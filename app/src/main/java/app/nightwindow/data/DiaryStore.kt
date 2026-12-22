package app.nightwindow.data

import android.content.Context
import android.util.AtomicFile
import app.nightwindow.domain.Diary
import app.nightwindow.domain.findError
import java.io.File
import java.io.IOException
import java.time.DateTimeException
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.decodeFromJsonElement

/** Keeps the diary in one JSON file in the app's private storage. */
class DiaryStore(private val file: File) {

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

    /** Moves the unreadable file away, so that the next save does not destroy it. */
    private fun keepUnreadableFile(): Diary {
        file.renameTo(File(file.path + ".unreadable-" + System.currentTimeMillis()))
        return Diary()
    }

    /** Writes everything or, if that fails, leaves the previous file untouched. */
    fun save(diary: Diary) {
        val bytes = encode(diary)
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

    companion object {
        private val json = Json {
            prettyPrint = true
            ignoreUnknownKeys = true
        }

        fun of(context: Context) = DiaryStore(File(context.filesDir, "diary.json"))

        fun encode(diary: Diary): ByteArray = json.encodeToString(diary).encodeToByteArray()

        /** Reads a backup chosen by the user. Returns null if it is not a complete, valid diary. */
        fun decodeBackup(bytes: ByteArray): Diary? {
            val diary = try {
                val root = json.parseToJsonElement(bytes.decodeToString()) as? JsonObject
                if (root == null || "nights" !in root) return null
                json.decodeFromJsonElement<Diary>(root)
            } catch (_: IllegalArgumentException) {
                return null
            } catch (_: DateTimeException) {
                return null
            }
            val valid = diary.nights.all { it.findError() == null } &&
                diary.nights.distinctBy { it.date }.size == diary.nights.size
            return diary.takeIf { valid }
        }
    }
}
