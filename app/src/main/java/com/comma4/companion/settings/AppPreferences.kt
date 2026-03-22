package com.comma4.companion.settings

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "settings")

class AppPreferences(private val context: Context) {

    private object Keys {
        val CAR_BT_ADDRESS = stringPreferencesKey("car_bt_address")
        val CAR_BT_NAME = stringPreferencesKey("car_bt_name")
        val SSH_HOST = stringPreferencesKey("ssh_host")
        val SSH_PORT = stringPreferencesKey("ssh_port")
        val SSH_USERNAME = stringPreferencesKey("ssh_username")
        val SSH_PASSWORD = stringPreferencesKey("ssh_password")
        val SSH_USE_KEY = booleanPreferencesKey("ssh_use_key")
        val AUTO_HOTSPOT = booleanPreferencesKey("auto_hotspot")
        val AUTO_SSH = booleanPreferencesKey("auto_ssh")
        val AUTO_DISABLE_HOTSPOT = booleanPreferencesKey("auto_disable_hotspot")
        val HOTSPOT_SSID = stringPreferencesKey("hotspot_ssid")
    }

    val carBtAddress: Flow<String> = context.dataStore.data.map { it[Keys.CAR_BT_ADDRESS] ?: "" }
    val carBtName: Flow<String> = context.dataStore.data.map { it[Keys.CAR_BT_NAME] ?: "" }
    val sshHost: Flow<String> = context.dataStore.data.map { it[Keys.SSH_HOST] ?: "192.168.43.1" }
    val sshPort: Flow<String> = context.dataStore.data.map { it[Keys.SSH_PORT] ?: "22" }
    val sshUsername: Flow<String> = context.dataStore.data.map { it[Keys.SSH_USERNAME] ?: "comma" }
    val sshPassword: Flow<String> = context.dataStore.data.map { it[Keys.SSH_PASSWORD] ?: "" }
    val sshUseKey: Flow<Boolean> = context.dataStore.data.map { it[Keys.SSH_USE_KEY] ?: true }
    val autoHotspot: Flow<Boolean> = context.dataStore.data.map { it[Keys.AUTO_HOTSPOT] ?: true }
    val autoSsh: Flow<Boolean> = context.dataStore.data.map { it[Keys.AUTO_SSH] ?: true }
    val autoDisableHotspot: Flow<Boolean> = context.dataStore.data.map { it[Keys.AUTO_DISABLE_HOTSPOT] ?: false }
    val hotspotSsid: Flow<String> = context.dataStore.data.map { it[Keys.HOTSPOT_SSID] ?: "TRoyphone" }

    suspend fun setCarBtDevice(address: String, name: String) {
        context.dataStore.edit {
            it[Keys.CAR_BT_ADDRESS] = address
            it[Keys.CAR_BT_NAME] = name
        }
    }

    suspend fun setSshHost(host: String) {
        context.dataStore.edit { it[Keys.SSH_HOST] = host }
    }

    suspend fun setSshPort(port: String) {
        context.dataStore.edit { it[Keys.SSH_PORT] = port }
    }

    suspend fun setSshUsername(username: String) {
        context.dataStore.edit { it[Keys.SSH_USERNAME] = username }
    }

    suspend fun setSshPassword(password: String) {
        context.dataStore.edit { it[Keys.SSH_PASSWORD] = password }
    }

    suspend fun setSshUseKey(useKey: Boolean) {
        context.dataStore.edit { it[Keys.SSH_USE_KEY] = useKey }
    }

    suspend fun setAutoHotspot(enabled: Boolean) {
        context.dataStore.edit { it[Keys.AUTO_HOTSPOT] = enabled }
    }

    suspend fun setAutoSsh(enabled: Boolean) {
        context.dataStore.edit { it[Keys.AUTO_SSH] = enabled }
    }

    suspend fun setAutoDisableHotspot(enabled: Boolean) {
        context.dataStore.edit { it[Keys.AUTO_DISABLE_HOTSPOT] = enabled }
    }

    suspend fun setHotspotSsid(ssid: String) {
        context.dataStore.edit { it[Keys.HOTSPOT_SSID] = ssid }
    }
}
