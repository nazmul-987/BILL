package com.example

import com.example.data.model.BillEntity
import com.example.ui.BillFormState
import com.example.ui.BillUiState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ExampleUnitTest {
    @Test
    fun addition_isCorrect() {
        assertEquals(4, 2 + 2)
    }

    @Test
    fun billEntity_editUpdatesFieldsCorrectly() {
        val original = BillEntity(
            id = 101L,
            acc = "12345678",
            amount = 1500.0,
            last = "5678",
            trx = "TX123",
            date = "09/11/2026"
        )

        // User edits typo in account number and amount
        val edited = original.copy(
            acc = "12345679",
            amount = 1750.50,
            last = "5679"
        )

        assertEquals(101L, edited.id)
        assertEquals("12345679", edited.acc)
        assertEquals(1750.50, edited.amount, 0.001)
        assertEquals("5679", edited.last)
        assertEquals("TX123", edited.trx)
        assertNotEquals(original.acc, edited.acc)
    }

    @Test
    fun billEntity_groupingAndTotalCalculation() {
        val bills = listOf(
            BillEntity(id = 1L, acc = "1001", amount = 1000.0, date = "09/11/2026"),
            BillEntity(id = 2L, acc = "1002", amount = 2500.0, date = "09/11/2026"),
            BillEntity(id = 3L, acc = "1003", amount = 500.0, date = "08/11/2026")
        )

        val grouped = bills.groupBy { it.date }
        assertEquals(2, grouped.size)
        assertEquals(3500.0, grouped["09/11/2026"]!!.sumOf { it.amount }, 0.001)
        assertEquals(500.0, grouped["08/11/2026"]!!.sumOf { it.amount }, 0.001)
    }

    @Test
    fun billFormState_pinFlagsAndUiStateHiddenDefault() {
        val defaultUi = BillUiState()
        assertFalse(defaultUi.isBillListVisible)

        val pinnedForm = BillFormState(
            last = "8899",
            date = "13/11/2026",
            isLastPinned = true,
            isDatePinned = true
        )
        assertTrue(pinnedForm.isLastPinned)
        assertTrue(pinnedForm.isDatePinned)
        assertEquals("8899", pinnedForm.last)
        assertEquals("13/11/2026", pinnedForm.date)
    }

    @Test
    fun billNumberLengthAndThemeModes_areConfiguredCorrectly() {
        assertEquals(13, com.example.ui.EXACT_BILL_NUMBER_LENGTH)
        assertEquals(3, com.example.ui.theme.ThemeMode.entries.size)
        assertEquals(5, com.example.ui.components.AppTab.entries.size)
        assertFalse("123456789012".length == com.example.ui.EXACT_BILL_NUMBER_LENGTH)
        assertTrue("1234567890123".length == com.example.ui.EXACT_BILL_NUMBER_LENGTH)
        assertFalse("12345678901234".length == com.example.ui.EXACT_BILL_NUMBER_LENGTH)
    }

    @Test
    fun appLanguages_bengaliAndEnglishConfiguredProperly() {
        assertEquals(2, com.example.ui.theme.AppLanguage.entries.size)
        assertEquals(com.example.ui.theme.AppLanguage.BN, com.example.ui.theme.BengaliStrings.language)
        assertEquals(com.example.ui.theme.AppLanguage.EN, com.example.ui.theme.EnglishStrings.language)
        assertNotEquals(
            com.example.ui.theme.BengaliStrings.appTitle,
            com.example.ui.theme.EnglishStrings.appTitle
        )
        assertNotEquals(
            com.example.ui.theme.BengaliStrings.tabLedger,
            com.example.ui.theme.EnglishStrings.tabLedger
        )
        assertNotEquals(
            com.example.ui.theme.BengaliStrings.tabPending,
            com.example.ui.theme.EnglishStrings.tabPending
        )
    }

    @Test
    fun pendingAndPaidBills_totalsStayIsolatedAndPromotionMovesBill() {
        val bills = listOf(
            BillEntity(id = 1L, acc = "1234567890123", amount = 1200.0, last = "4455", trx = "TX1", date = "23/11/2026", isPaid = true),
            BillEntity(id = 2L, acc = "9876543210123", amount = 800.0, last = "", trx = "", date = "23/11/2026", isPaid = false)
        )

        val paidBefore = bills.filter { it.isPaid }
        val pendingBefore = bills.filter { !it.isPaid }
        assertEquals(1200.0, paidBefore.sumOf { it.amount }, 0.001)
        assertEquals(800.0, pendingBefore.sumOf { it.amount }, 0.001)

        val promoted = pendingBefore.first().copy(last = "9911", trx = "TX99", isPaid = true)
        val after = listOf(paidBefore.first(), promoted)
        assertEquals(2, after.count { it.isPaid })
        assertEquals(0, after.count { !it.isPaid })
        assertEquals(2000.0, after.sumOf { it.amount }, 0.001)
    }

    @Test
    fun normalizeTrxId_convertsToUppercaseWhilePreservingCharacters() {
        assertEquals("TX98AB12", com.example.data.model.normalizeTrxId("  tx98ab12  "))
        assertEquals("BK-77X/90_Z", com.example.data.model.normalizeTrxId("bk-77x/90_z"))
        assertEquals("NGD123456", com.example.data.model.normalizeTrxId("Ngd123456"))
        assertEquals("", com.example.data.model.normalizeTrxId("   "))
    }

    @Test
    fun extractTrxIdFromClipboard_parsesSmsAndPlainText() {
        assertEquals(
            "9K8L7M6N5P",
            com.example.data.model.extractTrxIdFromClipboard("You have paid Tk 1,250.00. Fee Tk 0.00. TrxID 9k8l7m6n5p at 23/11/2026")
        )
        assertEquals(
            "72AB9C1D",
            com.example.data.model.extractTrxIdFromClipboard("Bill Pay successful. TxnID: 72ab9c1d. Balance Tk 500.")
        )
        assertEquals(
            "TX8899AA",
            com.example.data.model.extractTrxIdFromClipboard("  tx8899aa  ")
        )
        assertEquals("", com.example.data.model.extractTrxIdFromClipboard("   "))
    }

    @Test
    fun backupHelpers_handleFormattedAmountsDatesAndDeduplication() {
        val dummyDao = object : com.example.data.dao.BillDao {
            override fun getAllBills() = kotlinx.coroutines.flow.flowOf(emptyList<BillEntity>())
            override suspend fun getAllBillsOnce() = emptyList<BillEntity>()
            override suspend fun getBillById(id: Long): BillEntity? = null
            override fun searchBills(query: String) = kotlinx.coroutines.flow.flowOf(emptyList<BillEntity>())
            override suspend fun insertBill(bill: BillEntity) = 0L
            override suspend fun insertBills(bills: List<BillEntity>) = Unit
            override suspend fun updateBill(bill: BillEntity) = Unit
            override suspend fun updateBills(bills: List<BillEntity>) = Unit
            override suspend fun deleteBill(bill: BillEntity) = Unit
            override suspend fun deleteBillById(id: Long) = Unit
            override suspend fun clearAllBills() = Unit
            override suspend fun getAccountOccurrenceCount(accountNo: String) = 0
            override suspend fun normalizeAllTrxUppercase() = Unit
        }
        val repo = com.example.data.repository.BillRepository(dummyDao)

        assertEquals(1250.5, repo.parseSafeAmount("৳ 1,250.50")!!, 0.001)
        assertEquals(null, repo.parseSafeAmount("invalid"))
        assertEquals(null, repo.parseSafeAmount(Double.NaN))
        assertEquals("01/12/2026", repo.normalizeImportedDate("2026-12-01"))
        assertEquals("01/12/2026", repo.normalizeImportedDate("01/12/2026"))

        val billA = BillEntity(id = 1L, acc = "1234567890123", amount = 500.0, last = "1122", trx = "tx11", date = "01/12/2026", isPaid = true)
        val billB = BillEntity(id = 99L, acc = "1234567890123", amount = 500.0, last = "1122", trx = "TX11", date = "01/12/2026", isPaid = true)
        val billDue = billB.copy(isPaid = false)
        assertEquals(repo.billDedupeKey(billA), repo.billDedupeKey(billB))
        assertNotEquals(repo.billDedupeKey(billB), repo.billDedupeKey(billDue))
    }

    @Test
    fun restoreParsedBackup_supportsBothMergeAndReplaceModes() = kotlinx.coroutines.test.runTest {
        val backingList = mutableListOf(
            BillEntity(id = 1L, acc = "1234567890123", amount = 500.0, last = "1122", trx = "TX01", date = "01/12/2026", isPaid = true),
            BillEntity(id = 2L, acc = "2234567890123", amount = 300.0, last = "", trx = "", date = "01/12/2026", isPaid = false)
        )
        val inMemoryDao = object : com.example.data.dao.BillDao {
            override fun getAllBills() = kotlinx.coroutines.flow.flowOf(backingList.toList())
            override suspend fun getAllBillsOnce() = backingList.toList()
            override suspend fun getBillById(id: Long) = backingList.find { it.id == id }
            override fun searchBills(query: String) = kotlinx.coroutines.flow.flowOf(backingList.toList())
            override suspend fun insertBill(bill: BillEntity): Long {
                backingList.add(bill.copy(id = (backingList.size + 1).toLong()))
                return backingList.last().id
            }
            override suspend fun insertBills(bills: List<BillEntity>) {
                bills.forEach { backingList.add(it.copy(id = (backingList.size + 1).toLong())) }
            }
            override suspend fun updateBill(bill: BillEntity) = Unit
            override suspend fun updateBills(bills: List<BillEntity>) = Unit
            override suspend fun deleteBill(bill: BillEntity) = Unit
            override suspend fun deleteBillById(id: Long) = Unit
            override suspend fun clearAllBills() { backingList.clear() }
            override suspend fun getAccountOccurrenceCount(accountNo: String) = backingList.count { it.acc == accountNo }
            override suspend fun normalizeAllTrxUppercase() = Unit
        }
        val repo = com.example.data.repository.BillRepository(inMemoryDao)

        val driveBackupBills = listOf(
            BillEntity(id = 10L, acc = "1234567890123", amount = 500.0, last = "1122", trx = "tx01", date = "01/12/2026", isPaid = true),
            BillEntity(id = 11L, acc = "3234567890123", amount = 950.0, last = "7788", trx = "tx99", date = "2026-12-01", isPaid = true)
        )

        val mergeRes = repo.restoreParsedBackup(
            driveBackupBills,
            com.example.data.repository.BillRepository.RestoreMode.MERGE_NO_DUPLICATES
        )
        assertEquals(1, mergeRes.importedCount)
        assertEquals(1, mergeRes.skippedDuplicates)
        assertEquals(3, backingList.size)
        assertEquals("TX99", backingList.last().trx)
        assertEquals("01/12/2026", backingList.last().date)

        val replaceRes = repo.restoreParsedBackup(
            driveBackupBills,
            com.example.data.repository.BillRepository.RestoreMode.REPLACE_LOCAL
        )
        assertEquals(2, replaceRes.importedCount)
        assertEquals(2, backingList.size)
        assertTrue(backingList.none { it.acc == "2234567890123" })
    }

    @Test
    fun driveBackupUiState_defaultsAreDisconnectedAndAutoSyncEnabled() {
        val state = com.example.ui.DriveBackupUiState()
        assertFalse(state.isConnected)
        assertTrue(state.autoSyncEnabled)
        assertEquals(com.example.ui.DriveSyncStatus.DISCONNECTED, state.status)
        assertEquals("electricity_bill_backup.json", com.example.data.drive.GoogleDriveBackupManager.BACKUP_FILE_NAME)
    }

    @Test
    fun jsonBackupHelpers_handleBengaliDigitsIsoDatesAndWrappedText() {
        val dummyDao = object : com.example.data.dao.BillDao {
            override fun getAllBills() = kotlinx.coroutines.flow.flowOf(emptyList<BillEntity>())
            override suspend fun getAllBillsOnce() = emptyList<BillEntity>()
            override suspend fun getBillById(id: Long): BillEntity? = null
            override fun searchBills(query: String) = kotlinx.coroutines.flow.flowOf(emptyList<BillEntity>())
            override suspend fun insertBill(bill: BillEntity) = 0L
            override suspend fun insertBills(bills: List<BillEntity>) = Unit
            override suspend fun updateBill(bill: BillEntity) = Unit
            override suspend fun updateBills(bills: List<BillEntity>) = Unit
            override suspend fun deleteBill(bill: BillEntity) = Unit
            override suspend fun deleteBillById(id: Long) = Unit
            override suspend fun clearAllBills() = Unit
            override suspend fun getAccountOccurrenceCount(accountNo: String) = 0
            override suspend fun normalizeAllTrxUppercase() = Unit
        }
        val repo = com.example.data.repository.BillRepository(dummyDao)

        assertEquals("1234567890", repo.convertBengaliDigits("১২৩৪৫৬৭৮৯০"))
        assertEquals(1250.5, repo.parseSafeAmount("Tk ১,২৫০.৫০")!!, 0.001)
        assertEquals(700.0, repo.parseSafeAmount("BDT 700")!!, 0.001)
        assertEquals("05/03/2026", repo.normalizeImportedDate("2026-03-05T14:22:10Z"))
        assertEquals("05/03/2026", repo.normalizeImportedDate("2026/3/5"))
        assertEquals("05/03/2026", repo.normalizeImportedDate("৫/৩/২০২৬"))
        assertEquals(
            "[{\"acc\":\"1234567890123\",\"amount\":500}]",
            repo.extractJsonPayload("\uFEFFBackup note:\n[{\"acc\":\"1234567890123\",\"amount\":500}]\n--end")
        )
    }
}
