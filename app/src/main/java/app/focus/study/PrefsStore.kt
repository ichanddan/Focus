package app.focus.study

import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.nio.file.AtomicMoveNotSupportedException
import java.nio.file.Files
import java.nio.file.StandardCopyOption

internal fun writeAtomically(path: File, bytes: ByteArray): Boolean = runCatching {
    val tmp = File(path.parentFile, "${path.name}.tmp")
    path.parentFile?.mkdirs()
    try {
        FileOutputStream(tmp).use { stream ->
            stream.write(bytes)
            stream.fd.sync()
        }
        try {
            Files.move(
                tmp.toPath(),
                path.toPath(),
                StandardCopyOption.REPLACE_EXISTING,
                StandardCopyOption.ATOMIC_MOVE
            )
        } catch (_: AtomicMoveNotSupportedException) {
            Files.move(tmp.toPath(), path.toPath(), StandardCopyOption.REPLACE_EXISTING)
        }
    } catch (e: Exception) {
        tmp.delete()
        throw e
    }
    true
}.getOrDefault(false)

data class AppProfile(val id: String, val name: String, val packages: Set<String>)

data class FocusPrefs(
    val welcomed: Boolean = false,
    val lastSelection: Set<String> = emptySet(),
    val profiles: List<AppProfile> = emptyList()
)

class PrefsStore(private val path: File) {
    fun read(): FocusPrefs = runCatching {
        if (!path.exists()) return FocusPrefs()
        val json = JSONObject(path.readBytes().decodeToString())
        val lastArr = json.optJSONArray("lastSelection") ?: JSONArray()
        val last = buildSet {
            for (i in 0 until lastArr.length()) {
                val pkg = lastArr.optString(i)
                if (pkg.isNotBlank()) add(pkg)
            }
        }
        val profArr = json.optJSONArray("profiles") ?: JSONArray()
        val profiles = buildList {
            for (i in 0 until profArr.length()) {
                val obj = profArr.optJSONObject(i) ?: continue
                val id = obj.optString("id").ifBlank { continue }
                val name = obj.optString("name").trim().ifBlank { continue }
                val pkgsArr = obj.optJSONArray("packages") ?: continue
                val pkgs = buildSet {
                    for (j in 0 until pkgsArr.length()) {
                        val pkg = pkgsArr.optString(j)
                        if (pkg.isNotBlank()) add(pkg)
                    }
                }
                if (pkgs.isNotEmpty()) add(AppProfile(id, name, pkgs))
            }
        }
        FocusPrefs(
            welcomed = json.optBoolean("welcomed", false),
            lastSelection = last,
            profiles = profiles
        )
    }.getOrDefault(FocusPrefs())

    fun write(prefs: FocusPrefs): Boolean = runCatching {
        val profArr = JSONArray()
        prefs.profiles.forEach { p ->
            profArr.put(
                JSONObject()
                    .put("id", p.id)
                    .put("name", p.name)
                    .put("packages", JSONArray(p.packages))
            )
        }
        val bytes = JSONObject()
            .put("welcomed", prefs.welcomed)
            .put("lastSelection", JSONArray(prefs.lastSelection))
            .put("profiles", profArr)
            .toString()
            .encodeToByteArray()
        writeAtomically(path, bytes)
    }.getOrDefault(false)
}
