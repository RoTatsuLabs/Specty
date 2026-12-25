package com.rotatsulabs.specty.dev

import android.app.Activity
import android.app.ActivityManager
import android.app.Application
import android.content.ComponentCallbacks2
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.SharedPreferences
import android.content.res.Configuration
import android.os.BatteryManager
import android.os.Build
import android.os.Bundle
import android.os.Debug
import android.os.PowerManager
import android.os.Process
import android.os.SystemClock
import com.rotatsulabs.specty.BuildConfig
import com.rotatsulabs.specty.data.Trace
import java.io.File
import java.util.Locale
import java.util.TimeZone
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit

/**
 * Developer logging. Off until the user turns it on in Settings > Developer; messages are lazy, so a disabled log costs
 * one boolean check. The last crash is always kept (one small file) so it can be read after a restart.
 */
object AppLog {
    const val KEY_DEVELOPER = "developer_mode"
    const val KEY_LOGGING = "dev_logging"

    private val sink: (Char, String, String, Throwable?) -> Unit = { level, tag, message, error -> log(level, tag, error) { message } }

    @Volatile var enabled = false
        set(value) {
            field = value
            Trace.sink = if (value) sink else null
        }

    private var store: LogStore? = null
    private var crashFile: File? = null
    private var app: Context? = null
    private val writer = Executors.newSingleThreadExecutor { r -> Thread(r, "specty-log").apply { isDaemon = true } }

    /** Held here because preferences only keep a weak reference to their listeners. */
    private val settingsListener = SharedPreferences.OnSharedPreferenceChangeListener { prefs, key ->
        i("Settings") { "$key = ${prefs.all[key]}" }
    }

