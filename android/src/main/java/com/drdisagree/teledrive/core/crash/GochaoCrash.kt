package com.drdisagree.teledrive.core.crash

import android.app.ActivityManager
import android.app.ApplicationExitInfo
import android.content.Context
import android.os.Build
import com.drdisagree.teledrive.BuildConfig
import org.json.JSONException
import org.json.JSONObject
import java.io.File
import java.io.FileNotFoundException
import java.io.IOException
import java.io.PrintWriter
import java.io.StringWriter
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest
import kotlin.concurrent.thread

/**
 * Silent crash reports for the owner's admin panel. Every crash is written
 * to its own small local file (nothing is shown to the user), so several
 * crashes in a row are all kept instead of overwriting each other; on the
 * next launch they are all sent to the Megh Drive push Worker, which stores
 * them in Firestore. Only the build, phone model, Android version, a
 * one-way hash of the Telegram id, the stack trace and the time are sent.
 *
 * Deaths that never reach the uncaught-exception handler are picked up on
 * the next launch from [ApplicationExitInfo] (Android 11+): ANR, the system
 * killing the app for low memory, native crashes and excessive resource
 * use. An [OutOfMemoryError] crash is reported as its own kind with the
 * heap size at the time.
 */
object GochaoCrash {
    private const val ENDPOINT = "https://gochao-push.grafexoagency.workers.dev/crash"
    private const val DIR = "gochao_crashes"
    private const val LEGACY_FILE = "gochao_crash.json"
    private const val PREFS = "gochao_crash"
    private const val MAX_STACK = 15_000
    private const val MAX_REPORTS = 20
    private const val MAX_AGE_MS = 7 * 86_400_000L

    /** A Java crash also appears in the exit history moments later; do not report it twice. */
    private const val DEDUPE_WINDOW_MS = 15_000L

    fun install(context: Context) {
        val app = context.applicationContext
        val previous = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { t, e ->
            runCatching { save(app, t, e) }
            if (previous != null) previous.uncaughtException(t, e)
            else {
                android.os.Process.killProcess(android.os.Process.myPid())
                kotlin.system.exitProcess(10)
            }
        }
    }

    private fun save(context: Context, t: Thread, e: Throwable) {
        val outOfMemory = generateSequence(e) { it.cause }.any { it is OutOfMemoryError }
        val sw = StringWriter()
        e.printStackTrace(PrintWriter(sw))
        // Keep an OOM report small: the heap is already exhausted, and a
        // short stack that reaches disk beats a long one that does not.
        val stack = if (outOfMemory) {
            val runtime = Runtime.getRuntime()
            val usedMb = (runtime.totalMemory() - runtime.freeMemory()) / 1_048_576
            val maxMb = runtime.maxMemory() / 1_048_576
            "OutOfMemoryError · heap used $usedMb MB of $maxMb MB\n" +
                sw.toString().take(4_000)
        } else {
            sw.toString().take(MAX_STACK)
        }
        val now = System.currentTimeMillis()
        val json = baseJson(
            kind = if (outOfMemory) "out_of_memory" else "crash",
            time = now,
            stack = stack,
            thread = t.name
        )
        writeReport(context, json, now, System.nanoTime().toString(36))
    }

    /**
     * Stack traces carry absolute paths with the user's folder and
     * file names; reports leave the phone, so paths become <path>.
     */
    private fun sanitize(text: String): String = text
        .replace(Regex("/storage/[^\\s:)]+"), "<path>")
        .replace(Regex("/data/[^\\s:)]+"), "<path>")
        .replace(Regex("/sdcard/[^\\s:)]+"), "<path>")

