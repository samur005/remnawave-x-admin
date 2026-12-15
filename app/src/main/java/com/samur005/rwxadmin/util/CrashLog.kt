package com.samur005.rwxadmin.util

import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Looper
import android.os.Process
import android.os.SystemClock
import com.samur005.rwxadmin.BuildConfig
import kotlinx.coroutines.CoroutineExceptionHandler
import java.io.File
import java.io.PrintWriter
import java.io.StringWriter
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Local crash/error journal (never sent anywhere automatically; the user can copy/share it).
 * Fatal crashes on the main thread restart the app into a crash report instead of a silent close.
 */
object CrashLog {
    private const val MAX_BYTES = 256 * 1024
    private lateinit var dir: File
    private val file get() = File(dir, "crashes.log")
    private val pendingFile get() = File(dir, "crash_pending.txt")
    const val EXTRA_CRASHED = "rwx_crashed"

    @Volatile var onNonFatal: ((Throwable) -> Unit)? = null

    fun install(context: Context) {
        dir = File(context.filesDir, "crash").apply { mkdirs() }
        val prev = Thread.getDefaultUncaughtExceptionHandler()
        val app = context.applicationContext
        Thread.setDefaultUncaughtExceptionHandler { t, e ->
            val text = runCatching { record(e, fatal = true, thread = t.name) }.getOrNull()
            runCatching { pendingFile.writeText(text ?: stack(e)) }
            val lastRestart = app.getSharedPreferences("crash", 0).getLong("restartAt", 0)
            val now = System.currentTimeMillis()
            // Restart into the crash screen once; if we crash again within 10 s, let the system handle it.
            if (t == Looper.getMainLooper().thread && now - lastRestart > 10_000) {
                runCatching {
                    app.getSharedPreferences("crash", 0).edit().putLong("restartAt", now).commit()
                    val i = app.packageManager.getLaunchIntentForPackage(app.packageName)!!
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
                        .putExtra(EXTRA_CRASHED, true)
                    app.startActivity(i)
                    Process.killProcess(Process.myPid())
                    System.exit(10)
                }
            }
            prev?.uncaughtException(t, e)
        }
    }

    fun stack(e: Throwable): String = StringWriter().also { e.printStackTrace(PrintWriter(it)) }.toString()

    @Synchronized
    fun record(e: Throwable, fatal: Boolean, thread: String = Thread.currentThread().name, context: String? = null): String {
        val ts = SimpleDateFormat("yyyy-MM-dd HH:mm:ss Z", Locale.US).format(Date())
        val head = "=== " + (if (fatal) "CRASH" else "ERROR") + " " + ts + " ===\n" +
            "RW-X " + BuildConfig.VERSION_NAME + " (" + BuildConfig.VERSION_CODE + ", " + BuildConfig.BUILD_TYPE + ") · Android " + Build.VERSION.RELEASE +
            " (API " + Build.VERSION.SDK_INT + ") · " + Build.MANUFACTURER + " " + Build.MODEL + " · thread " + thread + "\n" +
            (if (context != null) "where: $context\n" else "")
        val entry = head + stack(e) + "\n"
        android.util.Log.e("RWX", head, e)
        if (::dir.isInitialized) runCatching {
            val old = if (file.exists()) file.readText() else ""
            val all = entry + old
            file.writeText(if (all.length > MAX_BYTES) all.substring(0, MAX_BYTES) else all)
        }
        return entry
    }

    fun nonFatal(e: Throwable, context: String? = null) {
        record(e, fatal = false, context = context)
        runCatching { onNonFatal?.invoke(e) }
    }

    fun read(): String = if (::dir.isInitialized && file.exists()) file.readText() else ""
    fun clear() { if (::dir.isInitialized) { file.delete(); pendingFile.delete() } }

    /** Last fatal crash not yet shown to the user (consumed on read). */
    fun takePending(): String? = if (::dir.isInitialized && pendingFile.exists()) pendingFile.readText().also { pendingFile.delete() } else null

    /** Coroutine guard: logs the error and reports it in UI instead of crashing. */
    val handler = CoroutineExceptionHandler { ctx, e -> nonFatal(e, ctx.toString().take(120)) }

    @Suppress("unused") private val boot = SystemClock.elapsedRealtime()
}
