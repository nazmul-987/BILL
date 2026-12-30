package com.example.data.repository

import com.example.data.dao.BillDao
import com.example.data.model.BillEntity
import com.example.data.model.normalizeTrxId
import kotlinx.coroutines.flow.Flow
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class BillRepository(private val billDao: BillDao) {

    val allBills: Flow<List<BillEntity>> = billDao.getAllBills()

    fun searchBills(query: String): Flow<List<BillEntity>> = billDao.searchBills(query)

    suspend fun insert(bill: BillEntity): Long =
        billDao.insertBill(bill.copy(trx = normalizeTrxId(bill.trx)))

    suspend fun update(bill: BillEntity) =
        billDao.updateBill(bill.copy(trx = normalizeTrxId(bill.trx)))

    suspend fun updateBatch(bills: List<BillEntity>) {
        if (bills.isEmpty()) return
        billDao.updateBills(bills.map { it.copy(trx = normalizeTrxId(it.trx)) })
    }

    suspend fun normalizeExistingTrxIds() = billDao.normalizeAllTrxUppercase()

    suspend fun delete(bill: BillEntity) = billDao.deleteBill(bill)

    suspend fun deleteById(id: Long) = billDao.deleteBillById(id)

    suspend fun clearAll() = billDao.clearAllBills()

    suspend fun checkAccountDuplicates(accountNo: String): Int {
        if (accountNo.isBlank()) return 0
        return billDao.getAccountOccurrenceCount(accountNo.trim())
    }

    /**
     * Generates standard CSV matching Excel Auto-Sum format from the HTML dashboard.
     * Compatible with Microsoft Excel, Google Sheets, and LibreOffice.
     */
    fun generateExcelCsv(bills: List<BillEntity>): String {
        val sb = StringBuilder()
        // UTF-8 BOM for Excel to properly display UTF-8 characters
        sb.append("\uFEFF")
        sb.append("Serial,Account No,Amount,Last No,TRX ID,Date\n")

        // Group by Date preserving order
        val dateGroups = bills.groupBy { it.date }
        var grandTotal = 0.0

        for ((dateKey, group) in dateGroups) {
            sb.append("\"--- DATE: $dateKey ---\",\"\",\"\",\"\",\"\",\"\"\n")
            var subtotal = 0.0
            group.forEachIndexed { index, bill ->
                subtotal += bill.amount
                sb.append("${index + 1},\"${escapeCsv(bill.acc)}\",${"%.2f".format(Locale.US, bill.amount)},\"${escapeCsv(bill.last)}\",\"${escapeCsv(normalizeTrxId(bill.trx))}\",\"${bill.date}\"\n")
            }
            grandTotal += subtotal
            sb.append("\"Total ($dateKey):\",\"${group.size} Bills\",${"%.2f".format(Locale.US, subtotal)},\"\",\"\",\"\"\n")
            sb.append(",,,,,\n")
        }

        sb.append("\"GRAND TOTAL:\",\"All Days Combined\",${"%.2f".format(Locale.US, grandTotal)},\"\",\"\",\"\"\n")
        return sb.toString()
    }

    /**
     * Exports bill data into JSON format compatible with web HTML dashboard.
     */
    fun exportToJson(bills: List<BillEntity>): String {
        val jsonArray = JSONArray()
        for (bill in bills) {
            val safeAmount = if (bill.amount.isFinite() && bill.amount >= 0.0) bill.amount else 0.0
            val obj = JSONObject()
            obj.put("id", bill.id.toString())
            obj.put("acc", bill.acc.trim())
            obj.put("amount", safeAmount)
            obj.put("last", bill.last.trim())
            obj.put("trx", normalizeTrxId(bill.trx))
            obj.put("date", bill.date.trim())
            obj.put("timestamp", bill.timestamp)
            obj.put("utilityProvider", bill.utilityProvider)
            obj.put("customerPhone", bill.customerPhone)
            obj.put("isPaid", bill.isPaid)
            jsonArray.put(obj)
        }
        return jsonArray.toString(2)
    }

    enum class RestoreMode {
        MERGE_NO_DUPLICATES,
        REPLACE_LOCAL
    }

    data class BackupPreview(
        val paidCount: Int,
        val pendingCount: Int,
        val totalPaidAmount: Double,
        val totalPendingAmount: Double,
        val bills: List<BillEntity>
    )

    data class RestoreResult(
        val importedCount: Int,
        val skippedDuplicates: Int,
        val mode: RestoreMode,
        val totalInBackup: Int
    )

    suspend fun getAllBillsSnapshot(): List<BillEntity> = billDao.getAllBillsOnce()

    /**
     * Parses and validates JSON backup before mutating local Room storage.
     */
    fun previewJsonBackup(jsonString: String): BackupPreview {
        val parsed = parseBillsFromJson(jsonString)
        if (parsed.isEmpty()) {
            throw IllegalArgumentException("No valid bill records found in JSON")
        }
        var paidCount = 0
        var pendingCount = 0
        var totalPaid = 0.0
        var totalPending = 0.0
        for (bill in parsed) {
            if (bill.isPaid) {
                paidCount++
                totalPaid += bill.amount
            } else {
                pendingCount++
                totalPending += bill.amount
            }
        }
        return BackupPreview(
            paidCount = paidCount,
            pendingCount = pendingCount,
            totalPaidAmount = totalPaid,
            totalPendingAmount = totalPending,
            bills = parsed
        )
    }

    suspend fun restoreParsedBackup(bills: List<BillEntity>, mode: RestoreMode): RestoreResult {
        if (bills.isEmpty()) {
            throw IllegalArgumentException("No valid bill records found in backup")
        }
        val sanitized = bills.map {
            it.copy(
                id = 0L,
                acc = it.acc.trim(),
                last = it.last.trim(),
                trx = normalizeTrxId(it.trx),
                date = normalizeImportedDate(it.date)
            )
        }
        return when (mode) {
            RestoreMode.REPLACE_LOCAL -> {
                billDao.replaceAllBills(sanitized)
                RestoreResult(
                    importedCount = sanitized.size,
                    skippedDuplicates = 0,
                    mode = mode,
                    totalInBackup = sanitized.size
                )
            }
            RestoreMode.MERGE_NO_DUPLICATES -> {
                val existingKeys = billDao.getAllBillsOnce()
                    .map { billDedupeKey(it) }
                    .toHashSet()

                val newEntities = ArrayList<BillEntity>(sanitized.size)
                var skipped = 0
                for (bill in sanitized) {
                    val key = billDedupeKey(bill)
                    if (existingKeys.add(key)) {
                        newEntities.add(bill)
                    } else {
                        skipped++
                    }
                }
                if (newEntities.isNotEmpty()) {
                    billDao.insertBills(newEntities)
                }
                RestoreResult(
                    importedCount = newEntities.size,
                    skippedDuplicates = skipped,
                    mode = mode,
                    totalInBackup = sanitized.size
                )
            }
        }
    }

    /**
     * Parses JSON string and restores / imports bills without duplicates.
     */
    suspend fun importFromJson(jsonString: String): Int {
        val preview = previewJsonBackup(jsonString)
        return restoreParsedBackup(preview.bills, RestoreMode.MERGE_NO_DUPLICATES).importedCount
    }

    internal fun extractJsonPayload(rawJson: String): String {
        val cleaned = rawJson
            .removePrefix("\uFEFF")
            .trim()
        if (cleaned.isEmpty()) {
            throw IllegalArgumentException("Empty JSON content")
        }
        if (cleaned.startsWith("[") || cleaned.startsWith("{")) {
            return cleaned
        }
        // Fallback when user pasted JSON copied with extra chat/header text around it
        val firstBracket = cleaned.indexOf('[')
        val lastBracket = cleaned.lastIndexOf(']')
        val firstBrace = cleaned.indexOf('{')
        val lastBrace = cleaned.lastIndexOf('}')

        val hasArray = firstBracket >= 0 && lastBracket > firstBracket
        val hasObject = firstBrace >= 0 && lastBrace > firstBrace

        return when {
            hasArray && (!hasObject || firstBracket < firstBrace) ->
                cleaned.substring(firstBracket, lastBracket + 1)
            hasObject ->
                cleaned.substring(firstBrace, lastBrace + 1)
            else -> throw IllegalArgumentException("Invalid JSON format")
        }
    }

    internal fun parseBillsFromJson(rawJson: String): List<BillEntity> {
        val cleaned = extractJsonPayload(rawJson)

        val array: JSONArray = when {
            cleaned.startsWith("[") -> JSONArray(cleaned)
            cleaned.startsWith("{") -> {
                val root = JSONObject(cleaned)
                root.optJSONArray("bills")
                    ?: root.optJSONArray("data")
                    ?: root.optJSONArray("records")
                    ?: root.optJSONArray("backup")
                    ?: JSONArray().apply { put(root) }
            }
            else -> throw IllegalArgumentException("Invalid JSON format")
        }

        val entities = mutableListOf<BillEntity>()
        val defaultDate = SimpleDateFormat("dd/MM/yyyy", Locale.getDefault()).format(Date())

        for (i in 0 until array.length()) {
            val obj = array.optJSONObject(i) ?: continue
            val acc = convertBengaliDigits(
                firstNonBlankString(obj, "acc", "account", "accountNo", "account_no", "billNo", "bill_no", "billNumber")
            ).trim()
            val amount = parseSafeAmount(
                firstPresentValue(obj, "amount", "billAmount", "total", "taka")
            )
            val last = convertBengaliDigits(
                firstNonBlankString(obj, "last", "last4", "lastNo", "last_no", "last_4")
            ).trim()
            val trx = normalizeTrxId(
                firstNonBlankString(obj, "trx", "trxId", "trx_id", "transactionId", "transaction_id")
            )
            val date = normalizeImportedDate(
                firstNonBlankString(obj, "date", "billDate", "paymentDate").ifEmpty { defaultDate }
            )
            val isPaid = parseSafePaidFlag(obj, defaultValue = true)
            val utilityProvider = firstNonBlankString(obj, "utilityProvider").ifEmpty { "Electricity" }
            val customerPhone = convertBengaliDigits(firstNonBlankString(obj, "customerPhone")).trim()

            if (acc.isNotEmpty() && amount != null && amount > 0.0) {
                val ts = parseSafeTimestamp(obj.opt("timestamp"))
                entities.add(
                    BillEntity(
                        acc = acc,
                        amount = amount,
                        last = last,
                        trx = trx,
                        date = date,
                        timestamp = if (ts > 0L) ts else System.currentTimeMillis() + i,
                        utilityProvider = utilityProvider,
                        customerPhone = customerPhone,
                        isPaid = isPaid
                    )
                )
            }
        }
        return entities
    }

    internal fun convertBengaliDigits(input: String): String {
        val sb = StringBuilder(input.length)
        for (ch in input) {
            if (ch in '০'..'৯') {
                sb.append((ch - '০' + '0'.code).toChar())
            } else {
                sb.append(ch)
            }
        }
        return sb.toString()
    }

    internal fun normalizeImportedDate(rawDate: String): String {
        var trimmed = convertBengaliDigits(rawDate).trim()
        if (trimmed.contains("T") && trimmed.indexOf("T") >= 8) {
            trimmed = trimmed.substringBefore("T").trim()
        }
        val sep = when {
            trimmed.contains("-") -> "-"
            trimmed.contains("/") -> "/"
            else -> return trimmed
        }
        val parts = trimmed.split(sep).map { it.trim() }
        if (parts.size == 3 && parts.all { it.isNotEmpty() && it.all { c -> c.isDigit() } }) {
            return if (parts[0].length == 4) {
                // yyyy-MM-dd or yyyy/MM/dd -> dd/MM/yyyy
                "${parts[2].padStart(2, '0')}/${parts[1].padStart(2, '0')}/${parts[0]}"
            } else if (parts[2].length == 4) {
                // d/M/yyyy or dd-MM-yyyy -> dd/MM/yyyy
                "${parts[0].padStart(2, '0')}/${parts[1].padStart(2, '0')}/${parts[2]}"
            } else {
                trimmed
            }
        }
        return trimmed
    }

    internal fun billDedupeKey(bill: BillEntity): String {
        val amtStr = "%.2f".format(Locale.US, bill.amount)
        return "${bill.acc.trim()}|$amtStr|${bill.last.trim()}|${normalizeTrxId(bill.trx)}|${bill.date.trim()}|${bill.isPaid}"
    }

    private fun firstPresentValue(obj: JSONObject, vararg keys: String): Any? {
        for (key in keys) {
            if (obj.has(key) && !obj.isNull(key)) {
                return obj.opt(key)
            }
        }
        return null
    }

    private fun firstNonBlankString(obj: JSONObject, vararg keys: String): String {
        for (key in keys) {
            if (obj.has(key) && !obj.isNull(key)) {
                val value = obj.optString(key, "").trim()
                if (value.isNotEmpty() && !value.equals("null", ignoreCase = true)) {
                    return value
                }
            }
        }
        return ""
    }

    internal fun parseSafeAmount(raw: Any?): Double? {
        val parsed = when (raw) {
            is Number -> raw.toDouble()
            is String -> convertBengaliDigits(raw)
                .replace(",", "")
                .replace("৳", "")
                .replace("tk", "", ignoreCase = true)
                .replace("bdt", "", ignoreCase = true)
                .replace("\\s+".toRegex(), "")
                .trim()
                .toDoubleOrNull()
            else -> null
        } ?: return null
        return if (parsed.isFinite() && parsed > 0.0) parsed else null
    }

    private fun parseSafeTimestamp(raw: Any?): Long {
        return when (raw) {
            is Number -> raw.toLong()
            is String -> convertBengaliDigits(raw).trim().toDoubleOrNull()?.toLong() ?: 0L
            else -> 0L
        }
    }

    private fun parseSafePaidFlag(obj: JSONObject, defaultValue: Boolean): Boolean {
        for (key in listOf("isPaid", "is_paid", "paid")) {
            if (obj.has(key) && !obj.isNull(key)) {
                return when (val raw = obj.opt(key)) {
                    is Boolean -> raw
                    is Number -> raw.toInt() != 0
                    is String -> when (raw.trim().lowercase(Locale.ROOT)) {
                        "false", "0", "no", "pending", "due", "unpaid" -> false
                        "true", "1", "yes", "paid", "completed" -> true
                        else -> defaultValue
                    }
                    else -> defaultValue
                }
            }
        }
        if (obj.has("status") && !obj.isNull("status")) {
            return when (obj.optString("status", "").trim().lowercase(Locale.ROOT)) {
                "pending", "due", "unpaid", "false", "0" -> false
                "paid", "completed", "done", "true", "1" -> true
                else -> defaultValue
            }
        }
        return defaultValue
    }

    private fun escapeCsv(text: String): String {
        return text.replace("\"", "\"\"")
    }
}
