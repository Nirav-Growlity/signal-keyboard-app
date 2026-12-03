package org.futo.inputmethod.latin.uix.settings.pages

// Signal Keyboard (personal modification of FUTO Keyboard):
// in-app updates from this fork's GitHub releases. This is the app's only updater: FUTO's own
// update checking (org.futo.inputmethod.updates) is switched off for the `signal` flavor.
// Only that flavor has the INTERNET / REQUEST_INSTALL_PACKAGES permissions (java/signal/AndroidManifest.xml).
// It asks GitHub for the latest release at most every 6 hours: when the keyboard opens, when the
// settings app opens, and from a background job that posts an "update available" notification.

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.job.JobInfo
import android.app.job.JobParameters
import android.app.job.JobScheduler
import android.app.job.JobService
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.UserManager
import android.provider.Settings
import android.util.Log
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.width
import androidx.compose.ui.Alignment
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import org.futo.inputmethod.latin.uix.settings.SlateButton
import org.futo.inputmethod.latin.uix.settings.SlateCardBox
import org.futo.inputmethod.latin.uix.settings.SlateMargin
import org.futo.inputmethod.latin.uix.settings.SlateTextButton
import org.futo.inputmethod.latin.uix.settings.slateBodyStyle
import org.futo.inputmethod.latin.uix.settings.slateColors
import org.futo.inputmethod.latin.uix.settings.slateCoralCard
import org.futo.inputmethod.latin.uix.settings.slateKeycap
import org.futo.inputmethod.latin.uix.settings.slateRowSubtitle
import org.futo.inputmethod.latin.uix.settings.slateRowTitle
import org.futo.inputmethod.latin.uix.theme.Slate
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.navigation.NavHostController
import androidx.core.content.FileProvider
import androidx.navigation.compose.rememberNavController
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.futo.inputmethod.latin.BuildConfig
import org.futo.inputmethod.latin.R
import org.futo.inputmethod.latin.uix.LocalNavController
import org.futo.inputmethod.latin.uix.settings.ScreenTitle
import org.futo.inputmethod.latin.uix.settings.SettingsActivity
import org.futo.inputmethod.latin.uix.settings.ScrollableList
import org.futo.inputmethod.latin.uix.settings.Tip
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL

object SelfUpdater {
    /** GitHub repo that publishes the APKs. Change this if the repo moves to another account. */
    const val REPO = "Nirav-Growlity/signal-keyboard-app"
    const val NAV_PATH = "selfUpdate"
    private const val TAG = "SelfUpdater"

    /** A GitHub release. Tags are `build-<versionCode>`, with one `.apk` asset. */
    data class Release(
        val versionCode: Int,
        val versionName: String,
        val notes: String,
        val apkUrl: String,
        val apkSize: Long,
        val pageUrl: String,
    ) {
        fun isNewer() = versionCode > BuildConfig.VERSION_CODE
    }

    private fun open(url: String): HttpURLConnection =
        (URL(url).openConnection() as HttpURLConnection).apply {
            connectTimeout = 15_000
            readTimeout = 30_000
            instanceFollowRedirects = true
            setRequestProperty("User-Agent", "SignalKeyboard/${BuildConfig.VERSION_CODE}")
        }

    fun fetchLatest(): Release {
        val conn = open("https://api.github.com/repos/$REPO/releases/latest")
        conn.setRequestProperty("Accept", "application/vnd.github+json")
        try {
            if (conn.responseCode == 404) throw Exception("No release published yet")
            if (conn.responseCode != 200) throw Exception("GitHub returned HTTP ${conn.responseCode}")
            val json = JSONObject(conn.inputStream.bufferedReader().use { it.readText() })
            val tag = json.getString("tag_name")
            val code = Regex("(\\d+)$").find(tag)?.value?.toInt()
                ?: throw Exception("Release tag '$tag' has no build number")
            val assets = json.getJSONArray("assets")
            for (i in 0 until assets.length()) {
                val asset = assets.getJSONObject(i)
                if (asset.getString("name").endsWith(".apk")) {
                    return Release(
                        versionCode = code,
                        versionName = json.optString("name").ifBlank { tag },
                        notes = json.optString("body"),
                        apkUrl = asset.getString("browser_download_url"),
                        apkSize = asset.getLong("size"),
                        pageUrl = json.optString("html_url"),
                    )
                }
            }
            throw Exception("Release '$tag' has no APK attached")
        } finally {
            conn.disconnect()
        }
    }

