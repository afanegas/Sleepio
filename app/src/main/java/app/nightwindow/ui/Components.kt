package app.nightwindow.ui

import androidx.annotation.DrawableRes
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.nightwindow.R
import java.time.LocalDate
import java.time.LocalTime

/** A full screen above the tabs, with a way back and buttons that are always in reach. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DetailScreen(
    title: String,
    onClose: () -> Unit,
    buttons: @Composable ColumnScope.() -> Unit,
    content: @Composable ColumnScope.() -> Unit,
) {
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(title) },
                navigationIcon = {
                    IconButton(onClick = onClose) {
                        Icon(painterResource(R.drawable.ic_back), contentDescription = "Back")
                    }
                },
            )
        },
        bottomBar = {
            Surface(color = MaterialTheme.colorScheme.surfaceContainer) {
                Column(
                    Modifier.fillMaxWidth().navigationBarsPadding().padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    content = buttons,
                )
            }
        },
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
            content = content,
        )
    }
}

/** What a screen has to say, in one line, and why. */
@Composable
fun Headline(text: String, explanation: String) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(text, Modifier.semantics { heading() }, style = MaterialTheme.typography.headlineMedium)
        Text(explanation)
    }
}

/** The most important button of a screen. */
@Composable
fun MainButton(text: String, onClick: () -> Unit) {
    Button(onClick = onClick, modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp)) {
        Text(text, style = MaterialTheme.typography.titleMedium)
    }
}

/** Another choice next to or below the [MainButton]. */
@Composable
fun SecondButton(text: String, modifier: Modifier = Modifier, onClick: () -> Unit) {
    OutlinedButton(
        onClick = onClick,
        modifier = modifier.fillMaxWidth().heightIn(min = 48.dp),
        colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.onSurface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
    ) { Text(text, textAlign = TextAlign.Center) }
}

/** The one thing to do next, which stands out from the other cards. */
@Composable
fun TaskCard(@DrawableRes icon: Int, title: String, text: String, button: String, onClick: () -> Unit) {
    Card(
        Modifier.fillMaxWidth(),
        shape = CardShape,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(14.dp), verticalAlignment = Alignment.CenterVertically) {
                Surface(shape = CircleShape, color = MaterialTheme.colorScheme.primary) {
                    Box(Modifier.size(40.dp), contentAlignment = Alignment.Center) {
                        Icon(painterResource(icon), contentDescription = null, Modifier.size(22.dp))
                    }
                }
                Column {
                    Text(title, style = MaterialTheme.typography.titleLarge)
                    Text(text, style = MaterialTheme.typography.bodyMedium)
                }
            }
            MainButton(button, onClick)
        }
    }
}

/** A title with a quieter line below. */
@Composable
fun CardTitle(title: String, info: String) {
    Column {
        Text(title, style = MaterialTheme.typography.titleMedium)
        Text(info, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/** One circle per day, filled if the day is in [marked]. [description] says what the marks mean. */
@Composable
fun DayCircles(
    days: List<LocalDate>,
    marked: Set<LocalDate>,
    description: String,
    color: Color = MaterialTheme.colorScheme.primary,
    onColor: Color = MaterialTheme.colorScheme.onPrimary,
) {
    val spoken = days.filter { it in marked }.joinToString { it.displayWeekday() }.ifEmpty { "none" }
    Row(Modifier.fillMaxWidth().clearAndSetSemantics { contentDescription = "$description: $spoken" }) {
        days.forEach { day ->
            Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                val filled = day in marked
                Surface(
                    shape = CircleShape,
                    color = if (filled) color else Color.Transparent,
                    contentColor = onColor,
                    border = if (filled) null else BorderStroke(2.dp, MaterialTheme.colorScheme.tertiary),
                ) {
                    Box(Modifier.size(32.dp), contentAlignment = Alignment.Center) {
                        if (filled) Icon(painterResource(R.drawable.ic_check), contentDescription = null, Modifier.size(18.dp))
                    }
                }
                DayLabel(day)
            }
        }
    }
}

@Composable
fun DayLabel(day: LocalDate) = Text(
    day.displayWeekday(),
    style = MaterialTheme.typography.labelMedium,
    color = MaterialTheme.colorScheme.onSurfaceVariant,
    softWrap = false,
    overflow = TextOverflow.Visible,
)

/** The instructions that make a sleep window work (S3 guideline, tables 7 and 8). */
@Composable
fun WindowRules() {
    InfoCard {
        Text("How to use your window", style = MaterialTheme.typography.titleMedium)
        WindowRule(R.drawable.ic_sun, "Get up at the same time every day, also at weekends and after a bad night.")
        WindowRule(R.drawable.ic_today, "Go to bed only when you are sleepy, and not before your bedtime.")
        WindowRule(
            R.drawable.ic_clock,
            "Awake for what feels like 15 minutes? Get up and do something calm. Go back when you are sleepy.",
        )
        WindowRule(R.drawable.ic_no, "Don't nap or lie down during the day.")
    }
}

@Composable
private fun WindowRule(@DrawableRes icon: Int, text: String) {
    Row(horizontalArrangement = Arrangement.spacedBy(14.dp), verticalAlignment = Alignment.CenterVertically) {
        IconCircle(icon)
        Text(text, Modifier.weight(1f))
    }
}

@Composable
fun SleepinessWarning() {
    Text(
        "You may be sleepier and less alert, especially in the first weeks. " +
            "Don't drive or do anything dangerous while you are sleepy.",
        color = MaterialTheme.colorScheme.error,
    )
}

private val CardShape = RoundedCornerShape(20.dp)

@Composable
fun InfoCard(content: @Composable ColumnScope.() -> Unit) {
    Card(Modifier.fillMaxWidth(), shape = CardShape) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            content()
        }
    }
}

/** Bedtime and wake time at the two ends of a bar. */
@Composable
fun WindowTimes(bedTime: LocalTime, wakeTime: LocalTime, minutes: Int) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            WindowEnd("Bed, not before", bedTime, Alignment.Start)
            WindowEnd("Get up", wakeTime, Alignment.End)
        }
        LengthBar(minutes)
    }
}

@Composable
private fun WindowEnd(label: String, time: LocalTime, alignment: Alignment.Horizontal) {
    Column(horizontalAlignment = alignment) {
        Text(label, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(time.display(), style = MaterialTheme.typography.displaySmall)
    }
}

/** A window drawn as a bar with its length written on it. */
@Composable
fun LengthBar(minutes: Int, modifier: Modifier = Modifier, color: Color = MaterialTheme.colorScheme.primary) {
    Surface(modifier.fillMaxWidth(), shape = CircleShape, color = color) {
        Box(Modifier.heightIn(min = 32.dp), contentAlignment = Alignment.Center) {
            Text(formatDuration(minutes.toDouble()), style = MaterialTheme.typography.titleMedium)
        }
    }
}

@Composable
fun ConfirmDialog(
    question: String,
    confirm: String,
    dismiss: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        text = { Text(question) },
        confirmButton = { TextButton(onClick = onConfirm) { Text(confirm) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(dismiss) } },
    )
}
