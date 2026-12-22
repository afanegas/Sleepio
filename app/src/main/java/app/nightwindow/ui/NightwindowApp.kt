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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import app.nightwindow.DiaryViewModel
import app.nightwindow.R
import app.nightwindow.domain.Review
import app.nightwindow.domain.Stage
import app.nightwindow.domain.stageOn
import java.time.LocalDate

private enum class Tab(val label: String, val icon: Int) {
    TODAY("Today", R.drawable.ic_today),
    HISTORY("History", R.drawable.ic_history),
    SETTINGS("Settings", R.drawable.ic_settings),
}

/** Full screens that open above the tabs. */
enum class Detail { SAFETY_CHECK, FIRST_WINDOW, REVIEW }

@Composable
fun NightwindowApp(viewModel: DiaryViewModel) {
    val diary = viewModel.diary
    val nights = diary.nights
    val today = viewModel.today
    val stage = diary.stageOn(today)

    var tab by rememberSaveable { mutableStateOf(Tab.TODAY) }
    var editing by rememberSaveable { mutableStateOf<LocalDate?>(null) }
    var detail by rememberSaveable { mutableStateOf<Detail?>(null) }
    val closeDetail = { detail = null }

    val date = editing
    if (date != null) {
        DiaryScreen(
            date = date,
            existing = nights.find { it.date == date },
            previous = nights.firstOrNull { it.date < date },
            onSave = { viewModel.saveNight(it); editing = null },
            onDelete = { viewModel.deleteNight(date); editing = null },
            onClose = { editing = null },
        )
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
            onStart = { wakeTime ->
                viewModel.setWakeTime(wakeTime)
                viewModel.decideWindow(stage.minutes)
                closeDetail()
            },
            onClose = closeDetail,
        )
        return
    }
    if (detail == Detail.REVIEW && stage is Stage.InWindow && stage.review is Review.Ready) {
        BackHandler(onBack = closeDetail)
        ReviewScreen(
            stage = stage,
            review = stage.review,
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
                        onClick = { tab = item },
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
                    onOpenNight = { editing = it },
                    onOpenDetail = { detail = it },
                    onWindow = viewModel::decideWindow,
                )
                Tab.HISTORY -> HistoryScreen(nights, today, onOpen = { editing = it })
                Tab.SETTINGS -> SettingsScreen(
                    window = stage as? Stage.InWindow,
                    safeToStart = diary.program.safeToStart,
                    onWakeTime = viewModel::setWakeTime,
                    onResume = viewModel::decideWindow,
                    onStop = viewModel::stopWindow,
                    onSafetyCheck = { detail = Detail.SAFETY_CHECK },
                )
            }
        }
    }
}