    fun canInstall(context: Context): Boolean =
        context.packageManager.canRequestPackageInstalls()

    fun openInstallPermissionSettings(context: Context) {
        context.startActivity(
            Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:${context.packageName}"))
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        )
    }

    private fun updatesDir(context: Context) = File(context.cacheDir, "updates")

    /** Deletes downloaded APKs (they are ~130 MB). */
    fun clearDownloads(context: Context) {
        updatesDir(context).listFiles()?.forEach { it.delete() }
    }

    /** Downloads the release APK into the app's cache and returns the file. */
    fun download(context: Context, release: Release, onProgress: (Float) -> Unit): File {
        val dir = updatesDir(context).apply { mkdirs() }
        clearDownloads(context)
        val file = File(dir, "signal-keyboard-${release.versionCode}.apk")
        val partial = File(dir, file.name + ".part")
        try {
            val conn = open(release.apkUrl)
            try {
                if (conn.responseCode != 200) throw Exception("Download failed: HTTP ${conn.responseCode}")
                val total = conn.contentLengthLong.takeIf { it > 0 } ?: release.apkSize
                var done = 0L
                conn.inputStream.use { input ->
                    partial.outputStream().use { out ->
                        val buffer = ByteArray(64 * 1024)
                        while (true) {
                            val n = input.read(buffer)
                            if (n < 0) break
                            out.write(buffer, 0, n)
                            done += n
                            onProgress(done.toFloat() / total)
                        }
                    }
                }
                if (release.apkSize > 0 && done != release.apkSize) {
                    throw Exception("Download incomplete (${done / 1024 / 1024} of ${release.apkSize / 1024 / 1024} MB). Try again.")
                }
            } finally {
                conn.disconnect()
            }
            if (!partial.renameTo(file)) throw Exception("Couldn't save the download")
            return file
        } catch (e: Throwable) {
            Log.w(TAG, "Download failed", e)
            partial.delete()
            throw e
        }
    }

    /**
     * Opens Android's own installer for the downloaded APK ("Do you want to update this app?"), the same
     * screen Chrome or a file manager opens. On "Update" Android closes this app, replaces it and keeps
     * all its data. Android shows any install error itself. This replaced a PackageInstaller session,
     * whose confirmation screen never appeared on some phones (OnePlus), so the update silently didn't happen.
     */
    fun openInstaller(context: Context, apk: File) {
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.updates", apk)
        val intent = Intent(Intent.ACTION_VIEW)
            .setDataAndType(uri, "application/vnd.android.package-archive")
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            .putExtra(Intent.EXTRA_NOT_UNKNOWN_SOURCE, true)
        if (context !is android.app.Activity) intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(intent)
    }

    // ---- Automatic checks ----
    // State lives in its own small SharedPreferences file, not in the keyboard's settings, so it
    // never touches (or appears in backups of) the user's settings.
    private const val PREFS = "signal_self_update"
    private const val CHECK_EVERY_MS = 6L * 60 * 60 * 1000
    private const val KEYBOARD_NOTICE_EVERY_MS = 12L * 60 * 60 * 1000
    private const val JOB_ID = 15782790 // FUTO's (disabled) update job uses 15782788
    private const val CHANNEL_ID = "app_updates"
    private const val NOTIFICATION_ID = 4471

    /** Newest build the last check found (0 = not known yet). Screens observe it. */
    val latestBuild = MutableStateFlow(0)

    private fun prefs(context: Context): SharedPreferences? = try {
        // Before the phone's first unlock the app's storage can't be read (the keyboard can run then)
        val userManager = context.getSystemService(Context.USER_SERVICE) as UserManager
        if (!userManager.isUserUnlocked) null
        else context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
    } catch (e: Exception) {
        null
    }

    private fun since(time: Long) = System.currentTimeMillis() - time
    private fun recent(time: Long, window: Long) = since(time) in 0 until window

    /** Saves what a check (automatic or on the update screen) found. */
    fun rememberLatest(context: Context, release: Release) {
        prefs(context)?.edit()?.putInt("latestBuild", release.versionCode)?.putLong("lastCheck", System.currentTimeMillis())?.apply()
        latestBuild.value = release.versionCode
    }

    /** The newer build found by the last check, or null. No network. */
    fun cachedNewerBuild(context: Context): Int? {
        val build = prefs(context)?.getInt("latestBuild", 0) ?: return null
        latestBuild.value = build
        return build.takeIf { it > BuildConfig.VERSION_CODE }
    }

