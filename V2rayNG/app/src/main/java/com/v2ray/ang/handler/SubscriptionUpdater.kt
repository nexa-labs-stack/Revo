package com.v2ray.ang.handler

import android.annotation.SuppressLint
import android.content.Context
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkerParameters
import androidx.work.multiprocess.RemoteWorkManager
import androidx.work.workDataOf
import com.v2ray.ang.AngApplication
import com.v2ray.ang.AppConfig
import com.v2ray.ang.dto.SubscriptionUpdateMessage
import com.v2ray.ang.helper.MessageHelper
import com.v2ray.ang.util.LogUtil
import java.util.concurrent.TimeUnit

object SubscriptionUpdater {

    /** Revo: every subscription is updated at least once a day (default on), also one without "auto update". */
    const val PREF_DAILY_UPDATE = "pref_patt_daily_sub_update"
    private const val DAY_MINUTES = 1440L
    private const val DAY_MILLIS = DAY_MINUTES * 60_000L
    private const val CATCH_UP_GAP_MILLIS = 30 * 60_000L
    @Volatile private var lastCatchUp = 0L

    fun dailyEnabled(): Boolean = MmkvManager.decodeSettingsBool(PREF_DAILY_UPDATE, true)

    /** Minutes between two updates of [sub]; null when it is not updated in the background. */
    private fun intervalFor(sub: com.v2ray.ang.dto.entities.SubscriptionItem): Long? {
        val daily = dailyEnabled()
        return when {
            sub.autoUpdate -> {
                val own = maxOf(AppConfig.SUBSCRIPTION_MIN_INTERVAL_MINUTES, sub.updateInterval)
                if (daily) minOf(own, DAY_MINUTES) else own
            }
            daily -> DAY_MINUTES
            else -> null
        }
    }

    /**
     * Revo: when the app opens, the subscriptions not updated for a day (the background work can be held back for
     * long by the system) are updated at once. At most every half hour.
     */
    fun catchUpStale(context: Context = AngApplication.application) {
        if (!dailyEnabled()) return
        val now = System.currentTimeMillis()
        if (now - lastCatchUp < CATCH_UP_GAP_MILLIS) return
        lastCatchUp = now
        val stale = MmkvManager.decodeSubscriptions()
            .filter {
                val sub = it.subscription
                sub.url.isNotEmpty() && sub.enabled && (sub.lastUpdated <= 0L || now - sub.lastUpdated >= DAY_MILLIS)
            }
            .map { it.guid }
        if (stale.isEmpty()) return
        LogUtil.i(AppConfig.TAG, "SubscriptionUpdater: catching up ${stale.size} stale subscriptions")
        MessageHelper.sendMsg2SubscriptionService(
            context,
            SubscriptionUpdateMessage(AppConfig.MSG_SUB_UPDATE_START, true, stale)
        )
    }

    // -------------------------------------------------------------------------
    // Public API — the only methods external callers should ever use
    // -------------------------------------------------------------------------

    /**
     * Sync all subscription tasks with current settings.
     *
     * Startup/boot callers should use the default mode so existing periodic work is kept.
     * Use forceReschedule=true only when the next run time needs to be recalculated from
     * the latest persisted subscription state (for example after a manual refresh).
     * Call from: MainActivity.onCreate(), BootReceiver.onReceive().
     */
    fun sync(
        context: Context = AngApplication.application,
        forceReschedule: Boolean = false
    ) {
        val existingWorkPolicy =
            if (forceReschedule) {
                ExistingPeriodicWorkPolicy.REPLACE
            } else {
                ExistingPeriodicWorkPolicy.KEEP
            }

        MmkvManager.decodeSubscriptions()
            .filter { it.subscription.url.isNotEmpty() }
            .forEach { sub ->
                scheduleOne(
                    context = context,
                    subId = sub.guid,
                    existingWorkPolicy = existingWorkPolicy
                )
            }
        LogUtil.i(
            AppConfig.TAG,
            "SubscriptionUpdater: sync complete forceReschedule=$forceReschedule"
        )
    }

    /**
     * Sync a single subscription's task.
     * Call from: SubEditActivity after saving, after a manual update (to reset the timer).
     */
    fun syncOne(context: Context = AngApplication.application, subId: String) {
        scheduleOne(
            context = context,
            subId = subId,
            existingWorkPolicy = ExistingPeriodicWorkPolicy.REPLACE
        )
    }

