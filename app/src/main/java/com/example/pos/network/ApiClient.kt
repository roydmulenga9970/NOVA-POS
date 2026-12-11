package com.example.pos.network

import android.content.Context
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import java.util.concurrent.TimeUnit

/**
 * Singleton Retrofit client for the NOVEX backend.
 *
 * Initialization: call [init] from the onCreate of the first Activity that
 * needs the API (SplashActivity, CashierLoginActivity, AdminLoginActivity,
 * CounterActivity, AdminDashboardActivity — each calls it defensively; the
 * call is idempotent, so duplicate calls cost nothing).
 *
 * Security behaviors:
 *   - Auth interceptor attaches `Authorization: Bearer <token>` to every
 *     request except paths starting with `/api/auth/` (login flows).
 *   - On HTTP 401 for any non-auth path, the token is cleared from
 *     TokenStore. The caller is responsible for navigating to login on 401;
 *     this layer cannot start an Activity from a background thread.
 *   - HTTP logging is BODY in debug builds, NONE in release. Tokens and PINs
 *     NEVER appear in release logs.
 */
object ApiClient {

    @Volatile
    private var initialized = false

    private lateinit var apiService: ApiService

    fun init(context: Context) {
        if (initialized) return
        synchronized(this) {
            if (initialized) return
            val appContext = context.applicationContext

            val logging = HttpLoggingInterceptor().apply {
                level = if (isDebugBuild()) {
                    HttpLoggingInterceptor.Level.BODY
                } else {
                    HttpLoggingInterceptor.Level.NONE
                }
            }

            val authInterceptor = AuthInterceptor(appContext)

            val okHttp = OkHttpClient.Builder()
                .addInterceptor(authInterceptor)
                .addInterceptor(logging)
                .connectTimeout(FeatureFlags.TIMEOUT_SECONDS, TimeUnit.SECONDS)
                .readTimeout(FeatureFlags.TIMEOUT_SECONDS, TimeUnit.SECONDS)
                .writeTimeout(FeatureFlags.TIMEOUT_SECONDS, TimeUnit.SECONDS)
                .build()

            val retrofit = Retrofit.Builder()
                .baseUrl(FeatureFlags.BASE_URL)
                .client(okHttp)
                .addConverterFactory(GsonConverterFactory.create())
                .build()

            apiService = retrofit.create(ApiService::class.java)
            initialized = true
        }
    }

    fun service(): ApiService {
        check(initialized) {
            "ApiClient.init(context) must be called before ApiClient.service()"
        }
        return apiService
    }

    private fun isDebugBuild(): Boolean {
        return try {
            val buildConfigClass = Class.forName("com.example.pos.BuildConfig")
            val debugField = buildConfigClass.getField("DEBUG")
            debugField.getBoolean(null)
        } catch (_: Throwable) {
            false
        }
    }
}

/**
 * Attaches the Bearer token to outgoing requests and clears it on HTTP 401
 * (except for `/api/auth/` paths, where 401 means "bad PIN", not "expired").
 */
private class AuthInterceptor(private val appContext: Context) : okhttp3.Interceptor {

    override fun intercept(chain: okhttp3.Interceptor.Chain): okhttp3.Response {
        val request = chain.request()
        val path = request.url.encodedPath

        // Login flows: no token attach, no 401-clear
        if (path.startsWith("/api/auth/")) {
            return chain.proceed(request)
        }

        val token = TokenStore.token(appContext)
        val authedRequest = if (!token.isNullOrBlank()) {
            request.newBuilder()
                .header("Authorization", "Bearer $token")
                .build()
        } else {
            request
        }

        val response = chain.proceed(authedRequest)

        if (response.code == 401) {
            TokenStore.clear(appContext)
        }

        return response
    }
}
