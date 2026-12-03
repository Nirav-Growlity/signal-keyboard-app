package org.futo.inputmethod.latin.uix.actions.gif

// Signal Keyboard: Gboard-style GIF / sticker / Emoji Kitchen panel.
// GIFs and stickers come from KLIPY (the user's own free API key), Emoji Kitchen stickers from
// Google's gstatic CDN. Nothing goes online until the panel is opened. Picked images are sent with
// commitContent, so it works in every app that accepts images.

import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.staggeredgrid.LazyVerticalStaggeredGrid
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridCells
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridItemSpan
import androidx.compose.foundation.lazy.staggeredgrid.items
import androidx.compose.foundation.lazy.staggeredgrid.rememberLazyStaggeredGridState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.futo.inputmethod.latin.R
import org.futo.inputmethod.latin.common.Constants
import org.futo.inputmethod.latin.uix.Action
import org.futo.inputmethod.latin.uix.ActionHeaderSearch
import org.futo.inputmethod.latin.uix.ActionWindow
import org.futo.inputmethod.latin.uix.CloseResult
import org.futo.inputmethod.latin.uix.KeyboardManagerForAction
import org.futo.inputmethod.latin.uix.LocalKeyboardScheme
import org.futo.inputmethod.latin.uix.getSetting
import org.futo.inputmethod.latin.uix.isDirectBootUnlocked
import org.futo.inputmethod.latin.uix.settings.SettingsActivity
import org.futo.inputmethod.latin.uix.settings.useDataStoreValue
import org.futo.inputmethod.latin.uix.settings.slateEnterFrom

private enum class PanelTab(val label: String) {
    Gifs("GIFs"),
    Stickers("Stickers"),
    Kitchen("Emoji Kitchen"),
}

private const val NO_IMAGE_APP = "This app doesn't accept GIFs or stickers."

/** One scrolling list of KLIPY results (trending or a search), loaded page by page. */
private class KlipyFeed(
    val kind: KlipyKind,
    private val scope: CoroutineScope,
    private val context: Context,
) {
    val items = mutableStateListOf<KlipyItem>()
    var loading by mutableStateOf(false)
    var error by mutableStateOf<String?>(null)
    var hasNext by mutableStateOf(true)
    var query: String? = null
        private set

    private var apiKey = ""
    private var page = 0
    private var generation = 0
    private val seen = HashSet<String>()

    fun setQuery(q: String, key: String) {
        if (q == query && key == apiKey && (items.isNotEmpty() || loading || error != null)) return
        generation++
        query = q
        apiKey = key
        page = 0
        hasNext = true
        items.clear()
        seen.clear()
        error = null
        loading = false
        loadMore()
    }

    fun retry() {
        error = null
        loadMore()
    }

    fun loadMore() {
        val q = query ?: return
        if (loading || !hasNext || error != null || apiKey.isEmpty()) return
        loading = true
        val gen = generation
        val nextPage = page + 1
        val key = apiKey
        scope.launch {
            try {
                val customerId = GifStickerSettings.customerId(context)
                val filter = context.getSetting(GifStickerSettings.KlipyContentFilter)
                    .takeIf { it in GifStickerSettings.ContentFilterOptions } ?: "medium"
                val result = KlipyClient.fetch(key, kind, q, nextPage, customerId, filter)
                if (gen != generation) return@launch
                page = nextPage
                result.items.forEach { if (seen.add(it.id)) items.add(it) }
                hasNext = result.hasNext && result.items.isNotEmpty()
            } catch (e: CancellationException) {
                throw e
            } catch (e: KlipyException) {
                if (gen == generation) error = e.message
            } catch (e: Exception) {
                if (gen == generation) error = "Something went wrong. Try again."
            } finally {
                if (gen == generation) loading = false
            }
        }
    }
}

