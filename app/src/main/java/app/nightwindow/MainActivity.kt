package app.nightwindow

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

class MainActivity : ComponentActivity() {
    private val viewModel: DiaryViewModel by viewModels {
        val store = DiaryStore.of(applicationContext)
        val scheduler = ReminderScheduler(applicationContext)
        viewModelFactory { initializer { DiaryViewModel(store, onChanged = scheduler::schedule) } }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            NightwindowTheme {
                NightwindowApp(viewModel)
            }
        }
    }

    override fun onResume() {
        super.onResume()
        viewModel.refreshToday()
        ReminderScheduler(applicationContext).schedule(viewModel.diary)
    }
}
