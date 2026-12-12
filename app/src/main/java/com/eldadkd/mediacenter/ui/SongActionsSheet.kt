package com.eldadkd.mediacenter.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.PlaylistAdd
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.rounded.Celebration
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import com.eldadkd.mediacenter.data.PlayAction

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SongActionsSheet(choice: PendingChoice, onAction: (PlayAction) -> Unit, onDismiss: () -> Unit) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = Palette.Surface,
    ) {
        Column(Modifier.navigationBarsPadding().padding(bottom = 16.dp)) {
            Row(
                Modifier.padding(start = 20.dp, end = 20.dp, bottom = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                AsyncImage(
                    choice.thumbnail, null, contentScale = ContentScale.Crop,
                    modifier = Modifier.width(88.dp).height(50.dp).clip(RoundedCornerShape(6.dp)).background(Palette.Surface2),
                )
                Column(Modifier.weight(1f)) {
                    Text(choice.title, fontSize = 16.sp, fontWeight = FontWeight.Medium, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    Text(choice.subtitle, fontSize = 13.sp, color = Palette.Muted, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
            HorizontalDivider(color = Palette.Line)

            Section(if (choice.isPlaylist) "כל הפלייליסט" else "שיר בודד")
            Option(Icons.Rounded.PlayArrow, "נגן עכשיו", "מחליף את התור של כולם") { onAction(PlayAction.Play) }
            Option(Icons.AutoMirrored.Rounded.QueueMusic, "הבא בתור") { onAction(PlayAction.PlayNext) }
            Option(Icons.AutoMirrored.Rounded.PlaylistAdd, "הוסף לסוף התור") { onAction(PlayAction.Add) }

            if (!choice.isPlaylist) {
                Section("מצב מסיבה")
                Row(
                    Modifier.padding(horizontal = 16.dp).fillMaxWidth().clip(RoundedCornerShape(12.dp))
                        .background(Palette.Surface2).clickable { onAction(PlayAction.Party) }.padding(14.dp),
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(Modifier.size(40.dp).clip(CircleShape).background(Palette.Accent), contentAlignment = Alignment.Center) {
                        Icon(Icons.Rounded.Celebration, null, tint = Palette.Bg)
                    }
                    Column(Modifier.weight(1f)) {
                        Text("התחל מסיבה מהשיר הזה", fontSize = 16.sp, fontWeight = FontWeight.Medium)
                        Text(
                            "השיר ואחריו שירים דומים מ-YouTube בלי סוף. מחליף את התור.",
                            fontSize = 12.sp, color = Palette.Muted, lineHeight = 16.sp,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun Section(title: String) {
    Text(title, fontSize = 13.sp, fontWeight = FontWeight.Medium, color = Palette.Muted, modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 16.dp, bottom = 4.dp))
}

@Composable
private fun Option(icon: ImageVector, title: String, hint: String? = null, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().heightIn(min = 56.dp).clickable(onClick = onClick).padding(horizontal = 20.dp),
        horizontalArrangement = Arrangement.spacedBy(16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, null)
        Column {
            Text(title, fontSize = 16.sp)
            hint?.let { Text(it, fontSize = 12.sp, color = Palette.Muted) }
        }
    }
}
