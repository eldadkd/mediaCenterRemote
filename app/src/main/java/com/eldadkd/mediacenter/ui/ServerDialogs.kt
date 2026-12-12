package com.eldadkd.mediacenter.ui

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.runtime.CompositionLocalProvider
import com.eldadkd.mediacenter.data.ServerJob
import com.eldadkd.mediacenter.data.ServerStatus
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

fun describeJob(j: ServerJob): String {
    val what = when (j.action) {
        "play" -> "מנגן"
        "add" -> "מוסיף לתור"
        "play-next" -> "מכניס הבא בתור"
        "party" -> "מצב מסיבה"
        else -> j.action
    }
    val stage = when (j.stage) {
        "starting" -> "מתחיל"
        "fetching_playlist" -> "קורא את הרשימה"
        "resolving" -> "מכין את השיר הראשון"
        "queueing" -> "מוסיף ל-Kodi"
        "prefetching" -> "מכין את שאר השירים"
        "waiting_for_space" -> "מחכה למקום פנוי"
        "downloading" -> "מוריד"
        "picking_next" -> "בוחר את השיר הבא"
        "queued_next" -> "השיר הבא מוכן"
        else -> j.stage
    }
    val count = j.total?.let { " · ${j.done} מתוך $it" } ?: if (j.mode == "party" && j.done > 0) " · ${j.done} שירים" else ""
    val cur = j.currentTitle?.let { " · $it" } ?: ""
    return "$what: $stage$count$cur"
}

@Composable
fun ServerStatusDialog(vm: AppViewModel, onDismiss: () -> Unit) {
    var status by remember { mutableStateOf<ServerStatus?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    var oldServer by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        while (true) {
            try {
                val s = vm.fetchStatus()
                if (s == null) oldServer = true else status = s
                error = null
            } catch (e: Exception) {
                error = e.message ?: "השרת לא זמין"
            }
            delay(2000)
        }
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("סטטוס שרת YouTube") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                when {
                    error != null -> Text("השרת לא זמין: $error", color = Palette.Danger)
                    oldServer -> Text("השרת פעיל, אבל הגרסה שלו לא מדווחת סטטוס. צריך לעדכן אותו.")
                    status == null -> Text("טוען…", color = Palette.Muted)
                    status!!.jobs.isEmpty() -> Text("השרת פנוי. אין הורדות פעילות.")
                    else -> status!!.jobs.forEach { Text(describeJob(it)) }
                }
                status?.lastError?.let { e ->
                    val ago = ((System.currentTimeMillis() / 1000.0 - e.atSec) / 60).toInt().coerceAtLeast(0)
                    Text("שגיאה אחרונה (לפני $ago דק׳): ${e.message}", color = Palette.Muted, fontSize = 13.sp)
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("סגור") } },
    )
}

@Composable
fun ServerLogDialog(vm: AppViewModel, onDismiss: () -> Unit) {
    var log by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()
    fun load() = scope.launch { log = runCatching { vm.fetchLog() }.getOrElse { "השרת לא זמין: ${it.message}" } }
    LaunchedEffect(Unit) { load() }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("לוג השרת") },
        text = {
            // Log lines are English: show them left to right.
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                Text(
                    log ?: "טוען…",
                    fontFamily = FontFamily.Monospace,
                    fontSize = 11.sp,
                    lineHeight = 14.sp,
                    modifier = Modifier.heightIn(max = 420.dp).verticalScroll(rememberScrollState()).horizontalScroll(rememberScrollState()),
                )
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("סגור") } },
        dismissButton = { TextButton(onClick = { log = null; load() }) { Text("רענן") } },
    )
}
