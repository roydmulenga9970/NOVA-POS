package com.example.pos.data

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "pending_sales",
    indices = [
        Index(value = ["idempotencyKey"], unique = true),
        Index(value = ["status"])
    ]
)
data class PendingSale(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val idempotencyKey: String,
    val requestJson: String,
    val businessId: Long,
    val employeeId: Long,
    val totalAmount: Double,
    val amountReceived: Double,
    val status: String,
    val attempts: Int = 0,
    val lastAttemptAt: Long? = null,
    val lastError: String? = null,
    val createdAt: Long = System.currentTimeMillis()
) {
    companion object {
        const val STATUS_PENDING = "PENDING"
        const val STATUS_SYNCED = "SYNCED"
        const val STATUS_FAILED_RETRY = "FAILED_RETRY"
        const val STATUS_FAILED_AUTH = "FAILED_AUTH"
        const val STATUS_FAILED_PERMANENT = "FAILED_PERMANENT"
    }
}
