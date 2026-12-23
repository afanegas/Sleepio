package app.nightwindow.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import app.nightwindow.DiaryViewModel
import app.nightwindow.R
import app.nightwindow.domain.NightDraft
import app.nightwindow.domain.Review
import app.nightwindow.domain.Stage
import app.nightwindow.domain.stageOn
import java.time.LocalDate
import java.time.LocalTime

private enum class Tab(val label: String, val icon: Int) {
    TODAY("Today", R.drawable.ic_today),
    HISTORY("History", R.drawable.ic_history),
    SETTINGS("Settings", R.drawable.ic_settings),
}

/** Full screens that open above the tabs. */
enum class Detail { SAFETY_CHECK, FIRST_WINDOW, REVIEW, INTRO }

@Composable
fun NightwindowApp(viewModel: DiaryViewModel) {
    val diary = viewModel.diary
    val nights = diary.nights
    val today = viewModel.today
    val stage = diary.stageOn(today)

    var tab by rememberSaveable { mutableStateOf(Tab.TODAY) }
    var editing by rememberSaveable { mutableStateOf<LocalDate?>(null) }
    var detail by rememberSaveable { mutableStateOf<Detail?>(null) }
    var history by rememberSaveable { mutableStateOf(HistoryPosition()) }
    var settingsPage by rememberSaveable { mutableStateOf<SettingsPage?>(null) }
    val closeDetail = { detail = null }

    // The morning reminder leads straight to the first question.
    LaunchedEffect(viewModel.openDiaryRequested) {
        if (viewModel.openDiaryRequested) {
            if (editing == null && viewModel.diary.nights.none { it.date == viewModel.today }) editing = viewModel.today
            viewModel.openDiaryRequested = false
        }
    }

    val date = editing
    if (date != null) {
        val window = stage as? Stage.InWindow
        val previous = nights.firstOrNull { it.date < date }
        val upTime = window?.wakeTime ?: previous?.upTime ?: LocalTime.of(7, 0)
        DiaryScreen(
            empty = NightDraft(
                date = date,
                bedTime = window?.bedTime ?: previous?.bedTime ?: LocalTime.of(23, 0),
                finalWake = upTime,
                upTime = upTime,
            ),
            existing = nights.find { it.date == date },
            onSave = { viewModel.saveNight(it); editing = null },
            onDelete = { viewModel.deleteNight(date); editing = null },
            onClose = { editing = null },
        )
        return
    }

    if (diary.needsIntro) {
        IntroScreen(firstTime = true, onClose = viewModel::finishIntro)
        return
    }
    if (detail == Detail.INTRO) {
        IntroScreen(firstTime = false, onClose = closeDetail)
        return
    }
    if (detail == Detail.SAFETY_CHECK) {
        BackHandler(onBack = closeDetail)
        SafetyScreen(onAnswer = { viewModel.answerSafetyCheck(it); closeDetail() }, onClose = closeDetail)
        return
    }
    if (detail == Detail.FIRST_WINDOW && stage is Stage.FirstWindowReady) {
        BackHandler(onBack = closeDetail)
        FirstWindowScreen(
            stage = stage,
            onStart = { viewModel.startWindow(stage.minutes, it); closeDetail() },
            onClose = closeDetail,
        )
        return
    }
    if (detail == Detail.REVIEW && stage is Stage.InWindow && stage.review is Review.Ready) {
        BackHandler(onBack = closeDetail)
        ReviewScreen(
            stage = stage,
            review = stage.review,
            nights = nights,
            today = today,
            onDecide = { viewModel.decideWindow(it); closeDetail() },
            onFinish = { viewModel.finishWithWindow(stage.minutes); closeDetail() },
            onClose = closeDetail,
        )
        return
    }

    BackHandler(enabled = tab != Tab.TODAY) { tab = Tab.TODAY }
    Scaffold(
        bottomBar = {
            NavigationBar {
                Tab.entries.forEach { item ->
                    NavigationBarItem(
                        selected = tab == item,
                        onClick = { tab = item; settingsPage = null },
                        icon = { Icon(painterResource(item.icon), contentDescription = null) },
                        label = { Text(item.label) },
                    )
                }
            }
        },
    ) { padding ->
        Box(Modifier.padding(padding)) {
            when (tab) {
                Tab.TODAY -> TodayScreen(
                    diary = diary,
                    stage = stage,
                    today = today,
                    beforeDecision = viewModel.beforeDecision,
                    onUndo = viewModel::undoDecision,
                    onOpenNight = { editing = it },
                    onOpenHistory = { tab = Tab.HISTORY },
                    onOpenDetail = { detail = it },
                    onWindow = viewModel::decideWindow,
                )
                Tab.HISTORY -> HistoryScreen(
                    diary = diary,
                    today = today,
                    position = history,
                    onMove = { history = it },
                    onOpenNight = { editing = it },
                )
                Tab.SETTINGS -> SettingsScreen(
                    viewModel = viewModel,
                    stage = stage,
                    page = settingsPage,
                    onOpen = { settingsPage = it },
                    onOpenDetail = { detail = it },
                )
            }
        }
    }
}
