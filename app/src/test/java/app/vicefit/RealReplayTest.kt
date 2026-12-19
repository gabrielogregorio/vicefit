package app.vicefit

import org.junit.Test
import java.io.File

/**
 * Runs the sets pulled from the watch (real-sensors/, kept out of git) through the current counter. Only writes app/build/real-replay.csv for comparison; the GoldTest is what blocks regressions.
 */
class RealReplayTest {
    @Test
    fun replay() {
        val dir = File("../real-sensors/$SENSOR_DIR")
        if (!dir.isDirectory) {
            return
        }
        val out = StringBuilder("file;counted_before;counted_now;times\n")
        dir.listFiles()!!.filter { it.name.endsWith(".csv") }.sortedBy { it.name }.forEach { f ->
            val r = Recording(f)
            val det = Catalog.detections[r.exercise] ?: return@forEach
            val times = r.replay(det).joinToString(" ") { "%.1f".format(java.util.Locale.US, it) }
            out.append("${f.name};${r.countedOnWatch};${times.split(" ").count { it.isNotEmpty() }};$times\n")
        }
        File("build/real-replay.csv").writeText(out.toString())
    }
}
