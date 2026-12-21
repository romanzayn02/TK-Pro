package com.example.data

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R
import com.example.ui.LocalizationProvider
import org.json.JSONArray

object TransactionNotificationHelper {
    private const val CHANNEL_ID = "tkpro_tx_alerts"
    private const val PREFS_NAME = "tkpro_notif_prefs"
    private const val KEY_NOTIFIED_TX_IDS = "notified_tx_ids"
    private const val KEY_NOTIFIED_REQ_IDS = "notified_req_ids"
    const val KEY_ASKED_NOTIF_PERM = "asked_notif_perm"
    private const val MAX_STORED_TX_IDS = 200
    private const val MAX_STORED_REQ_IDS = 100
    private const val NOTIF_ID_PENDING_TX = 8101
    private const val NOTIF_ID_LINK_REQ = 8102

    fun ensureChannel(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val mgr = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
            if (mgr.getNotificationChannel(CHANNEL_ID) == null) {
                val channel = NotificationChannel(
                    CHANNEL_ID,
                    "TK Pro Transactions",
                    NotificationManager.IMPORTANCE_DEFAULT
                ).apply {
                    description = "Alerts when a connected person or business adds an entry or request"
                }
                mgr.createNotificationChannel(channel)
            }
        }
    }

    fun hasNotificationPermission(context: Context): Boolean {
        val compat = NotificationManagerCompat.from(context)
        if (!compat.areNotificationsEnabled()) return false
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
    }

    fun shouldAskNotificationPermission(context: Context): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return false
        if (ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        ) {
            return false
        }
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        return !prefs.getBoolean(KEY_ASKED_NOTIF_PERM, false)
    }

    fun markAskedNotificationPermission(context: Context) {
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putBoolean(KEY_ASKED_NOTIF_PERM, true)
            .apply()
    }

    private fun readIdList(context: Context, key: String): MutableList<String> {
        val raw = context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getString(key, null)
            .orEmpty()
        if (raw.isBlank()) return mutableListOf()
        return try {
            val arr = JSONArray(raw)
            val list = mutableListOf<String>()
            for (i in 0 until arr.length()) {
                val v = arr.optString(i).trim()
                if (v.isNotEmpty()) list.add(v)
            }
            list
        } catch (_: Exception) {
            mutableListOf()
        }
    }

    private fun saveIdList(context: Context, key: String, items: List<String>, cap: Int) {
        val trimmed = if (items.size > cap) items.takeLast(cap) else items
        val arr = JSONArray()
        trimmed.forEach { arr.put(it) }
        context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(key, arr.toString())
            .apply()
    }

    fun markTransactionNotified(context: Context, txUuid: String) {
        val clean = txUuid.trim()
        if (clean.isEmpty()) return
        val list = readIdList(context, KEY_NOTIFIED_TX_IDS)
        if (clean !in list) {
            list.add(clean)
            saveIdList(context, KEY_NOTIFIED_TX_IDS, list, MAX_STORED_TX_IDS)
        }
    }

    /**
     * Filters out already-seen transaction UUIDs, persists new ones, and optionally posts a system notification.
     * Returns the count of genuinely new incoming transactions.
     */
    fun notifyNewIncomingTransactions(
        context: Context,
        newPendingTxs: List<Triple<String, String, String>>,
        isBn: Boolean,
        postSystemNotification: Boolean = true
    ): Int {
        if (newPendingTxs.isEmpty()) return 0
        val appCtx = context.applicationContext
        val seen = readIdList(appCtx, KEY_NOTIFIED_TX_IDS)
        val seenSet = seen.toHashSet()
        val unseen = newPendingTxs.filter { it.first.isNotBlank() && it.first !in seenSet }
        if (unseen.isEmpty()) return 0

        unseen.forEach { seen.add(it.first) }
        saveIdList(appCtx, KEY_NOTIFIED_TX_IDS, seen, MAX_STORED_TX_IDS)

        if (!postSystemNotification) return unseen.size
        if (!hasNotificationPermission(appCtx)) return unseen.size

        try {
            ensureChannel(appCtx)
            val title: String
            val body: String
            if (unseen.size == 1) {
                val (_, counterparty, amountSummary) = unseen.first()
                title = if (isBn) {
                    "$counterparty $amountSummary যোগ করেছেন"
                } else {
                    "$counterparty added $amountSummary"
                }
                body = if (isBn) {
                    "ট্যাপ করে হোম স্ক্রিনে দেখুন ও কনফার্ম করুন"
                } else {
                    "Tap to review & confirm on Home"
                }
            } else {
                val countText = if (isBn) {
                    LocalizationProvider.toBengaliDigits(unseen.size.toString())
                } else {
                    unseen.size.toString()
                }
                title = if (isBn) {
                    "$countText টি নতুন লেনদেন এসেছে"
                } else {
                    "$countText new incoming entries"
                }
                body = if (isBn) {
                    "অ্যাপ খুলে হোম স্ক্রিন থেকে ১ ট্যাপে কনফার্ম করুন"
                } else {
                    "Open TK Pro to confirm from Home"
                }
            }

            val openIntent = Intent(appCtx, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            }
            val pendingFlags = PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            val contentIntent = PendingIntent.getActivity(appCtx, NOTIF_ID_PENDING_TX, openIntent, pendingFlags)

            val notif = NotificationCompat.Builder(appCtx, CHANNEL_ID)
                .setSmallIcon(R.drawable.ic_notif_tk)
                .setContentTitle(title)
                .setContentText(body)
                .setPriority(NotificationCompat.PRIORITY_DEFAULT)
                .setAutoCancel(true)
                .setContentIntent(contentIntent)
                .build()

            NotificationManagerCompat.from(appCtx).notify(NOTIF_ID_PENDING_TX, notif)
        } catch (_: SecurityException) {
        } catch (_: Exception) {
        }
        return unseen.size
    }

    fun notifyNewLinkRequests(
        context: Context,
        requests: List<SharedLedgerDto>,
        isBn: Boolean
    ): Int {
        if (requests.isEmpty()) return 0
        val appCtx = context.applicationContext
        val seen = readIdList(appCtx, KEY_NOTIFIED_REQ_IDS)
        val seenSet = seen.toHashSet()
        val unseen = requests.filter { it.ledgerId.isNotBlank() && it.ledgerId !in seenSet }
        if (unseen.isEmpty()) return 0

        unseen.forEach { seen.add(it.ledgerId) }
        saveIdList(appCtx, KEY_NOTIFIED_REQ_IDS, seen, MAX_STORED_REQ_IDS)

        if (!hasNotificationPermission(appCtx)) return unseen.size

        try {
            ensureChannel(appCtx)
            val first = unseen.first()
            val title = if (unseen.size == 1) {
                if (isBn) "${first.ownerDisplayName} ২-ওয়ে হিসাব যুক্ত করতে চান"
                else "${first.ownerDisplayName} sent a 2-way ledger request"
            } else {
                val countText = if (isBn) LocalizationProvider.toBengaliDigits(unseen.size.toString()) else unseen.size.toString()
                if (isBn) "$countText টি নতুন ২-ওয়ে রিকোয়েস্ট"
                else "$countText new 2-way ledger requests"
            }
            val body = if (isBn) "ট্যাপ করে গ্রহণ বা বাতিল করুন" else "Tap to accept or decline"

            val openIntent = Intent(appCtx, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            }
            val pendingFlags = PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            val contentIntent = PendingIntent.getActivity(appCtx, NOTIF_ID_LINK_REQ, openIntent, pendingFlags)

            val notif = NotificationCompat.Builder(appCtx, CHANNEL_ID)
                .setSmallIcon(R.drawable.ic_notif_tk)
                .setContentTitle(title)
                .setContentText(body)
                .setPriority(NotificationCompat.PRIORITY_DEFAULT)
                .setAutoCancel(true)
                .setContentIntent(contentIntent)
                .build()

            NotificationManagerCompat.from(appCtx).notify(NOTIF_ID_LINK_REQ, notif)
        } catch (_: SecurityException) {
        } catch (_: Exception) {
        }
        return unseen.size
    }
}