    @Synchronized
    fun init(context: Context) {
        if (store != null) return
        val app = context.applicationContext
        this.app = app
        store = LogStore(File(app.filesDir, "logs"))
        crashFile = File(app.filesDir, "logs/last_crash.txt")
        val prefs = app.getSharedPreferences("specty", Context.MODE_PRIVATE)
        enabled = prefs.getBoolean(KEY_DEVELOPER, false) && prefs.getBoolean(KEY_LOGGING, false)
        prefs.registerOnSharedPreferenceChangeListener(settingsListener)
        watchLifecycle(app)
        val previous = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, error ->
            runCatching {
                // What was queued before the crash is what explains it, so it is written first.
                flush()
                val now = System.currentTimeMillis()
                crashFile?.apply { parentFile?.mkdirs() }?.writeText(
                    LogStore.format(now, 'E', "Crash", "Uncaught in ${thread.name}, ${memory()}", error) + "\n\n" + diagnostics(app),
                )
                if (enabled) store?.append(LogStore.format(now, 'E', "Crash", "Uncaught, ${memory()}", error, thread.name))
            }
            previous?.uncaughtException(thread, error)
        }
        session()
    }

    /** Writes the device and the settings, so a shared log says what it was recorded on. */
    fun session() {
        val context = app ?: return
        i("Session") {
            val settings = context.getSharedPreferences("specty", Context.MODE_PRIVATE).all.toSortedMap()
            "New session\n${diagnostics(context)}\nSettings: $settings"
        }
    }

    fun d(tag: String, msg: () -> String) = log('D', tag, null, msg)
    fun i(tag: String, msg: () -> String) = log('I', tag, null, msg)
    fun w(tag: String, error: Throwable? = null, msg: () -> String) = log('W', tag, error, msg)
    fun e(tag: String, error: Throwable? = null, msg: () -> String) = log('E', tag, error, msg)

    private fun log(level: Char, tag: String, error: Throwable?, msg: () -> String) {
        if (!enabled) return
        val s = store ?: return
        val now = System.currentTimeMillis()
        val thread = Thread.currentThread().name
        var text = runCatching(msg).getOrElse { "(message failed: $it)" }
        if (error != null || level == 'E') text += " [${memory()}]"
        writer.execute { runCatching { s.append(LogStore.format(now, level, tag, text, error, thread)) } }
    }

    /** Waits for queued lines to reach the file. */
    private fun flush() {
        runCatching { writer.submit {}.get(1, TimeUnit.SECONDS) }
    }

    fun read(maxChars: Int = 200_000): String {
        flush()
        return store?.tail(maxChars).orEmpty()
    }

    fun clear() {
        runCatching { writer.submit { store?.clear() }.get(2, TimeUnit.SECONDS) }
    }

    fun lastCrash(): String? = crashFile?.takeIf { it.exists() }?.readText()
    fun clearCrash() { crashFile?.delete() }

    private fun memory(): String {
        val rt = Runtime.getRuntime()
        return "heap ${(rt.totalMemory() - rt.freeMemory()) / 1_048_576}/${rt.maxMemory() / 1_048_576} MB, " +
            "native ${Debug.getNativeHeapAllocatedSize() / 1_048_576} MB"
    }

    /** Facts that help with a bug report. */
    fun diagnostics(context: Context): String {
        val app = context.applicationContext
        fun size(f: File): Long = if (f.isFile) f.length() else f.listFiles()?.sumOf { size(it) } ?: 0L
        fun mb(b: Long) = "%.1f MB".format(Locale.US, b / 1_048_576.0)
        return buildString {
            appendLine("Specty ${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE}, ${BuildConfig.BUILD_TYPE})")
            appendLine("Android ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT}), patch ${Build.VERSION.SECURITY_PATCH}")
            appendLine("Build: ${Build.DISPLAY}")
            appendLine("Device: ${Build.MANUFACTURER} ${Build.BRAND} ${Build.MODEL} (${Build.DEVICE}, ${Build.HARDWARE})")
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) appendLine("SoC: ${Build.SOC_MANUFACTURER} ${Build.SOC_MODEL}")
            appendLine("ABIs: ${Build.SUPPORTED_ABIS.joinToString()}, cores: ${Runtime.getRuntime().availableProcessors()}")
            appendLine("Locale: ${app.resources.configuration.locales.toLanguageTags()}, time zone: ${TimeZone.getDefault().id}")
            runCatching {
                val metrics = app.resources.displayMetrics
                val config = app.resources.configuration
                val night = config.uiMode and Configuration.UI_MODE_NIGHT_MASK == Configuration.UI_MODE_NIGHT_YES
                appendLine("Screen: ${metrics.widthPixels}x${metrics.heightPixels} px, density ${metrics.density}, font ${config.fontScale}, night $night")
            }
            appendLine("Memory: ${memory()}")
            runCatching {
                val info = ActivityManager.MemoryInfo()
                app.getSystemService(ActivityManager::class.java).getMemoryInfo(info)
                appendLine("RAM: ${mb(info.availMem)} free of ${mb(info.totalMem)}, low ${info.lowMemory}")
            }
            runCatching {
                val power = app.getSystemService(PowerManager::class.java)
                val battery = app.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
                val level = battery?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
                val status = battery?.getIntExtra(BatteryManager.EXTRA_STATUS, -1)
                val thermal = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) power.currentThermalStatus else null
                appendLine("Battery: $level (status $status), thermal $thermal, power save ${power.isPowerSaveMode}")
            }
            appendLine("Free storage: ${mb(app.filesDir.usableSpace)}")
            appendLine("App data: ${mb(size(app.filesDir))}, cache: ${mb(size(app.cacheDir))}")
            append("Process ${Process.myPid()}, running ${(SystemClock.elapsedRealtime() - Process.getStartElapsedRealtime()) / 1000} s")
        }
    }

    private fun watchLifecycle(app: Context) {
        app.registerComponentCallbacks(object : ComponentCallbacks2 {
            override fun onConfigurationChanged(newConfig: Configuration) = d("Life") { "Configuration: $newConfig" }
            override fun onTrimMemory(level: Int) = w("Life") { "Trim memory, level $level, ${memory()}" }
            @Deprecated("Deprecated in Java")
            override fun onLowMemory() = w("Life") { "Low memory, ${memory()}" }
        })
        (app as? Application)?.registerActivityLifecycleCallbacks(object : Application.ActivityLifecycleCallbacks {
            private fun note(activity: Activity, event: String) = d("Life") { "${activity.javaClass.simpleName} $event" }
            override fun onActivityCreated(activity: Activity, state: Bundle?) =
                note(activity, "created, restored ${state != null}, action ${activity.intent?.action}")
            override fun onActivityStarted(activity: Activity) = note(activity, "started")
            override fun onActivityResumed(activity: Activity) = note(activity, "resumed")
            override fun onActivityPaused(activity: Activity) = note(activity, "paused")
            override fun onActivityStopped(activity: Activity) = note(activity, "stopped")
            override fun onActivitySaveInstanceState(activity: Activity, outState: Bundle) = note(activity, "saving state")
            override fun onActivityDestroyed(activity: Activity) = note(activity, "destroyed, finishing ${activity.isFinishing}")
        })
    }
}