private class GifStickerWindow(private val manager: KeyboardManagerForAction) : ActionWindow() {
    private val context = manager.getContext()
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private val tab = mutableStateOf(PanelTab.Gifs)
    private val searchText = mutableStateOf("")
    private val searching = mutableStateOf(false)
    private val notice = mutableStateOf<String?>(null)
    private val sendingKey = mutableStateOf<String?>(null)
    private val kitchenSelected = mutableStateOf<Int?>(null)
    /** Set by the Kitchen back button so the emoji list slides back in from the left. */
    private var kitchenReturning = false
    /** The tab drawn last, so a new tab slides in from the side it sits on. */
    private var shownTab: PanelTab? = null

    private val gifFeed = KlipyFeed(KlipyKind.Gifs, scope, context)
    private val stickerFeed = KlipyFeed(KlipyKind.Stickers, scope, context)

    init {
        if (context.isDirectBootUnlocked) {
            scope.launch {
                try {
                    GifMedia.deleteOldFiles(context)
                } catch (_: Exception) {
                }
            }
        }
    }

    private fun feedFor(t: PanelTab) = if (t == PanelTab.Stickers) stickerFeed else gifFeed

    override fun close(): CloseResult {
        scope.cancel()
        GifImageLoader.trimMemory()
        return CloseResult.Default
    }

    @Composable
    override fun windowName(): String = stringResource(R.string.action_gif_sticker_title)

    private fun openSettings() {
        if (context.isDirectBootUnlocked && !manager.isDeviceLocked()) {
            SettingsActivity.openToNavDest(context, GifStickerSettings.NAV_PATH)
            manager.closeActionWindow()
        } else {
            notice.value = "Unlock your device to open settings."
        }
    }

    private fun stopSearch() {
        searching.value = false
        searchText.value = ""
        manager.forceActionWindowAboveKeyboard(false)
    }

    private fun send(key: String, choice: MediaChoice?) {
        if (sendingKey.value != null) return
        if (choice == null) {
            notice.value = NO_IMAGE_APP
            return
        }
        notice.value = null
        sendingKey.value = key
        scope.launch {
            try {
                when (val result = GifMedia.send(manager, choice)) {
                    is SendResult.Failed -> notice.value = result.message
                    else -> {}
                }
            } finally {
                sendingKey.value = null
            }
        }
    }

    private fun choiceFor(item: KlipyItem, kind: KlipyKind): MediaChoice? {
        val preference = if (kind == KlipyKind.Gifs) {
            listOf("image/gif", "image/webp", "image/png")
        } else {
            listOf("image/webp", "image/gif", "image/png")
        }
        val sizes = listOf("md", "sm", "hd", "xs")
        val prefix = "klipy_${kind.path}_${item.id}"
        for (mime in GifMedia.acceptedMimes(manager, preference)) {
            val choice = when (mime) {
                "image/gif" -> item.find(sizes, listOf("gif"))?.let {
                    MediaChoice(it.second.url, mime, "${prefix}_${it.second.url.hashCode().toUInt()}.gif")
                }
                "image/webp" -> item.find(sizes, listOf("webp"))?.let {
                    MediaChoice(it.second.url, mime, "${prefix}_${it.second.url.hashCode().toUInt()}.webp")
                }
                "image/png" -> item.find(sizes, listOf("png"))?.let {
                    MediaChoice(it.second.url, mime, "${prefix}_${it.second.url.hashCode().toUInt()}.png")
                } ?: item.find(sizes, listOf("webp", "gif", "jpg"))?.let {
                    MediaChoice(it.second.url, mime, "${prefix}_${it.second.url.hashCode().toUInt()}_c.png", convertToPng = true)
                }
                else -> null
            }
            if (choice != null) return choice
        }
        return null
    }

