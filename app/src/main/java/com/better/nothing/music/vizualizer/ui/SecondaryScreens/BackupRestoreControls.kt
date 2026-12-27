package com.better.nothing.music.vizualizer.ui.SecondaryScreens

import android.widget.Toast
import android.util.Log
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.width
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.FileDownload
import androidx.compose.material.icons.filled.FileUpload
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.better.nothing.music.vizualizer.R
import com.better.nothing.music.vizualizer.ui.MainViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.InputStreamReader
import java.io.OutputStreamWriter

@Composable
internal fun BackupRestoreControls(
    viewModel: MainViewModel,
    includeExport: Boolean,
    modifier: Modifier = Modifier,
    onImportSuccess: (() -> Unit)? = null,
) {
    val tag = "BackupRestoreControls"
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val exportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json"),
        onResult = { uri ->
            uri?.let { destination ->
                scope.launch {
                    try {
                        val backup = viewModel.getBackupJson()
                            ?: throw IllegalStateException(context.getString(R.string.backup_creation_error))
                        withContext(Dispatchers.IO) {
                            val outputStream = context.contentResolver.openOutputStream(destination)
                                ?: throw IllegalStateException(context.getString(R.string.backup_destination_error))
                            outputStream.use { stream ->
                                OutputStreamWriter(stream).use { writer ->
                                    writer.write(backup)
                                }
                            }
                        }
                        Toast.makeText(context, R.string.backup_export_success, Toast.LENGTH_SHORT).show()
                    } catch (e: Exception) {
                        Log.e(tag, "Backup export failed", e)
                        Toast.makeText(context, R.string.backup_export_error, Toast.LENGTH_SHORT).show()
                    }
                }
            }
        }
    )

    val importLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
        onResult = { uri ->
            uri?.let { source ->
                scope.launch {
                    try {
                        val backup = withContext(Dispatchers.IO) {
                            val inputStream = context.contentResolver.openInputStream(source)
                                ?: throw IllegalStateException(context.getString(R.string.backup_source_error))
                            inputStream.use { stream ->
                                InputStreamReader(stream).use { reader -> reader.readText() }
                            }
                        }
                        if (viewModel.importBackupJson(backup)) {
                            Toast.makeText(context, R.string.backup_import_success, Toast.LENGTH_LONG).show()
                            onImportSuccess?.invoke()
                        } else {
                            Toast.makeText(context, R.string.backup_import_error, Toast.LENGTH_SHORT).show()
                        }
                    } catch (e: Exception) {
                        Log.e(tag, "Backup import failed", e)
                        Toast.makeText(context, R.string.backup_import_error, Toast.LENGTH_SHORT).show()
                    }
                }
            }
        }
    )

    val importButton: @Composable (Modifier) -> Unit = { buttonModifier ->
        FilledTonalButton(
            onClick = {
                importLauncher.launch(arrayOf("application/json", "application/octet-stream", "*/*"))
            },
            modifier = buttonModifier,
            colors = ButtonDefaults.filledTonalButtonColors(
                containerColor = if (includeExport) {
                    MaterialTheme.colorScheme.secondary
                } else {
                    MaterialTheme.colorScheme.primary
                },
                contentColor = if (includeExport) {
                    MaterialTheme.colorScheme.onSecondary
                } else {
                    MaterialTheme.colorScheme.onPrimary
                }
            )
        ) {
            Icon(Icons.Default.FileUpload, contentDescription = null)
            Spacer(Modifier.width(8.dp))
            Text(stringResource(R.string.backup_import_button))
        }
    }

    if (includeExport) {
        Row(
            modifier = modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Button(
                onClick = { exportLauncher.launch("bnmv_settings_backup.json") },
                modifier = Modifier.weight(1f),
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary
                )
            ) {
                Icon(Icons.Default.FileDownload, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text(stringResource(R.string.backup_export_button))
            }
            importButton(Modifier.weight(1f))
        }
    } else {
        importButton(modifier.fillMaxWidth())
    }
}
