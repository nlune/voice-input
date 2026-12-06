package org.futo.voiceinput.settings.pages

import android.Manifest
import android.accessibilityservice.AccessibilityServiceInfo
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.text.InputType
import android.view.Gravity
import android.view.ViewTreeObserver
import android.view.WindowInsets
import android.view.accessibility.AccessibilityManager
import android.view.inputmethod.EditorInfo
import android.widget.EditText
import androidx.annotation.RequiresApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.navigation.NavHostController
import org.futo.voiceinput.R
import org.futo.voiceinput.Status
import org.futo.voiceinput.bubble.BubbleColor
import org.futo.voiceinput.bubble.BubbleAppearance
import org.futo.voiceinput.bubble.DictationBubbleService
import org.futo.voiceinput.settings.ScreenTitle
import org.futo.voiceinput.settings.SettingsActivity
import org.futo.voiceinput.settings.SettingsKey
import org.futo.voiceinput.settings.SettingsRootList
import org.futo.voiceinput.settings.useDataStore
import org.futo.voiceinput.settings.useIsMicrophonePermitted
import org.futo.voiceinput.theme.Typography
import kotlin.math.roundToInt

private val MicrophonePermissionRequested =
    SettingsKey(booleanPreferencesKey("floating_microphone_permission_requested"), false)

@RequiresApi(Build.VERSION_CODES.TIRAMISU)
@Composable
fun FloatingMicrophoneScreen(numberOfResumes: Int, navController: NavHostController) {
    val activity = LocalContext.current as SettingsActivity
    val accessibilityManager = activity.getSystemService(Context.ACCESSIBILITY_SERVICE) as AccessibilityManager
    val service = ComponentName(activity, DictationBubbleService::class.java)
    val root = LocalView.current.rootView
    fun keyboardVisible() = root.rootWindowInsets?.isVisible(WindowInsets.Type.ime()) == true
    var practicingWithKeyboard by remember(root) { mutableStateOf(keyboardVisible()) }
    DisposableEffect(root) {
        // The activity decor can consume IME insets before they reach Compose.
        val listener = ViewTreeObserver.OnGlobalLayoutListener { practicingWithKeyboard = keyboardVisible() }
        root.viewTreeObserver.addOnGlobalLayoutListener(listener)
        onDispose { root.viewTreeObserver.removeOnGlobalLayoutListener(listener) }
    }
    val microphonePermission by useIsMicrophonePermitted(numberOfResumes)
    val canRequestAgain = remember(numberOfResumes) {
        activity.shouldShowRequestPermissionRationale(Manifest.permission.RECORD_AUDIO)
    }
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
        Column(Modifier.padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            Text(
                stringResource(R.string.floating_microphone_intro),
                style = Typography.Body.RegularMl,
                modifier = Modifier.padding(horizontal = 4.dp)
            )
            when {
                microphonePermission == Status.False -> MicrophonePermissionCard(activity, canRequestAgain)
                microphonePermission == Status.True && !serviceEnabled -> AccessibilityPermissionCard(activity)
                microphonePermission == Status.True -> PracticeCard(activity)
            }
            if (!practicingWithKeyboard) AppearanceCard()
        }
    }
}

@Composable
private fun MicrophonePermissionCard(activity: SettingsActivity, canRequestAgain: Boolean) {
    val requested = useDataStore(MicrophonePermissionRequested)
    val needsSettings = requested.value && !canRequestAgain

    FloatingMicrophoneCard(
        title = stringResource(R.string.floating_microphone_permission_title),
        announceChanges = true
    ) {
        Text(stringResource(
            if (needsSettings) R.string.floating_microphone_permission_recovery
            else R.string.floating_microphone_permission_body
        ))
        Button(onClick = {
            if (needsSettings) {
                activity.startActivity(
                    Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", activity.packageName, null))
                )
            } else {
                requested.setValue(true)
                activity.requestPermission()
            }
        }) {
            Text(stringResource(
                if (needsSettings) R.string.floating_microphone_app_permissions
                else R.string.grant_microphone_permission
            ))
        }
    }
}

@Composable
private fun AccessibilityPermissionCard(context: Context) {
    FloatingMicrophoneCard(
        title = stringResource(R.string.floating_microphone_accessibility_title),
        announceChanges = true
    ) {
        Text(stringResource(R.string.floating_microphone_disclosure))
        Button(onClick = { context.startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)) }) {
            Text(stringResource(R.string.floating_microphone_accessibility_settings))
        }
    }
}

