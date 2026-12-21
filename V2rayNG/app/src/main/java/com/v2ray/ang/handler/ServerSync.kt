package com.v2ray.ang.handler

import com.v2ray.ang.AppConfig
import com.v2ray.ang.BuildConfig
import com.v2ray.ang.util.LogUtil
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.net.URLEncoder

/** One request to the server's api.php: the forced-update notice, the messages and the settings come in it. */
object ServerSync {

    suspend fun sync() {
        syncNow()
    }

    /** True when the server answered. */
    suspend fun syncNow(): Boolean = withContext(Dispatchers.IO) {
        try {
            val payload = ServerApi.fetch(
                "api.php?action=sync&version=" + URLEncoder.encode(BuildConfig.VERSION_NAME, "UTF-8") +
                    "&code=" + BuildConfig.VERSION_CODE
            ) ?: return@withContext false
            ForcedUpdateManager.apply(payload.optJSONObject("update"))
            AccessManager.apply(payload.optJSONObject("auth"))
            // A refused code gets nothing but the update notice
            if (!AccessManager.isLocked()) {
                ServerMessages.apply(payload.optJSONArray("messages"))
                RemoteConfigManager.apply(payload.optJSONObject("config"))
            }
            true
        } catch (e: Exception) {
            LogUtil.e(AppConfig.TAG, "Server sync failed", e)
            false
        }
    }
}
