package com.example.data

import android.app.job.JobInfo
import android.app.job.JobParameters
import android.app.job.JobScheduler
import android.app.job.JobService
import android.content.ComponentName
import android.content.Context
import com.example.ui.LocalizationProvider
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

class PartySyncBackgroundJobService : JobService() {

    private var serviceScope: CoroutineScope? = null
    private var activeJob: Job? = null

    override fun onStartJob(params: JobParameters?): Boolean {
        val appCtx = applicationContext
        if (PartySyncService.getSessionToken(appCtx) == null) {
            jobFinished(params, false)
            return false
        }

        val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        serviceScope = scope
        activeJob = scope.launch {
            try {
                val profile = PartySyncService.getSavedProfile(appCtx)
                if (profile == null) {
                    return@launch
                }
                val since = PartySyncService.getLastPullAtMillis(appCtx)
                val res = PartySyncService.pullDelta(appCtx, since)
                res.onSuccess { outcome ->
                    val repository = LedgerRepository(AppDatabase.getInstance(appCtx).ledgerDao(), appCtx)
                    repository.applyRemotePartySyncDelta(
                        ledgers = outcome.ledgers,
                        transactions = outcome.transactions,
                        myUserId = profile.userId
                    )
                    PartySyncService.saveLastPullAtMillis(appCtx, outcome.serverTime)

                    val settings = repository.settingsFlow.first()
                    val isBn = !settings.language.equals("EN", ignoreCase = true)
                    val currency = settings.currencySymbol.ifBlank { "৳" }

                    val namesByLedger = HashMap<String, String>()
                    outcome.ledgers.forEach { l ->
                        val name = if (l.isOwner) l.partyName else l.ownerDisplayName
                        if (name.isNotBlank()) namesByLedger[l.ledgerId] = name
                    }
                    repository.getAllCustomersSnapshot().forEach { c ->
                        val lid = c.sharedLedgerId
                        if (!lid.isNullOrBlank() && lid !in namesByLedger) {
                            namesByLedger[lid] = c.name
                        }
                    }

                    val pendingTriples = outcome.transactions
                        .filter { it.addedByRemote && !it.isDeleted && it.confirmationStatus == "PENDING" }
                        .map { tx ->
                            val who = namesByLedger[tx.ledgerId].orEmpty().ifBlank {
                                if (isBn) "একটি হিসাব" else "A connection"
                            }
                            val amtText = LocalizationProvider.formatAmount(tx.amount, currency, isBn)
                            Triple(tx.id, who, amtText)
                        }

                    TransactionNotificationHelper.notifyNewIncomingTransactions(
                        context = appCtx,
                        newPendingTxs = pendingTriples,
                        isBn = isBn,
                        postSystemNotification = true
                    )
                    TransactionNotificationHelper.notifyNewLinkRequests(
                        context = appCtx,
                        requests = outcome.incomingRequests,
                        isBn = isBn
                    )
                }
            } catch (_: Exception) {
            } finally {
                jobFinished(params, false)
            }
        }
        return true
    }

    override fun onStopJob(params: JobParameters?): Boolean {
        activeJob?.cancel()
        serviceScope?.cancel()
        serviceScope = null
        return true
    }

    override fun onDestroy() {
        activeJob?.cancel()
        serviceScope?.cancel()
        serviceScope = null
        super.onDestroy()
    }

    companion object {
        private const val JOB_ID = 7401
        private const val PERIODIC_INTERVAL_MS = 15L * 60L * 1000L

        fun schedule(context: Context) {
            try {
                val appCtx = context.applicationContext
                val scheduler = appCtx.getSystemService(Context.JOB_SCHEDULER_SERVICE) as? JobScheduler ?: return
                if (scheduler.getPendingJob(JOB_ID) != null) return
                val component = ComponentName(appCtx, PartySyncBackgroundJobService::class.java)
                val info = JobInfo.Builder(JOB_ID, component)
                    .setRequiredNetworkType(JobInfo.NETWORK_TYPE_ANY)
                    .setPeriodic(PERIODIC_INTERVAL_MS)
                    .setPersisted(true)
                    .build()
                scheduler.schedule(info)
            } catch (_: Exception) {
            }
        }

        fun cancel(context: Context) {
            try {
                val scheduler = context.applicationContext
                    .getSystemService(Context.JOB_SCHEDULER_SERVICE) as? JobScheduler ?: return
                scheduler.cancel(JOB_ID)
            } catch (_: Exception) {
            }
        }
    }
}
