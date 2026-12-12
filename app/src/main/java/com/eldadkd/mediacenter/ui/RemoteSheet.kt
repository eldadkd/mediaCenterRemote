package com.eldadkd.mediacenter.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.Menu
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp

/** Arrows, OK, back and a keyboard for windows the favourites open on the TV. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RemoteSheet(vm: AppViewModel, onDismiss: () -> Unit) {
    var text by remember { mutableStateOf("") }
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true), containerColor = Palette.Surface) {
        Column(Modifier.fillMaxWidth().navigationBarsPadding().padding(bottom = 16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            // The TV's arrows don't flip in Hebrew.
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Key(Icons.Rounded.KeyboardArrowUp, "למעלה") { vm.remote("Up") }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Key(Icons.AutoMirrored.Rounded.KeyboardArrowLeft, "שמאלה") { vm.remote("Left") }
                        Box(
                            Modifier.padding(8.dp).size(84.dp).clip(CircleShape).background(Palette.Accent).clickable { vm.remote("Select") },
                            contentAlignment = Alignment.Center,
                        ) { Text("אישור", color = Palette.Bg) }
                        Key(Icons.AutoMirrored.Rounded.KeyboardArrowRight, "ימינה") { vm.remote("Right") }
                    }
                    Key(Icons.Rounded.KeyboardArrowDown, "למטה") { vm.remote("Down") }
                }
            }
            Row(Modifier.padding(top = 12.dp), horizontalArrangement = Arrangement.spacedBy(24.dp)) {
                Small(Icons.AutoMirrored.Rounded.ArrowBack, "חזרה") { vm.remote("Back") }
                Small(Icons.Rounded.Home, "בית") { vm.remote("Home") }
                Small(Icons.Rounded.Menu, "תפריט הקשר") { vm.remote("ContextMenu") }
                Small(Icons.Rounded.Info, "מידע") { vm.remote("Info") }
            }
            OutlinedTextField(
                value = text,
                onValueChange = { text = it },
                label = { Text("הקלדה ל-Kodi") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                keyboardActions = KeyboardActions(onSend = { vm.sendText(text); text = "" }),
                trailingIcon = {
                    IconButton(onClick = { vm.sendText(text); text = "" }) { Icon(Icons.AutoMirrored.Rounded.Send, "שלח") }
                },
                modifier = Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 16.dp),
            )
        }
    }
}

@Composable
private fun Key(icon: ImageVector, label: String, onClick: () -> Unit) {
    Box(Modifier.padding(4.dp).size(64.dp).clip(CircleShape).background(Palette.Surface2).clickable(onClick = onClick), contentAlignment = Alignment.Center) {
        Icon(icon, label, modifier = Modifier.size(34.dp))
    }
}

@Composable
private fun Small(icon: ImageVector, label: String, onClick: () -> Unit) {
    IconButton(onClick = onClick, modifier = Modifier.clip(CircleShape).background(Palette.Surface2)) { Icon(icon, label) }
}
