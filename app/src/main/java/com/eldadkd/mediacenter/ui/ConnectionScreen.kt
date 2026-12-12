package com.eldadkd.mediacenter.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.eldadkd.mediacenter.data.Connection
import kotlinx.coroutines.launch

@Composable
fun ConnectionScreen(vm: AppViewModel, current: Connection, onClose: () -> Unit) {
    var name by rememberSaveable { mutableStateOf(current.name) }
    var host by rememberSaveable { mutableStateOf(current.host) }
    var kodiPort by rememberSaveable { mutableStateOf(current.kodiPort.toString()) }
    var user by rememberSaveable { mutableStateOf(current.user) }
    var password by rememberSaveable { mutableStateOf(current.password) }
    var serverPort by rememberSaveable { mutableStateOf(current.serverPort.toString()) }
    var result by remember { mutableStateOf<Pair<String, String>?>(null) }
    var testing by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    fun build() = Connection(
        name = name.ifBlank { "Kodi" },
        host = host.trim(),
        kodiPort = kodiPort.toIntOrNull() ?: 8080,
        user = user,
        password = password,
        serverPort = serverPort.toIntOrNull() ?: 5000,
    )

    Column(
        Modifier.fillMaxSize().background(Palette.Bg).statusBarsPadding().navigationBarsPadding().imePadding(),
    ) {
        Row(Modifier.fillMaxWidth().height(56.dp).padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            if (current.isConfigured) IconButton(onClick = onClose) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, "חזרה") }
            Text("חיבור ל-Kodi", fontSize = 19.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(start = 12.dp))
        }
        Column(
            Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (!current.isConfigured) {
                Text(
                    "ב-Kodi: הגדרות ← שירותים ← שליטה. מפעילים \"שליטה מרחוק דרך HTTP\" ומגדירים שם משתמש וסיסמה.",
                    color = Palette.Muted, fontSize = 13.sp,
                )
            }
            OutlinedTextField(name, { name = it }, label = { Text("שם המכשיר") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    host, { host = it }, label = { Text("כתובת") }, placeholder = { Text("10.100.102.103") }, singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri), modifier = Modifier.weight(2f),
                )
                OutlinedTextField(
                    kodiPort, { kodiPort = it }, label = { Text("פורט Kodi") }, singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.weight(1f),
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(user, { user = it }, label = { Text("משתמש") }, singleLine = true, modifier = Modifier.weight(1f))
                OutlinedTextField(
                    password, { password = it }, label = { Text("סיסמה") }, singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password), modifier = Modifier.weight(1f),
                )
            }
            OutlinedTextField(
                serverPort, { serverPort = it }, label = { Text("פורט שרת YouTube") }, singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.fillMaxWidth(),
            )
            result?.let { (k, s) ->
                Column(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(Palette.Surface).padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Text(k, color = if (k.endsWith("מחובר")) Palette.Ok else Palette.Danger)
                    Text(s, color = if (s.contains("מחובר")) Palette.Ok else Palette.Danger)
                }
            }
        }
        Row(Modifier.padding(16.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            OutlinedButton(
                onClick = {
                    testing = true
                    scope.launch { result = vm.test(build()); testing = false }
                },
                enabled = host.isNotBlank() && !testing,
                modifier = Modifier.weight(1f).height(48.dp),
            ) { Text(if (testing) "בודק…" else "בדוק חיבור") }
            Button(
                onClick = { vm.saveConnection(build()); onClose() },
                enabled = host.isNotBlank(),
                colors = ButtonDefaults.buttonColors(containerColor = Palette.Accent, contentColor = Palette.Bg),
                modifier = Modifier.weight(1f).height(48.dp),
            ) { Text("שמור", fontWeight = FontWeight.SemiBold) }
        }
    }
}
