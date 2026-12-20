package app.lawnchair.ui.preferences.destinations

import android.app.Activity
import android.content.Intent
import android.net.Uri
import android.util.Log
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import app.lawnchair.backup.LayoutJson
import app.lawnchair.backup.ui.restoreBackupOpener
import app.lawnchair.backup.ui.restoreNovaBackupOpener
import app.lawnchair.ui.preferences.LocalIsExpandedScreen
import app.lawnchair.ui.preferences.components.NavigationActionPreference
import app.lawnchair.ui.preferences.components.controls.ClickablePreference
import app.lawnchair.ui.preferences.components.layout.PreferenceGroup
import app.lawnchair.ui.preferences.components.layout.PreferenceLayout
import app.lawnchair.ui.preferences.navigation.CreateBackup
import app.lawnchair.util.restartLauncher
import com.android.launcher3.R
import kotlinx.coroutines.launch

@Composable
fun BackupAndRestorePreference(
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var pendingImportUri by remember { mutableStateOf<Uri?>(null) }

    val exportRequest = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult(),
    ) {
        if (it.resultCode != Activity.RESULT_OK) return@rememberLauncherForActivityResult
        val uri = it.data?.data ?: return@rememberLauncherForActivityResult
        scope.launch {
            try {
                LayoutJson.exportTo(context, uri)
                Toast.makeText(context, R.string.layout_json_export_success, Toast.LENGTH_SHORT)
                    .show()
            } catch (t: Throwable) {
                Log.e("LayoutJson", "failed to export layout JSON", t)
                Toast.makeText(context, R.string.layout_json_export_error, Toast.LENGTH_SHORT)
                    .show()
            }
        }
    }
    val importRequest = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult(),
    ) {
        if (it.resultCode != Activity.RESULT_OK) return@rememberLauncherForActivityResult
        pendingImportUri = it.data?.data
    }

    if (pendingImportUri != null) {
        AlertDialog(
            onDismissRequest = { pendingImportUri = null },
            title = { Text(stringResource(R.string.layout_json_import_title)) },
            text = { Text(stringResource(R.string.layout_json_import_description)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        val uri = pendingImportUri
                        pendingImportUri = null
                        if (uri != null) {
                            scope.launch {
                                try {
                                    LayoutJson.importFrom(context, uri)
                                    Toast.makeText(
                                        context,
                                        R.string.layout_json_import_success,
                                        Toast.LENGTH_SHORT,
                                    ).show()
                                    restartLauncher(context)
                                } catch (t: Throwable) {
                                    Log.e("LayoutJson", "failed to import layout JSON", t)
                                    Toast.makeText(
                                        context,
                                        R.string.layout_json_import_error,
                                        Toast.LENGTH_SHORT,
                                    ).show()
                                }
                            }
                        }
                    },
                ) {
                    Text(stringResource(R.string.layout_json_import_confirm))
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingImportUri = null }) {
                    Text(stringResource(android.R.string.cancel))
                }
            },
        )
    }

    PreferenceLayout(
        label = stringResource(R.string.backup_and_restore_label),
        backArrowVisible = !LocalIsExpandedScreen.current,
        modifier = modifier,
    ) {
        PreferenceGroup {
            NavigationActionPreference(
                label = stringResource(R.string.create_backup),
                subtitle = stringResource(R.string.create_backup_description),
                destination = CreateBackup,
            )
            ClickablePreference(
                label = stringResource(R.string.restore_backup),
                subtitle = stringResource(R.string.restore_backup_description),
                onClick = restoreBackupOpener(),
            )
        }
        PreferenceGroup {
            // Nova-parity (nova-v12): layout as human-readable JSON.
            ClickablePreference(
                label = stringResource(R.string.layout_json_export),
                subtitle = stringResource(R.string.layout_json_export_description),
                onClick = {
                    val intent = Intent(Intent.ACTION_CREATE_DOCUMENT)
                    intent.addCategory(Intent.CATEGORY_OPENABLE)
                    intent.type = LayoutJson.MIME_TYPE
                    intent.putExtra(Intent.EXTRA_TITLE, LayoutJson.generateFileName())
                    exportRequest.launch(intent)
                },
            )
            ClickablePreference(
                label = stringResource(R.string.layout_json_import),
                subtitle = stringResource(R.string.layout_json_import_subtitle),
                onClick = {
                    val intent = Intent(Intent.ACTION_OPEN_DOCUMENT)
                    intent.addCategory(Intent.CATEGORY_OPENABLE)
                    intent.type = "*/*"
                    intent.putExtra(
                        Intent.EXTRA_MIME_TYPES,
                        arrayOf(LayoutJson.MIME_TYPE, "text/plain", "application/octet-stream"),
                    )
                    importRequest.launch(intent)
                },
            )
        }
        PreferenceGroup {
            ClickablePreference(
                label = stringResource(R.string.restore_nova_backup),
                subtitle = stringResource(R.string.restore_nova_backup_description),
                onClick = restoreNovaBackupOpener(),
            )
        }
    }
}
