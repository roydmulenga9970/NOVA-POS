package com.example.pos.network.dto

// ============================================================
// Authentication DTOs — match server dto.*
// ============================================================

data class AdminLoginRequestDto(
    val businessId: Long,
    val pin: String
)

data class CashierLoginRequestDto(
    val businessId: Long,
    val name: String,
    val pin: String
)

data class AuthResponseDto(
    val accessToken: String,
    val tokenType: String,
    val expiresIn: Long,
    val employeeId: Long,
    val name: String,
    val role: String,
    val issuedAt: String,
    val expiresAt: String
)

// ============================================================
// Product DTOs — match server entity.Product (returned directly)
// Server uses Long IDs; Android Room uses Int. We hold Long here
// and translate at the boundary (not in this DTO).
// ============================================================

data class ProductDto(
    val id: Long,
    val name: String,
    val price: Double,
    val quantity: Int,
    val barcode: String,
    val lowStockThreshold: Int
)

// ============================================================
// Sale DTOs — match server dto.SaleRequest / SaleResponse
// ============================================================

data class SaleItemRequestDto(
    val productId: Long,
    val quantity: Int
)

data class SaleRequestDto(
    val items: List<SaleItemRequestDto>
)

data class SaleItemResponseDto(
    val productId: Long,
    val productName: String,
    val barcode: String,
    val quantity: Int,
    val unitPrice: Double,
    val lineTotal: Double
)

data class SaleResponseDto(
    val id: Long,
    val subtotal: Double,
    val total: Double,
    val paymentMethod: String,
    val paymentStatus: String,
    val createdAt: String,
    val items: List<SaleItemResponseDto>
)

// ============================================================
// Analytics DTOs — match server analytics.dto.OverviewResponse
// ============================================================

data class OverviewResponseDto(
    val revenue: Double,
    val completedSales: Long,
    val averageSaleValue: Double
)
