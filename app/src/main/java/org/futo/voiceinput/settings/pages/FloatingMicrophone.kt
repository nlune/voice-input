package org.futo.voiceinput.settings.pages

import android.accessibilityservice.AccessibilityServiceInfo
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.view.accessibility.AccessibilityManager
import androidx.annotation.RequiresApi
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.navigation.NavHostController
import org.futo.voiceinput.R
import org.futo.voiceinput.Status
import org.futo.voiceinput.bubble.DictationBubbleService
import org.futo.voiceinput.settings.ScreenTitle
import org.futo.voiceinput.settings.SettingsActivity
import org.futo.voiceinput.settings.SettingsRootList
import org.futo.voiceinput.settings.useIsMicrophonePermitted

@RequiresApi(Build.VERSION_CODES.TIRAMISU)
@Composable
fun FloatingMicrophoneScreen(numberOfResumes: Int, navController: NavHostController) {
    val context = LocalContext.current
    val accessibilityManager = context.getSystemService(Context.ACCESSIBILITY_SERVICE) as AccessibilityManager
    val service = ComponentName(context, DictationBubbleService::class.java)
    val microphonePermission by useIsMicrophonePermitted(numberOfResumes)
    var serviceEnabled by remember { mutableStateOf(accessibilityManager.isServiceEnabled(service)) }

    LaunchedEffect(numberOfResumes) {
        serviceEnabled = accessibilityManager.isServiceEnabled(service)
    }
    DisposableEffect(accessibilityManager, service) {
        val listener = AccessibilityManager.AccessibilityServicesStateChangeListener {
            serviceEnabled = it.isServiceEnabled(service)
        }
        accessibilityManager.addAccessibilityServicesStateChangeListener(listener)
        onDispose { accessibilityManager.removeAccessibilityServicesStateChangeListener(listener) }
    }

    SettingsRootList {
        ScreenTitle(stringResource(R.string.floating_microphone), showBack = true, navController)
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(stringResource(R.string.floating_microphone_disclosure))
            Text(stringResource(R.string.floating_microphone_usage))

            if (microphonePermission == Status.True) {
                Text(stringResource(R.string.floating_microphone_permission_granted))
            } else if (microphonePermission == Status.False) {
                Text(stringResource(R.string.floating_microphone_permission_missing))
                Button(onClick = { (context as SettingsActivity).requestPermission() }) {
                    Text(stringResource(R.string.grant_microphone_permission))
                }
                TextButton(onClick = {
                    context.startActivity(
                        Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", context.packageName, null))
                    )
                }) {
                    Text(stringResource(R.string.floating_microphone_app_permissions))
                }
            }

            Text(stringResource(
                if (serviceEnabled) R.string.floating_microphone_service_enabled
                else R.string.floating_microphone_service_disabled
            ))
            Button(onClick = { context.startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)) }) {
                Text(stringResource(R.string.floating_microphone_accessibility_settings))
            }
        }
    }
}

private fun AccessibilityManager.isServiceEnabled(service: ComponentName): Boolean =
    getEnabledAccessibilityServiceList(AccessibilityServiceInfo.FEEDBACK_ALL_MASK).any {
        val serviceInfo = it.resolveInfo.serviceInfo
        serviceInfo.packageName == service.packageName && serviceInfo.name == service.className
    }
