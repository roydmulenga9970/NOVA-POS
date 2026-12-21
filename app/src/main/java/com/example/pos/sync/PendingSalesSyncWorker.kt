package com.example.pos.sync

import android.content.Context
import android.util.Log
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.example.pos.data.AppDatabase
import com.example.pos.data.PendingSale
import com.example.pos.network.ApiClient
import com.example.pos.network.FeatureFlags
import com.example.pos.network.TokenStore
import com.example.pos.network.dto.SaleRequestDto
import com.google.gson.Gson
import retrofit2.HttpException
import java.io.IOException
import java.util.concurrent.TimeUnit

/**
 * Phase D3: WorkManager worker that drains the Room pending_sales queue.
 *
 * Each entry was created by CounterActivity.performCheckoutServerMode with a
 * frozen SaleRequestDto (requestJson) and a UUID idempotency key. The worker
 * replays the POST /api/sales request with the same Idempotency-Key header.
 * Backend D1 is idempotent: a replay of a previously-submitted sale returns
 * the original sale (201) and creates no new row / no extra stock deduction.
 *
 * Status transitions:
 *   PENDING / FAILED_RETRY -> SYNCED         on 201
 *   PENDING / FAILED_RETRY -> FAILED_RETRY   on transient error (network, 5xx)
 *   PENDING / FAILED_RETRY -> FAILED_PERMANENT on invalid or conflicting sale
 *   PENDING / FAILED_RETRY -> FAILED_AUTH      on 401 (token expired)
 *   PENDING / FAILED_RETRY -> FAILED_RETRY     on recoverable stock shortage,
 *                                                network or server error
 *
 * Constraints: NetworkType.CONNECTED — WorkManager automatically retries
 * when connectivity returns. Periodic (15 min) ensures eventual drain.
 * One-time enqueues on app launch + after login for faster pickup.
 *
 * Queue isolation: only sales belonging to the configured business and
 * currently authenticated employee are selected. Other employees' sales
 * remain queued until that employee authenticates again.
 */
