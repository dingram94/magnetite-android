package org.magnetitebrowser.android.ui

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitTouchSlopOrCancellation
import androidx.compose.foundation.gestures.drag
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.imeAnimationTarget
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.launch
import org.magnetitebrowser.android.R
import org.magnetitebrowser.android.model.Address
import org.magnetitebrowser.android.model.Browser
import org.magnetitebrowser.android.model.Tab
import org.magnetitebrowser.android.model.page
import org.magnetitebrowser.android.web.WebPage
import kotlin.math.abs

// Narrow screens

/** The height the narrow bar keeps clear above the bottom edge (the navigation bar's top). */
val PhoneBarHeight = 64.dp

private enum class PhoneBarLook { Full, Small, Find, Aside }

/**
 * The bar of a narrow screen, below the page on a strip of its colour: back
 * (and forward, while there is a page that way), the address, the page's
 * menu and the way to the sidebar (`onSidebar`). While the reader scrolls
 * down into a page it shrinks to the site's name, and Find on Page's bar
 * takes its place while finding. It sits on the keyboard while the address
 * is typed, with what the text could mean just above it, and steps aside
 * while a field of the page has the keyboard. A swipe along it goes through
 * the space's tabs (`swipe`), one up it opens the sidebar. The download that
 * runs shows in a card above it (`onDownloads` opens the list).
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PhoneBar(
    browser: Browser,
    page: WebPage?,
    address: AddressState,
    swipe: BarSwipe,
    onSidebar: () -> Unit,
    onDownloads: () -> Unit,
    modifier: Modifier = Modifier,
) {
    // Where the keyboard is going, so the bar does not wait for it to finish moving.
    val keyboard = WindowInsets.imeAnimationTarget.getBottom(LocalDensity.current) > 0
    val look = when {
        page?.finding == true -> PhoneBarLook.Find
        address.editing -> PhoneBarLook.Full
        keyboard -> PhoneBarLook.Aside
        page?.reading == true -> PhoneBarLook.Small
        else -> PhoneBarLook.Full
    }
    val context = LocalContext.current
    // A copied link is there to offer while typing; asked as typing starts.
    val copied = remember(address.editing) { address.editing && linkCopied(context) }
    Column(
        modifier
            .windowInsetsPadding(
                WindowInsets.ime.union(WindowInsets.navigationBars).union(WindowInsets.displayCutout)
                    .only(WindowInsetsSides.Horizontal + WindowInsetsSides.Bottom),
            )
            // The suggestions end below the status bar.
            .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top))
            .padding(start = 12.dp, end = 12.dp, bottom = 8.dp, top = 12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        if (address.editing) {
            SuggestionList(browser, address.text.text, address::finish, Modifier.weight(1f, fill = false).fillMaxWidth(), copied)
        } else if (look == PhoneBarLook.Full || look == PhoneBarLook.Small) {
            // Above the bar, not in it: the keyboard simply covers it.
            DownloadCard(browser, Modifier.fillMaxWidth(), onOpen = onDownloads)
        }
        Bar(browser, page, address, look, swipe, onSidebar)
    }
}

/** The narrow bar's row in its `look`, changing from one to the next. */
@Composable
private fun Bar(browser: Browser, page: WebPage?, address: AddressState, look: PhoneBarLook, swipe: BarSwipe, onSidebar: () -> Unit) {
    AnimatedContent(
        look,
        // Anywhere on the bar, its buttons too, and the small bar as the whole one.
        Modifier.swiped(browser, swipe, on = page != null && !address.editing && look != PhoneBarLook.Find, up = onSidebar),
        transitionSpec = { (fadeIn() + scaleIn(initialScale = 0.9f)) togetherWith fadeOut() },
        contentAlignment = Alignment.BottomCenter,
        label = "bar",
    ) { now ->
        when (now) {
            PhoneBarLook.Full -> Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (page != null && !address.editing) {
                    Floating { HistoryButton(page, forward = false) }
                    // Only while there is a page to go forward to: the address has the room otherwise.
                    AnimatedVisibility(page.canGoForward, enter = fadeIn() + scaleIn(), exit = fadeOut() + scaleOut()) {
                        Floating { HistoryButton(page, forward = true) }
                    }
                }
                SwipedAddress(browser, page, address, swipe, Modifier.weight(1f)) { field ->
                    Floating(Modifier.fillMaxWidth(), content = field)
                }
                if (address.editing) {
                    Floating { IconButton(onClick = address::stop) { Icon(Icons.Default.Close, "Cancel") } }
                } else if (page != null) {
                    PageMenu(browser, page, floating = true)
                    Floating { TabsButton(browser, onSidebar) }
                }
            }
            PhoneBarLook.Small -> page?.let { SiteLabel(it) }
            PhoneBarLook.Find -> page?.let { FindBar(it, Modifier.fillMaxWidth()) }
            PhoneBarLook.Aside -> Spacer(Modifier)
        }
    }
}

