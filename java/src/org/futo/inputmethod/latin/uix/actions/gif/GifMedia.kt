package org.futo.inputmethod.latin.uix.actions.gif

// Signal Keyboard: image loading and sending for the GIF & sticker panel.
// - one Coil ImageLoader for the whole process (small memory cache, disk cache in cacheDir/coil);
// - picked GIFs/stickers are downloaded to cacheDir/media/ and handed to the app through the
//   existing FileProvider (authority <applicationId>.updates, signal flavor) with commitContent.

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Build
import androidx.core.content.FileProvider
import coil3.ImageLoader
import coil3.disk.DiskCache
import coil3.gif.AnimatedImageDecoder
import coil3.gif.GifDecoder
import coil3.memory.MemoryCache
import coil3.network.okhttp.OkHttpNetworkFetcherFactory
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okio.Path.Companion.toOkioPath
import org.futo.inputmethod.latin.uix.KeyboardManagerForAction
import java.io.File
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

object GifImageLoader {
    @Volatile
    private var loader: ImageLoader? = null

    fun get(context: Context): ImageLoader {
        loader?.let { return it }
        return synchronized(this) {
            loader ?: build(context.applicationContext).also { loader = it }
        }
    }

    /** The IME process lives long: drop decoded previews when the panel closes. */
    fun trimMemory() {
        loader?.memoryCache?.clear()
    }

    private fun build(context: Context): ImageLoader =
        ImageLoader.Builder(context)
            .memoryCache {
                MemoryCache.Builder().maxSizePercent(context, 0.12).build()
            }
            .diskCache {
                DiskCache.Builder()
                    .directory(File(context.cacheDir, "coil").toOkioPath())
                    .maxSizeBytes(64L * 1024 * 1024)
                    .build()
            }
            .components {
                add(OkHttpNetworkFetcherFactory())
                if (Build.VERSION.SDK_INT >= 28) {
                    add(AnimatedImageDecoder.Factory())
                } else {
                    add(GifDecoder.Factory())
                }
            }
            .build()
}

/** A file the user picked, with the URL to fetch it from and its type. */
data class MediaChoice(val url: String, val mime: String, val fileName: String, val convertToPng: Boolean = false)

sealed interface SendResult {
    data object Sent : SendResult
    data object Rejected : SendResult
    data class Failed(val message: String) : SendResult
}

object GifMedia {
    private const val MAX_BYTES = 20L * 1024 * 1024
    private const val MAX_AGE_MS = 24L * 60 * 60 * 1000

    val ImageMimes = listOf("image/gif", "image/webp", "image/png")

    fun mediaDir(context: Context) = File(context.cacheDir, "media")

    /** Accepted image types of the app being typed in, in the given order of preference. */
    fun acceptedMimes(manager: KeyboardManagerForAction, preference: List<String>): List<String> =
        preference.filter { manager.appSupportsImageInsertion(it, true) }

    /** Previews: animated WebP needs API 28 (AnimatedImageDecoder); older devices get the GIF. */
    val previewFormats: List<String>
        get() = if (Build.VERSION.SDK_INT >= 28) listOf("webp", "gif", "jpg") else listOf("gif", "jpg", "webp")

    suspend fun deleteOldFiles(context: Context) = withContext(Dispatchers.IO) {
        val now = System.currentTimeMillis()
        mediaDir(context).listFiles()?.forEach {
            if (now - it.lastModified() > MAX_AGE_MS) it.delete()
        }
    }

    private fun safeName(name: String) = name.replace(Regex("[^A-Za-z0-9._-]"), "_").take(120)

    private fun download(url: String, target: File) {
        val tmp = File(target.parentFile, target.name + ".part")
        val conn = URL(url).openConnection() as HttpURLConnection
        try {
            conn.connectTimeout = 10_000
            conn.readTimeout = 20_000
            val code = conn.responseCode
            if (code !in 200..299) throw IOException("HTTP $code")
            conn.inputStream.use { input ->
                tmp.outputStream().use { output ->
                    val buf = ByteArray(32 * 1024)
                    var total = 0L
                    while (true) {
                        val n = input.read(buf)
                        if (n < 0) break
                        total += n
                        if (total > MAX_BYTES) throw IOException("File too large")
                        output.write(buf, 0, n)
                    }
                }
            }
            if (!tmp.renameTo(target)) throw IOException("rename failed")
        } finally {
            conn.disconnect()
            tmp.delete()
        }
    }

    private fun toPng(source: File, target: File) {
        val bitmap = BitmapFactory.decodeFile(source.path) ?: throw IOException("decode failed")
        try {
            target.outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
        } finally {
            bitmap.recycle()
        }
    }

    /** Downloads [choice] (or reuses an earlier download) and returns a content:// URI for it. */
    private suspend fun prepare(context: Context, choice: MediaChoice): Uri = withContext(Dispatchers.IO) {
        val dir = mediaDir(context).apply { mkdirs() }
        val target = File(dir, safeName(choice.fileName))
        if (!target.exists() || target.length() == 0L) {
            if (choice.convertToPng) {
                val raw = File(dir, safeName(choice.fileName) + ".src")
                try {
                    download(choice.url, raw)
                    toPng(raw, target)
                } finally {
                    raw.delete()
                }
            } else {
                download(choice.url, target)
            }
        } else {
            target.setLastModified(System.currentTimeMillis())
        }
        FileProvider.getUriForFile(context, context.packageName + ".updates", target)
    }

    /** Must be called on the main thread; downloads off it, then commits to the app. */
    suspend fun send(manager: KeyboardManagerForAction, choice: MediaChoice): SendResult {
        val context = manager.getContext()
        val uri = try {
            prepare(context, choice)
        } catch (e: IllegalArgumentException) {
            return SendResult.Failed("Sharing images isn't available in this build.")
        } catch (e: Exception) {
            return SendResult.Failed("Couldn't download it. Check your connection and try again.")
        }
        return if (manager.typeUri(uri, listOf(choice.mime), true)) SendResult.Sent else SendResult.Rejected
    }
}
