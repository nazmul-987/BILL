package com.example.data.dao

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import com.example.data.model.BillEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface BillDao {
    @Query("SELECT * FROM bills ORDER BY timestamp DESC")
    fun getAllBills(): Flow<List<BillEntity>>

    @Query("SELECT * FROM bills")
    suspend fun getAllBillsOnce(): List<BillEntity>

    @Query("SELECT * FROM bills WHERE id = :id")
    suspend fun getBillById(id: Long): BillEntity?

    @Query("SELECT * FROM bills WHERE acc LIKE '%' || :query || '%' OR trx LIKE '%' || :query || '%' OR date LIKE '%' || :query || '%' OR last LIKE '%' || :query || '%' ORDER BY timestamp DESC")
    fun searchBills(query: String): Flow<List<BillEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertBill(bill: BillEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertBills(bills: List<BillEntity>)

    @Update
    suspend fun updateBill(bill: BillEntity)

    @Update
    suspend fun updateBills(bills: List<BillEntity>)

    @Delete
    suspend fun deleteBill(bill: BillEntity)

    @Query("DELETE FROM bills WHERE id = :id")
    suspend fun deleteBillById(id: Long)

    @Query("DELETE FROM bills")
    suspend fun clearAllBills()

    @Transaction
    suspend fun replaceAllBills(bills: List<BillEntity>) {
        clearAllBills()
        if (bills.isNotEmpty()) {
            insertBills(bills)
        }
    }

    @Query("SELECT COUNT(*) FROM bills WHERE acc = :accountNo")
    suspend fun getAccountOccurrenceCount(accountNo: String): Int

    @Query("UPDATE bills SET trx = UPPER(TRIM(trx)) WHERE trx != UPPER(TRIM(trx))")
    suspend fun normalizeAllTrxUppercase()
}
