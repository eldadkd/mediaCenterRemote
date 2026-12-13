package com.eldadkd.mediacenter.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** "New version available" strip under the top bar; shows download progress after tapping Update. */
@Composable
fun UpdateBanner(state: UpdateState, onUpdate: () -> Unit, onDismiss: () -> Unit) {
    Column(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 4.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(Palette.Surface)
            .padding(start = 12.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Rounded.SystemUpdate, null, tint = Palette.Accent, modifier = Modifier.size(20.dp))
            val progress = state.progress
            Text(
                if (progress == null) "גרסה ${state.release.versionName} זמינה"
                else "מוריד גרסה ${state.release.versionName}… ${(progress * 100).toInt()}%",
                fontSize = 14.sp,
                modifier = Modifier.weight(1f).padding(start = 10.dp),
            )
            if (progress == null) {
                TextButton(onClick = onUpdate) { Text("עדכן", color = Palette.Accent) }
                IconButton(onClick = onDismiss) { Icon(Icons.Rounded.Close, contentDescription = "סגור", tint = Palette.Muted) }
            }
        }
        state.progress?.let {
            LinearProgressIndicator(
                progress = { it },
                modifier = Modifier.fillMaxWidth().padding(end = 8.dp, bottom = 8.dp),
                color = Palette.Accent,
                trackColor = Palette.Line,
            )
        }
    }
}
