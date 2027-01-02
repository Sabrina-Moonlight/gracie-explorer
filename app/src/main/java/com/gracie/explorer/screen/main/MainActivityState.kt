package com.gracie.explorer.screen.main

import androidx.compose.foundation.lazy.LazyListState
import com.gracie.explorer.App.Companion.globalClass
import com.gracie.explorer.R
import com.gracie.explorer.common.emptyString
import com.gracie.explorer.screen.main.tab.Tab
import com.gracie.explorer.screen.main.tab.files.holder.StorageDevice

data class MainActivityState(
    val title: String = globalClass.getString(R.string.main_activity_title),
    val subtitle: String = emptyString,
    val showJumpToPathDialog: Boolean = false,
    val showSaveEditorFilesDialog: Boolean = false,
    val showStartupTabsDialog: Boolean = false,
    val isSavingFiles: Boolean = false,
    val selectedTabIndex: Int = 0,
    val storageDevices: List<StorageDevice> = emptyList(),
    val tabs: List<Tab> = emptyList(),
    val tabLayoutState: LazyListState = LazyListState()
)