package com.eldadkd.mediacenter.ui

import android.content.Intent
import android.os.Bundle
import android.view.KeyEvent
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import com.eldadkd.mediacenter.util.SharedText

class MainActivity : ComponentActivity() {

    private val vm: AppViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        if (savedInstanceState == null) handleShare(intent)
        setContent {
            MediaCenterTheme { AppRoot(vm) }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleShare(intent)
    }

    override fun onStart() {
        super.onStart()
        vm.onStart()
    }

    override fun onStop() {
        vm.onStop()
        super.onStop()
    }

    /** Phone volume buttons control Kodi while the app is open (like Yatse). */
    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        val up = event.keyCode == KeyEvent.KEYCODE_VOLUME_UP
        val down = event.keyCode == KeyEvent.KEYCODE_VOLUME_DOWN
        if (up || down) {
            if (event.action == KeyEvent.ACTION_DOWN) {
                if (vm.volumeStep(up)) return true
            } else if (vm.reachability.value == Reachability.Connected && vm.volume.value != null) {
                return true // swallow the key-up of a press we handled
            }
        }
        return super.dispatchKeyEvent(event)
    }

    private fun handleShare(intent: Intent?) {
        if (intent?.action != Intent.ACTION_SEND) return
        // Reopening from "recents" delivers the old share again: don't replay it.
        if (intent.flags and Intent.FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY != 0) return
        // CharSequence: some apps share styled text, which getStringExtra drops.
        SharedText.parse(intent.getCharSequenceExtra(Intent.EXTRA_TEXT)?.toString())?.let(vm::shared)
    }
}