    @Composable
    override fun WindowTitleBar(rowScope: RowScope) {
        val apiKey = GifStickerSettings.effectiveKey(useDataStoreValue(GifStickerSettings.KlipyApiKey))
        with(rowScope) {
            if (searching.value && tab.value != PanelTab.Kitchen) {
                ActionHeaderSearch(
                    searchText, Modifier.weight(1.0f),
                    placeholder = if (tab.value == PanelTab.Gifs) "Search KLIPY GIFs" else "Search KLIPY stickers"
                )
                IconButton(onClick = { stopSearch() }) {
                    Icon(painterResource(R.drawable.close), contentDescription = "Close search")
                }
            } else {
                Text(windowName(), modifier = Modifier.align(Alignment.CenterVertically))
                Spacer(modifier = Modifier.weight(1.0f))
                if (tab.value != PanelTab.Kitchen && apiKey.isNotEmpty() && context.isDirectBootUnlocked) {
                    IconButton(onClick = { searching.value = true }) {
                        Icon(Icons.Default.Search, contentDescription = "Search")
                    }
                }
                IconButton(onClick = { openSettings() }) {
                    Icon(Icons.Default.Settings, contentDescription = "GIF & sticker settings")
                }
            }
        }
    }

    @Composable
    override fun WindowContents(keyboardShown: Boolean) {
        val apiKey = GifStickerSettings.effectiveKey(useDataStoreValue(GifStickerSettings.KlipyApiKey))
        val unlocked = context.isDirectBootUnlocked
        val acceptsImages = remember {
            GifMedia.acceptedMimes(manager, GifMedia.ImageMimes).isNotEmpty()
        }

        // Trending when the query is empty; searches are debounced.
        val currentTab = tab.value
        val query = if (searching.value) searchText.value.trim() else ""
        LaunchedEffect(currentTab, query, apiKey) {
            if (currentTab == PanelTab.Kitchen || apiKey.isEmpty() || !unlocked) return@LaunchedEffect
            val feed = feedFor(currentTab)
            if (feed.query != null && feed.query != query) delay(350)
            feed.setQuery(query, apiKey)
        }

        Column(Modifier.fillMaxSize()) {
            // Slate: pill tabs with a coral selected state (the plain tabs had no indicator)
            org.futo.inputmethod.latin.uix.SlatePillTabs(
                labels = PanelTab.entries.map { it.label },
                selected = currentTab.ordinal,
                onSelect = { i ->
                    val t = PanelTab.entries[i]
                    if (t == PanelTab.Kitchen && searching.value) stopSearch()
                    tab.value = t
                    notice.value = null
                }
            )

            val message = notice.value ?: if (!acceptsImages) "$NO_IMAGE_APP You can still look around." else null
            if (message != null) {
                Text(
                    message,
                    style = MaterialTheme.typography.bodySmall,
                    textAlign = TextAlign.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { notice.value = null }
                        .padding(8.dp, 4.dp)
                )
            }

            val fromTab = shownTab
            shownTab = currentTab
            Box(
                Modifier.fillMaxWidth().weight(1.0f).slateEnterFrom(
                    currentTab,
                    fromEnd = fromTab == null || currentTab.ordinal > fromTab.ordinal,
                    enabled = fromTab != null && fromTab != currentTab
                )
            ) {
                when {
                    currentTab == PanelTab.Kitchen -> KitchenTab()
                    !unlocked -> CenteredMessage("Unlock your device to use GIFs and stickers.")
                    apiKey.isEmpty() -> MissingKey()
                    else -> key(currentTab) { KlipyGrid(feedFor(currentTab)) }
                }
            }

            if (currentTab != PanelTab.Kitchen) {
                Text(
                    "Powered by KLIPY",
                    style = MaterialTheme.typography.labelSmall,
                    textAlign = TextAlign.End,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(8.dp, 2.dp)
                )
            }
        }
    }

