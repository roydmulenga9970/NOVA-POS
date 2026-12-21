package com.example.pos.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query

@Dao
interface PendingSaleDao {

    @Insert
    suspend fun insert(sale: PendingSale): Long

    @Query("SELECT * FROM pending_sales WHERE businessId = :businessId AND employeeId = :employeeId AND status IN ('PENDING', 'FAILED_RETRY') ORDER BY createdAt ASC")
    suspend fun getPending(businessId: Long, employeeId: Long): List<PendingSale>

    @Query("UPDATE pending_sales SET status = 'PENDING', lastError = NULL WHERE businessId = :businessId AND employeeId = :employeeId AND status = 'FAILED_AUTH'")
    suspend fun requeueFailedAuthForIdentity(businessId: Long, employeeId: Long): Int

    @Query("SELECT * FROM pending_sales WHERE idempotencyKey = :key LIMIT 1")
    suspend fun getByKey(key: String): PendingSale?

    @Query("SELECT * FROM pending_sales WHERE id = :id LIMIT 1")
    suspend fun getById(id: Int): PendingSale?

    @Query("SELECT * FROM pending_sales ORDER BY createdAt DESC")
    suspend fun getAll(): List<PendingSale>

    @Query("SELECT COUNT(*) FROM pending_sales WHERE businessId = :businessId AND employeeId = :employeeId AND status IN ('PENDING', 'FAILED_RETRY')")
    suspend fun countPending(businessId: Long, employeeId: Long): Int

    @Query("SELECT COUNT(*) FROM pending_sales WHERE businessId = :businessId AND employeeId = :employeeId AND status = 'FAILED_AUTH'")
    suspend fun countFailedAuth(businessId: Long, employeeId: Long): Int

    @Query("SELECT COUNT(*) FROM pending_sales WHERE businessId = :businessId AND employeeId = :employeeId AND status = 'FAILED_PERMANENT'")
    suspend fun countFailedPermanent(businessId: Long, employeeId: Long): Int

    @Query("UPDATE pending_sales SET status = 'SYNCED', lastAttemptAt = :attemptTime, lastError = NULL WHERE id = :id")
    suspend fun markSynced(id: Int, attemptTime: Long)

    @Query("UPDATE pending_sales SET status = :status, lastError = :error, lastAttemptAt = :attemptTime, attempts = attempts + 1 WHERE id = :id")
    suspend fun markFailed(id: Int, status: String, error: String?, attemptTime: Long)

    @Query("DELETE FROM pending_sales WHERE id = :id")
    suspend fun deleteById(id: Int)
}
