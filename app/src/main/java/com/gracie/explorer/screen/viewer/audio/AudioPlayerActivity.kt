package com.gracie.explorer.screen.viewer.audio

import android.net.Uri
import androidx.activity.compose.setContent
import com.gracie.explorer.screen.viewer.ViewerActivity
import com.gracie.explorer.screen.viewer.ViewerInstance
import com.gracie.explorer.screen.viewer.audio.ui.MusicPlayerScreen
import com.gracie.explorer.theme.GracieTheme

class AudioPlayerActivity : ViewerActivity() {
    override fun onCreateNewInstance(
        uri: Uri,
        uid: String
    ): ViewerInstance {
        return AudioPlayerInstance(uri, uid)
    }

    override fun onReady(instance: ViewerInstance) {
        setContent {
            GracieTheme {
                MusicPlayerScreen(
                    audioPlayerInstance = instance as AudioPlayerInstance,
                    onClosed = { onBackPressedDispatcher.onBackPressed() }
                )
            }
        }
    }
}