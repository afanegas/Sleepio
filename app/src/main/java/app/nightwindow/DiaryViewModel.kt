package app.nightwindow

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.nightwindow.data.DiaryStore
import app.nightwindow.domain.Diary
import app.nightwindow.domain.Night
import app.nightwindow.domain.Program
import app.nightwindow.domain.ReminderSettings
import app.nightwindow.domain.WindowDecision
import app.nightwindow.domain.diaryDate
import app.nightwindow.domain.withWakeTime
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class DiaryViewModel(private val store: DiaryStore, private val onChanged: (Diary) -> Unit) : ViewModel() {
    /** The nights are kept newest first. */
    var diary by mutableStateOf(store.load().sorted())
        private set

    var today: LocalDate by mutableStateOf(diaryDate(LocalDateTime.now()))
        private set

    /** The app can stay open overnight, so the date is checked every time it comes back. */
    fun refreshToday() {
        val now = diaryDate(LocalDateTime.now())
        if (now != today) beforeDecision = null
        today = now
    }

    /** The programme before today's last decision about the window, as long as that can be undone. */
    var beforeDecision by mutableStateOf<Program?>(null)
        private set

    fun saveNight(night: Night) =
        update(diary.copy(nights = diary.nights.filter { it.date != night.date } + night))

    fun deleteNight(date: LocalDate) =
        update(diary.copy(nights = diary.nights.filter { it.date != date }))

    fun answerSafetyCheck(safeToStart: Boolean) = updateProgram { it.copy(safeToStart = safeToStart) }

    fun setWakeTime(wakeTime: LocalTime) = updateProgram { it.withWakeTime(wakeTime, today) }

    fun startWindow(minutes: Int, wakeTime: LocalTime) =
        decide(WindowDecision(today, minutes)) { it.withWakeTime(wakeTime, today) }

    /** Applies from this evening. The next review follows after 7 nights. */
    fun decideWindow(minutes: Int) = decide(WindowDecision(today, minutes))

    fun finishWithWindow(minutes: Int) = decide(WindowDecision(today, minutes, finished = true))

    private fun decide(decision: WindowDecision, change: (Program) -> Program = { it }) {
        val before = diary.program
        updateProgram { change(it).copy(decisions = it.decisions + decision) }
        beforeDecision = before
    }

    fun undoDecision() {
        beforeDecision?.let { before -> updateProgram { before } }
    }

    fun stopWindow() = updateProgram { it.copy(decisions = it.decisions + WindowDecision(today, null)) }

    fun finishIntro() = update(diary.copy(introSeen = true))

    fun setReminders(settings: ReminderSettings) = update(diary.copy(reminders = settings))

    /** Set when the morning reminder was tapped. */
    var openDiaryRequested by mutableStateOf(false)

    /** Result of the last backup action, shown in Settings. */
    var backupMessage by mutableStateOf<String?>(null)
        private set

    /** A backup that has been read and waits for confirmation. */
    var pendingRestore by mutableStateOf<Diary?>(null)
        private set

    fun saveBackup(open: () -> OutputStream?) {
        val date = today
        val bytes = DiaryStore.encode(diary.copy(lastBackup = date))
        viewModelScope.launch {
            val saved = tryFile { open()?.use { it.write(bytes) } } != null
            if (saved) update(diary.copy(lastBackup = date))
            backupMessage = if (saved) "Backup saved." else "The backup could not be saved. Please try another place."
        }
    }

    fun readBackup(open: () -> InputStream?) {
        viewModelScope.launch {
            val backup = tryFile { open()?.use { it.readBytes() } }?.let(DiaryStore::decodeBackup)
            pendingRestore = backup
            backupMessage = if (backup == null) "This file is not a readable Nightwindow backup. Nothing was changed." else null
        }
    }

    fun confirmRestore() {
        pendingRestore?.let(::update)
        beforeDecision = null
        pendingRestore = null
        backupMessage = "Backup restored."
    }

    fun cancelRestore() {
        pendingRestore = null
    }

    /** Files can live in cloud storage, so they are not touched on the main thread. */
    private suspend fun <T> tryFile(action: () -> T?): T? = withContext(Dispatchers.IO) {
        try {
            action()
        } catch (_: IOException) {
            null
        } catch (_: SecurityException) {
            null
        }
    }

    private fun updateProgram(change: (Program) -> Program) {
        update(diary.copy(program = change(diary.program)))
        beforeDecision = null
    }

    private fun update(changed: Diary) {
        val sorted = changed.sorted()
        store.save(sorted)
        diary = sorted
        onChanged(sorted)
    }

    private fun Diary.sorted() = copy(nights = nights.sortedByDescending { it.date })
}
