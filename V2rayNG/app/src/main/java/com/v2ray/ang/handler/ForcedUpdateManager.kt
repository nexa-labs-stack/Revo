package com.v2ray.ang.handler

import com.v2ray.ang.BuildConfig
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONObject

/**
 * Forced-update notice from the author's server. The app asks it each time it opens; when the version running is
 * below the server's `min_version`, the app works until `deadline` (unix seconds) and then locks.
 * The last notice is kept, so the deadline still holds when the server cannot be reached later.
 */
object ForcedUpdateManager {

    private const val PREF_NOTICE = "pref_patt_forced_update_notice"

    data class Notice(
        val active: Boolean = false,
        val version: String = "",
        val deadlineMs: Long = 0L,
        val downloadUrl: String = "",
        val message: String = "",
    ) {
        /** A notice without a deadline locks at once. */
        fun locked(nowMs: Long): Boolean = active && nowMs >= deadlineMs
    }

    private val _notice = MutableStateFlow(load())
    val notice: StateFlow<Notice> = _notice.asStateFlow()

    fun isLocked(): Boolean = ServerApi.enabled && _notice.value.locked(System.currentTimeMillis())

    /** Asks the server (the answer also carries the messages and the settings, see ServerSync). */
    suspend fun check() = ServerSync.sync()

    /** The "update" part of a server answer; none there means no forced update. */
    fun apply(update: JSONObject?) = store(update?.toString())

    private fun store(raw: String?) {
        MmkvManager.encodeSettings(PREF_NOTICE, raw ?: "")
        _notice.value = parse(raw)
    }

    private fun load(): Notice = parse(MmkvManager.decodeSettingsString(PREF_NOTICE))

    private fun parse(raw: String?): Notice {
        if (raw.isNullOrBlank()) return Notice()
        return try {
            val o = JSONObject(raw)
            val min = o.optString("min_version")
            val active = min.isNotBlank() && compareVersions(BuildConfig.VERSION_NAME, min) < 0
            if (!active) Notice() else Notice(
                active = true,
                version = o.optString("latest_version", min).ifBlank { min },
                deadlineMs = o.optLong("deadline", 0L) * 1000L,
                downloadUrl = o.optString("download_url"),
                message = o.optString("message"),
            )
        } catch (e: Exception) {
            Notice()
        }
    }

    /** Numbers of a version like "2.4.6" compared one by one; anything else in it is ignored. */
    internal fun compareVersions(a: String, b: String): Int {
        val x = Regex("""\d+""").findAll(a).map { it.value.toInt() }.toList()
        val y = Regex("""\d+""").findAll(b).map { it.value.toInt() }.toList()
        for (i in 0 until maxOf(x.size, y.size)) {
            val c = (x.getOrElse(i) { 0 }).compareTo(y.getOrElse(i) { 0 })
            if (c != 0) return c
        }
        return 0
    }
}
