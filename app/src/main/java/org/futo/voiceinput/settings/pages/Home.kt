package org.futo.voiceinput.settings.pages

import android.os.Build
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowForward
import androidx.compose.material.icons.filled.Send
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavHostController
import androidx.navigation.compose.rememberNavController
import org.futo.voiceinput.R
import org.futo.voiceinput.openURI
import org.futo.voiceinput.theme.Typography
import org.futo.voiceinput.BuildConfig
import org.futo.voiceinput.settings.ConditionalUpdate
import org.futo.voiceinput.settings.IS_ALREADY_PAID
import org.futo.voiceinput.settings.KeyboardVoiceInputConfigState
import org.futo.voiceinput.settings.NavigationItem
import org.futo.voiceinput.settings.NavigationItemStyle
import org.futo.voiceinput.settings.ScreenTitle
import org.futo.voiceinput.settings.SettingItem
import org.futo.voiceinput.settings.SettingsKey
import org.futo.voiceinput.settings.SettingsRootList
import org.futo.voiceinput.settings.SettingsViewModel
import org.futo.voiceinput.settings.Tip
import org.futo.voiceinput.settings.TipKind
import org.futo.voiceinput.settings.useDataStore
import org.futo.voiceinput.settings.useDefaultIME
import org.futo.voiceinput.settings.useIsConfiguredInFUTOKeyboard


@Composable
fun ShareFeedbackOption(title: String = stringResource(R.string.send_feedback)) {
    val context = LocalContext.current
    val mailUri = "mailto:${stringResource(R.string.support_email)}"

    val color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.75f)
    val icon = painterResource(id = R.drawable.mail)
    SettingItem(title = title, onClick = {
        context.openURI(mailUri)
    }, icon = {
        Canvas(modifier = Modifier.fillMaxSize()) {
            translate(
                left = this.size.width / 2.0f - icon.intrinsicSize.width / 2.0f,
                top = this.size.height / 2.0f - icon.intrinsicSize.height / 2.0f
            ) {
                with(icon) {
                    draw(icon.intrinsicSize, colorFilter = ColorFilter.tint(color))
                }
            }
        }
    }) {
        Icon(Icons.Default.Send, contentDescription = null)
    }
}

@Composable
fun IssueTrackerOption(title: String = stringResource(R.string.issue_tracker)) {
    val context = LocalContext.current
    val trackerUri = stringResource(R.string.issue_tracker_url)

    NavigationItem(
        title = title,
        style = NavigationItemStyle.Misc,
        navigate = { context.openURI(trackerUri) },
        icon = painterResource(R.drawable.alert_circle)
    )
}

@Composable
fun SettingsSeparator(text: String) {
    Spacer(modifier = Modifier.height(16.dp))
    Text(text, style = Typography.Small, modifier = Modifier.padding(16.dp, 0.dp))
}


val NewsEntries = listOf(
    R.string.whats_new_body to (R.string.whats_new_read_more to "https://futo.tech/blog/asr4all"),
    R.string.whats_new_body_2 to null
)

val NewsViewed = SettingsKey(intPreferencesKey("news_viewed2"), 0)

@Composable
fun ConditionalWhatsNew(orElse: @Composable () -> Unit) {
    val context = LocalContext.current
    val newsViewed = useDataStore(NewsViewed)

    if(newsViewed.value < NewsEntries.size) {
        val entry = NewsEntries[newsViewed.value]
        Tip(stringResource(entry.first), TipKind.WhatsNew, onAction = entry.second?.let {{
            context.openURI(it.second)
        }}, actionText = entry.second?.first ?: 0, onDismiss = {
            newsViewed.setValue(newsViewed.value + 1)
        })
    } else orElse()
}

