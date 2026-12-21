package com.v2ray.ang.handler

import com.v2ray.ang.AppConfig
import org.json.JSONObject

/**
 * Settings from the server: {"version":3,"values":{"pref_remote_dns":"https://…"},"support":{"text":"…","url":"https://…"}}.
 * The values are written once per version number and only for the keys listed below, so a server answer can never
 * touch anything else. The support button follows the last answer.
 */
object RemoteConfigManager {

    const val PREF_SUPPORT_URL = "pref_patt_support_url"
    const val PREF_SUPPORT_TEXT = "pref_patt_support_text"
    private const val PREF_APPLIED_VERSION = "pref_patt_remote_config_version"

    private val allowed = setOf(
        AppConfig.PREF_REMOTE_DNS,
        AppConfig.PREF_DOMESTIC_DNS,
        AppConfig.PREF_DELAY_TEST_URL,
        AppConfig.PREF_MUX_ENABLED,
        AppConfig.PREF_SPEED_ENABLED,
    )

    fun apply(config: JSONObject?) {
        // A failed sync keeps what the last answer said
        if (config == null) return
        ImportPolicy.apply(config.optJSONObject("restrict"))
        val support = config.optJSONObject("support")
        val url = support?.optString("url").orEmpty()
        MmkvManager.encodeSettings(PREF_SUPPORT_URL, if (url.startsWith("https://")) url else "")
        MmkvManager.encodeSettings(PREF_SUPPORT_TEXT, support?.optString("text").orEmpty())

        val version = config.optInt("version", 0)
        val applied = MmkvManager.decodeSettingsString(PREF_APPLIED_VERSION)?.toIntOrNull() ?: 0
        if (version <= applied) return
        val values = config.optJSONObject("values") ?: return
        for (key in values.keys()) {
            if (key !in allowed) continue
            when (val v = values.get(key)) {
                is Boolean -> MmkvManager.encodeSettings(key, v)
                else -> MmkvManager.encodeSettings(key, v.toString())
            }
        }
        MmkvManager.encodeSettings(PREF_APPLIED_VERSION, version.toString())
    }
}
