package com.v2ray.ang.handler

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import org.json.JSONObject

/**
 * The user's access code. The server may require one (REQUIRE_TOKEN in its common.php): each request carries the code,
 * and an answer {"auth":{"ok":false,"reason":"missing|invalid|disabled|expired"}} locks the app behind a screen that
 * asks for the code. {"auth":{"ok":true,"name":"…","expires":<unix>}} keeps it open and tells whose code it is.
 * The last answer is kept, so a revoked code stays locked when the server cannot be reached.
 */
object AccessManager {

    private const val PREF_TOKEN = "pref_patt_user_token"
    private const val PREF_STATE = "pref_patt_access_state"

    data class State(
        val ok: Boolean = true,
        val reason: String = "",
        val name: String = "",
        val expiresMs: Long = 0L,
    )

    private val _state = MutableStateFlow(load())
    val state: StateFlow<State> = _state.asStateFlow()

    /** Raised each time a code is accepted, so the screens read the new subscriptions. */
    private val _accepted = MutableStateFlow(0)
    val accepted: StateFlow<Int> = _accepted.asStateFlow()

    fun isLocked(): Boolean = ServerApi.enabled && !_state.value.ok

    fun token(): String = MmkvManager.decodeSettingsString(PREF_TOKEN).orEmpty()

    /** The "auth" part of a server answer; none there means the server asks for nothing. */
    fun apply(auth: JSONObject?) {
        val s = if (auth == null) State() else State(
            ok = auth.optBoolean("ok", true),
            reason = auth.optString("reason"),
            name = auth.optString("name"),
            expiresMs = auth.optLong("expires", 0L) * 1000L,
        )
        MmkvManager.encodeSettings(PREF_STATE, JSONObject().apply {
            put("ok", s.ok); put("reason", s.reason); put("name", s.name); put("expires", s.expiresMs)
        }.toString())
        _state.value = s
    }

    private fun load(): State = try {
        val raw = MmkvManager.decodeSettingsString(PREF_STATE)
        if (raw.isNullOrBlank()) State() else JSONObject(raw).let {
            State(it.optBoolean("ok", true), it.optString("reason"), it.optString("name"), it.optLong("expires", 0L))
        }
    } catch (e: Exception) {
        State()
    }

    fun reasonText(reason: String): String = when (reason) {
        "missing" -> "برای استفاده از برنامه، کد دسترسی را وارد کنید."
        "invalid" -> "کد دسترسی درست نیست."
        "disabled" -> "این کد غیرفعال شده است."
        "expired" -> "مدت این کد تمام شده است."
        else -> "کد دسترسی را وارد کنید."
    }

    /**
     * Stores [code], asks the server again and takes its subscriptions. Null when the code was accepted, otherwise the
     * text to show. A server that cannot be reached is told as such, not as a wrong code.
     */
    suspend fun submit(code: String): String? = withContext(Dispatchers.IO) {
        val old = token()
        MmkvManager.encodeSettings(PREF_TOKEN, code.trim())
        val reached = ServerSync.syncNow()
        if (!reached) {
            MmkvManager.encodeSettings(PREF_TOKEN, old)
            return@withContext "به سرور وصل نشد. اینترنت را بررسی کنید."
        }
        if (_state.value.ok) {
            try { PresetSubscriptionManager.sync() } catch (e: Exception) { }
            _accepted.value = _accepted.value + 1
            null
        } else {
            reasonText(_state.value.reason)
        }
    }
}
