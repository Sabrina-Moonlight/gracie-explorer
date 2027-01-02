package com.gracie.explorer.screen.logs

import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.gracie.explorer.base.BaseActivity
import com.gracie.explorer.screen.logs.ui.LogsScreen
import com.gracie.explorer.theme.GracieTheme

class LogsActivity : BaseActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        checkPermissions()
    }

    override fun onPermissionGranted() {
        setContent {
            GracieTheme {
                LogsScreen { onBackPressedDispatcher.onBackPressed() }
            }
        }
    }
}