class PendingSalesSyncWorker(
    context: Context,
    params: WorkerParameters
) : CoroutineWorker(context, params) {

    companion object {
        private const val TAG = "PendingSalesSync"
        private const val WORK_NAME_PERIODIC = "pending_sales_sync_periodic"
        private const val WORK_NAME_IMMEDIATE = "pending_sales_sync_immediate"

        fun schedulePeriodic(context: Context) {
            val request = PeriodicWorkRequestBuilder<PendingSalesSyncWorker>(
                15, TimeUnit.MINUTES
            )
                .setConstraints(
                    Constraints.Builder()
                        .setRequiredNetworkType(NetworkType.CONNECTED)
                        .build()
                )
                .build()
            WorkManager.getInstance(context).enqueueUniquePeriodicWork(
                WORK_NAME_PERIODIC,
                ExistingPeriodicWorkPolicy.KEEP,
                request
            )
        }

        fun enqueueImmediate(context: Context) {
            val request = OneTimeWorkRequestBuilder<PendingSalesSyncWorker>()
                .setConstraints(
                    Constraints.Builder()
                        .setRequiredNetworkType(NetworkType.CONNECTED)
                        .build()
                )
                .setBackoffCriteria(
                    BackoffPolicy.EXPONENTIAL,
                    30,
                    TimeUnit.SECONDS
                )
                .build()
            WorkManager.getInstance(context).enqueueUniqueWork(
                WORK_NAME_IMMEDIATE,
                ExistingWorkPolicy.REPLACE,
                request
            )
        }
    }

    override suspend fun doWork(): Result {
        if (!FeatureFlags.SERVER_MODE) {
            Log.d(TAG, "SERVER_MODE=false, skipping")
            return Result.success()
        }

        val ctx = applicationContext
        val identity = TokenStore.identity(ctx)
        if (identity == null || identity.token.isBlank()) {
            Log.d(TAG, "No complete auth identity - skipping pending-sale sync")
            return Result.success()
        }

        // Ensure ApiClient is initialised; init is idempotent.
        ApiClient.init(ctx)

        val db = AppDatabase.getDatabase(ctx)
        val pending = db.pendingSaleDao().getPending(
            FeatureFlags.DEFAULT_BUSINESS_ID,
            identity.employeeId
        )
        if (pending.isEmpty()) {
            Log.d(TAG, "No pending sales")
            return Result.success()
        }

        Log.d(TAG, "Draining ${pending.size} pending sale(s)")
        val gson = Gson()
        var needsRetry = false

        for (sale in pending) {
            val activeIdentity = TokenStore.identity(ctx)
            if (activeIdentity == null ||
                activeIdentity.employeeId != identity.employeeId ||
                activeIdentity.token != identity.token) {
                Log.w(TAG, "Active identity changed; stopping this sync run")
                break
            }

            val request: SaleRequestDto = try {
                gson.fromJson(sale.requestJson, SaleRequestDto::class.java)
            } catch (e: Exception) {
                Log.e(TAG, "Corrupt pending sale #${sale.id}", e)
                db.pendingSaleDao().markFailed(
                    sale.id,
                    PendingSale.STATUS_FAILED_PERMANENT,
                    "Corrupt payload - requires manual review",
                    System.currentTimeMillis()
                )
                continue
            }

            try {
                val response = ApiClient.service()
                    .createSale(sale.idempotencyKey, request)
                db.pendingSaleDao().markSynced(
                    sale.id,
                    System.currentTimeMillis()
                )
                Log.d(TAG, "Synced pending sale #${sale.id} -> server #${response.id}")
            } catch (e: HttpException) {
                val code = e.code()
                val errorBody = try {
                    e.response()?.errorBody()?.string().orEmpty()
                } catch (_: Exception) {
                    ""
                }
                val errorCode = if (code == 409) extractErrorCode(errorBody) else ""
                val isIdempotencyConflict = code == 409 && errorCode == "IDEMPOTENCY_KEY_REUSED"
                val isStockShortage = code == 409 && (
                    errorCode == "INSUFFICIENT_STOCK" ||
                        (errorCode.isEmpty() && errorBody.contains("Insufficient stock", ignoreCase = true))
                    )
                val isPermanent = code == 400 || code == 403 || code == 404 ||
                    (code in 405..499 && code != 408 && code != 409 && code != 429) ||
                    isIdempotencyConflict ||
                    (code == 409 && !isStockShortage)

                Log.w(TAG, "Pending sale #${sale.id} HTTP $code: ${e.message()}")
                when {
                    code == 401 -> {
                        db.pendingSaleDao().markFailed(
                            sale.id,
                            PendingSale.STATUS_FAILED_AUTH,
                            "HTTP 401",
                            System.currentTimeMillis()
                        )
                        TokenStore.clear(ctx)
                        Log.w(TAG, "Auth expired - stopping sync")
                        break
                    }
                    isPermanent -> {
                        val detail = errorBody.take(300).ifBlank { "HTTP $code - requires manual review" }
                        db.pendingSaleDao().markFailed(
                            sale.id,
                            PendingSale.STATUS_FAILED_PERMANENT,
                            detail,
                            System.currentTimeMillis()
                        )
                        Log.w(TAG, "Sale #${sale.id} permanently rejected")
                    }
                    else -> {
                        db.pendingSaleDao().markFailed(
                            sale.id,
                            PendingSale.STATUS_FAILED_RETRY,
                            "HTTP $code",
                            System.currentTimeMillis()
                        )
                        needsRetry = true
                    }
                }
            } catch (e: IOException) {
                Log.w(TAG, "Pending sale #${sale.id} network error", e)
                db.pendingSaleDao().markFailed(
                    sale.id,
                    PendingSale.STATUS_FAILED_RETRY,
                    "Network error",
                    System.currentTimeMillis()
                )
                needsRetry = true
            } catch (e: Exception) {
                Log.e(TAG, "Pending sale #${sale.id} unexpected error", e)
                db.pendingSaleDao().markFailed(
                    sale.id,
                    PendingSale.STATUS_FAILED_RETRY,
                    e.message ?: "Error",
                    System.currentTimeMillis()
                )
                needsRetry = true
            }
        }

        return if (needsRetry) Result.retry() else Result.success()
    }

private fun extractErrorCode(errorBody: String): String {
    if (errorBody.isBlank()) return ""
    val startKey = "\"code\""
    val idx = errorBody.indexOf(startKey)
    if (idx < 0) return ""
    val colonIdx = errorBody.indexOf(':', idx + startKey.length)
    if (colonIdx < 0) return ""
    val firstQuote = errorBody.indexOf('"', colonIdx + 1)
    if (firstQuote < 0) return ""
    val secondQuote = errorBody.indexOf('"', firstQuote + 1)
    if (secondQuote < 0) return ""
    return errorBody.substring(firstQuote + 1, secondQuote).trim()
}
}