/**
 * A swipe along a bar, through the space's tabs: how far it has pulled the
 * address aside, and the room the address has there. The page goes along
 * by `slide` (`RootView`).
 */
@Stable
class BarSwipe {
    /** How far the address is pulled aside, in pixels: below 0 towards the newer tab. */
    var pull by mutableFloatStateOf(0f)
    /** The width the address has between the buttons, in pixels. */
    var slot by mutableFloatStateOf(0f)

    /** The way a swipe goes to the next tab: the address's room, also for the small bar, which has none of its own. */
    val way get() = if (slot > 0) slot else 720f

    /** The share of the way gone: below 0 towards the newer tab. */
    val slide get() = pull / way
}

/**
 * Makes a bar, or a part of it, take the swipe through the space's tabs as
 * they lie in a row, the newest last: to the left shows the next newer one,
 * and past the newest a new tab; to the right the next older one. A swipe
 * up runs `up`. Not `on`: no swipe (typing, no page). The bar's buttons
 * still take their taps: only a finger that moves is the swipe's.
 */
@Composable
private fun Modifier.swiped(browser: Browser, swipe: BarSwipe, on: Boolean, up: (() -> Unit)? = null): Modifier {
    val scope = rememberCoroutineScope()
    val haptics = LocalHapticFeedback.current
    val whenUp by rememberUpdatedState(up)
    if (!on) return this
    return pointerInput(browser, swipe) {
        awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed = false)
            var total = Offset.Zero
            val start = awaitTouchSlopOrCancellation(down.id) { change, over ->
                change.consume()
                total = over
            } ?: return@awaitEachGesture
            val speed = VelocityTracker()
            speed.addPosition(start.uptimeMillis, start.position)
            // Along the bar from its start, or it is no swipe through the tabs.
            val along = abs(total.x) >= abs(total.y)
            val ended = drag(start.id) { change ->
                total += change.positionChange()
                speed.addPosition(change.uptimeMillis, change.position)
                change.consume()
                if (along) {
                    val across = total.x.coerceIn(-swipe.way, swipe.way)
                    // No tab that way: the address only gives a little.
                    swipe.pull = if (across > 0 && browser.neighbour(newer = false) == null) across / 5 else across
                }
            }
            val (across, rise) = total.x to -total.y
            // A short quick swipe counts as a long slow one, but not a mere twitch.
            val far = abs(across) > 56.dp.toPx() || (abs(across) > 24.dp.toPx() && abs(speed.calculateVelocity().x) > 600.dp.toPx())
            val tab = browser.neighbour(newer = across < 0)
            if (!ended || !along || !far || abs(across) < 2 * abs(rise) || (tab == null && across > 0)) {
                scope.settle(swipe, 0f)
                if (ended && rise > 40.dp.toPx() && rise > 2 * abs(across)) whenUp?.invoke()
                return@awaitEachGesture
            }
            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            val from = browser.frontTab
            scope.launch {
                // The next one takes the whole room, then is the address.
                animate(swipe.pull, if (across < 0) -swipe.way else swipe.way, animationSpec = tween(250)) { value, _ -> swipe.pull = value }
                swipe.pull = 0f
                // Meanwhile another device may have taken one of the two tabs: then the one in front stays.
                if (browser.front != from?.id) return@launch
                if (tab != null) {
                    browser.tabs.firstOrNull { it.id == tab.id }?.let(browser::show)
                } else {
                    // In the space of the tab swiped from, not the one the
                    // sidebar shows: past a private tab, a private one.
                    browser.newTab(browser.spaces.firstOrNull { it.id == from?.space })
                }
            }
        }
    }
}

