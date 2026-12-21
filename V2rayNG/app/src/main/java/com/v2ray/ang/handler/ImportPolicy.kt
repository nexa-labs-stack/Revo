package com.v2ray.ang.handler

import com.v2ray.ang.AngApplication
import com.v2ray.ang.extension.toast
import org.json.JSONObject
import java.net.URI

/**
 * What the user may add by hand, set from the server: {"enabled":true,"sub_hosts":["a.com"],"config_hosts":["b.com"]}.
 *
 * When enabled, a subscription link can be added only if its host is in sub_hosts, and a single configuration
 * (import, QR, clipboard, the editor) only if its server address is in config_hosts. A host matches itself and its
 * subdomains. A list left empty allows nothing of that kind. Subscriptions and configurations that come from the
 * server's own preset subscriptions are never checked, and neither are the updates of a subscription already added.
 * The last answer of the server is kept, so a failed sync does not lift the rule.
 */
object ImportPolicy {

    private const val PREF_ENABLED = "pref_patt_import_restrict"
    private const val PREF_SUB_HOSTS = "pref_patt_import_sub_hosts"
    private const val PREF_CONFIG_HOSTS = "pref_patt_import_config_hosts"

    fun apply(restrict: JSONObject?) {
        if (restrict == null) {
            MmkvManager.encodeSettings(PREF_ENABLED, false)
            return
        }
        MmkvManager.encodeSettings(PREF_ENABLED, restrict.optBoolean("enabled", false))
        MmkvManager.encodeSettings(PREF_SUB_HOSTS, hashesOf(restrict, "sub"))
        MmkvManager.encodeSettings(PREF_CONFIG_HOSTS, hashesOf(restrict, "config"))
    }

    private fun sha256(text: String): String =
        java.security.MessageDigest.getInstance("SHA-256").digest(text.toByteArray(Charsets.UTF_8))
            .joinToString("") { "%02x".format(it) }

    private fun hashOfHost(host: String) = sha256("revo:$host")

    /** The server sends only hashes ("<kind>_hashes"); plain names ("<kind>_hosts") are still read, and hashed here. */
    private fun hashesOf(o: JSONObject, kind: String): String {
        val out = mutableListOf<String>()
        o.optJSONArray("${kind}_hashes")?.let { arr ->
            for (i in 0 until arr.length()) out += arr.optString(i).trim().lowercase()
        }
        o.optJSONArray("${kind}_hosts")?.let { arr ->
            for (i in 0 until arr.length()) {
                val h = arr.optString(i).trim().lowercase().removePrefix("*.").removePrefix(".")
                if (h.isNotEmpty()) out += hashOfHost(h)
            }
        }
        return out.filter { it.isNotEmpty() }.joinToString("\n")
    }

    val enabled: Boolean
        get() = MmkvManager.decodeSettingsBool(PREF_ENABLED, false)

    /** The host itself, or any name it is a subdomain of, is in [list] (one hash per line). */
    private fun matches(host: String?, list: String): Boolean {
        val h = host?.trim()?.trim('[', ']')?.lowercase().orEmpty()
        if (h.isEmpty()) return false
        val hashes = list.lines().filter { it.isNotBlank() }.toSet()
        if (hashes.isEmpty()) return false
        val labels = h.split('.')
        return labels.indices.any { i -> hashOfHost(labels.drop(i).joinToString(".")) in hashes }
    }

    fun allowsSubUrl(url: String?): Boolean {
        if (!enabled) return true
        val host = try {
            URI(com.v2ray.ang.util.Utils.fixIllegalUrl(url.orEmpty())).host
        } catch (e: Exception) {
            null
        }
        return matches(host, MmkvManager.decodeSettingsString(PREF_SUB_HOSTS).orEmpty())
    }

    /** [server] is the address of the configuration; a configuration without one cannot be checked, so it is refused. */
    fun allowsConfigHost(server: String?): Boolean {
        if (!enabled) return true
        return matches(server, MmkvManager.decodeSettingsString(PREF_CONFIG_HOSTS).orEmpty())
    }

    @Volatile private var blocked = false
    fun resetBlocked() { blocked = false }
    fun markBlocked() { blocked = true }
    fun wasBlocked() = blocked

    fun notifyBlocked() {
        AngApplication.application.toast("فقط اشتراک و کانفیگ‌های مجاز Revo قابل افزودن است")
    }
}
