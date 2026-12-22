package app.nightwindow

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import app.nightwindow.ui.NightwindowApp
import app.nightwindow.ui.NightwindowTheme

class MainActivity : ComponentActivity() {
    private val viewModel: DiaryViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            NightwindowTheme {
                NightwindowApp(
                    nights = viewModel.nights,
                    today = viewModel.today,
                    onSave = viewModel::save,
                    onDelete = viewModel::delete,
                )
            }
        }
    }

    override fun onResume() {
        super.onResume()
        viewModel.refreshToday()
    }
}
