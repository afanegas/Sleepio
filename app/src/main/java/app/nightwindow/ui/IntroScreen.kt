package app.nightwindow.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import app.nightwindow.R
import app.nightwindow.domain.BASELINE_NIGHTS
import app.nightwindow.domain.LENGTHEN_FROM_EFFICIENCY
import app.nightwindow.domain.MIN_WINDOW
import app.nightwindow.domain.STEP
import app.nightwindow.domain.SleepStats
import kotlinx.coroutines.launch

private enum class IntroPage { WELCOME, IDEA, WEEKS, DAYS, SAFETY }

/** Explains the method and the app. Opens on the first start, and from Settings at any time. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun IntroScreen(firstTime: Boolean, onClose: () -> Unit) {
    val pager = rememberPagerState { IntroPage.entries.size }
    val scope = rememberCoroutineScope()
    val page = pager.currentPage
    val isLast = page == IntroPage.entries.lastIndex

    fun show(index: Int) {
        scope.launch { pager.animateScrollToPage(index) }
    }

    fun back() = if (page == 0) onClose() else show(page - 1)

    // On the first start, going back from the first page leaves the app as usual.
    val canGoBack = page > 0 || !firstTime
    BackHandler(enabled = canGoBack) { back() }
    Scaffold(
        topBar = {
            TopAppBar(
                title = { if (!firstTime) Text("How Nightwindow works") },
                navigationIcon = {
                    if (canGoBack) {
                        IconButton(onClick = { back() }) {
                            Icon(painterResource(R.drawable.ic_back), contentDescription = "Back")
                        }
                    }
                },
                actions = {
                    // Nobody should miss the warnings on the last page.
                    if (firstTime && !isLast) {
                        TextButton(onClick = { show(IntroPage.SAFETY.ordinal) }) { Text("Skip") }
                    }
                },
            )
        },
        bottomBar = {
            Column(
                Modifier.fillMaxWidth().navigationBarsPadding().padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                StepProgress(page + 1, IntroPage.entries.size, name = "Page")
                MainButton(
                    when {
                        !isLast -> "Next"
                        firstTime -> "Start"
                        else -> "Done"
                    },
                ) { if (isLast) onClose() else show(page + 1) }
            }
        },
    ) { padding ->
        HorizontalPager(pager, Modifier.fillMaxSize().padding(padding)) { index ->
            Column(
                Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(20.dp),
            ) {
                when (IntroPage.entries[index]) {
                    IntroPage.WELCOME -> WelcomePage()
                    IntroPage.IDEA -> IdeaPage()
                    IntroPage.WEEKS -> WeeksPage()
                    IntroPage.DAYS -> DaysPage()
                    IntroPage.SAFETY -> BeforeYouStartPage(firstTime)
                }
            }
        }
    }
}

@Composable
private fun WelcomePage() {
    Box(Modifier.fillMaxWidth().padding(vertical = 24.dp), contentAlignment = Alignment.Center) {
        Surface(shape = CircleShape, color = MaterialTheme.colorScheme.primaryContainer) {
            Box(Modifier.size(128.dp), contentAlignment = Alignment.Center) {
                Icon(
                    painterResource(R.drawable.ic_today),
                    contentDescription = null,
                    Modifier.size(72.dp),
                    tint = MaterialTheme.colorScheme.primary,
                )
            }
        }
    }
    Headline(
        "Welcome to Nightwindow",
        "This app is for people who lie awake for a long time, in the evening or during the night.",
    )
    Text(
        "It guides you through sleep restriction: for some weeks you spend less time in bed, at fixed times. " +
            "That can make your sleep deeper and less broken. Then your time in bed grows again, step by step.",
    )
    Text("The method is a well-studied treatment for insomnia. You can find the sources in Settings.")
}

/** Minutes awake and asleep in turn, starting awake. Both nights have the same 6 hours of sleep. */
private val brokenNight = listOf(45, 100, 35, 120, 40, 140)
private val solidNight = listOf(10, 200, 10, 160, 10)

