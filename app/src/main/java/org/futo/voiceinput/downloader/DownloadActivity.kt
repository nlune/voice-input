package org.futo.voiceinput.downloader

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import org.futo.voiceinput.R
import org.futo.voiceinput.settings.ScreenTitle
import org.futo.voiceinput.settings.SettingsRootList
import org.futo.voiceinput.shared.ALL_MODELS
import org.futo.voiceinput.shared.types.ModelDownloadable
import org.futo.voiceinput.theme.Typography
import org.futo.voiceinput.theme.UixThemeAuto

// Dictation can request several missing models when multiple languages are enabled.
class DownloadActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val names = intent.getStringArrayListExtra("models").orEmpty()
        val models = ALL_MODELS.filterIsInstance<ModelDownloadable>().filter { it.ggmlFile in names }
        setContent {
            UixThemeAuto {
                SettingsRootList {
                    ScreenTitle(stringResource(R.string.download_required))
                    val required = models.filter { model ->
                        val state = ModelInstaller.forModel(model).operation.collectAsState().value
                        state is ModelOperation.Downloading || model.getRequiredDownloadList(this, true).isNotEmpty()
                    }
                    LaunchedEffect(required.isEmpty()) {
                        if (required.isEmpty()) {
                            setResult(RESULT_OK)
                            finish()
                        }
                    }
                    required.forEach { model ->
                        Text(stringResource(model.name), Modifier.padding(horizontal = 16.dp), style = Typography.Heading.Medium)
                        ModelControls(model, Modifier.fillMaxWidth().padding(16.dp))
                    }
                }
            }
        }
    }
}