    /**
     * Asks GitHub for the latest release, at most every 6 hours, and returns its build number if it is
     * newer than this one. Never throws. Call it off the main thread. Synchronized so the keyboard
     * opening (onCreate + onStartInputView) doesn't send two requests at once.
     */
    @Synchronized
    fun checkIfDue(context: Context): Int? {
        val p = prefs(context) ?: return null
        if (recent(p.getLong("lastCheck", 0), CHECK_EVERY_MS)) return cachedNewerBuild(context)
        // Saved before trying, so a phone that is offline doesn't retry on every keyboard open
        p.edit().putLong("lastCheck", System.currentTimeMillis()).apply()
        try {
            rememberLatest(context, fetchLatest())
        } catch (e: Throwable) {
            Log.i(TAG, "Automatic update check failed: ${e.message}")
        }
        return cachedNewerBuild(context)
    }

    // ---- Did the update actually install? ----
    sealed interface InstallOutcome {
        data class Installed(val build: Int) : InstallOutcome
        data class NotInstalled(val build: Int) : InstallOutcome
    }

    /**
     * Called just before Android's installer is opened for [build]. Written with commit(), not apply():
     * tapping Update kills this app straight away, and an apply() write was lost then (seen on Android 17),
     * so the new version couldn't say "Updated to build N". Call it off the main thread.
     */
    fun markInstallStarted(context: Context, build: Int) {
        prefs(context)?.edit()?.putInt("pendingBuild", build)?.putLong("pendingAt", System.currentTimeMillis())?.commit()
    }

    /** Forgets the install attempt, so its card isn't shown again. */
    @Volatile private var installedThisRun = false
    @Volatile private var installedSeen = false

    /** "Updated to build N" was acknowledged (OK); don't show it again. */
    fun installedSeen() {
        installedSeen = true
    }

    fun forgetInstallAttempt(context: Context) {
        prefs(context)?.edit()?.remove("pendingBuild")?.remove("pendingAt")?.apply()
    }

    /**
     * After the installer was opened: [InstallOutcome.Installed] once, the first time the app runs as
     * the new build, or [InstallOutcome.NotInstalled] while the old build is still the one running.
     * A failed attempt is forgotten after a day, or once a build newer than it is out (then the
     * normal "Update available" card shows instead). Reads a file, so call it off the main thread.
     */
    fun installOutcome(context: Context): InstallOutcome? {
        // The "Updated" result is kept in memory until OK is tapped: on a fresh start the settings screen
        // recreates itself once, and the first copy used to read (and clear) the file before it vanished.
        if (installedThisRun) return if (installedSeen) null else InstallOutcome.Installed(BuildConfig.VERSION_CODE)
        val p = prefs(context) ?: return null
        val pending = p.getInt("pendingBuild", 0)
        return when {
            pending <= 0 -> null
            BuildConfig.VERSION_CODE >= pending -> {
                forgetInstallAttempt(context)
                installedThisRun = true
                InstallOutcome.Installed(BuildConfig.VERSION_CODE)
            }
            !recent(p.getLong("pendingAt", 0), 24L * 60 * 60 * 1000) || p.getInt("latestBuild", 0) > pending -> {
                forgetInstallAttempt(context)
                null
            }
            else -> InstallOutcome.NotInstalled(pending)
        }
    }

    // ---- "Update available" in the keyboard's suggestion bar ----
    /**
     * The build to announce in the keyboard, or null: at most every 12 hours, and never again once
     * closed with X. Call [markKeyboardNoticeShown] once it is on screen. Off the main thread.
     */
    fun buildForKeyboardNotice(context: Context): Int? {
        val build = checkIfDue(context) ?: return null
        val p = prefs(context) ?: return null
        if (p.getInt("noticeClosedBuild", 0) >= build) return null
        if (recent(p.getLong("noticeShownAt", 0), KEYBOARD_NOTICE_EVERY_MS)) return null
        return build
    }

    fun markKeyboardNoticeShown(context: Context) {
        prefs(context)?.edit()?.putLong("noticeShownAt", System.currentTimeMillis())?.apply()
    }

    fun closeKeyboardNotice(context: Context, build: Int) {
        prefs(context)?.edit()?.putInt("noticeClosedBuild", build)?.apply()
    }

