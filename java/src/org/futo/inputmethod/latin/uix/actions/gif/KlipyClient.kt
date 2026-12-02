package org.futo.inputmethod.latin.uix.actions.gif

// Signal Keyboard: minimal client for the KLIPY GIF/sticker API (https://docs.klipy.com).
// Request URLs contain the user's API key, so they are never logged.

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.util.Locale

enum class KlipyKind(val path: String) { Gifs("gifs"), Stickers("stickers") }

data class KlipyMedia(val url: String, val width: Int, val height: Int)

data class KlipyItem(
    val id: String,
    val title: String,
    /** size (hd, md, sm, xs) -> format (gif, webp, jpg, png, ...) -> file */
    val files: Map<String, Map<String, KlipyMedia>>
) {
    fun find(sizes: List<String>, formats: List<String>): Pair<String, KlipyMedia>? {
        for (format in formats) {
            for (size in sizes) {
                files[size]?.get(format)?.let { return format to it }
            }
        }
        return null
    }
}

data class KlipyPage(val items: List<KlipyItem>, val hasNext: Boolean)

class KlipyException(message: String) : Exception(message)

object KlipyClient {
    private const val BASE = "https://api.klipy.com/api/v1/"
    const val PER_PAGE = 24

    private fun enc(s: String) = URLEncoder.encode(s, "UTF-8")

    suspend fun fetch(
        apiKey: String,
        kind: KlipyKind,
        query: String,
        page: Int,
        customerId: String,
        contentFilter: String
    ): KlipyPage = withContext(Dispatchers.IO) {
        val endpoint = if (query.isBlank()) "trending" else "search"
        val params = buildList {
            add("page=$page")
            add("per_page=$PER_PAGE")
            if (query.isNotBlank()) add("q=" + enc(query.trim()))
            if (customerId.isNotEmpty()) add("customer_id=" + enc(customerId))
            Locale.getDefault().country.takeIf { it.length == 2 }?.let { add("locale=" + it.lowercase(Locale.ROOT)) }
            add("content_filter=" + enc(contentFilter))
        }
        val url = URL(BASE + enc(apiKey) + "/" + kind.path + "/" + endpoint + "?" + params.joinToString("&"))

        val conn = url.openConnection() as HttpURLConnection
        try {
            conn.connectTimeout = 10_000
            conn.readTimeout = 15_000
            conn.setRequestProperty("Accept", "application/json")
            val code = try {
                conn.responseCode
            } catch (e: IOException) {
                throw KlipyException("No connection. Check your internet and try again.")
            }
            when {
                code == 401 || code == 403 -> throw KlipyException("KLIPY rejected the API key. Check it in Settings → GIFs & stickers.")
                code == 429 -> throw KlipyException("Too many requests to KLIPY. Wait a moment and try again.")
                code !in 200..299 -> throw KlipyException("KLIPY returned an error (HTTP $code). Try again.")
            }
            val body = try {
                conn.inputStream.bufferedReader().use { it.readText() }
            } catch (e: IOException) {
                throw KlipyException("The connection was interrupted. Try again.")
            }
            parse(body)
        } finally {
            conn.disconnect()
        }
    }

    internal fun parse(body: String): KlipyPage {
        val root = try {
            JSONObject(body)
        } catch (e: Exception) {
            throw KlipyException("KLIPY sent an unexpected answer. Try again.")
        }
        if (root.has("result") && !root.optBoolean("result", true)) {
            throw KlipyException(root.optString("message").ifBlank { "KLIPY returned an error. Check your API key." })
        }
        val data = root.optJSONObject("data") ?: return KlipyPage(emptyList(), false)
        val array = data.optJSONArray("data") ?: return KlipyPage(emptyList(), false)

        val items = ArrayList<KlipyItem>(array.length())
        for (i in 0 until array.length()) {
            val obj = array.optJSONObject(i) ?: continue
            if (obj.optString("type") == "ad") continue
            val file = obj.optJSONObject("file") ?: continue
            val files = HashMap<String, Map<String, KlipyMedia>>()
            for (size in file.keys()) {
                val formats = file.optJSONObject(size) ?: continue
                val map = HashMap<String, KlipyMedia>()
                for (format in formats.keys()) {
                    val m = formats.optJSONObject(format) ?: continue
                    val u = m.optString("url")
                    if (!u.startsWith("https://")) continue
                    map[format] = KlipyMedia(u, m.optInt("width"), m.optInt("height"))
                }
                if (map.isNotEmpty()) files[size] = map
            }
            if (files.isEmpty()) continue
            val id = obj.opt("id")?.toString()?.takeIf { it.isNotBlank() && it != "null" }
                ?: obj.optString("slug").takeIf { it.isNotBlank() }
                ?: files.values.first().values.first().url
            items.add(KlipyItem(id = id, title = obj.optString("title"), files = files))
        }
        return KlipyPage(items, data.optBoolean("has_next", items.isNotEmpty()))
    }
}
