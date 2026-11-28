package com.pocketdev.advance_erp.data.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import com.pocketdev.advance_erp.data.entity.ChartOfAccount
import com.pocketdev.advance_erp.data.entity.JournalEntry
import com.pocketdev.advance_erp.data.entity.JournalLine
import kotlinx.coroutines.flow.Flow

@Dao
interface AccountingDao {

    // Chart of Accounts
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAccount(account: ChartOfAccount)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAccounts(accounts: List<ChartOfAccount>)

    @Query("SELECT * FROM chart_of_accounts ORDER BY accountCode ASC")
    fun getAllAccounts(): Flow<List<ChartOfAccount>>

    @Query("SELECT * FROM chart_of_accounts ORDER BY accountCode ASC")
    suspend fun getAllAccountsSync(): List<ChartOfAccount>

    @Query("SELECT * FROM chart_of_accounts WHERE id = :id")
    suspend fun getAccountById(id: String): ChartOfAccount?

    @Query("SELECT * FROM chart_of_accounts WHERE accountCode = :code")
    suspend fun getAccountByCode(code: String): ChartOfAccount?

    @Update
    suspend fun updateAccount(account: ChartOfAccount)

    /** Cash, bank and mobile-banking accounts (money accounts), ordered by kind then code. */
    @Query("""
        SELECT * FROM chart_of_accounts WHERE accountSubType IS NOT NULL AND isActive = 1
        ORDER BY CASE accountSubType WHEN 'CASH' THEN 0 WHEN 'BANK' THEN 1 ELSE 2 END, accountCode ASC
    """)
    fun getLiquidAccounts(): Flow<List<ChartOfAccount>>

    @Query("SELECT * FROM chart_of_accounts WHERE accountSubType IS NOT NULL AND isActive = 1 ORDER BY accountCode ASC")
    suspend fun getLiquidAccountsSync(): List<ChartOfAccount>

    @Query("DELETE FROM chart_of_accounts WHERE id = :accountId")
    suspend fun deleteAccountById(accountId: String)

    @Query("SELECT COUNT(*) FROM journal_lines WHERE accountId = :accountId")
    suspend fun getLineCountForAccount(accountId: String): Int

    // Journal Entries & Lines
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertJournalEntry(entry: JournalEntry)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertJournalLines(lines: List<JournalLine>)

    @Query("SELECT * FROM journal_entries ORDER BY entryDate DESC, createdAt DESC")
    fun getAllJournalEntries(): Flow<List<JournalEntry>>

    @Query("SELECT * FROM journal_entries WHERE id = :entryId")
    suspend fun getJournalEntryById(entryId: String): JournalEntry?

    @Query("SELECT * FROM journal_lines WHERE journalEntryId = :entryId ORDER BY isDebit DESC, accountCode ASC")
    fun getLinesForEntry(entryId: String): Flow<List<JournalLine>>

    @Query("SELECT * FROM journal_lines WHERE journalEntryId = :entryId ORDER BY isDebit DESC, accountCode ASC")
    suspend fun getLinesForEntrySync(entryId: String): List<JournalLine>

    @Query("SELECT * FROM journal_lines WHERE accountId = :accountId ORDER BY id ASC")
    fun getLinesForAccount(accountId: String): Flow<List<JournalLine>>

    @Query("SELECT COUNT(*) FROM journal_entries")
    suspend fun getEntryCount(): Int

    @Query("UPDATE journal_entries SET isReversed = 1, reversalEntryId = :reversalEntryId WHERE id = :originalEntryId")
    suspend fun markEntryReversed(originalEntryId: String, reversalEntryId: String)

    @Transaction
    suspend fun postJournalEntryWithLines(entry: JournalEntry, lines: List<JournalLine>) {
        insertJournalEntry(entry)
        insertJournalLines(lines)
    }

    @Query("""
        SELECT jl.* FROM journal_lines jl
        INNER JOIN journal_entries je ON jl.journalEntryId = je.id
        WHERE je.isPosted = 1 AND je.isReversed = 0
          AND je.referenceType != 'REVERSAL' AND je.reversalOfEntryId IS NULL
    """)
    suspend fun getActivePostedLines(): List<JournalLine>

