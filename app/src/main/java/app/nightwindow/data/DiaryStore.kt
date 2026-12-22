package app.nightwindow.data

import android.util.AtomicFile
import app.nightwindow.domain.Diary
import java.io.File
import java.io.IOException
import java.time.DateTimeException
import kotlinx.serialization.json.Json

/** Keeps the diary in one JSON file in the app's private storage. */
class DiaryStore(private val file: File) {

    private val json = Json {
        prettyPrint = true
        ignoreUnknownKeys = true
    }

    fun load(): Diary {
        val atomicFile = AtomicFile(file)
        val text = try {
            atomicFile.readFully().decodeToString()
        } catch (_: IOException) {
            return Diary() // Nothing saved yet.
        }
        return try {
            json.decodeFromString<Diary>(text)
        } catch (_: IllegalArgumentException) {
            keepUnreadableFile()
        } catch (_: DateTimeException) {
            keepUnreadableFile()
        }
    }

    /** Copies the unreadable file, so that the next save does not destroy it. */
    private fun keepUnreadableFile(): Diary {
        file.copyTo(File(file.path + ".unreadable-" + System.currentTimeMillis()))
        return Diary()
    }

    /** Writes everything or, if that fails, leaves the previous file untouched. */
    fun save(diary: Diary) {
        val bytes = json.encodeToString(diary).encodeToByteArray()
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