@Composable
private fun IdeaPage() {
    Headline(
        "Why less time in bed helps",
        "Many hours in bed spread your sleep thin. In a shorter window, it can become more solid.",
    )
    InfoCard {
        Text(
            "An example with 6 hours of sleep in both nights",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        NightExample("A long night in bed", brokenNight)
        NightExample("A night with a window", solidNight)
        Row(horizontalArrangement = Arrangement.spacedBy(20.dp)) {
            Legend("Asleep", asleep = true)
            Legend("Awake", asleep = false)
        }
    }
    Text(
        "The percentage is your sleep efficiency: how much of your time in bed you are asleep. " +
            "From $LENGTHEN_FROM_EFFICIENCY%, your sleep counts as solid.",
    )
}

@Composable
private fun NightExample(title: String, parts: List<Int>) {
    val stats = SleepStats(
        inBed = parts.sum().toDouble(),
        asleep = parts.filterIndexed { index, _ -> index.isAsleep() }.sum().toDouble(),
    )
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.weight(1f)) {
                CardTitle(title, "${formatMinutes(stats.asleep.toInt())} asleep, ${formatMinutes(stats.inBed.toInt())} in bed")
            }
            Text("${stats.efficiency}%", style = MaterialTheme.typography.headlineSmall)
        }
        // Both nights end at the same time.
        Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.CenterEnd) {
            Row(
                Modifier.fillMaxWidth(parts.sum() / brokenNight.sum().toFloat()).height(32.dp).clip(CircleShape),
            ) {
                parts.forEachIndexed { index, minutes ->
                    Box(Modifier.weight(minutes.toFloat()).fillMaxHeight().background(sleepColor(index.isAsleep())))
                }
            }
        }
    }
}

private fun Int.isAsleep() = this % 2 == 1

@Composable
private fun sleepColor(asleep: Boolean) =
    if (asleep) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.tertiary

@Composable
private fun Legend(name: String, asleep: Boolean) {
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(12.dp).background(sleepColor(asleep), CircleShape))
        Text(name, style = MaterialTheme.typography.bodyMedium)
    }
}

@Composable
private fun WeeksPage() {
    Headline("How it goes", "The app does the calculating. Every change is a suggestion, and you decide.")
    InfoCard {
        Step(
            1,
            "$BASELINE_NIGHTS normal nights",
            "Sleep as usual and fill in the diary each morning. It shows how much you really sleep.",
        )
        Step(
            2,
            "Your first window",
            "You get a bedtime and a time to get up. The window is about as long as you sleep now, " +
                "but at least ${MIN_WINDOW / 60} hours.",
        )
        Step(
            3,
            "A review every week",
            "Solid sleep brings $STEP minutes more in bed. A lot of time awake brings $STEP minutes less.",
        )
        Step(
            4,
            "The window that fits you",
            "When you sleep well and feel good during the day, you keep your times and end the reviews.",
        )
    }
}

@Composable
private fun Step(number: Int, title: String, text: String) {
    Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
        Surface(shape = CircleShape, color = MaterialTheme.colorScheme.primary) {
            Box(Modifier.size(40.dp), contentAlignment = Alignment.Center) {
                Text("$number", style = MaterialTheme.typography.titleMedium)
            }
        }
        Column(Modifier.weight(1f)) { CardTitle(title, text) }
    }
}

@Composable
private fun DaysPage() {
    Headline("What you do each day", "The diary starts right away. The other rules start with your window.")
    InfoCard {
        Text("In the morning", style = MaterialTheme.typography.titleMedium)
        IconText(R.drawable.ic_edit, "Fill in the diary. It takes about a minute, and estimates are fine.")
        IconText(R.drawable.ic_bell, "If you like, turn on a reminder in Settings.")
    }
    WindowRules()
}

@Composable
private fun BeforeYouStartPage(firstTime: Boolean) {
    Headline(
        if (firstTime) "Before you start" else "Good to know",
        "Less time in bed has side effects, and it isn't right for everyone.",
    )
    InfoCard {
        Text("Sleepiness during the day", style = MaterialTheme.typography.titleMedium)
        SleepinessWarning()
        Text("If you get too sleepy, the app offers you more time in bed.")
    }
    InfoCard {
        IconText(
            R.drawable.ic_shield,
            "A short safety check comes before your first window. It asks about conditions that speak against this method.",
        )
        IconText(
            R.drawable.ic_info,
            "Nightwindow is a personal project, not a medical device. It doesn't replace a doctor.",
        )
        IconText(
            R.drawable.ic_save,
            "Your diary stays on this phone. Save a backup in Settings from time to time.",
        )
    }
    if (firstTime) {
        Text(
            "You can read all this again in Settings. If you already have a backup, you can restore it there.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