    /**
     * Cancel the auto-update task for a single subscription.
     * Call from: when a subscription is deleted.
     */
    fun cancelOne(context: Context = AngApplication.application, subId: String) {
        RemoteWorkManager.getInstance(context)
            .cancelUniqueWork(taskName(subId))
    }

    /**
     * Update the last updated timestamp and reschedule the task.
     * This is used to reset the periodic timer and prevent rapid rescheduling loops.
     */
    fun updateLastUpdatedAndReschedule(context: Context = AngApplication.application, subId: String): Boolean {
        // PattNG: on the subscription as stored now, which keeps what an edit wrote; one removed is not listed again, and
        // its task, which a schedule around its removal can leave behind, stops. Whether it is still stored.
        if (!MmkvManager.trySetSubscriptionUpdated(subId, System.currentTimeMillis())) {
            cancelOne(context, subId)
            return false
        }
        syncOne(context, subId)
        return true
    }

    // -------------------------------------------------------------------------
    // Internal scheduling logic
    // -------------------------------------------------------------------------

    private fun taskName(subId: String) = "${AppConfig.SUBSCRIPTION_UPDATE_TASK_NAME}_$subId"

    private fun scheduleOne(
        context: Context,
        subId: String,
        existingWorkPolicy: ExistingPeriodicWorkPolicy
    ) {
        val subItem = MmkvManager.decodeSubscription(subId) ?: return
        val rw = RemoteWorkManager.getInstance(context)
        val intervalMinutes = intervalFor(subItem)
        if (intervalMinutes == null) {
            cancelOne(context, subId)
            LogUtil.d(AppConfig.TAG, "SubscriptionUpdater: cancelled task for ${subItem.remarks}")
            return
        }

        if (subItem.url.isEmpty()) {
            LogUtil.i(AppConfig.TAG, "SubscriptionUpdater: url isEmpty for ${subItem.remarks}, skip")
            return
        }

        // Base initial delay on the last successful update time persisted in subscription.
        val lastUpdated = subItem.lastUpdated
        val intervalMillis = intervalMinutes * 60 * 1000L
        val now = System.currentTimeMillis()
        var initialDelayMillis = if (lastUpdated <= 0L) {
            0L
        } else {
            maxOf(0L, lastUpdated + intervalMillis - now)
        }

        // Add a small floor to initial delay to prevent rapid rescheduling loops.
        if (existingWorkPolicy == ExistingPeriodicWorkPolicy.REPLACE && initialDelayMillis < 5000L) {
            initialDelayMillis = 5000L
        }

        val request = PeriodicWorkRequestBuilder<UpdateTask>(intervalMinutes, TimeUnit.MINUTES)
            .setConstraints(
                Constraints.Builder()
                    .setRequiredNetworkType(NetworkType.CONNECTED)
                    .build()
            )
            .setInputData(workDataOf(KEY_SUB_ID to subId))
            .setInitialDelay(initialDelayMillis, TimeUnit.MILLISECONDS)
            .addTag(AppConfig.SUBSCRIPTION_UPDATE_TASK_NAME)
            .build()

        rw.enqueueUniquePeriodicWork(
            taskName(subId),
            existingWorkPolicy,
            request
        )

        LogUtil.i(
            AppConfig.TAG,
            "SubscriptionUpdater: scheduled [${subItem.remarks}] interval=${intervalMinutes}min " +
                    "initialDelay=${initialDelayMillis / 1000}s policy=$existingWorkPolicy"
        )
    }

    // -------------------------------------------------------------------------
    // Worker
    // -------------------------------------------------------------------------

    private const val KEY_SUB_ID = "subId"

    class UpdateTask(context: Context, params: WorkerParameters) :
        CoroutineWorker(context, params) {

        @SuppressLint("MissingPermission")
        override suspend fun doWork(): Result {
            val subId = inputData.getString(KEY_SUB_ID)
            LogUtil.i(AppConfig.TAG, "SubscriptionUpdater update starting via Service: $subId")

            if (subId.isNullOrEmpty()) {
                LogUtil.w(AppConfig.TAG, "SubscriptionUpdater: missing subId in worker input")
                return Result.success()
            }

            // PattNG: a subscription gone has nothing to update.
            if (!updateLastUpdatedAndReschedule(applicationContext, subId)) return Result.success()

            MessageHelper.sendMsg2SubscriptionService(
                applicationContext,
                SubscriptionUpdateMessage(AppConfig.MSG_SUB_UPDATE_START, true, listOf(subId))
            )

            return Result.success()
        }
    }
}
