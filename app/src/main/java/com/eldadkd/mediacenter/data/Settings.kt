package com.eldadkd.mediacenter.data

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** Where Kodi and the YouTube server (osmc-yt-service) live. */
data class Connection(
    val name: String = "סלון",
    val host: String = "",
    val kodiPort: Int = 8080,
    val user: String = "kodi",
    val password: String = "",
    val serverPort: Int = 5000,
) {
    val isConfigured: Boolean get() = host.isNotBlank()
    val kodiBase: String get() = "http://$host:$kodiPort"
    val serverBase: String get() = "http://$host:$serverPort"
}

class SettingsStore(context: Context) {
    private val prefs = context.getSharedPreferences("connection", Context.MODE_PRIVATE)
    private val _connection = MutableStateFlow(load())
    val connection: StateFlow<Connection> = _connection.asStateFlow()

    private fun load(): Connection {
        val d = Connection()
        return Connection(
            name = prefs.getString("name", d.name) ?: d.name,
            host = prefs.getString("host", d.host) ?: d.host,
            kodiPort = prefs.getInt("kodiPort", d.kodiPort),
            user = prefs.getString("user", d.user) ?: d.user,
            password = prefs.getString("password", d.password) ?: d.password,
            serverPort = prefs.getInt("serverPort", d.serverPort),
        )
    }

    fun save(c: Connection) {
        prefs.edit()
            .putString("name", c.name.trim())
            .putString("host", c.host.trim())
            .putInt("kodiPort", c.kodiPort)
            .putString("user", c.user.trim())
            .putString("password", c.password)
            .putInt("serverPort", c.serverPort)
            .apply()
        _connection.value = load()
    }
}