    // ---- Background check with a notification ----
    fun scheduleBackgroundCheck(context: Context) {
        try {
            val scheduler = context.getSystemService(JobScheduler::class.java) ?: return
            if (scheduler.getPendingJob(JOB_ID) != null) return
            scheduler.schedule(
                JobInfo.Builder(JOB_ID, ComponentName(context, SelfUpdateJobService::class.java))
                    .setPeriodic(12L * 60 * 60 * 1000)
                    .setRequiredNetworkType(JobInfo.NETWORK_TYPE_ANY)
                    .setPersisted(true)
                    .build()
            )
        } catch (e: Exception) {
            Log.w(TAG, "Couldn't schedule the update check", e)
        }
    }

    fun canNotify(context: Context): Boolean =
        Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED

    /** Posts "Update available" once per new build, if notifications are allowed. */
    fun notifyIfNew(context: Context) {
        val build = checkIfDue(context) ?: return
        val p = prefs(context) ?: return
        if (p.getInt("notifiedBuild", 0) >= build || !canNotify(context)) return
        val manager = context.getSystemService(NotificationManager::class.java) ?: return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            manager.createNotificationChannel(
                NotificationChannel(CHANNEL_ID, "App updates", NotificationManager.IMPORTANCE_DEFAULT)
            )
        }
        val open = PendingIntent.getActivity(
            context, 0,
            Intent(context, SettingsActivity::class.java)
                .putExtra("navDest", NAV_PATH)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.slate_ic_notification)
            .setContentTitle("${context.getString(R.string.signal_app_name)} update available")
            .setContentText("Build $build is ready. Tap to install it.")
            .setContentIntent(open)
            .setAutoCancel(true)
            .build()
        manager.notify(NOTIFICATION_ID, notification)
        p.edit().putInt("notifiedBuild", build).apply()
    }
}

/** Runs about twice a day while online; see [SelfUpdater.scheduleBackgroundCheck]. */
class SelfUpdateJobService : JobService() {
    private var job: Job? = null

    override fun onStartJob(params: JobParameters?): Boolean {
        job = CoroutineScope(Dispatchers.IO).launch {
            try {
                SelfUpdater.notifyIfNew(applicationContext)
            } finally {
                jobFinished(params, false)
            }
        }
        return true
    }

    override fun onStopJob(params: JobParameters?): Boolean {
        job?.cancel()
        return true
    }
}

/** Small card on the settings home screen: "Update available", "Updated to build N", or "didn't install". */
@Composable
fun SelfUpdateHomeBanner() {
    val context = LocalContext.current
    val navController = LocalNavController.current
    var outcome by remember { mutableStateOf<SelfUpdater.InstallOutcome?>(null) }
    var outcomeHidden by remember { mutableStateOf(false) }
    val latest by SelfUpdater.latestBuild.collectAsState()
    LaunchedEffect(Unit) {
        outcome = withContext(Dispatchers.IO) {
            SelfUpdater.scheduleBackgroundCheck(context) // also set up here, in case the keyboard's try failed
            SelfUpdater.cachedNewerBuild(context)
            SelfUpdater.installOutcome(context)
        }
        withContext(Dispatchers.IO) { SelfUpdater.checkIfDue(context) }
    }
    fun openUpdates() {
        if (navController != null) navController.navigate(SelfUpdater.NAV_PATH)
        else SettingsActivity.openToNavDest(context, SelfUpdater.NAV_PATH)
    }

    val o = outcome
    when {
        o is SelfUpdater.InstallOutcome.NotInstalled && !outcomeHidden -> UpdateCard(
            "The update to build ${o.build} didn't install",
            "You're still on build ${BuildConfig.VERSION_CODE}. Open the update screen to try again.",
            "Open updates",
            dismissLabel = "Dismiss",
            onDismiss = {
                outcomeHidden = true
                SelfUpdater.forgetInstallAttempt(context)
            }
        ) { openUpdates() }

        latest > BuildConfig.VERSION_CODE -> UpdateCard(
            "Update available",
            "Build $latest is ready (you have build ${BuildConfig.VERSION_CODE}).",
            "Update now"
        ) { openUpdates() }

        o is SelfUpdater.InstallOutcome.Installed && !outcomeHidden -> UpdateCard(
            "Updated to build ${o.build}",
            "The update installed. Your settings were kept.",
            "OK"
        ) {
            outcomeHidden = true
            SelfUpdater.installedSeen()
        }
    }
}

