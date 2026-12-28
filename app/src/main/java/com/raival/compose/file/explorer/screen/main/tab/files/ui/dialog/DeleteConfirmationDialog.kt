package com.raival.compose.file.explorer.screen.main.tab.files.ui.dialog

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.raival.compose.file.explorer.App.Companion.globalClass
import com.raival.compose.file.explorer.R
import com.raival.compose.file.explorer.common.SystemTrash
import com.raival.compose.file.explorer.common.ui.CheckableText
import com.raival.compose.file.explorer.common.ui.Space
import com.raival.compose.file.explorer.screen.main.tab.files.FilesTab
import com.raival.compose.file.explorer.screen.main.tab.files.holder.LocalFileHolder
import com.raival.compose.file.explorer.screen.main.tab.files.task.CopyTask
import com.raival.compose.file.explorer.screen.main.tab.files.task.CopyTaskParameters
import com.raival.compose.file.explorer.screen.main.tab.files.task.DeleteTask
import com.raival.compose.file.explorer.screen.main.tab.files.task.DeleteTaskParameters
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun DeleteConfirmationDialog(
    show: Boolean,
    tab: FilesTab,
    onDismissRequest: () -> Unit
) {
    if (show) {
        val preferencesManager = globalClass.preferencesManager

        var moveToRecycleBin by remember {
            mutableStateOf(preferencesManager.moveToRecycleBin)
        }
        var showRememberChoice by remember {
            mutableStateOf(false)
        }
        var rememberChoice by remember {
            mutableStateOf(false)
        }

        val targetFiles by remember(tab.id, tab.activeFolder.uniquePath) {
            mutableStateOf(tab.selectedFiles.map { it.value }.toList())
        }

        val bottomOptionsBarState = tab.bottomOptionsBarState.collectAsState()

        var askPermission by remember {
            mutableStateOf(false)
        }

        fun delete() {
            onDismissRequest()
            tab.unselectAllFiles()
            if (showRememberChoice && rememberChoice) {
                preferencesManager.moveToRecycleBin =
                    moveToRecycleBin
            }
            tab.scope.launch {
                if (!bottomOptionsBarState.value.showEmptyRecycleBinButton && moveToRecycleBin) {
                    // Primero la papelera del sistema; lo que no se pueda va a la papelera propia
                    val leftovers = withContext(Dispatchers.IO) {
                        targetFiles.filterNot { it is LocalFileHolder && SystemTrash.trash(it.file) }
                    }
                    if (leftovers.size < targetFiles.size) tab.reloadFiles()
                    if (leftovers.isNotEmpty()) {
                        globalClass.recycleBinDir.createSubFolder(
                            System.currentTimeMillis().toString()
                        ) { newDir ->
                            if (newDir != null) {
                                globalClass.taskManager.addTaskAndRun(
                                    CopyTask(leftovers, true),
                                    CopyTaskParameters(
                                        newDir
                                    )
                                )
                            } else {
                                globalClass.showMsg(globalClass.getString(R.string.unable_to_move_to_recycle_bin))
                            }
                        }
                    }
                } else {
                    globalClass.taskManager.addTaskAndRun(
                        DeleteTask(targetFiles),
                        DeleteTaskParameters()
                    )
                }
            }
        }

        if (askPermission) {
            ManageMediaDialog(
                onGrant = {
                    // Back to the confirmation: confirming again uses the permission
                    askPermission = false
                    SystemTrash.requestPermission()
                },
                onSkip = { delete() },
                onDismissRequest = { askPermission = false }
            )
            return
        }

        AlertDialog(
            onDismissRequest = { onDismissRequest() },
            confirmButton = {
                TextButton(
                    onClick = {
                        val toTrash = moveToRecycleBin &&
                                !bottomOptionsBarState.value.showEmptyRecycleBinButton
                        val localFiles = targetFiles.filterIsInstance<LocalFileHolder>().map { it.file }
                        if (toTrash && SystemTrash.needsPermissionFor(localFiles)) {
                            askPermission = true
                        } else {
                            delete()
                        }
                    }
                ) { Text(stringResource(R.string.confirm)) }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        onDismissRequest()
                    }
                ) { Text(stringResource(R.string.dismiss)) }
            },
            title = { Text(text = stringResource(R.string.delete_confirmation)) },
            text = {
                Column(Modifier.fillMaxWidth()) {
                    Text(
                        text = stringResource(id = R.string.delete_confirmation_message)
                    )

                    if (!bottomOptionsBarState.value.showEmptyRecycleBinButton) {
                        Space(size = 8.dp)

                        CheckableText(
                            modifier = Modifier.fillMaxWidth(),
                            checked = moveToRecycleBin,
                            onCheckedChange = {
                                moveToRecycleBin = it
                                showRememberChoice = true
                            },
                            text = {
                                Text(
                                    modifier = Modifier.alpha(0.7f),
                                    text = stringResource(R.string.move_to_recycle_bin)
                                )
                            }
                        )

                        if (showRememberChoice) {
                            Space(size = 4.dp)
                            CheckableText(
                                modifier = Modifier.fillMaxWidth(),
                                checked = rememberChoice,
                                onCheckedChange = { rememberChoice = it },
                                text = {
                                    Text(
                                        modifier = Modifier.alpha(0.6f),
                                        text = stringResource(R.string.remember_this_choice)
                                    )
                                }
                            )
                        }
                    }
                }
            }
        )
    }
}