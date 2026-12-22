package app.nightwindow.data

import android.util.AtomicFile
import app.nightwindow.domain.Night
import java.io.File
import java.io.IOException
import java.time.DateTimeException
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/** Keeps the diary in one JSON file in the app's private storage. */
class NightStore(private val file: File) {

    @Serializable
    private data class Diary(val nights: List<Night>)

    private val json = Json {
        prettyPrint = true
        ignoreUnknownKeys = true
    }

    fun load(): List<Night> {
        val atomicFile = AtomicFile(file)
        val text = try {
            atomicFile.readFully().decodeToString()
        } catch (_: IOException) {
            return emptyList() // Nothing saved yet.
        }
        return try {
            json.decodeFromString<Diary>(text).nights
        } catch (_: IllegalArgumentException) {
            keepUnreadableFile()
        } catch (_: DateTimeException) {
            keepUnreadableFile()
        }
    }

    /** Copies the unreadable file, so that the next save does not destroy it. */
    private fun keepUnreadableFile(): List<Night> {
        file.copyTo(File(file.path + ".unreadable-" + System.currentTimeMillis()))
        return emptyList()
    }

    /** Writes everything or, if that fails, leaves the previous file untouched. */
    fun save(nights: List<Night>) {
        val bytes = json.encodeToString(Diary(nights)).encodeToByteArray()
        val atomicFile = AtomicFile(file)
        val stream = atomicFile.startWrite()
        try {
            stream.write(bytes)
            atomicFile.finishWrite(stream)
        } catch (e: IOException) {
            atomicFile.failWrite(stream)
            throw e
        }
    }
}
