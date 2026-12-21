package com.v2ray.ang.handler

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray

/**
 * The server's messages for the main page: {"id","text","type":"info|warning","link","link_text","from","to",
 * "dismissible"}; from/to are unix seconds. The last list is kept, and a message the user closed stays closed by its id.
 */
object ServerMessages {

    private const val PREF_MESSAGES = "pref_patt_server_messages"
    private const val PREF_DISMISSED = "pref_patt_server_messages_dismissed"

    data class Message(
        val id: String,
        val text: String,
        val warning: Boolean,
        val link: String,
        val linkText: String,
        val fromMs: Long,
        val toMs: Long,
        val dismissible: Boolean,
    )

    private val _all = MutableStateFlow(parse(MmkvManager.decodeSettingsString(PREF_MESSAGES)))
    val all: StateFlow<List<Message>> = _all.asStateFlow()

    private val _dismissed = MutableStateFlow(
        MmkvManager.decodeSettingsString(PREF_DISMISSED).orEmpty().split('\n').filter { it.isNotBlank() }.toSet()
    )
    val dismissed: StateFlow<Set<String>> = _dismissed.asStateFlow()

    fun apply(array: JSONArray?) {
        val raw = array?.toString() ?: "[]"
        MmkvManager.encodeSettings(PREF_MESSAGES, raw)
        _all.value = parse(raw)
    }

    fun dismiss(id: String) {
        val next = _dismissed.value + id
        MmkvManager.encodeSettings(PREF_DISMISSED, next.joinToString("\n"))
        _dismissed.value = next
    }

    fun visible(all: List<Message>, dismissed: Set<String>, nowMs: Long): List<Message> =
        all.filter { it.id !in dismissed && nowMs >= it.fromMs && (it.toMs == 0L || nowMs <= it.toMs) }

    private fun parse(raw: String?): List<Message> {
        if (raw.isNullOrBlank()) return emptyList()
        return try {
            val list = JSONArray(raw)
            (0 until list.length()).mapNotNull { i ->
                val o = list.optJSONObject(i) ?: return@mapNotNull null
                val id = o.optString("id")
                val text = o.optString("text")
                if (id.isBlank() || text.isBlank()) return@mapNotNull null
                Message(
                    id = id,
                    text = text,
                    warning = o.optString("type") == "warning",
                    link = o.optString("link").takeIf { it.startsWith("https://") } ?: "",
                    linkText = o.optString("link_text").ifBlank { "بیشتر" },
                    fromMs = o.optLong("from", 0L) * 1000L,
                    toMs = o.optLong("to", 0L) * 1000L,
                    dismissible = o.optBoolean("dismissible", true),
                )
            }
        } catch (e: Exception) {
            emptyList()
        }
    }
}