@Composable
private fun PracticeCard(context: Context) {
    FloatingMicrophoneCard(
        title = stringResource(R.string.floating_microphone_practice_title),
        announceChanges = true
    ) {
        Text(stringResource(R.string.floating_microphone_practice_body))
        val colors = MaterialTheme.colorScheme
        val practiceLabel = stringResource(R.string.floating_microphone_practice_field)
        // A native editor exposes input focus independently of accessibility focus.
        AndroidView(
            factory = { viewContext ->
                EditText(viewContext).apply {
                    inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_CAP_SENTENCES or
                        InputType.TYPE_TEXT_FLAG_MULTI_LINE
                    imeOptions = EditorInfo.IME_FLAG_NO_PERSONALIZED_LEARNING
                    gravity = Gravity.TOP or Gravity.START
                    minLines = 2
                    textSize = 16f
                    background = null
                    val padding = (12 * resources.displayMetrics.density).roundToInt()
                    setPaddingRelative(padding, padding, padding, padding)
                }
            },
            update = {
                it.hint = practiceLabel
                it.setTextColor(colors.onSurface.toArgb())
                it.setHintTextColor(colors.onSurfaceVariant.toArgb())
            },
            modifier = Modifier.fillMaxWidth().border(1.dp, colors.outline, RoundedCornerShape(12.dp))
        )
        TextButton(onClick = { context.startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)) }) {
            Text(stringResource(R.string.floating_microphone_manage_accessibility))
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AppearanceCard() {
    val vibrate = useDataStore(BubbleAppearance.vibrateOnHoldSetting)
    val storedColor = useDataStore(BubbleAppearance.colorSetting)
    val color = BubbleColor.fromKey(storedColor.value)
    val size = useDataStore(BubbleAppearance.sizeSetting)
    val storedTransparency = useDataStore(BubbleAppearance.transparencySetting)
    var transparency by remember(storedTransparency.value) { mutableStateOf(storedTransparency.value) }

    FloatingMicrophoneCard(title = stringResource(R.string.floating_microphone_appearance)) {
        BubblePreview(size.value, transparency, color)
        Column {
            Text(stringResource(R.string.floating_microphone_color), style = Typography.Body.Medium)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                BubbleColor.entries.forEach { option ->
                    val label = when (option) {
                        BubbleColor.BABY_BLUE -> R.string.floating_microphone_baby_blue
                        BubbleColor.DUSTY_PINK -> R.string.floating_microphone_dusty_pink
                    }
                    FilterChip(
                        selected = color == option,
                        onClick = { storedColor.setValue(option.key) },
                        leadingIcon = { Box(Modifier.size(16.dp).background(Color(option.background), CircleShape)) },
                        label = { Text(stringResource(label)) }
                    )
                }
            }
        }
        Column {
            Text(stringResource(R.string.floating_microphone_size), style = Typography.Body.Medium)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                BubbleAppearance.sizes.forEach { diameter ->
                    val label = when (diameter) {
                        40 -> R.string.floating_microphone_size_small
                        56 -> R.string.floating_microphone_size_large
                        else -> R.string.floating_microphone_size_standard
                    }
                    FilterChip(
                        selected = size.value == diameter,
                        onClick = { size.setValue(diameter) },
                        label = { Text(stringResource(label)) }
                    )
                }
            }
        }
        Column {
            val label = stringResource(R.string.floating_microphone_transparency)
            val value = stringResource(R.string.floating_microphone_transparency_value, transparency)
            Text(
                stringResource(R.string.floating_microphone_transparency_display, label, value),
                style = Typography.Body.Medium
            )
            Slider(
                value = transparency.toFloat(),
                onValueChange = { transparency = (it / 10).roundToInt() * 10 },
                onValueChangeFinished = { storedTransparency.setValue(transparency) },
                valueRange = 0f..BubbleAppearance.maxTransparency.toFloat(),
                steps = BubbleAppearance.maxTransparency / 10 - 1,
                modifier = Modifier.semantics {
                    contentDescription = label
                    stateDescription = value
                }
            )
        }
        Row(
            modifier = Modifier.fillMaxWidth().toggleable(
                value = vibrate.value, role = Role.Switch, onValueChange = { vibrate.setValue(it) }
            ),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(stringResource(R.string.floating_microphone_vibrate), modifier = Modifier.weight(1f))
            Switch(checked = vibrate.value, onCheckedChange = null)
        }
    }
}

@Composable
private fun FloatingMicrophoneCard(
    title: String,
    announceChanges: Boolean = false,
    content: @Composable () -> Unit
) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        shape = RoundedCornerShape(24.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                title,
                style = Typography.Heading.Medium,
                modifier = Modifier.semantics {
                    heading()
                    if (announceChanges) liveRegion = LiveRegionMode.Polite
                }
            )
            content()
        }
    }
}

@Composable
private fun BubblePreview(size: Int, transparency: Int, color: BubbleColor) {
    val colors = MaterialTheme.colorScheme
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp))) {
        Box(
            Modifier.fillMaxWidth().height(64.dp).background(colors.surface),
            contentAlignment = Alignment.CenterStart
        ) {
            Column(
                Modifier.fillMaxWidth(0.52f).padding(start = 16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Box(Modifier.fillMaxWidth().height(5.dp).background(colors.surfaceVariant, CircleShape))
                Box(Modifier.fillMaxWidth(0.65f).height(5.dp).background(colors.surfaceVariant, CircleShape))
            }
            Box(Modifier.align(Alignment.BottomEnd).padding(4.dp).size(maxOf(48, size).dp)) {
                Box(
                    Modifier.align(Alignment.Center).size(size.dp)
                        .alpha(BubbleAppearance.opacity(transparency))
                        .background(Color(color.background), CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        painterResource(org.futo.voiceinput.shared.R.drawable.mic_2_),
                        contentDescription = null,
                        tint = Color(color.ink),
                        modifier = Modifier.size((size / 2).dp)
                    )
                }
            }
        }
        Column(
            Modifier.fillMaxWidth().background(colors.surfaceVariant).padding(8.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            for (keyCount in listOf(10, 9, 7)) {
                Row(
                    Modifier.fillMaxWidth(keyCount / 10f).align(Alignment.CenterHorizontally),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    repeat(keyCount) {
                        Box(Modifier.weight(1f).height(10.dp).background(colors.surface, RoundedCornerShape(3.dp)))
                    }
                }
            }
            Box(
                Modifier.fillMaxWidth(0.46f).height(10.dp).align(Alignment.CenterHorizontally)
                    .background(colors.surface, RoundedCornerShape(3.dp))
            )
        }
    }
}

private fun AccessibilityManager.isServiceEnabled(service: ComponentName): Boolean =
    getEnabledAccessibilityServiceList(AccessibilityServiceInfo.FEEDBACK_ALL_MASK).any {
        val serviceInfo = it.resolveInfo.serviceInfo
        serviceInfo.packageName == service.packageName && serviceInfo.name == service.className
    }
