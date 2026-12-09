package foxlost.miracast.sink

import java.io.File
import java.io.IOException
import java.util.concurrent.TimeUnit

internal enum class RootAccessResult { GRANTED, DENIED, UNAVAILABLE, TIMED_OUT }

/** Runs only a UID check; never starts a bridge or changes device state. */
internal fun checkRootAccess(
    timeoutMs: Long = 60_000L,
    start: (String) -> Process = { command ->
        ProcessBuilder("su", "-c", command)
            .redirectOutput(File("/dev/null"))
            .redirectError(File("/dev/null"))
            .start()
    },
): RootAccessResult {
    var process: Process? = null
    return try {
        process = start("test \"\$(id -u)\" = 0")
        process.outputStream.close()
        when {
            !process.waitFor(timeoutMs, TimeUnit.MILLISECONDS) -> RootAccessResult.TIMED_OUT
            process.exitValue() == 0 -> RootAccessResult.GRANTED
            else -> RootAccessResult.DENIED
        }
    } catch (_: IOException) {
        RootAccessResult.UNAVAILABLE
    } catch (_: SecurityException) {
        RootAccessResult.UNAVAILABLE
    } catch (e: InterruptedException) {
        Thread.currentThread().interrupt()
        throw e
    } finally {
        process?.let { if (it.isAlive) it.destroyForcibly() }
    }
}
