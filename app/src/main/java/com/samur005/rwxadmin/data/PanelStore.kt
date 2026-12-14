package com.samur005.rwxadmin.data

import android.content.Context
import android.content.SharedPreferences
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json

/** Panels (URL + API token) are kept in EncryptedSharedPreferences backed by an Android Keystore master key. */
class PanelStore(context: Context) {
    private val prefs: SharedPreferences = run {
        val key = MasterKey.Builder(context).setKeyScheme(MasterKey.KeyScheme.AES256_GCM).build()
        EncryptedSharedPreferences.create(
            context, "panels_secure", key,
            EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
            EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM,
        )
    }
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }

    private val _panels = MutableStateFlow(load())
    val panels: StateFlow<List<Panel>> = _panels
    private val _activeId = MutableStateFlow(prefs.getString(KEY_ACTIVE, null))
    val activeId: StateFlow<String?> = _activeId

    val active: Panel? get() = _panels.value.firstOrNull { it.id == _activeId.value } ?: _panels.value.firstOrNull()

    private fun load(): List<Panel> = runCatching {
        prefs.getString(KEY_PANELS, null)?.let { json.decodeFromString(ListSerializer(Panel.serializer()), it) }
    }.getOrNull() ?: emptyList()

    private fun save(list: List<Panel>) {
        prefs.edit().putString(KEY_PANELS, json.encodeToString(ListSerializer(Panel.serializer()), list)).apply()
        _panels.value = list
    }

    fun upsert(panel: Panel) {
        val list = _panels.value.toMutableList()
        val i = list.indexOfFirst { it.id == panel.id }
        if (i >= 0) list[i] = panel else list.add(panel)
        save(list)
        if (_activeId.value == null || i < 0) setActive(panel.id)
    }

    fun remove(id: String) {
        save(_panels.value.filterNot { it.id == id })
        if (_activeId.value == id) setActive(_panels.value.firstOrNull()?.id)
    }

    fun setActive(id: String?) {
        prefs.edit().putString(KEY_ACTIVE, id).apply()
        _activeId.value = id
    }

    companion object {
        private const val KEY_PANELS = "panels"
        private const val KEY_ACTIVE = "active"
    }
}