/** Slate: the update banner is a coral keycap with ink text and an ink button. */
@Composable
private fun UpdateCard(
    title: String,
    body: String,
    button: String,
    dismissLabel: String? = null,
    onDismiss: () -> Unit = {},
    onClick: () -> Unit,
) {
    val c = slateColors()
    Column(
        Modifier
            .padding(horizontal = SlateMargin)
            .padding(bottom = 15.dp)
            .fillMaxWidth()
            .slateCoralCard(radius = 18.dp)
            .padding(start = 16.dp, end = 14.dp, top = 14.dp, bottom = 14.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold), color = c.onFill)
                Text(body, style = MaterialTheme.typography.bodyMedium, color = c.onFill, modifier = Modifier.padding(top = 2.dp))
            }
            Spacer(Modifier.width(12.dp))
            Box(
                Modifier
                    .slateKeycap(Slate.Ink, Color.Black.copy(alpha = 0.35f), radius = 12.dp, lip = 2.dp)
                    .clickable(role = Role.Button) { onClick() }
                    .padding(horizontal = 14.dp, vertical = 9.dp)
            ) {
                Text(button, style = MaterialTheme.typography.labelLarge, color = Color.White)
            }
        }
        if (dismissLabel != null) {
            SlateTextButton(dismissLabel, onDismiss, Modifier.padding(top = 4.dp).offset(x = (-12).dp), color = c.onFill)
        }
    }
}

private sealed interface UpdateState {
    data object Checking : UpdateState
    data class Failed(val message: String) : UpdateState
    data class UpToDate(val release: SelfUpdater.Release) : UpdateState
    data class Available(val release: SelfUpdater.Release) : UpdateState
    data class Downloading(val release: SelfUpdater.Release, val progress: Float) : UpdateState
    data class ReadyToInstall(val release: SelfUpdater.Release, val apk: File) : UpdateState
}

