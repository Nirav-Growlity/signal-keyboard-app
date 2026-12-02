package org.futo.inputmethod.latin.uix.settings.pages

// Signal Keyboard (personal modification of FUTO Keyboard):
// in-app updates from this fork's GitHub releases. Only the `signal` build flavor
// has the INTERNET / REQUEST_INSTALL_PACKAGES permissions (java/signal/AndroidManifest.xml),
// and only this screen uses the network, when it is opened.

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import android.util.Log
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.futo.inputmethod.latin.BuildConfig
import org.futo.inputmethod.latin.uix.settings.ScreenTitle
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

    LaunchedEffect(checkCount) {
        state = UpdateState.Checking
        state = try {
            val release = withContext(Dispatchers.IO) { SelfUpdater.fetchLatest() }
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
            SelfUpdater.openInstaller(context, apk)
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
                    }
                }
                openInstaller(release, apk)
            } catch (e: Throwable) {
                state = UpdateState.Failed(e.message ?: e.javaClass.simpleName)
            }
        }
    }

    ScrollableList {
        ScreenTitle("Check for updates", showBack = true, navController)
        Column(Modifier.fillMaxWidth().padding(16.dp)) {
            Text("Installed: ${BuildConfig.VERSION_NAME} (build ${BuildConfig.VERSION_CODE})")

            when (val s = state) {
                UpdateState.Checking -> {
                    Text("Checking GitHub for a new version…", Modifier.padding(top = 12.dp))
                    LinearProgressIndicator(Modifier.fillMaxWidth().padding(top = 8.dp))
                }
                is UpdateState.Failed -> {
                    Text("Couldn't update: ${s.message}", Modifier.padding(top = 12.dp))
                    Button(onClick = { checkCount++ }, Modifier.padding(top = 8.dp)) { Text("Try again") }
                }
                is UpdateState.UpToDate -> {
                    Text("You're up to date. Latest: ${s.release.versionName} (build ${s.release.versionCode})",
                        Modifier.padding(top = 12.dp))
                    Button(onClick = { checkCount++ }, Modifier.padding(top = 8.dp)) { Text("Check again") }
                    // Repairs a broken install, and lets the install path be tested on an up-to-date phone
                    TextButton(onClick = { install(s.release) }, Modifier.padding(top = 4.dp)) {
                        Text("Reinstall this version")
                    }
                }
                is UpdateState.Available -> {
                    Text("New version: ${s.release.versionName} (build ${s.release.versionCode}), " +
                        "${s.release.apkSize / (1024 * 1024)} MB", Modifier.padding(top = 12.dp))
                    if (s.release.notes.isNotBlank()) {
                        Text(s.release.notes, Modifier.padding(top = 8.dp))
                    }
                    Button(onClick = { install(s.release) }, Modifier.padding(top = 12.dp)) {
                        Text("Download and install")
                    }
                    if (!SelfUpdater.canInstall(context)) {
                        Text("The first time, Android asks you to allow this app to install updates. " +
                            "Switch it on, come back, and tap the button again.", Modifier.padding(top = 8.dp))
                    }
                }
                is UpdateState.Downloading -> {
                    Text("Downloading… ${(s.progress * 100).toInt()}%", Modifier.padding(top = 12.dp))
                    LinearProgressIndicator(progress = { s.progress }, modifier = Modifier.fillMaxWidth().padding(top = 8.dp))
                }
                is UpdateState.ReadyToInstall -> {
                    Text("Downloaded. Android's installer asks \"Do you want to update this app?\": tap Update. " +
                        "This app then closes and the new version is installed (that's normal). " +
                        "If you see an error there, send a screenshot of it.", Modifier.padding(top = 12.dp))
                    Button(onClick = { openInstaller(s.release, s.apk) }, Modifier.padding(top = 12.dp)) {
                        Text("Open installer again")
                    }
                }
            }
        }
        Tip("Updates come from github.com/${SelfUpdater.REPO}/releases. Your settings, personal dictionary " +
            "and imported language model are kept.")
    }
}
