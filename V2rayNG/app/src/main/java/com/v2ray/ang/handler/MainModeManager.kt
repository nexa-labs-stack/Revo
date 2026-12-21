package com.v2ray.ang.handler

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * PattNG: which of the two main screens the app shows once it is connected.
 *
 * Off is the classic one: the speed, delay and IP cards stand above the server list. On (the default) is the
 * dashboard: those cards move to a page of their own that opens by itself on connecting, and a button on it goes
 * back to the list to change the server.
 *
 * The switch lives in the settings and is kept here as a flow, so the main screen follows it at once; it is not one
 * of the settings that restart the core, see SettingsChangeManager.
 */
object MainModeManager {
    const val PREF_DASHBOARD_MODE = "pref_patt_dashboard_mode"

    /** Revo: after connecting, the connection test runs once by itself, so ping and location show (default on). */
    const val PREF_AUTO_TEST = "pref_patt_auto_test_on_connect"

    private val _dashboard = MutableStateFlow(MmkvManager.decodeSettingsBool(PREF_DASHBOARD_MODE, true))
    val dashboard: StateFlow<Boolean> = _dashboard.asStateFlow()

    fun setDashboard(enabled: Boolean) {
        MmkvManager.encodeSettings(PREF_DASHBOARD_MODE, enabled)
        _dashboard.value = enabled
    }
}