/** Let the address, and the page with it, go to `pull`. */
private fun CoroutineScope.settle(swipe: BarSwipe, pull: Float) = launch {
    animate(swipe.pull, pull, animationSpec = tween(300)) { value, _ -> swipe.pull = value }
}

/**
 * The address of a bar that can be swiped (`swiped`), on the ground `ground`
 * gives it. During a swipe the address goes with the finger, and what the
 * swipe brings in follows it from the other side: the site of the tab
 * beside the one in front, to the left "New Tab" past the newest.
 */
@Composable
private fun SwipedAddress(
    browser: Browser,
    page: WebPage?,
    address: AddressState,
    swipe: BarSwipe,
    modifier: Modifier = Modifier,
    reversed: Boolean = true,
    ground: @Composable (field: @Composable () -> Unit) -> Unit,
) {
    Box(modifier.onSizeChanged { swipe.slot = it.width.toFloat() }) {
        ground {
            val pull = swipe.pull
            Box(Modifier.clip(CircleShape)) {
                AddressField(browser, page, address, Modifier.graphicsLayer { translationX = pull }, reversed)
                val next = when {
                    pull == 0f -> null
                    else -> browser.neighbour(newer = pull < 0)?.let { Address.site(it.url) } ?: "New Tab".takeIf { pull < 0 }
                }
                if (next != null) {
                    // A gap between the two, so they read as two tabs.
                    val gap = with(LocalDensity.current) { 32.dp.toPx() }
                    Box(
                        Modifier
                            .matchParentSize()
                            .graphicsLayer { translationX = pull + (if (pull < 0) 1 else -1) * (swipe.slot + gap) }
                            .clearAndSetSemantics {},
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(next, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
        }
    }
}

/** The bar while reading: the site's name, small. A tap brings the bar back. */
@Composable
private fun SiteLabel(page: WebPage) {
    Floating {
        Text(
            Address.site(page.url),
            Modifier
                .clickable(onClickLabel = "Show the bar") { page.reading = false }
                .padding(horizontal = 16.dp, vertical = 7.dp),
            style = MaterialTheme.typography.labelLarge, maxLines = 1, overflow = TextOverflow.Ellipsis,
        )
    }
}

/**
 * The way to the sidebar: the number of tabs open in the space in front, in
 * its colour. Held, it offers a new tab and closing the one in front, or
 * all of the space.
 */
@Composable
private fun TabsButton(browser: Browser, onClick: () -> Unit) {
    val count = browser.tabs(browser.space).size
    HeldButton(
        onClick,
        Modifier.semantics {
            contentDescription = "Tabs"
            stateDescription = "$count"
        },
        menu = { close ->
            // The nearest to the button last: it is at the bar's end, below the menu.
            browser.frontTab?.let { tab ->
                if (count > 1) {
                    MenuEntry("Close All $count Tabs", rememberVectorPainter(Icons.Default.Clear), danger = true) {
                        close()
                        browser.closeAll(browser.space)
                    }
                }
                MenuEntry("Close Tab", rememberVectorPainter(Icons.Default.Close), danger = true) {
                    close()
                    browser.close(tab)
                }
                HorizontalDivider()
            }
            NewTabEntries(browser, close, reversed = true)
        },
    ) {
        val tint = MaterialTheme.colorScheme.primary
        Box(
            Modifier.size(22.dp).border(2.dp, tint, RoundedCornerShape(7.dp)).clearAndSetSemantics {},
            contentAlignment = Alignment.Center,
        ) {
            Text(
                if (count < 100) "$count" else "99+", color = tint,
                fontSize = if (count < 10) 13.sp else 10.sp, fontWeight = FontWeight.Bold,
            )
        }
    }
}

/** "New Tab" and "New Private Tab", as menus offer them; `reversed`: the other way up. */
@Composable
private fun NewTabEntries(browser: Browser, close: () -> Unit, reversed: Boolean = false) {
    val entries: List<@Composable () -> Unit> = listOf(
        {
            MenuEntry("New Tab", rememberVectorPainter(Icons.Default.Add)) {
                close()
                browser.newTab()
            }
        },
        {
            MenuEntry("New Private Tab", painterResource(R.drawable.ic_space_mask)) {
                close()
                browser.newTab(Browser.PRIVATE_SPACE)
            }
        },
    )
    (if (reversed) entries.asReversed() else entries).forEach { it() }
}

/**
 * A piece of the narrow bar, or something floating with it: a tonal surface
 * with a soft shadow, so that it stands out over any page.
 */
@Composable
fun Floating(modifier: Modifier = Modifier, shape: Shape = CircleShape, content: @Composable () -> Unit) {
    Surface(
        modifier, shape = shape, color = MaterialTheme.colorScheme.surfaceContainerHigh,
        shadowElevation = 3.dp, border = BorderStroke(Dp.Hairline, MaterialTheme.colorScheme.outlineVariant),
        content = content,
    )
}

// Wide screens

/**
 * The bar above the page on a wide screen (a tablet), beside the sidebar
 * column, which its first button shows and hides (`onSidebar`). Its address
 * is swiped through the tabs as a phone's bar is. What the typed text could
 * mean shows below it, over the page (`RootView`).
 */
@Composable
fun TopBar(browser: Browser, page: WebPage?, address: AddressState, swipe: BarSwipe, onSidebar: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surfaceContainer)
            .padding(6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconButton(onClick = onSidebar) { Icon(painterResource(R.drawable.ic_sidebar), "Sidebar") }
        if (page != null) {
            HistoryButton(page, forward = false)
            HistoryButton(page, forward = true)
        }
        Box(Modifier.weight(1f).padding(horizontal = 6.dp), contentAlignment = Alignment.Center) {
            SwipedAddress(
                browser, page, address, swipe,
                Modifier.widthIn(max = 640.dp).fillMaxWidth().swiped(browser, swipe, on = page != null && !address.editing),
                reversed = false,
            ) { field ->
                Box(Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surfaceContainerHigh, CircleShape)) { field() }
            }
        }
        if (page != null) PageMenu(browser, page, floating = false)
    }
}

// Shared

/** What the address field holds: the text typed, and whether it is being typed. */
@Stable
class AddressState {
    var text by mutableStateOf(TextFieldValue())
    var editing by mutableStateOf(false)
        private set

    /** Start typing, from `url` (the page's address), all of it selected so that typing replaces it. */
    fun edit(url: String?) {
        val start = url.orEmpty()
        text = TextFieldValue(start, TextRange(0, start.length))
        editing = true
    }

    fun stop() {
        editing = false
    }

    /** Typing ended with a page gone to: the text goes too. */
    fun finish() {
        text = TextFieldValue()
        editing = false
    }
}

/**
 * The state of a bar's address field. It starts typing when asked
 * (`Browser.addressAsked`: a key, New Tab), and a page picked while
 * typing ends the typing.
 */
@Composable
fun rememberAddressState(browser: Browser): AddressState {
    val address = remember { AddressState() }
    LaunchedEffect(browser) {
        snapshotFlow { browser.addressAsked }.drop(1).collect {
            address.edit(browser.frontTab?.let(browser::page)?.url)
        }
    }
    LaunchedEffect(browser.front) {
        if (browser.front != null) address.stop()
    }
    return address
}

/**
 * The address of the page in front: its site while browsing, between the
 * site's menu and a button to reload it (or stop it loading), a text field
 * while typing. A tap on the site starts typing; held, it offers to copy
 * the address, and to go to what was copied. Along its bottom edge, how far
 * the page loaded. `reversed`: its menus open upwards (a bar at the bottom),
 * with the nearest entry last.
 */
@Composable
fun AddressField(browser: Browser, page: WebPage?, address: AddressState, modifier: Modifier = Modifier, reversed: Boolean = false) {
    val typing = address.editing || page == null
    val field = remember { FocusRequester() }
    val focus = LocalFocusManager.current
    var focused by remember { mutableStateOf(false) }
    LaunchedEffect(address.editing) {
        if (address.editing) field.requestFocus() else if (focused) focus.clearFocus()
    }
    BackHandler(address.editing) { address.stop() }

    Box(modifier.clip(CircleShape).height(48.dp)) {
        Row(Modifier.fillMaxSize().padding(start = if (typing) 16.dp else 0.dp, end = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            if (typing) {
                Icon(
                    Icons.Default.Search, null, Modifier.padding(end = 10.dp).size(20.dp),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            } else if (page != null) {
                SiteMenu(browser, page, reversed)
            }
            Box(Modifier.weight(1f).fillMaxHeight(), contentAlignment = Alignment.CenterStart) {
                BasicTextField(
                    value = address.text,
                    onValueChange = { address.text = it },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("address")
                        .focusRequester(field)
                        .onFocusChanged { state ->
                            // Tapped itself (on the start page), or reached with a key.
                            if (state.isFocused && !address.editing) address.edit(page?.url)
                            if (focused && !state.isFocused) address.stop()
                            focused = state.isFocused
                        }
                        // While not typing, the site shows in its place.
                        .alpha(if (typing) 1f else 0f),
                    singleLine = true,
                    textStyle = MaterialTheme.typography.bodyLarge.copy(color = MaterialTheme.colorScheme.onSurface),
                    cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                    keyboardOptions = KeyboardOptions(
                        capitalization = KeyboardCapitalization.None, autoCorrectEnabled = false,
                        keyboardType = KeyboardType.Uri, imeAction = ImeAction.Go,
                    ),
                    keyboardActions = KeyboardActions(onGo = {
                        browser.go(address.text.text)
                        address.finish()
                    }),
                )
                if (!typing && page != null) {
                    // Over the field, so that a tap does not place the cursor in it.
                    SiteName(browser, page, Modifier.matchParentSize()) { address.edit(page.url) }
                } else if (address.text.text.isEmpty()) {
                    Text("Search or enter address", color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
                }
            }
            if (page != null && !typing) {
                // One place for both: stop while the page loads, else reload.
                if (page.loading) {
                    IconButton(onClick = { page.view.stopLoading() }) { Icon(Icons.Default.Close, "Stop") }
                } else {
                    IconButton(onClick = page::reload) {
                        Icon(Icons.Default.Refresh, "Reload", tint = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            } else if (address.editing && address.text.text.isNotEmpty()) {
                IconButton(onClick = { address.text = TextFieldValue() }) {
                    Icon(Icons.Default.Clear, "Clear", tint = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
        if (page != null && page.loading) {
            LinearProgressIndicator(
                progress = { page.progress },
                modifier = Modifier.align(Alignment.BottomCenter).padding(horizontal = 22.dp).fillMaxWidth().height(2.dp),
                trackColor = Color.Transparent, gapSize = 0.dp, drawStopIndicator = {},
            )
        }
    }
}

/**
 * The site's name, in the middle; a private tab and a page without https
 * say so. A tap runs `edit`; held, it offers to go to what is copied
 * (whatever it is: an address is gone to, other text searched for) and to
 * copy the page's address.
 */
@Composable
private fun SiteName(browser: Browser, page: WebPage, modifier: Modifier, edit: () -> Unit) {
    val context = LocalContext.current
    var shown by remember { mutableStateOf(false) }
    Box(modifier) {
        Row(
            Modifier.fillMaxSize().combinedClickable(onClickLabel = "Edit the address", onLongClick = { shown = true }, onClick = edit),
            horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically,
        ) {
            val quiet = MaterialTheme.colorScheme.onSurfaceVariant
            if (browser.frontTab?.let(browser::isPrivate) == true) {
                Icon(painterResource(R.drawable.ic_space_mask), "Private", Modifier.padding(end = 4.dp).size(14.dp), tint = quiet)
            }
            if (page.url.startsWith("http:")) {
                Icon(painterResource(R.drawable.ic_not_secure), "Not secure", Modifier.padding(end = 4.dp).size(14.dp), tint = quiet)
            }
            Text(Address.site(page.url), fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        DropdownMenu(expanded = shown, onDismissRequest = { shown = false }) {
            // Asking whether there is something does not read it.
            val clipboard = context.getSystemService(ClipboardManager::class.java)
            if (clipboard?.hasPrimaryClip() == true) {
                MenuEntry("Paste and Go", painterResource(R.drawable.ic_paste)) {
                    shown = false
                    clipboard.primaryClip?.getItemAt(0)?.coerceToText(context)?.toString()?.let(browser::go)
                }
            }
            MenuEntry("Copy Link", painterResource(R.drawable.ic_link)) {
                shown = false
                copy(context, browser.links.shared(page.url))
            }
        }
    }
}

/**
 * What belongs to the site in front, at the start of its address: how its
 * pages are shown (text size, the desktop's pages, with or without ads) and
 * finding in the page. `reversed`: the other way up, for a bar at the bottom.
 */
@Composable
private fun SiteMenu(browser: Browser, page: WebPage, reversed: Boolean) {
    var shown by remember { mutableStateOf(false) }
    fun closing(action: () -> Unit): () -> Unit = {
        shown = false
        action()
    }
    // Whether the site's ads are blocked; null: blocking is off, or the page is no web page.
    val blocked = if (browser.blocker.enabled && Address.isWeb(page.url)) !browser.blocker.isAllowed(page.url) else null

    val sections: List<@Composable () -> Unit> = listOf(
        // The size stays open while it changes step by step.
        { TextSize(page) },
        {
            // Buttons that say what they do, not check marks.
            MenuEntry(if (page.desktopSite) "Mobile Site" else "Desktop Site", painterResource(R.drawable.ic_desktop_site), onClick = closing {
                page.askDesktopSite(!page.desktopSite)
            })
            if (blocked != null) {
                // For the whole site, in every tab; the page loads again.
                MenuEntry(if (blocked) "Allow Ads Here" else "Block Ads Here", painterResource(R.drawable.ic_space_shield), onClick = closing {
                    browser.blocker.allow(Address.site(page.url), blocked)
                    page.reload()
                })
            }
        },
        { MenuEntry("Find on Page", painterResource(R.drawable.ic_find), onClick = closing(page::startFinding)) },
    )
    Box {
        // Sliders, for settings: a shield or a lock here would read as the state of the connection.
        IconButton(onClick = { shown = true }) {
            Icon(painterResource(R.drawable.ic_site_settings), "Site Settings", Modifier.size(20.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        DropdownMenu(expanded = shown, onDismissRequest = { shown = false }) {
            (if (reversed) sections.asReversed() else sections).forEachIndexed { i, section ->
                if (i > 0) HorizontalDivider()
                section()
            }
        }
    }
}

/** A row of a menu: its `label` after its `icon`; `danger`: in the error colour. */
@Composable
private fun MenuEntry(label: String, icon: Painter, danger: Boolean = false, onClick: () -> Unit) = DropdownMenuItem(
    text = { Text(label, maxLines = 1, overflow = TextOverflow.Ellipsis) },
    leadingIcon = { Icon(icon, null, Modifier.size(24.dp)) },
    colors = if (danger) {
        MenuDefaults.itemColors(textColor = MaterialTheme.colorScheme.error, leadingIconColor = MaterialTheme.colorScheme.error)
    } else {
        MenuDefaults.itemColors()
    },
    onClick = onClick,
)

/**
 * A round button of a bar that does `onClick` and, held, opens `menu`
 * (which gets what closes it); without `enabled` it does neither, dimmed.
 */
@Composable
private fun HeldButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    menu: @Composable ColumnScope.(close: () -> Unit) -> Unit,
    content: @Composable () -> Unit,
) {
    var shown by remember { mutableStateOf(false) }
    val haptics = LocalHapticFeedback.current
    Box {
        Box(
            modifier
                .size(48.dp)
                .clip(CircleShape)
                .combinedClickable(
                    enabled = enabled, role = Role.Button,
                    onLongClick = {
                        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                        shown = true
                    },
                    onClick = onClick,
                )
                .alpha(if (enabled) 1f else 0.38f),
            contentAlignment = Alignment.Center,
        ) {
            content()
        }
        DropdownMenu(expanded = shown, onDismissRequest = { shown = false }) { menu { shown = false } }
    }
}

/**
 * Back, or forward, in the page's own history. Held, it lists the pages
 * that way, the nearest first, to go several steps at once.
 */
@Composable
private fun HistoryButton(page: WebPage, forward: Boolean) {
    HeldButton(
        onClick = { if (forward) page.view.goForward() else page.view.goBack() },
        enabled = if (forward) page.canGoForward else page.canGoBack,
        menu = { close ->
            // The list is the web view's, read as the menu opens.
            val list = remember { page.view.copyBackForwardList() }
            val at = list.currentIndex
            val steps = if (forward) (at + 1 until list.size).toList() else (at - 1 downTo 0).toList()
            for (index in steps.take(12)) {
                val item = list.getItemAtIndex(index)
                val site = Address.site(item.url)
                DropdownMenuItem(
                    text = {
                        Column {
                            Text(item.title?.ifEmpty { null } ?: site, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(
                                site, maxLines = 1, overflow = TextOverflow.Ellipsis,
                                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    },
                    onClick = {
                        close()
                        page.view.goBackOrForward(index - at)
                    },
                )
            }
        },
    ) {
        Icon(
            if (forward) Icons.AutoMirrored.Filled.ArrowForward else Icons.AutoMirrored.Filled.ArrowBack,
            if (forward) "Forward" else "Back", tint = LocalContentColor.current,
        )
    }
}

/**
 * What can be done with the tab in front: a new one beside it, sharing its
 * page, keeping the page in the chain, moving or closing it. From a button
 * of the narrow bar (`floating`), whose menu has the nearest entries at the
 * bottom, or of the wide one. What belongs to the site is in `SiteMenu`:
 * with both in one menu, a phone would not show it whole.
 */
@Composable
fun PageMenu(browser: Browser, page: WebPage, floating: Boolean) {
    var shown by remember { mutableStateOf(false) }
    /** The menu lists the spaces the tab can move to. */
    var moving by remember { mutableStateOf(false) }
    val context = LocalContext.current
    val tab = browser.frontTab
    val web = Address.isWeb(page.url)

    fun closing(action: () -> Unit): () -> Unit = {
        shown = false
        action()
    }

    // A pinned page or favorite that went elsewhere: its own page again.
    val home = tab?.let { browser.origin(it, page.url) }
    // In a chain, for a tab that is not private: keeping the page in the tab's space (`Sync`).
    val chained = tab != null && browser.sync.joined && !browser.isPrivate(tab)
    val space = browser.chainSpaces.firstOrNull { it.id == tab?.space }?.takeIf { chained && web }

    // As the wide bar's menu shows them; the narrow one's is the other way up.
    val sections: List<@Composable () -> Unit> = listOfNotNull(
        {
            NewTabEntries(browser, { shown = false })
            if (tab != null) MenuEntry("Duplicate Tab", painterResource(R.drawable.ic_open_new_tab), onClick = closing { browser.duplicate(tab) })
        },
        home?.let {
            {
                MenuEntry(
                    "Back to “${it.title.ifEmpty { Address.site(it.url) }}”", painterResource(R.drawable.ic_back_to),
                    onClick = closing { browser.load(it.url) },
                )
            }
        },
        {
            MenuEntry("Share", rememberVectorPainter(Icons.Default.Share), onClick = closing { share(context, browser.links.shared(page.url)) })
            MenuEntry("Copy Link", painterResource(R.drawable.ic_link), onClick = closing { copy(context, browser.links.shared(page.url)) })
        },
        if (tab != null && chained) {
            {
                if (space != null) {
                    // A page that is pinned or a favorite already can stop being one here.
                    val pin = space.pinned.firstNotNullOfOrNull { row -> row.item.page?.takeIf { it.url == page.url } }
                    if (pin != null) {
                        MenuEntry("Unpin from “${space.title}”", painterResource(R.drawable.ic_unpin), onClick = closing {
                            browser.change { it.remove(pin.id) }
                        })
                    } else {
                        MenuEntry("Pin in “${space.title}”", painterResource(R.drawable.ic_pin), onClick = closing {
                            browser.change { it.pin(page.url, page.title, space) }
                        })
                    }
                    val favorite = space.favorites.firstOrNull { it.url == page.url }
                    if (favorite != null) {
                        MenuEntry("Remove from Favorites", painterResource(R.drawable.ic_space_star), onClick = closing {
                            browser.change { it.remove(favorite.id) }
                        })
                    } else {
                        MenuEntry("Add to Favorites", painterResource(R.drawable.ic_space_star), onClick = closing {
                            browser.change { it.addFavorite(page.url, page.title, space) }
                        })
                    }
                    // A bookmark is saved once per space; taken out again in the library or in Settings.
                    if (space.bookmarks.none { it.item.page?.url == page.url }) {
                        MenuEntry("Add to Bookmarks", painterResource(R.drawable.ic_bookmark), onClick = closing {
                            browser.change { it.addBookmark(page.url, page.title, space) }
                        })
                    }
                }
                MenuEntry("Send to Desktop", painterResource(R.drawable.ic_desktop), onClick = closing { browser.sendToDesktop(tab) })
            }
        } else {
            null
        },
        tab?.let {
            {
                if (browser.spaces.size > 1) MenuEntry("Move to", painterResource(R.drawable.ic_move_to)) { moving = true }
                MenuEntry("Close Tab", rememberVectorPainter(Icons.Default.Close), danger = true, onClick = closing { browser.close(tab) })
            }
        },
    )

    Box {
        val button = @Composable { IconButton(onClick = { shown = true }) { Icon(Icons.Default.MoreVert, "More") } }
        if (floating) Floating(content = button) else button()
        DropdownMenu(
            expanded = shown,
            onDismissRequest = {
                shown = false
                moving = false
            },
        ) {
            if (moving && tab != null) {
                MoveMenu(browser, tab) {
                    shown = false
                    moving = false
                }
            } else {
                (if (floating) sections.asReversed() else sections).forEachIndexed { i, section ->
                    if (i > 0) HorizontalDivider()
                    section()
                }
            }
        }
    }
}

/** In a menu of a tab: the spaces it can move to, each with its icon; `close` closes the menu. */
@Composable
private fun MoveMenu(browser: Browser, tab: Tab, close: () -> Unit) {
    Text(
        "Move to", Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
        style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    for (space in browser.spaces.filter { it.id != tab.space }) {
        DropdownMenuItem(
            text = { Text(space.title, maxLines = 1, overflow = TextOverflow.Ellipsis) },
            leadingIcon = { SpaceIcon(space, 22.dp) },
            onClick = {
                close()
                browser.move(tab, space)
            },
        )
    }
}

/** Hand `url` to an app the reader picks. */
fun share(context: Context, url: String) {
    val send = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, url)
    context.startActivity(Intent.createChooser(send, null))
}

fun copy(context: Context, url: String) {
    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
    clipboard.setPrimaryClip(ClipData.newPlainText("Link", url))
}

/** Smaller and larger text, and the size now, which a tap resets. */
@Composable
private fun TextSize(page: WebPage) {
    Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        IconButton(onClick = { page.sizeText(-1) }, enabled = page.textSize > 50) {
            Icon(painterResource(R.drawable.ic_text_smaller), "Smaller Text")
        }
        TextButton(onClick = page::resetTextSize, Modifier.weight(1f)) {
            Text("${page.textSize} %", color = MaterialTheme.colorScheme.onSurface)
        }
        IconButton(onClick = { page.sizeText(1) }, enabled = page.textSize < 300) {
            Icon(painterResource(R.drawable.ic_text_larger), "Larger Text")
        }
    }
}

/**
 * Find on Page: what to look for, which match shows of how many, the way
 * to the previous and the next one, and Done. In the narrow bar's place,
 * or over the bottom of the page on a wide screen.
 */
/** How high Find on Page's bar is in the narrow bar's place: its row and the gap below. */
val FindBarHeight = 56.dp

@Composable
fun FindBar(page: WebPage, modifier: Modifier = Modifier) {
    val field = remember { FocusRequester() }
    LaunchedEffect(Unit) { field.requestFocus() }
    BackHandler { page.endFinding() }
    val found = page.matches?.takeIf { page.query.isNotEmpty() }

    Row(modifier, horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
        Floating(Modifier.weight(1f)) {
            Row(Modifier.height(48.dp).padding(start = 16.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                    BasicTextField(
                        value = page.query,
                        onValueChange = page::find,
                        modifier = Modifier.fillMaxWidth().focusRequester(field).testTag("find"),
                        singleLine = true,
                        textStyle = MaterialTheme.typography.bodyLarge.copy(color = MaterialTheme.colorScheme.onSurface),
                        cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                        keyboardOptions = KeyboardOptions(autoCorrectEnabled = false, imeAction = ImeAction.Search),
                        keyboardActions = KeyboardActions(onSearch = { page.findNext(true) }),
                    )
                    if (page.query.isEmpty()) {
                        Text("Find on page", color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
                    }
                }
                if (found != null) {
                    Text(
                        "${found.current} of ${found.count}", Modifier.padding(horizontal = 4.dp),
                        style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                val some = (found?.count ?: 0) > 0
                IconButton(onClick = { page.findNext(false) }, enabled = some) { Icon(Icons.Default.KeyboardArrowUp, "Previous") }
                IconButton(onClick = { page.findNext(true) }, enabled = some) { Icon(Icons.Default.KeyboardArrowDown, "Next") }
            }
        }
        Floating {
            IconButton(onClick = page::endFinding) { Icon(Icons.Default.Check, "Done", tint = MaterialTheme.colorScheme.primary) }
        }
    }
}
