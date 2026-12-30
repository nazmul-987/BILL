package com.example.data.model

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "bills",
    indices = [
        Index(value = ["acc"]),
        Index(value = ["date"]),
        Index(value = ["timestamp"]),
        Index(value = ["isPaid"])
    ]
)
data class BillEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val acc: String,
    val amount: Double,
    val last: String = "",
    val trx: String = "",
    val date: String,
    val timestamp: Long = System.currentTimeMillis(),
    val utilityProvider: String = "Electricity",
    val customerPhone: String = "",
    val isPaid: Boolean = true
)

fun normalizeTrxId(raw: String): String = raw.trim().uppercase(java.util.Locale.ROOT)

private val SMS_TRX_REGEX = Regex(
    """(?i)(?:trx\s*id|txn\s*id|txnid|trxid|tx\s*id|reference|ref)\s*[:#\-]?\s*([A-Za-z0-9\-_]{4,32})"""
)

fun extractTrxIdFromClipboard(raw: String): String {
    val trimmed = raw.trim()
    if (trimmed.isEmpty()) return ""
    val smsMatch = SMS_TRX_REGEX.find(trimmed)
    if (smsMatch != null) {
        return normalizeTrxId(smsMatch.groupValues[1])
    }
    return normalizeTrxId(trimmed.lineSequence().firstOrNull().orEmpty())
}

