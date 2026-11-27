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

    /** Sends the outbox and refreshes the cached reference data. */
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
        var postFailure: SyncException? = null

        val items = db.pending()
        if (items.isNotEmpty()) {
            try {
                val outcome = client.post(items)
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
            } catch (error: SyncException) {
                postFailure = error
            }
        }

        // Reference data is fetched every time: it is what the form needs to
        // label accounts, categories and payees.
        var metaFailure: SyncException? = null
        var metaSummary = ""
        try {
            val raw = client.metaRaw()
            val parsed = Meta.parse(raw)
            if (parsed == null) {
                metaFailure = SyncException("unreadable reference data")
            } else {
                prefs.metaJson = raw
                prefs.lastSync = System.currentTimeMillis()
                metaSummary = "${parsed.accounts.size} accounts · " +
                    "${parsed.categories.size} categories · " +
                    "${parsed.payees.size} payees · ${parsed.tags.size} tags"
            }
        } catch (error: SyncException) {
            metaFailure = error
        }

        val error = postFailure ?: metaFailure
        prefs.lastError = error?.message.orEmpty()
        val remaining = db.count()
        SyncOutcome(
            ok = error == null,
            retryable = (postFailure?.retryable ?: false) ||
                (metaFailure?.retryable ?: false),
            inserted = inserted,
            failed = failed,
            remaining = remaining,
            message = when {
                error != null -> error.message ?: "sync failed"
                inserted > 0 -> "sent $inserted · $metaSummary"
                else -> "up to date · $metaSummary"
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
