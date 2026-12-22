package app.vicefit

import android.content.Context
import android.content.SharedPreferences
import java.io.File

/**
 * Text backup of everything the app saves: the two preference files and the profile history. One line per value, so it can be read, diffed and moved between installs with adb.
 *
 * Format: `P|<file>|<type>|<key>|<value>` (type: int, float, bool, string, set; set values joined by ",") and `H|<history line>`.
 */
object Backup {
    const val FILE = "backup.txt"
    const val RESTORE_FILE = "restore.txt"

    fun export(progress: SharedPreferences, profile: SharedPreferences, history: String): String {
        val out = StringBuilder()
        listOf(Progress.PREFS to progress, Profile.PREFS to profile).forEach { (file, sp) ->
            sp.all.toSortedMap().forEach { (key, value) ->
                val (type, text) = when (value) {
                    is Int -> "int" to "$value"
                    is Float -> "float" to "$value"
                    is Boolean -> "bool" to "$value"
                    is String -> "string" to value.replace("\n", " ")
                    is Set<*> -> "set" to value.map { "$it" }.sorted().joinToString(",")
                    else -> return@forEach
                }
                out.append("P|$file|$type|$key|$text\n")
            }
        }
        history.lines().filter { it.isNotBlank() }.forEach { out.append("H|$it\n") }

        return out.toString()
    }

    /** Writes the backup values into the preferences and returns the history text. Unknown or broken lines are skipped. */
    fun restore(text: String, progress: SharedPreferences, profile: SharedPreferences): String {
        val editors = mapOf(Progress.PREFS to progress.edit(), Profile.PREFS to profile.edit())
        val history = StringBuilder()
        text.lines().forEach { line ->
            if (line.startsWith("H|")) {
                history.append(line.removePrefix("H|")).append("\n")

                return@forEach
            }
            val p = line.split("|", limit = 5)
            if (p.size < 5 || p[0] != "P") {
                return@forEach
            }
            val editor = editors[p[1]] ?: return@forEach
            val key = p[3]
            val value = p[4]
            when (p[2]) {
                "int" -> value.toIntOrNull()?.let { editor.putInt(key, it) }
                "float" -> value.toFloatOrNull()?.let { editor.putFloat(key, it) }
                "bool" -> editor.putBoolean(key, value == "true")
                "string" -> editor.putString(key, value)
                "set" -> editor.putStringSet(key, value.split(",").filter { it.isNotEmpty() }.toMutableSet())
            }
        }
        editors.values.forEach { it.commit() }

        return history.toString()
    }
}

/**
 * One-time conversion of the data saved by version 1.0 (Portuguese keys and exercise ids) to the current names, so an update keeps level, goals, records, profile and history. The old values are left in place.
 */
object Legacy {
    private val exerciseIds = mapOf(
        "agachamento" to "squat", "flexao" to "pushup", "remada" to "row", "desenvolvimento" to "press", "rosca" to "curl",
        "afundo" to "lunge", "terra" to "romanian_deadlift", "prancha" to "plank", "polichinelo" to "jumping_jack",
        "ponte" to "bridge", "lateral" to "lateral_raise", "triceps" to "triceps", "swing" to "swing", "abdominal" to "crunch",
        "escalador" to "climber", "barra_agachamento" to "barbell_squat", "barra_terra" to "barbell_deadlift",
        "barra_remada" to "barbell_row", "barra_desenvolvimento" to "barbell_press", "barra_rosca" to "barbell_curl",
        "barra_supino" to "barbell_floor_press", "corrida_tempo" to "run_in_place", "pulos" to "jumps",
        "pulos_tempo" to "timed_jumps", "mira" to "aim", "equilibrio" to "balance", "reflexo" to "reflex",
        "respiracao" to "box_breathing", "folego" to "breath_hold",
    )
    private val fields = mapOf("peso" to "weight", "altura" to "height", "idade" to "age", "sexo" to "sex", "nome" to "name")
    private val sexes = mapOf("MASCULINO" to "MALE", "FEMININO" to "FEMALE")

    const val OLD_PROFILE_PREFS = "perfil"
    const val OLD_HISTORY_FILE = "perfil-historico.txt"

    private fun ids(old: Set<String>?): MutableSet<String>? = old?.mapNotNull { exerciseIds[it] }?.toMutableSet()

