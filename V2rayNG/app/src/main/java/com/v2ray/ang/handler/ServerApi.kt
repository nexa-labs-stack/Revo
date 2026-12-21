package com.v2ray.ang.handler

import android.util.Base64
import com.v2ray.ang.AppConfig
import com.v2ray.ang.dto.UrlContentRequest
import com.v2ray.ang.util.HttpUtil
import com.v2ray.ang.util.LogUtil
import org.json.JSONObject
import java.security.KeyFactory
import java.security.Signature
import java.security.spec.X509EncodedKeySpec

/**
 * Talks to the author's server. An answer is {"payload":"<json text>","sig":"<base64>"}: the signature is over the
 * payload text exactly as sent. With a public key set in AppConfig, an answer whose signature does not fit, or that is
 * older than one already accepted (a replay), is thrown away. Each address of AppConfig.SERVER_BASES, and the ones the
 * server itself handed out, is tried in turn, first directly and then through the app's own proxy.
 */
object ServerApi {

    private const val PREF_MIRRORS = "pref_patt_server_mirrors"
    private const val PREF_LAST_TS = "pref_patt_server_last_ts"

    /**
     * The server is used only while AppConfig.SERVER_BASES names an address. Empty (the default for now), the app never
     * contacts it: no forced update, no preset subscriptions, no messages, no access code, no remote settings.
     */
    val enabled: Boolean
        get() = AppConfig.SERVER_BASES.isNotEmpty()

    private fun bases(): List<String> {
        val extra = MmkvManager.decodeSettingsString(PREF_MIRRORS).orEmpty()
            .split('\n').map { it.trim() }.filter { it.startsWith("https://") }
        return (AppConfig.SERVER_BASES + extra).distinct()
    }

    /** Blocking. The checked payload of [path] (like "api.php?action=sync"), or null when no address gave one. */
    fun fetch(path: String): JSONObject? {
        if (!enabled) return null
        val bases = bases()
        for (viaProxy in listOf(false, true)) {
            for (base in bases) {
                val url = base.trimEnd('/') + "/" + authorized(path)
                val body = try {
                    HttpUtil.getUrlContent(request(url, viaProxy))
                } catch (e: Exception) {
                    null
                }
                if (body.isNullOrBlank()) continue
                val payload = unwrap(body)
                if (payload != null) return payload
            }
        }
        return null
    }

    /** [path] with the time and the HMAC the server checks: h = HMAC-SHA256(secret, "<t>|<file name>"), hex. */
    private fun authorized(path: String): String {
        val token = AccessManager.token()
        val withToken = if (token.isBlank()) path
            else path + (if (path.contains('?')) "&" else "?") + "k=" + java.net.URLEncoder.encode(token, "UTF-8")
        val secret = AppConfig.SERVER_APP_SECRET
        if (secret.isBlank()) return withToken
        val t = System.currentTimeMillis() / 1000
        val file = path.substringBefore('?')
        val mac = javax.crypto.Mac.getInstance("HmacSHA256")
        mac.init(javax.crypto.spec.SecretKeySpec(secret.toByteArray(Charsets.UTF_8), "HmacSHA256"))
        val h = mac.doFinal("$t|$file".toByteArray(Charsets.UTF_8)).joinToString("") { "%02x".format(it) }
        return withToken + (if (withToken.contains('?')) "&" else "?") + "t=$t&h=$h"
    }

    private fun request(url: String, viaProxy: Boolean) =
        if (!viaProxy) UrlContentRequest(url = url, timeout = 8000)
        else UrlContentRequest(
            url = url,
            timeout = 8000,
            httpPort = SettingsManager.getHttpPort(),
            proxyUsername = SettingsManager.getSocksUsername(),
            proxyPassword = SettingsManager.getSocksPassword()
        )

    private fun unwrap(body: String): JSONObject? {
        return try {
            val wrapper = JSONObject(body)
            val text = wrapper.getString("payload")
            val signed = AppConfig.SERVER_PUBLIC_KEY.isNotBlank()
            if (signed && !verify(text, wrapper.optString("sig"))) {
                LogUtil.w(AppConfig.TAG, "Server answer rejected: bad signature")
                return null
            }
            val payload = JSONObject(text)
            if (signed) {
                val ts = payload.optLong("ts", 0L)
                val last = MmkvManager.decodeSettingsString(PREF_LAST_TS)?.toLongOrNull() ?: 0L
                if (ts < last) {
                    LogUtil.w(AppConfig.TAG, "Server answer rejected: older than one already accepted")
                    return null
                }
                MmkvManager.encodeSettings(PREF_LAST_TS, ts.toString())
                // More addresses are taken only from a signed answer.
                payload.optJSONArray("mirrors")?.let { list ->
                    val urls = (0 until list.length()).map { list.optString(it) }.filter { it.startsWith("https://") }
                    MmkvManager.encodeSettings(PREF_MIRRORS, urls.joinToString("\n"))
                }
            }
            payload
        } catch (e: Exception) {
            LogUtil.e(AppConfig.TAG, "Server answer unreadable", e)
            null
        }
    }

    private fun verify(text: String, sigBase64: String): Boolean {
        return try {
            val key = KeyFactory.getInstance("EC")
                .generatePublic(X509EncodedKeySpec(Base64.decode(AppConfig.SERVER_PUBLIC_KEY, Base64.DEFAULT)))
            val sig = Signature.getInstance("SHA256withECDSA")
            sig.initVerify(key)
            sig.update(text.toByteArray(Charsets.UTF_8))
            sig.verify(Base64.decode(sigBase64, Base64.DEFAULT))
        } catch (e: Exception) {
            false
        }
    }
}
