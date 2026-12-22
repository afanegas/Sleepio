package app.nightwindow

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import app.nightwindow.data.DiaryStore
import app.nightwindow.domain.Diary
import app.nightwindow.domain.Night
import app.nightwindow.domain.Program
import app.nightwindow.domain.WindowDecision
import app.nightwindow.domain.diaryDate
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime

class DiaryViewModel(private val store: DiaryStore) : ViewModel() {
    /** The nights are kept newest first. */
    var diary by mutableStateOf(store.load().sorted())
        private set

    var today: LocalDate by mutableStateOf(diaryDate(LocalDateTime.now()))
        private set

    /** The app can stay open overnight, so the date is checked every time it comes back. */
    fun refreshToday() {
        today = diaryDate(LocalDateTime.now())
    }

    fun saveNight(night: Night) =
        update(diary.copy(nights = diary.nights.filter { it.date != night.date } + night))

    fun deleteNight(date: LocalDate) =
        update(diary.copy(nights = diary.nights.filter { it.date != date }))

    fun answerSafetyCheck(safeToStart: Boolean) = updateProgram { it.copy(safeToStart = safeToStart) }

    fun setWakeTime(wakeTime: LocalTime) = updateProgram { it.copy(wakeTime = wakeTime) }

    /** Applies from this evening. The next review follows after 7 nights. */
    fun decideWindow(minutes: Int) = updateProgram { it.copy(decisions = it.decisions + WindowDecision(today, minutes)) }

    fun finishWithWindow(minutes: Int) =
        updateProgram { it.copy(decisions = it.decisions + WindowDecision(today, minutes, finished = true)) }

    fun stopWindow() = updateProgram { it.copy(decisions = it.decisions + WindowDecision(today, null)) }

    private fun updateProgram(change: (Program) -> Program) = update(diary.copy(program = change(diary.program)))

    private fun update(changed: Diary) {
        val sorted = changed.sorted()
        store.save(sorted)
        diary = sorted
    }

    private fun Diary.sorted() = copy(nights = nights.sortedByDescending { it.date })
}