    @Query("""
        SELECT jl.* FROM journal_lines jl
        INNER JOIN journal_entries je ON jl.journalEntryId = je.id
        WHERE je.isPosted = 1 AND je.isReversed = 0
          AND je.referenceType != 'REVERSAL' AND je.reversalOfEntryId IS NULL
          AND je.entryDate <= :upToMillis
    """)
    suspend fun getActivePostedLinesUpTo(upToMillis: Long): List<JournalLine>

    @Query("""
        SELECT jl.* FROM journal_lines jl
        INNER JOIN journal_entries je ON jl.journalEntryId = je.id
        WHERE je.isPosted = 1 AND je.isReversed = 0
          AND je.referenceType != 'REVERSAL' AND je.reversalOfEntryId IS NULL
          AND je.entryDate >= :fromMillis AND je.entryDate <= :toMillis
    """)
    suspend fun getActivePostedLinesInRange(fromMillis: Long, toMillis: Long): List<JournalLine>

    @Query("""
        SELECT COALESCE(SUM(CASE WHEN jl.isDebit = 1 THEN jl.amountMinor ELSE -jl.amountMinor END), 0)
        FROM journal_lines jl
        INNER JOIN journal_entries je ON jl.journalEntryId = je.id
        WHERE je.isPosted = 1 AND je.isReversed = 0
          AND je.referenceType != 'REVERSAL' AND je.reversalOfEntryId IS NULL
          AND jl.accountCode = :accountCode
    """)
    suspend fun getNetDebitBalanceForAccount(accountCode: String): Long

    @Query("SELECT * FROM journal_entries WHERE referenceType = :refType AND referenceId = :refId AND isReversed = 0")
    suspend fun getActiveEntriesForReference(refType: String, refId: String): List<JournalEntry>

    @Query("""
        SELECT * FROM journal_entries
        WHERE referenceType = 'PO_FREIGHT_PAYMENT' AND referenceId = :orderId AND isPosted = 1 AND isReversed = 0
        ORDER BY entryDate DESC, createdAt DESC
    """)
    fun getActiveFreightPaymentsForOrder(orderId: String): Flow<List<JournalEntry>>

    @Query("""
        SELECT * FROM journal_entries
        WHERE referenceType = 'PO_IMPORT_EXPENSE' AND referenceId = :orderId AND isPosted = 1 AND isReversed = 0
        ORDER BY entryDate DESC, createdAt DESC
    """)
    fun getActiveImportExpenseEntriesForOrder(orderId: String): Flow<List<JournalEntry>>

    @Query("""
        SELECT * FROM journal_entries WHERE isPosted = 1 AND isReversed = 0
        AND referenceType IN ('CUSTOMER_LEDGER_DEBIT_ADJUSTMENT', 'CUSTOMER_LEDGER_CREDIT_ADJUSTMENT')
        AND (:customerId IS NULL OR referenceId = :customerId)
        ORDER BY entryDate, createdAt, id
    """)
    suspend fun getCustomerLedgerAdjustments(customerId: String?): List<JournalEntry>

    @Query("""
        SELECT * FROM journal_entries
        WHERE isPosted = 1 AND isReversed = 0
          AND referenceType IN ('CUSTOMER_LEDGER_DEBIT_ADJUSTMENT', 'CUSTOMER_LEDGER_CREDIT_ADJUSTMENT')
        ORDER BY entryDate, createdAt, id
    """)
    fun getAllCustomerLedgerAdjustmentsFlow(): Flow<List<JournalEntry>>

    @Query("""
        SELECT * FROM journal_entries WHERE isPosted = 1 AND isReversed = 0
        AND referenceType IN ('SUPPLIER_LEDGER_CREDIT_ADJUSTMENT', 'SUPPLIER_LEDGER_DEBIT_ADJUSTMENT')
        AND (:supplierId IS NULL OR referenceId = :supplierId)
        ORDER BY entryDate, createdAt, id
    """)
    suspend fun getSupplierLedgerAdjustments(supplierId: String?): List<JournalEntry>

    @Query("""
        SELECT * FROM journal_entries
        WHERE isPosted = 1 AND isReversed = 0
          AND referenceType IN ('PO_FREIGHT_PAYMENT', 'FREIGHT_DUTY_PAYMENT', 'IMPORT_EXPENSE', 'POST_FINALIZE_IMPORT_EXPENSE', 'ADDITIONAL_COST', 'ADDITIONAL_PRODUCT_COST')
        ORDER BY entryDate ASC, createdAt ASC
    """)
    suspend fun getActiveImportCashJournalEntriesSync(): List<JournalEntry>
}