    private fun baseJson(kind: String, time: Long, stack: String, thread: String): JSONObject =
        JSONObject()
            .put("kind", kind)
            .put("stack", sanitize(stack).take(MAX_STACK))
            .put("thread", thread.take(80))
            .put("time", time)
            .put("build", "${BuildConfig.VERSION_CODE} (${BuildConfig.VERSION_NAME})")
            .put("device", "${Build.MANUFACTURER} ${Build.MODEL}".take(80))
            .put("android", "${Build.VERSION.RELEASE} (${Build.VERSION.SDK_INT})")

    /** One file per report, written via a temp file so a kill mid-write never leaves half a report. */
    private fun writeReport(context: Context, json: JSONObject, time: Long, suffix: String) {
        val dir = File(context.filesDir, DIR).apply { mkdirs() }
        val file = File(dir, "crash_${time}_$suffix.json")
        if (file.exists()) return
        val tmp = File(dir, file.name + ".tmp")
        tmp.writeText(json.toString())
        if (!tmp.renameTo(file)) {
            tmp.delete()
            file.writeText(json.toString())
        }
    }

    private fun reportTime(file: File): Long =
        file.name.removePrefix("crash_").substringBefore('_').toLongOrNull()
            ?: file.lastModified()

    /** All waiting reports, oldest first, including the old single-file format. */
    private fun reportFiles(context: Context): List<File> {
        val dir = File(context.filesDir, DIR)
        val files = dir.listFiles { f -> f.name.startsWith("crash_") && f.name.endsWith(".json") }
            ?.toMutableList() ?: mutableListOf()
        File(context.filesDir, LEGACY_FILE).takeIf { it.exists() }?.let { files += it }
        return files.sortedBy { reportTime(it) }
    }

    /** Drops reports older than a week and keeps at most [MAX_REPORTS] newest. */
    private fun prune(files: List<File>): List<File> {
        val cutoff = System.currentTimeMillis() - MAX_AGE_MS
        val fresh = files.filter { file ->
            if (reportTime(file) < cutoff) {
                file.delete()
                false
            } else {
                true
            }
        }
        if (fresh.size <= MAX_REPORTS) return fresh
        val excess = fresh.size - MAX_REPORTS
        fresh.take(excess).forEach { it.delete() }
        return fresh.drop(excess)
    }

