package com.example.data

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

@Dao
interface LedgerDao {

    @Query("SELECT * FROM customers ORDER BY updatedAt DESC")
    fun getAllCustomersFlow(): Flow<List<CustomerEntity>>

    @Query("SELECT * FROM customers ORDER BY updatedAt DESC")
    suspend fun getAllCustomersSnapshot(): List<CustomerEntity>

    @Query("SELECT * FROM customers WHERE id = :customerId LIMIT 1")
    fun getCustomerByIdFlow(customerId: Long): Flow<CustomerEntity?>

    @Query("SELECT * FROM customers WHERE id = :customerId LIMIT 1")
    suspend fun getCustomerByIdSnapshot(customerId: Long): CustomerEntity?

    @Query("SELECT * FROM customers WHERE uuid = :uuid LIMIT 1")
    suspend fun getCustomerByUuidSnapshot(uuid: String): CustomerEntity?

    @Query("SELECT * FROM customers WHERE sharedLedgerId = :sharedLedgerId LIMIT 1")
    suspend fun getCustomerBySharedLedgerIdSnapshot(sharedLedgerId: String): CustomerEntity?

    @Query(
        """
        UPDATE customers
        SET sharedLedgerId = :sharedLedgerId,
            sharedInviteCode = :sharedInviteCode,
            sharedViewToken = :sharedViewToken,
            sharedLinkStatus = :sharedLinkStatus,
            updatedAt = :updatedAt
        WHERE id = :customerId
        """
    )
    suspend fun updateCustomerShareInfo(
        customerId: Long,
        sharedLedgerId: String?,
        sharedInviteCode: String?,
        sharedViewToken: String?,
        sharedLinkStatus: String,
        updatedAt: Long
    )

    @Query("SELECT * FROM transactions WHERE uuid = :uuid LIMIT 1")
    suspend fun getTransactionByUuidSnapshot(uuid: String): TransactionEntity?

    @Query("UPDATE transactions SET syncStatus = :syncStatus, updatedAt = :updatedAt WHERE id = :transactionId")
    suspend fun updateTransactionSyncStatus(
        transactionId: Long,
        syncStatus: String,
        updatedAt: Long
    )

    @Query("UPDATE customers SET uuid = :uuid WHERE id = :customerId")
    suspend fun updateCustomerUuid(customerId: Long, uuid: String)

    @Query("UPDATE transactions SET uuid = :uuid WHERE id = :transactionId")
    suspend fun updateTransactionUuid(transactionId: Long, uuid: String)

    // Use @Upsert instead of OnConflictStrategy.REPLACE so existing rows are updated in-place
    // without triggering SQLite DELETE + ForeignKey.CASCADE deletion of child transactions.
    @Upsert
    suspend fun insertCustomer(customer: CustomerEntity): Long

    @Upsert
    suspend fun insertAllCustomers(customers: List<CustomerEntity>)

    @Update
    suspend fun updateCustomer(customer: CustomerEntity)

    @Query("UPDATE customers SET updatedAt = :updatedAt WHERE id = :customerId")
    suspend fun touchCustomerUpdatedAt(customerId: Long, updatedAt: Long)

    @Query("UPDATE customers SET photoUri = :photoUri, updatedAt = :updatedAt WHERE id = :customerId")
    suspend fun updateCustomerPhotoUri(customerId: Long, photoUri: String?, updatedAt: Long)

    @Delete
    suspend fun deleteCustomer(customer: CustomerEntity)

    @Query("DELETE FROM customers WHERE id = :customerId")
    suspend fun deleteCustomerById(customerId: Long)

    @Query("SELECT * FROM transactions ORDER BY timestamp DESC, id DESC")
    fun getAllTransactionsFlow(): Flow<List<TransactionEntity>>

    @Query("SELECT * FROM transactions ORDER BY timestamp DESC, id DESC")
    suspend fun getAllTransactionsSnapshot(): List<TransactionEntity>

    @Query("SELECT * FROM transactions WHERE id = :transactionId LIMIT 1")
    suspend fun getTransactionByIdSnapshot(transactionId: Long): TransactionEntity?

    @Query("SELECT * FROM transactions WHERE customerId = :customerId ORDER BY timestamp DESC, id DESC")
    fun getTransactionsForCustomerFlow(customerId: Long): Flow<List<TransactionEntity>>

    @Upsert
    suspend fun insertTransaction(transaction: TransactionEntity): Long

    @Upsert
    suspend fun insertAllTransactions(transactions: List<TransactionEntity>)

    @Update
    suspend fun updateTransaction(transaction: TransactionEntity)

    @Query("DELETE FROM transactions WHERE id = :transactionId")
    suspend fun deleteTransactionById(transactionId: Long)

    @Query("DELETE FROM transactions")
    suspend fun clearAllTransactions()

    @Query("DELETE FROM customers")
    suspend fun clearAllCustomers()

    @Transaction
    suspend fun getConsistentSnapshot(): Pair<List<CustomerEntity>, List<TransactionEntity>> {
        return getAllCustomersSnapshot() to getAllTransactionsSnapshot()
    }

    @Transaction
    suspend fun insertCustomerWithOpeningTransactions(
        customer: CustomerEntity,
        openingTransactions: List<TransactionEntity>
    ): Long {
        val insertedId = insertCustomer(customer)
        val resolvedCustomerId = if (insertedId > 0L) insertedId else customer.id
        if (openingTransactions.isNotEmpty() && resolvedCustomerId > 0L) {
            insertAllTransactions(openingTransactions.map { it.copy(customerId = resolvedCustomerId) })
        }
        return resolvedCustomerId
    }

    @Transaction
    suspend fun insertTransactionAndTouchCustomer(
        transaction: TransactionEntity,
        updatedAt: Long
    ): Long {
        val txId = insertTransaction(transaction)
        touchCustomerUpdatedAt(transaction.customerId, updatedAt)
        return txId
    }

    @Transaction
    suspend fun updateTransactionAndTouchCustomer(
        transaction: TransactionEntity,
        updatedAt: Long
    ) {
        updateTransaction(transaction)
        touchCustomerUpdatedAt(transaction.customerId, updatedAt)
    }

    @Transaction
    suspend fun replaceFullDatabase(
        customers: List<CustomerEntity>,
        transactions: List<TransactionEntity>
    ) {
        clearAllTransactions()
        clearAllCustomers()
        insertAllCustomers(customers)
        insertAllTransactions(transactions)
    }
}