@Composable
@Preview
fun HomeScreen(
    settingsViewModel: SettingsViewModel = viewModel(),
    navController: NavHostController = rememberNavController()
) {
    val isAlreadyPaid = useDataStore(IS_ALREADY_PAID)

    val defaultIME = useDefaultIME(0)
    val isSet = useIsConfiguredInFUTOKeyboard(defaultIME.value, 0, false)

    SettingsRootList {
        Spacer(modifier = Modifier.height(12.dp))
        ScreenTitle(stringResource(R.string.futo_voice_input_settings))
        val distributionNotice = stringResource(R.string.distribution_notice)
        if (distributionNotice.isNotEmpty()) {
            Text(distributionNotice, style = Typography.SmallMl, modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp))
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            FloatingMicrophoneEntry { navController.navigate("floatingMicrophone") }
        }

        SettingsSeparator(stringResource(R.string.options))
        NavigationItem(
            title = stringResource(R.string.languages),
            subtitle = null,
            style = NavigationItemStyle.Misc,
            navigate = { navController.navigate("languages") },
            icon = painterResource(R.drawable.globe)
        )

        NavigationItem(
            title = stringResource(R.string.model),
            subtitle = modelsSubtitle(),
            style = NavigationItemStyle.Misc,
            navigate = { navController.navigate("models") },
            icon = painterResource(R.drawable.cpu)
        )

        NavigationItem(
            title = stringResource(R.string.input_options),
            style = NavigationItemStyle.Misc,
            navigate = { navController.navigate("input") },
            icon = painterResource(R.drawable.shift)
        )
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            NavigationItem(
                title = stringResource(R.string.keyboard_integration),
                subtitle = stringResource(R.string.keyboard_integration_summary),
                style = NavigationItemStyle.Misc,
                navigate = { navController.navigate("keyboardIntegration") },
                icon = painterResource(R.drawable.keyboard_icon)
            )
        }

        SettingsSeparator(stringResource(R.string.miscellaneous))
        NavigationItem(
            title = stringResource(R.string.theme),
            style = NavigationItemStyle.Misc,
            navigate = { navController.navigate("themes") },
            icon = painterResource(R.drawable.eye)
        )

        NavigationItem(
            title = stringResource(R.string.testing_menu),
            subtitle = stringResource(R.string.try_out_voice_input),
            style = NavigationItemStyle.Misc,
            navigate = { navController.navigate("testing") },
            icon = painterResource(R.drawable.edit)
        )

        if(unpaidNoticeCondition(showOnlyIfReminder = true)) {
            NavigationItem(
                title = stringResource(R.string.payment),
                style = NavigationItemStyle.Misc,
                navigate = { navController.navigate("pleasePay") },
                icon = painterResource(R.drawable.dollar_sign)
            )
        }

        NavigationItem(
            title = stringResource(R.string.advanced),
            style = NavigationItemStyle.Misc,
            navigate = { navController.navigate("advanced") },
            icon = painterResource(R.drawable.code)
        )

        SettingsSeparator(stringResource(R.string.about))
        NavigationItem(
            title = stringResource(R.string.help),
            subtitle = if(defaultIME.value.startsWith("org.futo.inputmethod.latin") && isSet.value != KeyboardVoiceInputConfigState.Set) {
                stringResource(R.string.help_futo_keyboard_title)
            } else null,
            style = NavigationItemStyle.Misc,
            navigate = { navController.navigate("help") },
            icon = painterResource(R.drawable.help_circle)
        )

        NavigationItem(
            title = stringResource(R.string.credits),
            style = NavigationItemStyle.Misc,
            navigate = { navController.navigate("credits") },
            icon = painterResource(R.drawable.users)
        )
        ShareFeedbackOption()
        IssueTrackerOption()
        if (BuildConfig.FLAVOR == "floatingMic") {
            val context = LocalContext.current
            NavigationItem(
                title = stringResource(R.string.github_releases),
                style = NavigationItemStyle.Misc,
                navigate = { context.openURI("https://github.com/nlune/voice-input/releases") },
                icon = painterResource(R.drawable.code)
            )
        }

        Spacer(modifier = Modifier.height(16.dp))
        ConditionalWhatsNew(orElse = { ConditionalUnpaidNoticeWithNav(navController) })
        ConditionalUpdate()
        if (isAlreadyPaid.value) {
            Text(
                stringResource(R.string.thank_you_for_using_the_paid_version_of_futo_voice_input),
                style = Typography.Small,
                modifier = Modifier.fillMaxWidth(),
                textAlign = TextAlign.Center
            )
        }
        Text(
            BuildConfig.VERSION_NAME,
            style = Typography.Small,
            modifier = Modifier.fillMaxWidth().padding(24.dp, 12.dp),
            textAlign = TextAlign.End
        )
        Spacer(modifier = Modifier.height(32.dp))
    }
}

@Composable
private fun FloatingMicrophoneEntry(onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    Surface(
        onClick = onClick,
        color = colors.primaryContainer,
        contentColor = colors.onPrimaryContainer,
        shape = RoundedCornerShape(24.dp),
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp)
    ) {
        Row(
            Modifier.padding(16.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                Modifier.size(44.dp).background(colors.primary, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    painterResource(org.futo.voiceinput.shared.R.drawable.mic_2_),
                    contentDescription = null,
                    tint = colors.onPrimary,
                    modifier = Modifier.size(22.dp)
                )
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(stringResource(R.string.floating_microphone), style = Typography.Heading.Medium)
                Text(stringResource(R.string.floating_microphone_summary), style = Typography.SmallMl)
            }
            Icon(Icons.Default.ArrowForward, contentDescription = null, modifier = Modifier.size(20.dp))
        }
    }
}
