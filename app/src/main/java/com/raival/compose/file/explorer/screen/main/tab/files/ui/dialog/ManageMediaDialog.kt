package com.raival.compose.file.explorer.screen.main.tab.files.ui.dialog

import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.raival.compose.file.explorer.R

/** Explains why the "media management" permission is wanted, before going to its settings screen. */
@Composable
fun ManageMediaDialog(
    onGrant: () -> Unit,
    onSkip: () -> Unit,
    onDismissRequest: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismissRequest,
        title = { Text(stringResource(R.string.manage_media_title)) },
        text = { Text(stringResource(R.string.manage_media_message)) },
        confirmButton = {
            TextButton(onClick = onGrant) { Text(stringResource(R.string.grant_access)) }
        },
        dismissButton = {
            TextButton(onClick = onSkip) { Text(stringResource(R.string.not_now)) }
        }
    )
}
