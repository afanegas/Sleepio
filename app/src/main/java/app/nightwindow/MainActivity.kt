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
import java.io.File

class MainActivity : ComponentActivity() {
    private val viewModel: DiaryViewModel by viewModels {
        val file = File(applicationContext.filesDir, "diary.json")
        viewModelFactory { initializer { DiaryViewModel(DiaryStore(file)) } }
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
    }
}
