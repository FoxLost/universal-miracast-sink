package foxlost.miracast.sink

import java.io.File
import java.io.IOException
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicReference
import org.junit.Assert.*
import org.junit.Test

class RootAccessProbeTest {
    private fun shell(command: String): Process = ProcessBuilder("sh", "-c", command)
        .redirectOutput(File("/dev/null"))
        .redirectError(File("/dev/null"))
        .start()

    private fun identity(uid: String) = checkRootAccess(start = { command ->
        shell("id() { printf '%s\\n' '$uid'; }; $command")
    })

    @Test fun rootUidIsAccepted() {
        assertEquals(RootAccessResult.GRANTED, identity("0"))
    }

    @Test fun successfulIdCommandWithoutRootIsRejected() {
        assertEquals(RootAccessResult.DENIED, identity("2000"))
    }

    @Test fun emptyIdentityIsNotRoot() {
        assertEquals(RootAccessResult.DENIED, identity(""))
    }

    @Test fun unavailableOrForbiddenSuDoesNotBecomeGranted() {
        assertEquals(RootAccessResult.UNAVAILABLE, checkRootAccess(start = { throw IOException("su missing") }))
        assertEquals(RootAccessResult.UNAVAILABLE, checkRootAccess(start = { throw SecurityException("exec denied") }))
    }

    @Test fun timeoutTerminatesThePendingProcess() {
        val process = shell("exec sleep 30")
        try {
            assertEquals(RootAccessResult.TIMED_OUT, checkRootAccess(100, start = { process }))
            assertTrue("Timed-out root client must not remain running", process.waitFor(5, TimeUnit.SECONDS))
        } finally {
            process.destroyForcibly()
        }
    }

    @Test fun cancellationKillsTheProcessAndPreservesInterruption() {
        val executor = Executors.newSingleThreadExecutor()
        val started = CountDownLatch(1)
        val finished = CountDownLatch(1)
        val interrupted = AtomicBoolean()
        val process = AtomicReference<Process>()
        try {
            val check = executor.submit {
                try {
                    checkRootAccess(start = {
                        shell("exec sleep 30").also { process.set(it); started.countDown() }
                    })
                } catch (_: InterruptedException) {
                    interrupted.set(Thread.currentThread().isInterrupted)
                } finally {
                    finished.countDown()
                }
            }
            assertTrue(started.await(5, TimeUnit.SECONDS))
            check.cancel(true)
            assertTrue(finished.await(5, TimeUnit.SECONDS))
            assertTrue(interrupted.get())
            assertTrue(process.get().waitFor(5, TimeUnit.SECONDS))
        } finally {
            process.get()?.destroyForcibly()
            executor.shutdownNow()
        }
    }
}