    /** Progress lived in the same file ("vicefit"): copies the old keys to the new ones. True if something was migrated. */
    fun progress(sp: SharedPreferences): Boolean {
        if (!sp.contains("nivel") || sp.contains("level")) {
            return false
        }
        val e = sp.edit()
        e.putInt("level", sp.getInt("nivel", 1))
        e.putInt("streak", sp.getInt("sequencia", 0))
        e.putInt("best_streak", sp.getInt("melhor", 0))
        e.putInt("total_exercises", sp.getInt("totalEx", 0))
        e.putInt("total_missions", sp.getInt("total", 0))
        ids(sp.getStringSet("objetivos", null))?.let { e.putStringSet("goals", it) }
        ids(sp.getStringSet("feitos", null))?.let { e.putStringSet("done", it) }
        sp.getString("feitosDia", null)?.let { e.putString("done_day", it) }
        sp.getString("ultimo", null)?.let { e.putString("last_day", it) }
        sp.getString("nome", null)?.let { e.putString("name", it) }
        e.putBoolean("focus_in_goals", sp.getBoolean("foco_nas_metas", false))
        mapOf("rec_reflexo" to "record_reflex", "rec_folego" to "record_breath_hold").forEach { (old, new) ->
            if (sp.contains(old)) {
                e.putInt(new, sp.getInt(old, 0))
            }
        }
        e.commit()

        return true
    }

    /** The profile lived in the "perfil" file: copies it to "profile". True if something was migrated. */
    fun profile(old: SharedPreferences, new: SharedPreferences): Boolean {
        if (old.all.isEmpty() || new.all.isNotEmpty()) {
            return false
        }
        val e = new.edit()
        if (old.contains("peso")) {
            e.putFloat("weight", old.getFloat("peso", 0f))
        }
        if (old.contains("altura")) {
            e.putInt("height", old.getInt("altura", 0))
        }
        if (old.contains("idade")) {
            e.putInt("age", old.getInt("idade", 0))
        }
        old.getString("sexo", null)?.let { e.putString("sex", sexes[it] ?: it) }
        e.commit()

        return true
    }

    /** History lines "at;field;value" with the old field names and values. */
    fun history(text: String): String = text.lines().filter { it.isNotBlank() }.joinToString("") { line ->
        val p = line.split(";", limit = 3)
        if (p.size < 3) {
            return@joinToString "$line\n"
        }
        val field = fields[p[1]] ?: p[1]
        val value = if (field == "sex") sexes[p[2]] ?: p[2] else p[2]

        "${p[0]};$field;$value\n"
    }
}

/**
 * Runs before the app reads its data: migrates what version 1.0 saved, restores a backup dropped in the app's external folder and, when asked, writes one.
 *
 * Moving the data to another install: start the old one with `--ez export true`, `adb pull` its `backup.txt`, `adb push` it as `restore.txt` into the new install's external files folder and open the app.
 */
fun prepareData(ctx: Context, export: Boolean) {
    val progress = ctx.getSharedPreferences(Progress.PREFS, Context.MODE_PRIVATE)
    val profile = ctx.getSharedPreferences(Profile.PREFS, Context.MODE_PRIVATE)
    val history = File(ctx.filesDir, Profile.HISTORY_FILE)

    Legacy.progress(progress)
    Legacy.profile(ctx.getSharedPreferences(Legacy.OLD_PROFILE_PREFS, Context.MODE_PRIVATE), profile)
    val oldHistory = File(ctx.filesDir, Legacy.OLD_HISTORY_FILE)
    if (oldHistory.exists() && !history.exists()) {
        history.writeText(Legacy.history(oldHistory.readText()))
    }

    val external = ctx.getExternalFilesDir(null) ?: return
    val restore = File(external, Backup.RESTORE_FILE)
    // the file may belong to adb and not be removable by the app: its timestamp marks it as already restored
    if (restore.exists() && progress.getLong("restored", 0L) != restore.lastModified()) {
        runCatching {
            history.writeText(Backup.restore(restore.readText(), progress, profile))
            progress.edit().putLong("restored", restore.lastModified()).commit()
        }
    }
    if (export) {
        runCatching {
            File(external, Backup.FILE).writeText(Backup.export(progress, profile, if (history.exists()) history.readText() else ""))
        }
    }
}
