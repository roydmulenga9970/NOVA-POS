package com.example.pos.network

import com.example.pos.network.dto.AdminLoginRequestDto
import com.example.pos.network.dto.AuthResponseDto
import com.example.pos.network.dto.CashierLoginRequestDto
import com.example.pos.network.dto.OverviewResponseDto
import com.example.pos.network.dto.ProductDto
import com.example.pos.network.dto.SaleRequestDto
import com.example.pos.network.dto.SaleResponseDto
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.POST
import retrofit2.http.Path
import retrofit2.http.Query
import retrofit2.http.Header

/**
 * Retrofit interface for the NOVEX Retail POS backend.
 *
 * All methods are suspend functions (Retrofit 2.11 native support).
 * Callers use try/catch to handle:
 *   - retrofit2.HttpException     (non-2xx status; check .code())
 *   - java.io.IOException         (network, timeout, DNS)
 *   - com.google.gson.JsonParseException (unexpected response shape)
 *
 * Auth: the OkHttp interceptor in ApiClient attaches the Bearer token to
 * every request except /api/auth/ (login flows send no token and receive
 * no 401-clear treatment on failure).
 */
interface ApiService {

    // ---- Auth ----

    @POST("api/auth/admin-login")
    suspend fun adminLogin(
        @Body body: AdminLoginRequestDto
    ): AuthResponseDto

    @POST("api/auth/cashier-login")
    suspend fun cashierLogin(
        @Body body: CashierLoginRequestDto
    ): AuthResponseDto

    // ---- Products ----

    @GET("api/products")
    suspend fun getProducts(): List<ProductDto>

    @GET("api/products/{id}")
    suspend fun getProductById(@Path("id") id: Long): ProductDto

    // ---- Sales ----

    @POST("api/sales")
    suspend fun createSale(
        @Header("Idempotency-Key") idempotencyKey: String?,
        @Body body: SaleRequestDto
    ): SaleResponseDto

    @GET("api/sales")
    suspend fun getSales(): List<SaleResponseDto>

    @GET("api/sales/{id}")
    suspend fun getSaleById(@Path("id") id: Long): SaleResponseDto

    // ---- Analytics ----

    @GET("api/analytics/overview")
    suspend fun getOverview(
        @Query("from") fromIsoDate: String,
        @Query("to") toIsoDate: String
    ): OverviewResponseDto
}
