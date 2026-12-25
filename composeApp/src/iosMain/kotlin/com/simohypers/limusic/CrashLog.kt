package com.simohypers.limusic

import com.simohypers.limusic.logger.Logger
import kotlinx.coroutines.DelicateCoroutinesApi
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.GlobalScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import okio.FileSystem
import okio.Path.Companion.toPath
import okio.SYSTEM
import okio.buffer
import okio.use
import platform.Foundation.NSProcessInfo
import platform.darwin.DISPATCH_TIME_NOW
import platform.darwin.dispatch_after
import platform.darwin.dispatch_get_main_queue
import platform.darwin.dispatch_time
import platform.posix.usleep
import kotlin.experimental.ExperimentalNativeApi
import kotlin.time.Clock

private const val CRASH_ENV = "LIMUSIC_SELFTEST_CRASH"

// Kermit's writer thread gets this long to put down the lines logged just before the crash, so they
// come before the Uncaught line instead of being lost with the process.
private const val DRAIN_US = 100_000u

/**
 * Puts an uncaught Kotlin exception into app.log and error.log, with its stack trace, before the app
 * ends as it did without the hook (`terminateWithUnhandledException`: stderr, SIGABRT, a `.ips`).
 *
 * Kermit's file writer is asynchronous and dies with the process, so the line is appended here, on the
 * crashing thread, in the shape the App log screen parses (`<instant> E/App: Uncaught …`, stack after).
 * Called right after [Logger.enableFileLogging].
 */
@OptIn(ExperimentalNativeApi::class)
internal fun installCrashLog() {
    val files = listOf(Logger.APP_LOG, Logger.ERROR_LOG).mapNotNull { Logger.logFiles(it).lastOrNull() }
    if (files.isEmpty()) return
    setUnhandledExceptionHook { e ->
        runCatching {
            usleep(DRAIN_US)
            val entry = "${Clock.System.now()} E/App: Uncaught $e\n${e.stackTraceToString().trimEnd()}\n"
            for (file in files) {
                FileSystem.SYSTEM.appendingSink(file.toPath()).buffer().use { it.writeUtf8(entry) }
            }
        }
        terminateWithUnhandledException(e)
    }
}

/**
 * 10.1: `LIMUSIC_SELFTEST_CRASH=1` throws on the main thread 3 s after start, from a coroutine;
 * `=block` throws from a GCD block instead, the way an exception leaves Kotlin through interop (as the
 * 2026-12-22 crash did from Compose's `drawRect:`). Either way the app ends; the next launch's app.log
 * holds `E/App: Uncaught IllegalStateException: crash self-test (…)` with its stack.
 */
@OptIn(DelicateCoroutinesApi::class)
internal fun maybeSelfTestCrash() {
    val value = NSProcessInfo.processInfo.environment[CRASH_ENV] as? String ?: return
    Logger.i("App", "crash self-test ($value) in 3 s")
    if (value == "block") {
        dispatch_after(dispatch_time(DISPATCH_TIME_NOW, 3_000_000_000L), dispatch_get_main_queue()) {
            error("crash self-test (block)")
        }
    } else {
        GlobalScope.launch(Dispatchers.Main) {
            delay(3_000)
            error("crash self-test (coroutine)")
        }
    }
}