@Composable
fun SelfUpdateScreen(navController: NavHostController = rememberNavController()) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var state by remember { mutableStateOf<UpdateState>(UpdateState.Checking) }
    var checkCount by remember { mutableStateOf(0) }
    var outcome by remember { mutableStateOf<SelfUpdater.InstallOutcome?>(null) }
    LaunchedEffect(Unit) { outcome = withContext(Dispatchers.IO) { SelfUpdater.installOutcome(context) } }
    var canNotify by remember { mutableStateOf(SelfUpdater.canNotify(context)) }
    val notificationPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        canNotify = it
    }

    LaunchedEffect(checkCount) {
        state = UpdateState.Checking
        state = try {
            val release = withContext(Dispatchers.IO) {
                SelfUpdater.fetchLatest().also { SelfUpdater.rememberLatest(context, it) }
            }
            if (release.isNewer()) {
                UpdateState.Available(release)
            } else {
                withContext(Dispatchers.IO) { SelfUpdater.clearDownloads(context) }
                UpdateState.UpToDate(release)
            }
        } catch (e: Throwable) {
            UpdateState.Failed(e.message ?: e.javaClass.simpleName)
        }
    }

    fun openInstaller(release: SelfUpdater.Release, apk: File) {
        state = try {
            SelfUpdater.openInstaller(context, apk) // the install attempt was saved when the download finished
            UpdateState.ReadyToInstall(release, apk)
        } catch (e: Throwable) {
            UpdateState.Failed("Couldn't open Android's installer: ${e.message ?: e.javaClass.simpleName}")
        }
    }

    fun install(release: SelfUpdater.Release) {
        if (!SelfUpdater.canInstall(context)) {
            SelfUpdater.openInstallPermissionSettings(context)
            return
        }
        scope.launch {
            state = UpdateState.Downloading(release, 0f)
            try {
                val apk = withContext(Dispatchers.IO) {
                    SelfUpdater.download(context, release) { p ->
                        scope.launch { if (state is UpdateState.Downloading) state = UpdateState.Downloading(release, p) }
                    }.also { SelfUpdater.markInstallStarted(context, release.versionCode) }
                }
                openInstaller(release, apk)
            } catch (e: Throwable) {
                state = UpdateState.Failed(e.message ?: e.javaClass.simpleName)
            }
        }
    }

    val c = slateColors()
    ScrollableList {
        ScreenTitle("Check for updates", showBack = true, navController)
        when (val o = outcome) {
            is SelfUpdater.InstallOutcome.Installed -> UpdateCard(
                "Updated to build ${o.build}",
                "The update installed. Your settings were kept.",
                "Check again"
            ) { checkCount++ }
            is SelfUpdater.InstallOutcome.NotInstalled -> UpdateCard(
                "The update to build ${o.build} didn't install",
                "This phone is still on build ${BuildConfig.VERSION_CODE}. Tap \"Download and install\" below, " +
                    "then tap Update in Android's installer and wait until it finishes. If the installer " +
                    "shows an error, take a screenshot of it.",
                "Check again"
            ) { checkCount++ }
            null -> {}
        }
        SlateCardBox(Modifier.padding(horizontal = SlateMargin), contentPadding = PaddingValues(16.dp)) {
            Text("Installed", style = slateRowSubtitle(), color = c.sub)
            Text("${BuildConfig.VERSION_NAME} (build ${BuildConfig.VERSION_CODE})", style = slateRowTitle(), color = c.text)

            val body = Modifier.padding(top = 14.dp)
            val bar = Modifier.fillMaxWidth().padding(top = 10.dp)
            when (val s = state) {
                UpdateState.Checking -> {
                    Text("Checking GitHub for a new version…", body, style = slateBodyStyle(), color = c.text)
                    LinearProgressIndicator(bar, color = c.fill, trackColor = c.track)
                }
                is UpdateState.Failed -> {
                    Text("Couldn't update: ${s.message}", body, style = slateBodyStyle(), color = c.text)
                    SlateButton("Try again", { checkCount++ }, Modifier.padding(top = 12.dp))
                }
                is UpdateState.UpToDate -> {
                    Text("You're up to date. Latest: ${s.release.versionName} (build ${s.release.versionCode})",
                        body, style = slateBodyStyle(), color = c.text)
                    Row(Modifier.padding(top = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                        SlateButton("Check again", { checkCount++ }, secondary = true, onCard = true)
                        Spacer(Modifier.width(8.dp))
                        // Repairs a broken install, and lets the install path be tested on an up-to-date phone
                        SlateTextButton("Reinstall this version", { install(s.release) })
                    }
                }
                is UpdateState.Available -> {
                    Text("New version: ${s.release.versionName} (build ${s.release.versionCode}), " +
                        "${s.release.apkSize / (1024 * 1024)} MB", body, style = slateBodyStyle(), color = c.text)
                    if (s.release.notes.isNotBlank()) {
                        Text(s.release.notes, Modifier.padding(top = 8.dp), style = slateRowSubtitle(), color = c.sub)
                    }
                    SlateButton("Download and install", { install(s.release) }, Modifier.padding(top = 14.dp))
                    if (!SelfUpdater.canInstall(context)) {
                        Text("The first time, Android asks you to allow this app to install updates. " +
                            "Switch it on, come back, and tap the button again.", Modifier.padding(top = 10.dp),
                            style = slateRowSubtitle(), color = c.sub)
                    }
                }
                is UpdateState.Downloading -> {
                    Text("Downloading… ${(s.progress * 100).toInt()}%", body, style = slateBodyStyle(), color = c.text)
                    LinearProgressIndicator(progress = { s.progress }, modifier = bar, color = c.fill, trackColor = c.track)
                }
                is UpdateState.ReadyToInstall -> {
                    Text("Downloaded. Android's installer asks \"Do you want to update this app?\": tap Update. " +
                        "This app then closes and the new version is installed (that's normal). " +
                        "If you see an error there, send a screenshot of it.", body, style = slateBodyStyle(), color = c.text)
                    SlateButton("Open installer again", { openInstaller(s.release, s.apk) }, Modifier.padding(top = 14.dp))
                }
            }
        }
        if (!canNotify && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            Spacer(Modifier.height(6.dp))
            SlateCardBox(Modifier.padding(horizontal = SlateMargin), contentPadding = PaddingValues(16.dp)) {
                Text("Get a notification when a new version is out", style = slateRowTitle(), color = c.text)
                SlateButton(
                    "Turn on update notifications",
                    { notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS) },
                    Modifier.padding(top = 12.dp),
                    secondary = true,
                    onCard = true
                )
            }
        }
        Spacer(Modifier.height(6.dp))
        Tip("The app checks for new versions by itself a few times a day and shows \"Update available\" " +
            "in the keyboard's suggestion bar" + (if (canNotify) " and as a notification" else "") + ". " +
            "Updates come from github.com/${SelfUpdater.REPO}/releases. Your settings, personal dictionary " +
            "and imported language model are kept.")
        Spacer(Modifier.height(24.dp))
    }
}
