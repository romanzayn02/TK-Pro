package com.example

import android.app.Application
import android.os.Looper
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelStore
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.AppDatabase
import com.example.data.AppSettings
import com.example.data.LedgerRepository
import com.example.ui.LedgerViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class LedgerViewModelTest {

    private lateinit var app: Application
    private lateinit var database: AppDatabase
    private lateinit var repository: LedgerRepository
    private lateinit var viewModelStore: ViewModelStore
    private lateinit var viewModel: LedgerViewModel

    @Before
    fun setUp() {
        app = ApplicationProvider.getApplicationContext()
        database = Room.inMemoryDatabaseBuilder(app, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        repository = LedgerRepository(database.ledgerDao(), app)
        runBlocking {
            repository.clearAllCategories()
            repository.clearAllPaymentMethods()
            LedgerRepository.DEFAULT_PAYMENT_METHODS.forEach { repository.addPaymentMethod(it) }
            repository.clearPendingDeletionTombstones()
        }
        viewModelStore = ViewModelStore()
        val factory = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T {
                return LedgerViewModel(app, repository) as T
            }
        }
        viewModel = ViewModelProvider(viewModelStore, factory)[LedgerViewModel::class.java]
        flushMainLooperAndIo()
    }

    @After
    fun tearDown() {
        viewModelStore.clear()
        flushMainLooperAndIo(iterations = 3)
        database.close()
    }

    private fun flushMainLooperAndIo(iterations: Int = 10) {
        repeat(iterations) {
            shadowOf(Looper.getMainLooper()).idle()
            Thread.sleep(25)
            shadowOf(Looper.getMainLooper()).idle()
        }
    }

    private fun waitUntil(timeoutMs: Long = 3000L, predicate: suspend () -> Boolean) = runBlocking {
        val deadline = System.currentTimeMillis() + timeoutMs
        while (System.currentTimeMillis() < deadline) {
            shadowOf(Looper.getMainLooper()).idle()
            if (predicate()) return@runBlocking
            Thread.sleep(25)
        }
        shadowOf(Looper.getMainLooper()).idle()
        assertTrue("Condition was not met within ${timeoutMs}ms", predicate())
    }

    @Test
    fun `addTransaction and updateTransaction reject NaN Infinity and non-positive amounts`() = runBlocking {
        val customerId = repository.addCustomer(
            name = "টেস্ট কাস্টমার",
            phone = "01711000001",
            partyType = "CUSTOMER",
            address = "ঢাকা"
        )
        viewModel.addTransaction(
            customerId = customerId,
            type = "DEBIT",
            amount = Double.NaN,
            category = "বাকি",
            paymentMethod = "CASH",
            note = "bad nan",
            receiptUri = null
        )
        viewModel.addTransaction(
            customerId = customerId,
            type = "DEBIT",
            amount = Double.POSITIVE_INFINITY,
            category = "বাকি",
            paymentMethod = "CASH",
            note = "bad inf",
            receiptUri = null
        )
        viewModel.addTransaction(
            customerId = customerId,
            type = "DEBIT",
            amount = -100.0,
            category = "বাকি",
            paymentMethod = "CASH",
            note = "bad neg",
            receiptUri = null
        )
        flushMainLooperAndIo()
        assertEquals(0, repository.getAllTransactionsSnapshot().size)

        // Add valid transaction, then attempt invalid update
        viewModel.addTransaction(
            customerId = customerId,
            type = "DEBIT",
            amount = 500.0,
            category = "বাকি",
            paymentMethod = "CASH",
            note = "valid",
            receiptUri = null
        )
        waitUntil { repository.getAllTransactionsSnapshot().size == 1 }
        val savedTx = repository.getAllTransactionsSnapshot().first()

        viewModel.updateTransaction(
            transactionId = savedTx.id,
            customerId = customerId,
            type = "DEBIT",
            amount = Double.NaN,
            category = "বাকি",
            paymentMethod = "CASH",
            note = "mutated nan",
            receiptUri = null,
            timestamp = savedTx.timestamp
        )
        flushMainLooperAndIo()
        val after = repository.getAllTransactionsSnapshot().first { it.id == savedTx.id }
        assertEquals(500.0, after.amount, 0.0)
        assertEquals("valid", after.note)
    }

    @Test
    fun `adding customer with Int MIN_VALUE hash name and opening balance succeeds without crash`() = runBlocking {
        // "polygenelubricants".hashCode() == Int.MIN_VALUE; abs(Int.MIN_VALUE) < 0 in Kotlin/Java
        val minHashName = "polygenelubricants"
        assertEquals(Int.MIN_VALUE, minHashName.hashCode())

        var createdId = -1L
        viewModel.addCustomer(
            name = minHashName,
            phone = "01722000002",
            partyType = "CUSTOMER",
            address = "খুলনা",
            openingDebit = 1250.5,
            openingCredit = 250.0,
            onCreated = { createdId = it }
        )

        waitUntil { createdId > 0L && repository.getAllTransactionsSnapshot().size == 2 }
        val customer = database.ledgerDao().getCustomerByIdSnapshot(createdId)
        assertEquals(minHashName, customer?.name)
        val txs = repository.getAllTransactionsSnapshot().filter { it.customerId == createdId }
        val totalDebit = com.example.data.MoneyMath.sumExact(txs.filter { it.type == "DEBIT" }.map { it.amount })
        val totalCredit = com.example.data.MoneyMath.sumExact(txs.filter { it.type == "CREDIT" }.map { it.amount })
        assertEquals(1250.5, totalDebit, 0.0)
        assertEquals(250.0, totalCredit, 0.0)
    }

    @Test
    fun `addCustomer and updateCustomerPhoto complete cleanly without blocking state`() = runBlocking {
        var createdId = -1L
        viewModel.addCustomer(
            name = "করিম স্টোর",
            phone = "01833000003",
            partyType = "CUSTOMER",
            address = "রাজশাহী",
            onCreated = { createdId = it }
        )
        waitUntil { createdId > 0L }

        viewModel.updateCustomerPhoto(createdId, null)
        flushMainLooperAndIo()
        assertFalse(viewModel.uiState.value.isSyncingGoogleDocs)
    }

    @Test
    fun `deleteCustomer and deleteTransaction persist tombstones in repository`() = runBlocking {
        val c1 = repository.addCustomer("কাস্টমার ১", "01711111111", "CUSTOMER", "")
        val c2 = repository.addCustomer("কাস্টমার ২", "01722222222", "CUSTOMER", "")
        val txId = repository.addTransaction(c1, "DEBIT", 300.0, "বাকি", "CASH", "", null)

        viewModel.deleteTransaction(txId)
        waitUntil { repository.getPendingDeletionTombstones().txIds.contains(txId) }

        viewModel.deleteCustomer(c2)
        waitUntil { repository.getPendingDeletionTombstones().customerIds.contains(c2) }

        val tombstones = repository.getPendingDeletionTombstones()
        assertTrue(tombstones.txIds.contains(txId))
        assertTrue(tombstones.customerIds.contains(c2))
        assertTrue(tombstones.txUuids.isNotEmpty())
        assertTrue(tombstones.customerUuids.isNotEmpty())
    }

    @Test
    fun `biometric unlock auto-lock on background and suppressNextAutoLock work as expected`() = runBlocking {
        val collector = launch(Dispatchers.Unconfined) {
            viewModel.uiState.collect {}
        }
        try {
            viewModel.onAppForegroundStateChanged(true)
            waitUntil { !viewModel.uiState.value.isBiometricUnlocked }

            viewModel.unlockBiometric()
            waitUntil { viewModel.uiState.value.isBiometricUnlocked }

            // Picker launch suppresses the next background transition from locking
            viewModel.suppressNextAutoLock()
            viewModel.onAppForegroundStateChanged(false)
            flushMainLooperAndIo(iterations = 2)
            assertTrue(viewModel.uiState.value.isBiometricUnlocked)

            // Returning to foreground clears one-shot suppression; next background locks again
            viewModel.onAppForegroundStateChanged(true)
            viewModel.onAppForegroundStateChanged(false)
            waitUntil { !viewModel.uiState.value.isBiometricUnlocked }

            // Explicit lock also locks immediately
            viewModel.unlockBiometric()
            waitUntil { viewModel.uiState.value.isBiometricUnlocked }
            viewModel.lockBiometricNow()
            waitUntil { !viewModel.uiState.value.isBiometricUnlocked }
        } finally {
            collector.cancel()
        }
    }
}
