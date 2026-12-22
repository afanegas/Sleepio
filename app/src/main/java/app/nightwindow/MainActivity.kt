package app.nightwindow

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import app.nightwindow.data.DiaryStore
import app.nightwindow.ui.NightwindowApp
import app.nightwindow.ui.NightwindowTheme

/** Opens the first question for last night. */
const val EXTRA_OPEN_DIARY = "openDiary"

class MainActivity : ComponentActivity() {
    private val viewModel: DiaryViewModel by viewModels {
        val store = DiaryStore.of(applicationContext)
        val scheduler = ReminderScheduler(applicationContext)
        viewModelFactory { initializer { DiaryViewModel(store, onChanged = scheduler::schedule) } }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        if (savedInstanceState == null) handle(intent)
        setContent {
            NightwindowTheme {
                NightwindowApp(viewModel)
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handle(intent)
    }

    private fun handle(intent: Intent) {
        if (intent.getBooleanExtra(EXTRA_OPEN_DIARY, false)) viewModel.openDiaryRequested = true
    }

    override fun onResume() {
        super.onResume()
        viewModel.refreshToday()
        ReminderScheduler(applicationContext).schedule(viewModel.diary)
    }
}
