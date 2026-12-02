package org.futo.inputmethod.latin.uix.actions.gif

// Signal Keyboard: Emoji Kitchen combinations, read from assets/emoji_kitchen.bin
// (made by tools/emoji-kitchen/build_emoji_kitchen.py; format documented there).

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.DataInputStream

class EmojiKitchenData(
    /** Codepoint ids like "1f642-200d-2195-fe0f", in Gboard order */
    val ids: Array<String>,
    /** The emoji characters for [ids] */
    val emojis: Array<String>,
    private val dates: Array<String>,
    private val left: CharArray,
    private val right: CharArray,
    private val date: ByteArray,
) {
    data class Combination(val other: Int, val left: Int, val right: Int, val url: String)

    fun combinationsFor(index: Int): List<Combination> {
        val result = ArrayList<Combination>()
        for (i in left.indices) {
            val l = left[i].code
            val r = right[i].code
            if (l == index || r == index) {
                val other = if (l == index) r else l
                result.add(Combination(other, l, r, url(dates[date[i].toInt() and 0xFF], ids[l], ids[r])))
            }
        }
        result.sortBy { it.other }
        return result
    }

    companion object {
        const val ASSET = "emoji_kitchen.bin"

        private val mutex = Mutex()
        @Volatile
        private var cached: EmojiKitchenData? = null

        fun url(date: String, left: String, right: String): String {
            val l = left.replace("-", "-u")
            val r = right.replace("-", "-u")
            return "https://www.gstatic.com/android/keyboard/emojikitchen/$date/u$l/u${l}_u$r.png"
        }

        fun idToEmoji(id: String): String = buildString {
            id.split("-").forEach { part ->
                part.toIntOrNull(16)?.let { appendCodePoint(it) }
            }
        }

        /** Loads the asset once, off the main thread. Null if this build has no asset. */
        suspend fun load(context: Context): EmojiKitchenData? {
            cached?.let { return it }
            return mutex.withLock {
                cached ?: withContext(Dispatchers.IO) {
                    try {
                        read(context)
                    } catch (e: Exception) {
                        null
                    }
                }?.also { cached = it }
            }
        }

        private fun read(context: Context): EmojiKitchenData =
            DataInputStream(context.assets.open(ASSET).buffered(64 * 1024)).use { input ->
                val magic = ByteArray(4).also { input.readFully(it) }
                require(String(magic, Charsets.US_ASCII) == "EKC1") { "bad magic" }

                val emojiCount = input.readUnsignedShort()
                val ids = Array(emojiCount) {
                    val len = input.readUnsignedByte()
                    String(ByteArray(len).also { b -> input.readFully(b) }, Charsets.US_ASCII)
                }
                val dateCount = input.readUnsignedByte()
                val dates = Array(dateCount) {
                    String(ByteArray(8).also { b -> input.readFully(b) }, Charsets.US_ASCII)
                }
                val pairCount = input.readInt()
                val left = CharArray(pairCount)
                val right = CharArray(pairCount)
                val date = ByteArray(pairCount)
                for (i in 0 until pairCount) {
                    left[i] = input.readChar()
                    right[i] = input.readChar()
                    date[i] = input.readByte()
                }
                EmojiKitchenData(ids, Array(emojiCount) { idToEmoji(ids[it]) }, dates, left, right, date)
            }
    }
}
