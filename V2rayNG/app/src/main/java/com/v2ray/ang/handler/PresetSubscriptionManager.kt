package com.v2ray.ang.handler

import com.v2ray.ang.AppConfig
import com.v2ray.ang.dto.entities.SubscriptionItem
import com.v2ray.ang.util.LogUtil
import com.tencent.mmkv.MMKV
import org.json.JSONArray
import org.json.JSONObject

/**
 * The subscriptions the author's server presets. The server's list is the truth: each entry is added or brought up to
 * date, and a preset the server no longer lists is removed with its profiles. A failed or unreadable answer changes
 * nothing. Locked ones can be neither edited nor shared by the user.
 *
 * subs.php answers {"subscriptions":[{"id":"main","name":"...","url":"https://...","locked":true,"tag":"VLESS"}]}
 */
object PresetSubscriptionManager {

    private const val GUID_PREFIX = "preset_"

    fun isLocked(subscriptionId: String): Boolean =
        subscriptionId.isNotEmpty() && MmkvManager.decodeSubscription(subscriptionId)?.locked == true

    /** False when the subscription's server asked that its profiles stay. */
    fun profilesRemovable(subscriptionId: String): Boolean =
        subscriptionId.isEmpty() || MmkvManager.decodeSubscription(subscriptionId)?.profilesDeletable != false

    /** False when the subscription itself must stay. */
    fun subscriptionRemovable(subscriptionId: String): Boolean =
        MmkvManager.decodeSubscription(subscriptionId)?.deletable != false

    /**
     * Takes the locked subscriptions, their profiles and links out of a backup just written into [dir] (a copy of the
     * storage files, named by their ids), so that a backup never holds what the user may not share. True when there was
     * nothing to take out or it is out; false when it could not be done, and then the backup must not be kept.
     * The ids and keys are those of MmkvManager.
     */
    fun stripLockedFromBackup(dir: String): Boolean {
        return try {
            val locked = MmkvManager.decodeSubscriptions().filter { it.subscription.locked }
            if (locked.isEmpty()) return true
            val lockedIds = locked.map { it.guid }.toSet()
            val guids = locked.flatMap { MmkvManager.decodeServerList(it.guid) }.toSet()
            val open = { id: String -> MMKV.mmkvWithID(id, MMKV.SINGLE_PROCESS_MODE, null, dir) }

            val keys = guids.toTypedArray()
            if (keys.isNotEmpty()) {
                for (id in listOf("PROFILE_FULL_CONFIG", "SERVER_RAW", "SERVER_AFF")) open(id).removeValuesForKeys(keys)
            }
            val sub = open("SUB")
            lockedIds.forEach { sub.removeValueForKey(it) }

            val main = open("MAIN")
            main.allKeys()?.filter { it.startsWith("SUB_SERVERS_") }?.forEach { key ->
                val list = JSONArray(main.decodeString(key) ?: "[]")
                val kept = JSONArray()
                for (i in 0 until list.length()) if (list.optString(i) !in guids) kept.put(list.optString(i))
                if (key.removePrefix("SUB_SERVERS_") in lockedIds) main.removeValueForKey(key) else main.encode(key, kept.toString())
            }
            main.decodeString("SUB_IDS")?.let { raw ->
                val list = JSONArray(raw)
                val kept = JSONArray()
                for (i in 0 until list.length()) if (list.optString(i) !in lockedIds) kept.put(list.optString(i))
                main.encode("SUB_IDS", kept.toString())
            }
            if (main.decodeString("SELECTED_SERVER") in guids) main.removeValueForKey("SELECTED_SERVER")
            true
        } catch (e: Exception) {
            LogUtil.e(AppConfig.TAG, "Stripping locked subscriptions from the backup failed", e)
            false
        }
    }

    /**
     * The server is switched off (no address in AppConfig.SERVER_BASES): what it once gave is taken away, the preset
     * subscriptions with their profiles, the notice, the messages, the lock and the support link, so that nothing of it
     * is left on a phone that had it. True when a subscription was removed.
     */
    private fun serverOff(): Boolean {
        ForcedUpdateManager.apply(null)
        AccessManager.apply(null)
        ServerMessages.apply(null)
        ImportPolicy.apply(null)
        MmkvManager.encodeSettings(RemoteConfigManager.PREF_SUPPORT_URL, "")
        var changed = false
        for (cache in MmkvManager.decodeSubscriptions()) {
            if (cache.subscription.presetId != null && MmkvManager.tryRemoveSubscription(cache.guid)) changed = true
        }
        return changed
    }

    /** Blocking. True when anything changed, so that the lists are drawn anew. */
    fun sync(): Boolean {
        if (!ServerApi.enabled) return serverOff()
        val answer = ServerApi.fetch("subs.php")
        answer?.optJSONObject("auth")?.let { AccessManager.apply(it) }
        val array = answer?.optJSONArray("subscriptions") ?: return false
        var changed = false
        val listed = mutableSetOf<String>()
        for (i in 0 until array.length()) {
            val o = array.optJSONObject(i) ?: continue
            val id = o.optString("id")
            val url = o.optString("url")
            if (id.isBlank() || url.isBlank()) continue
            val guid = GUID_PREFIX + id
            listed.add(guid)
            val old = MmkvManager.decodeSubscription(guid)
            val item = (old ?: SubscriptionItem()).copy().apply {
                remarks = o.optString("name", id).ifBlank { id }
                this.url = url
                enabled = true
                presetId = id
                locked = o.optBoolean("locked", false)
                deletable = o.optBoolean("deletable", true)
                profilesDeletable = o.optBoolean("configs_deletable", true)
                typeTag = o.optString("tag").takeIf { it.isNotBlank() }
                allowInsecureUrl = false
            }
            if (old == null || old != item) {
                if (MmkvManager.tryEncodeSubscription(guid, item, listFirst = true) == null) continue
                changed = true
            }
        }
        // Presets the server dropped.
        for (cache in MmkvManager.decodeSubscriptions()) {
            if (cache.subscription.presetId != null && cache.guid !in listed) {
                if (MmkvManager.tryRemoveSubscription(cache.guid)) changed = true
            }
        }
        // Fresh profiles of every preset.
        for (cache in MmkvManager.decodeSubscriptions()) {
            if (cache.guid in listed) {
                val result = AngConfigManager.updateConfigViaSub(cache)
                if (result.successCount > 0) changed = true
            }
        }
        return changed
    }
}
