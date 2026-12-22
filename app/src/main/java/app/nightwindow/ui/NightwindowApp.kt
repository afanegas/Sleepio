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
import app.nightwindow.R
import app.nightwindow.domain.Night
import java.time.LocalDate

private enum class Tab(val label: String, val icon: Int) {
    TODAY("Today", R.drawable.ic_today),
    HISTORY("History", R.drawable.ic_history),
}

@Composable
fun NightwindowApp(
    nights: List<Night>,
    today: LocalDate,
    onSave: (Night) -> Unit,
    onDelete: (LocalDate) -> Unit,
) {
    var tab by rememberSaveable { mutableStateOf(Tab.TODAY) }
    var editing by rememberSaveable { mutableStateOf<LocalDate?>(null) }

    val date = editing
    if (date != null) {
        DiaryScreen(
            date = date,
            existing = nights.find { it.date == date },
            previous = nights.firstOrNull { it.date < date },
            onSave = { onSave(it); editing = null },
            onDelete = { onDelete(date); editing = null },
            onClose = { editing = null },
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
                Tab.TODAY -> TodayScreen(nights, today, onOpen = { editing = it })
                Tab.HISTORY -> HistoryScreen(nights, today, onOpen = { editing = it })
            }
        }
    }
}
