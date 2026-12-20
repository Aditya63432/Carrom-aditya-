package com.aditya.carromlegends.save

import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.security.MessageDigest

/** Where the game state is kept. A server-backed version can replace the local one later. */
interface SaveRepository {
    /** Never throws: a missing or damaged save gives a fresh default. */
    fun load(): LoadResult
    fun save(data: SaveData)
}

enum class LoadSource { MAIN, BACKUP, FRESH }

data class LoadResult(val data: SaveData, val source: LoadSource, val recoveredFromCorruption: Boolean)

/**
 * Saves to a file in the app's private storage.
 *
 * Safety measures:
 *  - Every file carries a SHA-256 checksum, so a half-written or damaged file is noticed.
 *  - Writes go to a temporary file first, are flushed to disk, and only then replace the real file,
 *    so a crash mid-save never leaves a half-written save.
 *  - The previous good save is kept as a backup and used if the main file is damaged.
 *  - A damaged file is kept with a ".corrupt" name for inspection instead of being silently deleted.
 *
 * Limit: the checksum catches accidents, not a determined user. Anyone with access to the phone's files
 * could still edit the save and recompute the checksum. Real protection for coins needs a server.
 */
class FileSaveRepository(private val dir: File, private val name: String = "carrom_save") : SaveRepository {
    private val main = File(dir, "$name.json")
    private val backup = File(dir, "$name.bak")
    private val temp = File(dir, "$name.tmp")

    override fun load(): LoadResult {
        val m = read(main)
        if (m != null) return LoadResult(m, LoadSource.MAIN, false)
        val damagedMain = main.exists()
        if (damagedMain) quarantine(main)
        val b = read(backup)
        if (b != null) return LoadResult(b, LoadSource.BACKUP, damagedMain)
        if (backup.exists()) quarantine(backup)
        return LoadResult(SaveData(), LoadSource.FRESH, damagedMain || backup.exists())
    }

    override fun save(data: SaveData) {
        dir.mkdirs()
        val text = encode(data)
        FileOutputStream(temp).use { out ->
            out.write(text.toByteArray(Charsets.UTF_8))
            out.flush()
            out.fd.sync()
        }
        if (main.exists() && read(main) != null) {
            main.copyTo(backup, overwrite = true)
        }
        if (!temp.renameTo(main)) {
            // renameTo can fail when the target exists on some systems
            main.delete()
            if (!temp.renameTo(main)) throw java.io.IOException("Could not replace save file")
        }
    }

    private fun quarantine(f: File) {
        try {
            f.renameTo(File(dir, f.name + ".corrupt"))
        } catch (e: Exception) {
            f.delete()
        }
    }

    private fun read(f: File): SaveData? {
        if (!f.exists()) return null
        return try {
            decode(f.readText(Charsets.UTF_8))
        } catch (e: Exception) {
            null
        }
    }

    companion object {
        private const val SALT = "carrom-legends-save-v1"

        internal fun checksum(payload: String): String {
            val md = MessageDigest.getInstance("SHA-256")
            val bytes = md.digest((payload + SALT).toByteArray(Charsets.UTF_8))
            return bytes.joinToString("") { "%02x".format(it) }
        }

        fun encode(data: SaveData): String {
            val payload = data.toJson().toString()
            return JSONObject().put("sum", checksum(payload)).put("data", payload).toString()
        }

        /** Returns null if the text is damaged, was changed by hand, or comes from a newer game version. */
        fun decode(text: String): SaveData? {
            val env = JSONObject(text)
            val payload = env.getString("data")
            if (checksum(payload) != env.getString("sum")) return null
            val data = saveDataFromJson(JSONObject(payload))
            if (data.version > SaveData.CURRENT_VERSION) return null
            return data
        }
    }
}
