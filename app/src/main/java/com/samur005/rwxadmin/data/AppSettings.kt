package com.samur005.rwxadmin.data

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

class AppSettings(context: Context) {
    private val p = context.getSharedPreferences("settings", Context.MODE_PRIVATE)

    private val _lockEnabled = MutableStateFlow(p.getBoolean("lock", false))
    val lockEnabled: StateFlow<Boolean> = _lockEnabled
    fun setLock(v: Boolean) { p.edit().putBoolean("lock", v).apply(); _lockEnabled.value = v }

    private val _theme = MutableStateFlow(p.getString("theme", "dark") ?: "dark")
    val theme: StateFlow<String> = _theme
    fun setTheme(v: String) { p.edit().putString("theme", v).apply(); _theme.value = v }

    var monitoringEnabled: Boolean
        get() = p.getBoolean("mon", true)
        set(v) { p.edit().putBoolean("mon", v).apply() }
    var monitorIntervalMin: Int
        get() = p.getInt("mon_int", 15)
        set(v) { p.edit().putInt("mon_int", v).apply() }
    var notifyNodes: Boolean
        get() = p.getBoolean("n_nodes", true)
        set(v) { p.edit().putBoolean("n_nodes", v).apply() }
    var notifyExpiry: Boolean
        get() = p.getBoolean("n_exp", true)
        set(v) { p.edit().putBoolean("n_exp", v).apply() }
    var expiryDays: Int
        get() = p.getInt("exp_days", 3)
        set(v) { p.edit().putInt("exp_days", v).apply() }
    var notifyTraffic: Boolean
        get() = p.getBoolean("n_traf", true)
        set(v) { p.edit().putBoolean("n_traf", v).apply() }
    var trafficPercent: Int
        get() = p.getInt("traf_pct", 90)
        set(v) { p.edit().putInt("traf_pct", v).apply() }

    /** Monitor state (last known node statuses, already-notified keys). */
    fun getState(key: String): String? = p.getString("st_" + key, null)
    fun putState(key: String, value: String) { p.edit().putString("st_" + key, value).apply() }
}
