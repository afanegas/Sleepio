package app.nightwindow

import app.nightwindow.data.NightStore
import app.nightwindow.domain.Night
import app.nightwindow.domain.Sleep
import app.nightwindow.domain.Sleepiness
import java.io.File
import java.time.LocalDate
import java.time.LocalTime
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class NightStoreTest {
    @get:Rule val folder = TemporaryFolder()

    private val night = Night(
        date = LocalDate.of(2026, 12, 22),
        bedTime = LocalTime.of(23, 0),
        sleep = Sleep(LocalTime.of(0, 5), LocalTime.of(6, 40), 25),
        upTime = LocalTime.of(7, 0),
        quality = 4,
        napMinutes = 15,
        sleepiness = Sleepiness.SLIGHT,
    )

    @Test fun `saved nights can be loaded again`() {
        val file = File(folder.root, "diary.json")
        val nights = listOf(night, night.copy(date = night.date.minusDays(1), sleep = null))
        assertEquals(emptyList<Night>(), NightStore(file).load())
        NightStore(file).save(nights)
        assertEquals(nights, NightStore(file).load())
    }

    @Test fun `an unreadable diary is kept, not overwritten`() {
        val file = File(folder.root, "diary.json").apply { writeText("broken") }
        val store = NightStore(file)
        assertEquals(emptyList<Night>(), store.load())
        store.save(listOf(night))
        val copies = folder.root.listFiles()!!.filter { ".unreadable-" in it.name }
        assertEquals(listOf("broken"), copies.map { it.readText() })
    }
}
