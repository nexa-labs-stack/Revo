package com.v2ray.ang.handler

import com.v2ray.ang.AngApplication
import com.v2ray.ang.dto.entities.SubscriptionCache
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/**
 * Revo: a subscription the user has just added is updated at once, and the app connects to its first configuration.
 *
 * It does so when the user had nothing of his own before (no subscription and no configuration; the server's preset
 * subscriptions do not count), or, with the setting [PREF_CONNECT_NEW_SUB] on (the default), whenever one is added.
 * The connection itself is started by the main screen, which owns the VPN permission: it reads [request].
 */
object AutoConnectManager {
    const val PREF_CONNECT_NEW_SUB = "pref_patt_connect_new_sub"

    data class Request(val guid: String, val nonce: Long)

    private val _request = MutableStateFlow<Request?>(null)
    val request: StateFlow<Request?> = _request.asStateFlow()

    fun consume() {
        _request.value = null
    }

    /** What an import has added and not yet connected to: its subscription, and whether it was the user's first. */
    @Volatile
    private var pendingSub: String? = null
    @Volatile
    private var pendingFirst = false

    private fun isPreset(subId: String): Boolean =
        subId.isNotBlank() && !MmkvManager.decodeSubscription(subId)?.presetId.isNullOrBlank()

    /** True when the user has no subscription and no configuration of his own yet. */
    fun hasNothing(): Boolean = try {
        MmkvManager.decodeSubscriptions().none { it.subscription.presetId.isNullOrBlank() } &&
            MmkvManager.decodeAllServerList().none { guid ->
                !isPreset(MmkvManager.decodeServerConfig(guid)?.subscriptionId.orEmpty())
            }
    } catch (e: Exception) {
        false
    }

    /** Called just before a subscription is stored. */
    fun noteAdding(): Boolean = hasNothing()

    /** The import stored [subId]; [wasFirst] is what [noteAdding] said. Its update follows, then [completePending]. */
    fun notePending(subId: String, wasFirst: Boolean) {
        pendingSub = subId
        pendingFirst = wasFirst
    }

    /** The update of the imported subscription is done: connect if it is to be. */
    fun completePending() {
        val sub = pendingSub ?: return
        pendingSub = null
        onSubscriptionReady(sub, pendingFirst)
    }

    /** A subscription added by hand: updates it in the background, then connects if it is to be. */
    fun updateAndConnect(subId: String, sub: com.v2ray.ang.dto.entities.SubscriptionItem, wasFirst: Boolean) {
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            try {
                AngConfigManager.updateConfigViaSub(SubscriptionCache(subId, sub))
                onSubscriptionReady(subId, wasFirst)
            } catch (e: Exception) {
                com.v2ray.ang.util.LogUtil.e(com.v2ray.ang.AppConfig.TAG, "Update of a new subscription failed", e)
            }
        }
    }

    fun onSubscriptionReady(subId: String, wasFirst: Boolean) {
        if (!wasFirst && !MmkvManager.decodeSettingsBool(PREF_CONNECT_NEW_SUB, true)) return
        val first = MmkvManager.decodeServerList(subId).firstOrNull() ?: return
        MmkvManager.setSelectServer(first)
        _request.value = Request(first, System.nanoTime())
    }
}
