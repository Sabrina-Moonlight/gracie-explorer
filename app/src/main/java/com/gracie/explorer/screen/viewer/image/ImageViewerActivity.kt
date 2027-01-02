package com.gracie.explorer.screen.viewer.image

import android.net.Uri
import androidx.activity.compose.setContent
import com.gracie.explorer.common.ui.SafeSurface
import com.gracie.explorer.screen.viewer.ViewerActivity
import com.gracie.explorer.screen.viewer.ViewerInstance
import com.gracie.explorer.screen.viewer.image.ui.ImageViewerScreen
import com.gracie.explorer.theme.GracieTheme

class ImageViewerActivity : ViewerActivity() {
    override fun onCreateNewInstance(uri: Uri, uid: String): ViewerInstance {
        return ImageViewerInstance(uri, uid)
    }

    override fun onReady(instance: ViewerInstance) {
        setContent {
            GracieTheme {
                SafeSurface(enableStatusBarsPadding = false) {
                    ImageViewerScreen(instance)
                }
            }
        }
    }
}