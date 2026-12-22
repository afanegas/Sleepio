package app.nightwindow

import android.app.Application
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import app.nightwindow.data.NightStore
import app.nightwindow.domain.Night
import app.nightwindow.domain.diaryDate
import java.io.File
import java.time.LocalDate
import java.time.LocalDateTime

class DiaryViewModel(application: Application) : AndroidViewModel(application) {
    private val store = NightStore(File(application.filesDir, "diary.json"))

    /** All entries, newest first. */
    var nights by mutableStateOf(store.load().sortedByDescending { it.date })
        private set

    var today: LocalDate by mutableStateOf(diaryDate(LocalDateTime.now()))
        private set

    /** The app can stay open overnight, so the date is checked every time it comes back. */
    fun refreshToday() {
        today = diaryDate(LocalDateTime.now())
    }

    fun save(night: Night) = update(nights.filter { it.date != night.date } + night)

    fun delete(date: LocalDate) = update(nights.filter { it.date != date })

    private fun update(changed: List<Night>) {
        val sorted = changed.sortedByDescending { it.date }
        store.save(sorted)
        nights = sorted
    }
}
