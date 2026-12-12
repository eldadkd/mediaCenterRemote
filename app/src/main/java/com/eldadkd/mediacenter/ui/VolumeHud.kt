package com.eldadkd.mediacenter.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle

/** Shown while the phone's volume buttons change Kodi's volume. */
@Composable
fun VolumeHud(vm: AppViewModel, modifier: Modifier) {
    val hud by vm.volumeHud.collectAsStateWithLifecycle()
    AnimatedVisibility(hud != null, modifier, enter = fadeIn(), exit = fadeOut()) {
        val level = hud?.first ?: 0
        Column(
            Modifier.width(56.dp).height(220.dp).clip(RoundedCornerShape(28.dp)).background(Palette.Surface2).padding(vertical = 14.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text("Kodi", fontSize = 11.sp, color = Palette.Muted)
            Box(Modifier.weight(1f).width(8.dp).clip(RoundedCornerShape(4.dp)).background(Palette.Line), contentAlignment = Alignment.BottomCenter) {
                Box(Modifier.fillMaxWidth().fillMaxHeight(level / 100f).background(Palette.Accent))
            }
            Text("$level", fontSize = 12.sp)
            Icon(Icons.AutoMirrored.Rounded.VolumeUp, null, modifier = Modifier.size(20.dp))
        }
    }
}
