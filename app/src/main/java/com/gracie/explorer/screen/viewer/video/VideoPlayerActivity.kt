package com.gracie.explorer.screen.viewer.video

import android.net.Uri
import androidx.activity.compose.setContent
import com.gracie.explorer.screen.viewer.ViewerActivity
import com.gracie.explorer.screen.viewer.ViewerInstance
import com.gracie.explorer.screen.viewer.video.ui.VideoPlayerScreen
import com.gracie.explorer.theme.GracieTheme

class VideoPlayerActivity : ViewerActivity() {
    override fun onCreateNewInstance(
        uri: Uri,
        uid: String
    ): ViewerInstance {
        return VideoPlayerInstance(uri, uid)
    }

    override fun onReady(instance: ViewerInstance) {
        val videoPlayerInstance = instance as VideoPlayerInstance
        setContent {
            GracieTheme {
                VideoPlayerScreen(
                    videoUri = videoPlayerInstance.uri,
                    videoPlayerInstance = videoPlayerInstance,
                    onBackPressed = { finish() }
                )
            }
        }
    }

}