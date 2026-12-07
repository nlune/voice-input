package org.futo.voiceinput.downloader

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Button
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import org.futo.voiceinput.R
import org.futo.voiceinput.shared.types.ModelDownloadable
import org.futo.voiceinput.shared.types.ModelPresence

@Composable
internal fun ModelControls(model: ModelDownloadable, modifier: Modifier = Modifier) {
    DownloadableModelControls(model, ModelInstaller.forModel(model), modifier)
}

@Composable
internal fun DownloadableModelControls(model: ModelDownloadable, installer: ModelInstaller, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val operation by installer.operation.collectAsState()
    Column(modifier) {
        when (val state = operation) {
            is ModelOperation.Downloading -> {
                val bar = Modifier.fillMaxWidth()
                if (state.total != null) {
                    val progress = (state.bytes.toFloat() / state.total).coerceIn(0f, 1f)
                    Text(stringResource(R.string.model_downloading_percent, (progress * 100).toInt()))
                    LinearProgressIndicator(progress = { progress }, modifier = bar)
                } else {
                    Text(stringResource(R.string.download_in_progress))
                    LinearProgressIndicator(modifier = bar)
                }
                OutlinedButton(onClick = installer::cancel) {
                    Text(stringResource(R.string.cancel))
                }
            }
            ModelOperation.Cancelling -> Text(stringResource(R.string.model_cancelling))
            ModelOperation.Finishing -> Text(stringResource(R.string.model_finishing))
            ModelOperation.Removing -> Text(stringResource(R.string.model_removing))
            else -> {
                val presence = model.getPresence(context)
                Text(stringResource(when (presence) {
                    ModelPresence.Missing -> R.string.model_not_installed
                    ModelPresence.Exists -> R.string.model_installed
                    ModelPresence.UpgradeAvailable -> R.string.model_installed_update
                }))
                if (state is ModelOperation.Failed) {
                    Text(state.message, color = MaterialTheme.colorScheme.error)
                }
                Row {
                    if (presence != ModelPresence.Exists) {
                        Button(onClick = { installer.install(context) }) {
                            Text(stringResource(if (presence == ModelPresence.Missing) R.string.model_install else R.string.model_update_button))
                        }
                    }
                    if (presence != ModelPresence.Missing) {
                        OutlinedButton(onClick = { installer.remove(context) }) {
                            Text(stringResource(R.string.model_remove))
                        }
                    }
                }
            }
        }
    }
}
