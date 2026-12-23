package app.nightwindow

import app.nightwindow.data.DiaryStore
import app.nightwindow.domain.Diary
import app.nightwindow.domain.Night
import app.nightwindow.domain.Program
import app.nightwindow.domain.Sleep
import app.nightwindow.domain.Sleepiness
import app.nightwindow.domain.WindowDecision
import java.io.File
import java.time.LocalDate
import java.time.LocalTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class DiaryStoreTest {
    @get:Rule val folder = TemporaryFolder()

    private val night = Night(
        date = LocalDate.of(2026, 12, 22),
        bedTime = LocalTime.of(23, 0),
        sleep = Sleep(LocalTime.of(0, 5), LocalTime.of(6, 40), 25),
        upTime = LocalTime.of(7, 0),
        quality = 4,
        sleepiness = Sleepiness.SLIGHT,
    )

    @Test fun `a saved diary can be loaded again`() {
        val file = File(folder.root, "diary.json")
        val diary = Diary(
            nights = listOf(night.copy(sleepingPill = true), night.copy(date = night.date.minusDays(1), sleep = null)),
            program = Program(
                safeToStart = true,
                wakeTime = LocalTime.of(6, 30),
                decisions = listOf(WindowDecision(night.date, 375), WindowDecision(night.date.plusDays(7), null)),
            ),
        )
        assertEquals(Diary(), DiaryStore(file).load())
        DiaryStore(file).save(diary)
        assertEquals(diary, DiaryStore(file).load())
    }

    @Test fun `a diary from version 1_0_2 can be loaded`() {
        val file = File(folder.root, "diary.json")
        file.writeText(
            """
            {"nights": [{"date": "2026-12-22", "bedTime": "23:00",
              "sleep": {"fellAsleep": "00:05", "finalWake": "06:40", "awakeMinutes": 25},
              "upTime": "07:00", "quality": 4, "napMinutes": 15, "sleepiness": "SLIGHT"}]}
            """,
        )
        assertEquals(Diary(listOf(night)), DiaryStore(file).load())
    }

    @Test fun `an unreadable diary is kept, not overwritten`() {
        val file = File(folder.root, "diary.json").apply { writeText("broken") }
        val store = DiaryStore(file)
        assertEquals(Diary(), store.load())
        store.save(Diary(listOf(night)))
        val copies = folder.root.listFiles()!!.filter { ".unreadable-" in it.name }
        assertEquals(listOf("broken"), copies.map { it.readText() })
    }

    @Test fun `a backup can be restored`() {
        val diary = Diary(listOf(night), Program(true, LocalTime.of(6, 30), listOf(WindowDecision(night.date, 375))))
        assertEquals(diary, DiaryStore.decodeBackup(DiaryStore.encode(diary)))
    }

    @Test fun `files that are not a valid backup are refused`() {
        fun decode(text: String) = DiaryStore.decodeBackup(text.toByteArray())
        assertNull(decode("not json"))
        assertNull(decode("[]"))
        assertNull(decode("""{"name": "something else"}"""))
        assertNull(decode("""{"nights": [{"date": "2026-99-99"}]}"""))
        val twice = Diary(listOf(night, night))
        assertNull(DiaryStore.decodeBackup(DiaryStore.encode(twice)))
        val impossible = Diary(listOf(night.copy(upTime = night.bedTime)))
        assertNull(DiaryStore.decodeBackup(DiaryStore.encode(impossible)))
    }
}
