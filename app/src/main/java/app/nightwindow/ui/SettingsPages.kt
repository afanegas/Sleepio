package app.nightwindow.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.UriHandler
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import app.nightwindow.R
import app.nightwindow.domain.LENGTHEN_FROM_EFFICIENCY
import app.nightwindow.domain.MIN_WINDOW
import app.nightwindow.domain.Review
import app.nightwindow.domain.SHORTEN_BELOW_EFFICIENCY
import app.nightwindow.domain.SLEEPINESS_STEP
import app.nightwindow.domain.STEP
import app.nightwindow.domain.Stage

private const val REPOSITORY = "github.com/afanegas/nightwindow"

@Composable
private fun PageTitle(title: String, onBack: () -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        IconButton(onClick = onBack) {
            Icon(painterResource(R.drawable.ic_back), contentDescription = "Back")
        }
        Text(title, style = MaterialTheme.typography.headlineSmall)
    }
}

@Composable
fun WindowPage(
    window: Stage.InWindow,
    onChangeWakeTime: () -> Unit,
    onRestartReviews: () -> Unit,
    onStop: () -> Unit,
    onBack: () -> Unit,
) {
    var confirmStop by rememberSaveable { mutableStateOf(false) }

    PageTitle("Your window", onBack)
    InfoCard {
        WindowTimes(window.bedTime, window.wakeTime, window.minutes)
        OutlinedButton(onClick = onChangeWakeTime, modifier = Modifier.fillMaxWidth()) { Text("Change wake time") }
    }
    InfoCard {
        Text("Weekly review", style = MaterialTheme.typography.titleLarge)
        when (val review = window.review) {
            is Review.Finished -> {
                Text("You decided to keep this window, so there are no more reviews.")
                OutlinedButton(onClick = onRestartReviews, modifier = Modifier.fillMaxWidth()) {
                    Text("Start weekly reviews again")
                }
            }
            is Review.NotYet -> Text("Next on ${review.due.displayShort()}. The app suggests, you decide.")
            else -> Text("Due now, see Today. The app suggests, you decide.")
        }
        Column {
            Rule("Efficiency $LENGTHEN_FROM_EFFICIENCY% or more", "$STEP min longer")
            Rule("$SHORTEN_BELOW_EFFICIENCY to ${LENGTHEN_FROM_EFFICIENCY - 1}%", "stays the same")
            Rule("Below $SHORTEN_BELOW_EFFICIENCY%", "$STEP min shorter")
            Rule("Too sleepy during the day", "$SLEEPINESS_STEP min longer")
            Rule("Shortest window", "${MIN_WINDOW / 60} h")
        }
    }
    WindowRules()
    SleepinessWarning()
    HorizontalDivider(Modifier.padding(top = 12.dp))
    OutlinedButton(
        onClick = { confirmStop = true },
        modifier = Modifier.fillMaxWidth(),
        colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
    ) { Text("Stop the sleep window") }

    if (confirmStop) {
        ConfirmDialog(
            question = "Stop the sleep window? Your diary stays, and you can start a new window later.",
            confirm = "Stop",
            dismiss = "Keep it",
            onConfirm = { confirmStop = false; onStop() },
            onDismiss = { confirmStop = false },
        )
    }
}

@Composable
private fun Rule(condition: String, result: String) {
    HorizontalDivider()
    Row(Modifier.padding(vertical = 10.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(condition, Modifier.weight(1.3f))
        Text(result, Modifier.weight(1f), style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.End)
    }
}

@Composable
fun SafetyPage(safeToStart: Boolean?, onSafetyCheck: () -> Unit, onBack: () -> Unit) {
    PageTitle("Safety check", onBack)
    InfoCard {
        Text(
            when (safeToStart) {
                null -> "Some conditions speak against sleep restriction. The app asks about them before your first window. You can also answer now."
                true -> "You answered that none of the conditions apply. If that changes, please repeat the check."
                false -> "You answered that at least one condition applies, so there is no sleep window."
            },
        )
        OutlinedButton(onClick = onSafetyCheck, modifier = Modifier.fillMaxWidth()) {
            Text(if (safeToStart == null) "Start" else "Repeat")
        }
    }
}

@Composable
fun AboutPage(onBack: () -> Unit) {
    val context = LocalContext.current
    val links = LocalUriHandler.current
    val version = remember { context.packageManager.getPackageInfo(context.packageName, 0).versionName }

    PageTitle("About Nightwindow", onBack)
    InfoCard {
        Column {
            Text("Version $version", style = MaterialTheme.typography.titleLarge)
            Text("Installed on this phone", color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Button(onClick = { links.open("https://$REPOSITORY/releases/latest") }, modifier = Modifier.fillMaxWidth()) {
            Text("See the newest version")
        }
        Text(
            "Opens in your browser. If the number there is higher than $version, download the file that " +
                "ends in .apk and open it to install the update. Your diary stays.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
    SettingsRow(
        R.drawable.ic_open,
        "Code and all versions",
        REPOSITORY,
        first = true,
        last = true,
        onClick = { links.open("https://$REPOSITORY") },
    )
    InfoCard {
        Text("Not a medical device", style = MaterialTheme.typography.titleMedium)
        Text("Nightwindow is a personal project. It doesn't replace medical advice.")
    }
    InfoCard {
        Text("Where the method comes from", style = MaterialTheme.typography.titleMedium)
        Text("• German S3 guideline on insomnia in adults (2025)")
        Text("• Spielman et al., Sleep Restriction Therapy (2011)")
    }
    InfoCard {
        Text("Privacy", style = MaterialTheme.typography.titleMedium)
        Text("The app cannot go online: it has no internet permission. Links open in your browser.")
        Text("Your diary stays on this phone unless you save a backup. Uninstalling the app deletes it.")
    }
}

/** Does nothing on a phone without a browser. */
private fun UriHandler.open(address: String) {
    try {
        openUri(address)
    } catch (_: IllegalArgumentException) {
    }
}
