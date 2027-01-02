package com.gracie.explorer.screen.viewer.pdf

import android.net.Uri
import androidx.activity.compose.setContent
import com.gracie.explorer.App.Companion.globalClass
import com.gracie.explorer.R
import com.gracie.explorer.common.ui.SafeSurface
import com.gracie.explorer.screen.viewer.ViewerActivity
import com.gracie.explorer.screen.viewer.ViewerInstance
import com.gracie.explorer.screen.viewer.pdf.ui.PdfViewerContent
import com.gracie.explorer.theme.GracieTheme
import net.engawapg.lib.zoomable.ExperimentalZoomableApi

class PdfViewerActivity : ViewerActivity() {
    override fun onCreateNewInstance(uri: Uri, uid: String): ViewerInstance {
        return PdfViewerInstance(uri, uid)
    }

    @OptIn(ExperimentalZoomableApi::class)
    override fun onReady(instance: ViewerInstance) {
        if (instance is PdfViewerInstance) {
            setContent {
                GracieTheme {
                    SafeSurface(false) {
                        PdfViewerContent(
                            instance = instance,
                            onBackPress = { onBackPressedDispatcher.onBackPressed() }
                        )
                    }
                }
            }
        } else {
            globalClass.showMsg(getString(R.string.invalid_pdf))
            finish()
        }
    }
}