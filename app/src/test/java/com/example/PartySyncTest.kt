package com.example

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.AppDatabase
import com.example.data.LedgerRepository
import com.example.data.PartySyncService
import com.example.data.SharedLedgerDto
import com.example.data.SharedTransactionDto
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class PartySyncTest {

    private lateinit var context: Context
    private lateinit var database: AppDatabase
    private lateinit var repository: LedgerRepository

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        database = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        repository = LedgerRepository(database.ledgerDao(), context)
    }

    @After
    fun tearDown() {
        database.close()
    }

    @Test
    fun `phone and invite code helpers normalize Bengali and formatted inputs`() {
        assertEquals("8801711223344", PartySyncService.normalizePhoneNumber("01711-223344"))
        assertEquals("8801711223344", PartySyncService.normalizePhoneNumber("+880 1711-223344"))
        assertEquals("8801711223344", PartySyncService.normalizePhoneNumber("০১৭১১-২২৩৩৪৪"))
        assertEquals("", PartySyncService.normalizePhoneNumber("   "))

        assertEquals("A7K9M2", PartySyncService.normalizeInviteCode("a7k9-m2"))
        assertEquals("TK7K4M", PartySyncService.normalizeInviteCode("tkpro://join?code=tk7k4m"))

        assertEquals("CREDIT", PartySyncService.flipPerspectiveType("DEBIT"))
        assertEquals("DEBIT", PartySyncService.flipPerspectiveType("CREDIT"))

        assertEquals(
            "https://tkpro-sync.tkpro-rz.workers.dev/s/tok_abc123",
            PartySyncService.buildStatementUrl("tok_abc123")
        )
        assertEquals("", PartySyncService.buildStatementUrl("   "))
    }

    @Test
    fun `applyRemotePartySyncDelta syncs linked party entries and leaves local customers untouched`() = runBlocking {
        // Offline-only local customer (no app, no link)
        val localOnlyId = repository.addCustomer(
            name = "অফলাইন কাস্টমার",
            phone = "01900000001",
            partyType = "CUSTOMER",
            address = ""
        )

        val remoteLedger = SharedLedgerDto(
            ledgerId = "ldg_test_1",
            isOwner = false,
            ownerUserId = "usr_shop",
            ownerDisplayName = "রহিম স্টোর",
            ownerPhone = "8801711111111",
            partyName = "করিম",
            partyPhone = "8801811111111",
            partyUserId = "usr_me",
            ownerCustomerUuid = "cust_owner_uuid",
            partyCustomerUuid = null,
            status = "LINKED",
            inviteCode = "AB12CD",
            viewToken = "view_tok_123",
            currencySymbol = "৳",
            updatedAt = 1000L
        )

        val pendingRequest = remoteLedger.copy(
            ledgerId = "ldg_pending_req",
            status = "PENDING_ACCEPT",
            inviteCode = "PQ99ZZ",
            viewToken = "view_req_999"
        )

        val remoteTx = SharedTransactionDto(
            id = "tx_uuid_remote_1",
            ledgerId = "ldg_test_1",
            type = "CREDIT",
            amount = 500.0,
            category = "বাকি",
            paymentMethod = "CASH",
            note = "দোকান থেকে এন্ট্রি",
            timestamp = 1500L,
            createdByUserId = "usr_shop",
            addedByRemote = true,
            confirmationStatus = "PENDING",
            isDeleted = false,
            updatedAt = 1500L
        )

        val applied = repository.applyRemotePartySyncDelta(
            ledgers = listOf(remoteLedger, pendingRequest),
            transactions = listOf(remoteTx),
            myUserId = "usr_me"
        )
        assertTrue(applied >= 2)

        val customers = repository.getAllCustomersSnapshot()
        // Offline local customer + linked customer created; PENDING_ACCEPT request NOT auto-inserted as customer yet
        assertEquals(2, customers.size)

        val offlineCustomer = customers.first { it.id == localOnlyId }
        assertEquals("LOCAL", offlineCustomer.sharedLinkStatus)
        assertNull(offlineCustomer.sharedLedgerId)

        val linkedCustomer = customers.first { it.sharedLedgerId == "ldg_test_1" }
        assertEquals("LINKED", linkedCustomer.sharedLinkStatus)
        assertEquals("AB12CD", linkedCustomer.sharedInviteCode)

        val syncedTx = database.ledgerDao().getTransactionByUuidSnapshot("tx_uuid_remote_1")!!
        assertEquals(linkedCustomer.id, syncedTx.customerId)
        assertEquals("CREDIT", syncedTx.type)
        assertEquals(500.0, syncedTx.amount, 0.0)
        assertEquals("PENDING", syncedTx.syncStatus)
        assertTrue(syncedTx.addedByRemote)

        // Confirm status update arrives on next pull
        repository.applyRemotePartySyncDelta(
            ledgers = listOf(remoteLedger),
            transactions = listOf(remoteTx.copy(confirmationStatus = "CONFIRMED", updatedAt = 2000L)),
            myUserId = "usr_me"
        )
        val confirmedTx = database.ledgerDao().getTransactionByUuidSnapshot("tx_uuid_remote_1")!!
        assertEquals("CONFIRMED", confirmedTx.syncStatus)
        assertFalse(confirmedTx.customerId == localOnlyId)
    }

    @Test
    fun `legacy blank UUID rows from pre-v4 migration are backfilled before live link share`() = runBlocking {
        // Simulate pre-v4 MIGRATION_3_4 rows where ALTER TABLE defaulted uuid to ''
        val legacyCustomerId = database.ledgerDao().insertCustomer(
            com.example.data.CustomerEntity(
                name = "পুরাতন কাস্টমার",
                phone = "01755555555",
                uuid = ""
            )
        )
        val legacyTxId = database.ledgerDao().insertTransaction(
            com.example.data.TransactionEntity(
                customerId = legacyCustomerId,
                type = "DEBIT",
                amount = 1200.0,
                category = "বাকি",
                paymentMethod = "CASH",
                uuid = ""
            )
        )

        val ensured = repository.ensureCustomerAndTransactionsHaveUuids(legacyCustomerId)
        org.junit.Assert.assertNotNull(ensured)
        val (customer, txs) = ensured!!
        assertTrue(customer.uuid.isNotBlank())
        assertEquals(1, txs.size)
        assertEquals(legacyTxId, txs.first().id)
        assertTrue(txs.first().uuid.isNotBlank())

        // Subsequent reads from Room retain the exact same backfilled UUIDs
        val persistedCustomer = repository.getCustomerByIdSnapshot(legacyCustomerId)!!
        val persistedTx = repository.getTransactionByIdSnapshot(legacyTxId)!!
        assertEquals(customer.uuid, persistedCustomer.uuid)
        assertEquals(txs.first().uuid, persistedTx.uuid)
    }
}