    @Composable
    private fun CenteredMessage(text: String, action: String? = null, onAction: (() -> Unit)? = null) {
        Column(
            Modifier.fillMaxSize().padding(16.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(text, textAlign = TextAlign.Center)
            if (action != null && onAction != null) {
                TextButton(onClick = onAction) { Text(action) }
            }
        }
    }

    @Composable
    private fun MissingKey() {
        Column(
            Modifier.fillMaxSize().padding(16.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text("Add your free Klipy key", style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(4.dp))
            Text(
                "GIFs and stickers come from KLIPY. Get a free API key and paste it in settings. " +
                    "Emoji Kitchen works without a key.",
                style = MaterialTheme.typography.bodySmall,
                textAlign = TextAlign.Center
            )
            Spacer(Modifier.height(8.dp))
            Button(onClick = { openSettings() }) { Text("Open settings") }
        }
    }

    @Composable
    private fun KlipyGrid(feed: KlipyFeed) {
        val view = LocalView.current
        val loader = GifImageLoader.get(LocalContext.current)
        val gridState = rememberLazyStaggeredGridState()
        val isGifs = feed.kind == KlipyKind.Gifs

        val nearEnd by remember {
            derivedStateOf {
                val info = gridState.layoutInfo
                val last = info.visibleItemsInfo.lastOrNull()?.index ?: 0
                info.totalItemsCount > 0 && last >= info.totalItemsCount - 8
            }
        }
        LaunchedEffect(nearEnd, feed.items.size) {
            if (nearEnd) feed.loadMore()
        }

        LazyVerticalStaggeredGrid(
            columns = StaggeredGridCells.Adaptive(if (isGifs) 110.dp else 84.dp),
            state = gridState,
            contentPadding = PaddingValues(4.dp),
            verticalItemSpacing = 4.dp,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            modifier = Modifier.fillMaxSize()
        ) {
            items(feed.items, key = { it.id }) { item ->
                val preview = item.find(listOf("sm", "xs", "md"), GifMedia.previewFormats)?.second
                val ratio = preview?.let {
                    if (it.width > 0 && it.height > 0) (it.width.toFloat() / it.height).coerceIn(0.5f, 2.5f) else 1f
                } ?: 1f
                val tileKey = "${feed.kind.path}:${item.id}"
                Box(
                    Modifier
                        .fillMaxWidth()
                        .aspectRatio(ratio)
                        .clip(RoundedCornerShape(8.dp))
                        .background(if (isGifs) LocalKeyboardScheme.current.keyboardContainer else androidx.compose.ui.graphics.Color.Transparent)
                        .clickable {
                            manager.performHapticAndAudioFeedback(Constants.CODE_OUTPUT_TEXT, view)
                            send(tileKey, choiceFor(item, feed.kind))
                        }
                ) {
                    if (preview != null) {
                        AsyncImage(
                            model = preview.url,
                            contentDescription = item.title.ifBlank { null },
                            imageLoader = loader,
                            contentScale = if (isGifs) ContentScale.Crop else ContentScale.Fit,
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                    if (sendingKey.value == tileKey) {
                        CircularProgressIndicator(
                            strokeWidth = 3.dp,
                            modifier = Modifier.align(Alignment.Center).size(28.dp)
                        )
                    }
                }
            }

            item(span = StaggeredGridItemSpan.FullLine) {
                Box(Modifier.fillMaxWidth().padding(8.dp), contentAlignment = Alignment.Center) {
                    val error = feed.error
                    when {
                        error != null -> Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(error, textAlign = TextAlign.Center, style = MaterialTheme.typography.bodySmall)
                            TextButton(onClick = { feed.retry() }) { Text("Retry") }
                        }
                        feed.loading -> CircularProgressIndicator(strokeWidth = 3.dp, modifier = Modifier.size(28.dp))
                        feed.items.isEmpty() && feed.query != null -> Text("Nothing found", style = MaterialTheme.typography.bodySmall)
                        else -> {}
                    }
                }
            }
        }
    }

    @Composable
    private fun KitchenTab() {
        val view = LocalView.current
        val ctx = LocalContext.current
        val loader = GifImageLoader.get(ctx)
        // first = loading finished, second = the data (null if this build has no asset)
        val state by produceState<Pair<Boolean, EmojiKitchenData?>>(false to null) {
            value = true to EmojiKitchenData.load(ctx)
        }

        val kitchen = state.second
        if (kitchen == null) {
            if (!state.first) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(strokeWidth = 3.dp, modifier = Modifier.size(28.dp))
                }
            } else {
                CenteredMessage("Emoji Kitchen isn't available in this build.")
            }
            return
        }

        val selected = kitchenSelected.value
        if (selected == null) {
            val gridState = rememberLazyGridState()
            val cameBack = remember { kitchenReturning.also { kitchenReturning = false } }
            LazyVerticalGrid(
                columns = GridCells.Adaptive(48.dp),
                state = gridState,
                contentPadding = PaddingValues(4.dp),
                modifier = Modifier.fillMaxSize().slateEnterFrom(Unit, fromEnd = false, enabled = cameBack)
            ) {
                item(span = { androidx.compose.foundation.lazy.grid.GridItemSpan(maxLineSpan) }) {
                    Text(
                        "Pick an emoji to mix",
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.padding(4.dp)
                    )
                }
                items(kitchen.emojis.indices.toList(), key = { it }) { index ->
                    Box(
                        Modifier
                            .size(48.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .clickable { kitchenSelected.value = index },
                        contentAlignment = Alignment.Center
                    ) {
                        Text(kitchen.emojis[index], fontSize = 26.sp)
                    }
                }
            }
        } else {
            val combos by produceState<List<EmojiKitchenData.Combination>?>(null, selected) {
                value = withContext(Dispatchers.Default) { kitchen.combinationsFor(selected) }
            }
            Column(Modifier.fillMaxSize().slateEnterFrom(selected, fromEnd = true)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = { kitchenReturning = true; kitchenSelected.value = null }) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back to emojis")
                    }
                    Text(kitchen.emojis[selected], fontSize = 24.sp)
                    Spacer(Modifier.size(8.dp))
                    Text(
                        combos?.let { "${it.size} mixes" } ?: "",
                        style = MaterialTheme.typography.bodySmall
                    )
                }
                val list = combos
                if (list == null) {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(strokeWidth = 3.dp, modifier = Modifier.size(28.dp))
                    }
                } else {
                    LazyVerticalGrid(
                        columns = GridCells.Adaptive(76.dp),
                        contentPadding = PaddingValues(4.dp),
                        modifier = Modifier.fillMaxSize()
                    ) {
                        items(list, key = { it.url }) { combo ->
                            val tileKey = "kitchen:${combo.left}:${combo.right}"
                            Box(
                                Modifier
                                    .aspectRatio(1f)
                                    .padding(2.dp)
                                    .clip(RoundedCornerShape(8.dp))
                                    .clickable {
                                        manager.performHapticAndAudioFeedback(Constants.CODE_OUTPUT_TEXT, view)
                                        val choice = if (manager.appSupportsImageInsertion("image/png", true)) {
                                            MediaChoice(
                                                combo.url, "image/png",
                                                "kitchen_${kitchen.ids[combo.left]}_${kitchen.ids[combo.right]}.png"
                                            )
                                        } else null
                                        send(tileKey, choice)
                                    }
                            ) {
                                AsyncImage(
                                    model = combo.url,
                                    contentDescription = kitchen.emojis[combo.left] + kitchen.emojis[combo.right],
                                    imageLoader = loader,
                                    contentScale = ContentScale.Fit,
                                    modifier = Modifier.fillMaxSize()
                                )
                                if (sendingKey.value == tileKey) {
                                    CircularProgressIndicator(
                                        strokeWidth = 3.dp,
                                        modifier = Modifier.align(Alignment.Center).size(28.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

val GifStickerAction = Action(
    icon = R.drawable.gif_box,
    name = R.string.action_gif_sticker_title,
    canShowKeyboard = true,
    simplePressImpl = null,
    windowImpl = { manager, _ -> GifStickerWindow(manager) },
)
