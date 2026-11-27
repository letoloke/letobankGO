package com.letobank.companion

import android.content.Context
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.concurrent.TimeUnit

data class SyncOutcome(
    val ok: Boolean,
    val retryable: Boolean,
    val inserted: Int = 0,
    val failed: Int = 0,
    val remaining: Int = 0,
    val message: String = "",
)

object Syncer {
    private const val PERIODIC_WORK = "letobank-periodic-sync"

    fun schedulePeriodic(context: Context) {
        val request = PeriodicWorkRequestBuilder<SyncWorker>(15, TimeUnit.MINUTES)
            .setConstraints(
                Constraints.Builder()
                    .setRequiredNetworkType(NetworkType.CONNECTED)
                    .build(),
            )
            .build()
        WorkManager.getInstance(context).enqueueUniquePeriodicWork(
            PERIODIC_WORK,
            ExistingPeriodicWorkPolicy.KEEP,
            request,
        )
    }

    /** Sends the outbox, then refreshes the cached reference data. */
    suspend fun syncNow(context: Context): SyncOutcome = withContext(Dispatchers.IO) {
        val prefs = Prefs(context)
        if (!prefs.configured) {
            return@withContext SyncOutcome(
                ok = false,
                retryable = false,
                message = "Set the server address and token first",
            )
        }
        val db = QueueDb(context)
        val client = SyncClient(prefs.serverUrl, prefs.token)

        var inserted = 0
        var failed = 0
        val items = db.pending()
        if (items.isNotEmpty()) {
            val outcome = try {
                client.post(items)
            } catch (error: SyncException) {
                return@withContext SyncOutcome(
                    ok = false,
                    retryable = error.retryable,
                    remaining = items.size,
                    message = error.message ?: "network error",
                )
            }
            if (outcome.accepted.isNotEmpty()) {
                db.delete(outcome.accepted)
                inserted = outcome.accepted.size
            }
            if (outcome.errors.isNotEmpty()) {
                outcome.errors.forEach { (uuid, message) ->
                    db.markError(listOf(uuid), message)
                }
                failed = outcome.errors.size
            }
        }

        // Fresh accounts/categories keep the form in step with the desktop.
        runCatching {
            val raw = client.metaRaw()
            if (Meta.parse(raw) != null) {
                prefs.metaJson = raw
                prefs.lastSync = System.currentTimeMillis()
            }
        }

        val remaining = db.count()
        SyncOutcome(
            ok = true,
            retryable = false,
            inserted = inserted,
            failed = failed,
            remaining = remaining,
            message = when {
                inserted > 0 -> "Sent $inserted to LetoBank"
                failed > 0 -> "$failed rejected, $remaining waiting"
                remaining > 0 -> "$remaining waiting"
                else -> "Up to date"
            },
        )
    }
}

class SyncWorker(context: Context, params: WorkerParameters) :
    CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        val outcome = Syncer.syncNow(applicationContext)
        return if (!outcome.ok && outcome.retryable) Result.retry() else Result.success()
    }
}