    /**
     * Turns the system's record of how the process died last time into
     * reports: ANR and low-memory kills never run any app code, so this is
     * the only way to see them. Each exit is handled once (the newest seen
     * timestamp is remembered), and a Java crash already saved by the
     * handler is not reported a second time.
     */
    private fun collectExitReasons(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) return
        collectExitReasonsR(context)
    }

    @androidx.annotation.RequiresApi(Build.VERSION_CODES.R)
    private fun collectExitReasonsR(context: Context) {
        val manager = context.getSystemService(ActivityManager::class.java) ?: return
        val infos = runCatching {
            manager.getHistoricalProcessExitReasons(context.packageName, 0, MAX_REPORTS)
        }.getOrNull() ?: return
        if (infos.isEmpty()) return

        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        var lastSeen = prefs.getLong("last_exit", 0L)
        val cutoff = System.currentTimeMillis() - MAX_AGE_MS
        val existingTimes = reportFiles(context).map { reportTime(it) }.toMutableList()

        for (info in infos.sortedBy { it.timestamp }) {
            if (info.timestamp <= lastSeen) continue
            val kind = when (info.reason) {
                ApplicationExitInfo.REASON_ANR -> "anr"
                ApplicationExitInfo.REASON_LOW_MEMORY -> "low_memory"
                ApplicationExitInfo.REASON_CRASH -> "crash"
                ApplicationExitInfo.REASON_CRASH_NATIVE -> "native_crash"
                ApplicationExitInfo.REASON_EXCESSIVE_RESOURCE_USAGE -> "excessive_resource"
                else -> null
            }
            val alreadySaved = existingTimes.any { saved ->
                saved == info.timestamp ||
                    (kind == "crash" && kotlin.math.abs(saved - info.timestamp) <= DEDUPE_WINDOW_MS)
            }
            if (kind != null && !alreadySaved && info.timestamp >= cutoff) {
                val trace = runCatching {
                    info.traceInputStream?.use { input ->
                        // Manual bounded read: readNBytes needs Android 13.
                        val buffer = ByteArray(MAX_STACK)
                        var read = 0
                        while (read < buffer.size) {
                            val n = input.read(buffer, read, buffer.size - read)
                            if (n < 0) break
                            read += n
                        }
                        String(buffer, 0, read, Charsets.UTF_8)
                    }
                }.getOrNull()
                val stack = buildString {
                    append(kind.uppercase())
                    info.description?.takeIf { it.isNotBlank() }?.let { append(" · ").append(it) }
                    append("\nstatus=").append(info.status)
                    append(" importance=").append(info.importance)
                    append(" pss=").append(info.pss).append("KB")
                    append(" rss=").append(info.rss).append("KB")
                    if (!trace.isNullOrBlank()) append('\n').append(trace)
                }
                val json = baseJson(kind, info.timestamp, stack, info.processName ?: "main")
                    .put("reason", info.reason)
                    .put("status", info.status)
                    .put("importance", info.importance)
                    .put("pss_kb", info.pss)
                    .put("rss_kb", info.rss)
                // A failed write stops here without marking the exit seen,
                // so the next launch tries again instead of losing it.
                runCatching {
                    writeReport(context, json, info.timestamp, "exit${info.reason}")
                }.getOrElse { return }
                existingTimes += info.timestamp
            }
            lastSeen = info.timestamp
            prefs.edit().putLong("last_exit", lastSeen).commit()
        }
    }

    /**
     * Remembers a one-way hash of the signed-in Telegram id for later
     * reports. A null id (signed out) clears it, so a later crash is never
     * attributed to the previous account.
     */
    fun setUser(context: Context, telegramId: Long?) {
        if (telegramId == null) {
            context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
                .edit().remove("user").apply()
            return
        }
        val hash = MessageDigest.getInstance("SHA-256").digest("gochao:$telegramId".toByteArray())
            .joinToString("") { "%02x".format(it) }.take(32)
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putString("user", hash).apply()
    }

    /** Collects exit-reason reports and sends every waiting report in the background. Never throws. */
    fun uploadPending(context: Context) {
        val app = context.applicationContext
        thread(name = "gochao-crash", isDaemon = true) {
            runCatching { collectExitReasons(app) }
            val files = runCatching { prune(reportFiles(app)) }.getOrDefault(emptyList())
            if (files.isEmpty()) return@thread
            val user = app.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString("user", null)
            for (file in files) {
                // Offline: stop and retry everything next launch instead of
                // timing out once per report.
                if (!uploadOne(file, user)) break
            }
        }
    }

    /** True when the next report may be tried; false when the network is unreachable. */
    private fun uploadOne(file: File, user: String?): Boolean {
        val json = try {
            JSONObject(file.readText())
        } catch (e: JSONException) {
            file.delete()
            return true
        } catch (e: FileNotFoundException) {
            return true
        } catch (e: IOException) {
            return false
        }
        if (user != null) json.put("user", user)
        val code = try {
            val conn = (URL(ENDPOINT).openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                connectTimeout = 10_000
                readTimeout = 10_000
                doOutput = true
                setRequestProperty("Content-Type", "application/json")
            }
            conn.outputStream.use { it.write(json.toString().toByteArray()) }
            val response = conn.responseCode
            conn.disconnect()
            response
        } catch (e: IOException) {
            return false
        }
        // Sent, or rejected for good (bad/too big): drop it. Server trouble:
        // keep it for the next launch, but never keep a report older than a week.
        val time = json.optLong("time", 0L).takeIf { it > 0 } ?: reportTime(file)
        val old = System.currentTimeMillis() - time > MAX_AGE_MS
        if (code in 200..299 || code in 400..428 || code in 430..499 || old) file.delete()
        return true
    }
}
