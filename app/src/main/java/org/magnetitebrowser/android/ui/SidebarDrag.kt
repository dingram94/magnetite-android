package org.magnetitebrowser.android.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationVector2D
import androidx.compose.animation.core.VectorConverter
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.round
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.magnetitebrowser.android.R
import org.magnetitebrowser.android.model.Address
import org.magnetitebrowser.android.model.Browser
import org.magnetitebrowser.android.model.Place
import org.magnetitebrowser.android.model.Tab
import org.magnetitebrowser.android.model.children
import org.magnetitebrowser.android.model.id
import org.magnetitebrowser.android.model.moving
import org.magnetitebrowser.android.model.parent
import org.magnetitebrowser.android.model.place
import uniffi.magnetite_mobile_core.Page
import uniffi.magnetite_mobile_core.RowItem
import uniffi.magnetite_mobile_core.Space
import kotlin.math.roundToInt
import uniffi.magnetite_mobile_core.Row as PinnedRow

// Holding and moving the sidebar's items.
//
// An item that is held lifts, and after a moment its menu comes up beside
// it. Moved, the menu goes and the item hangs at the finger, as wide and as
// high as it stands in the list, while the others make room; near the list's
// upper or lower edge the list scrolls. Let go, it settles into the place
// the others left open, and the chain is told. Let go without a move, it
// stays lifted with its menu.
//
// Not the system's drag and drop and not a menu per row: the system carries
// a small picture of the item over a list that stands still, and a menu of
// its own would take the finger, so a held row could not be moved. One
// detector on the whole list instead, which finds the row under the finger:
// the rows move under a carried one, and a detector on a row would move
// with it.

/** A favorite, a pinned page, a folder or a tab, as the finger holds it. */
internal sealed interface Held {
    /** Its id as the rows are tracked. */
    val id: String
    val title: String
    /** None: a folder. */
    val url: String?

    data class Favorite(val page: Page) : Held {
        override val id get() = page.id
        override val title get() = page.title
        override val url get() = page.url
    }

    data class Pinned(val page: Page) : Held {
        override val id get() = page.id
        override val title get() = page.title
        override val url get() = page.url
    }

    data class Folder(override val id: String, override val title: String, val smart: Boolean) : Held {
        override val url: String? get() = null
    }

    data class Open(val tab: Tab) : Held {
        override val id get() = tab.id
        override val title get() = tab.label
        override val url get() = tab.url
    }
}

/** The item that is carried, as it hangs at the finger. */
internal class Lift(
    val held: Held,
    /** Where it stood in the list when it was lifted, and where in it the finger is. */
    val frame: Rect,
    val grab: Offset,
) {
    /** Its top left corner in the list, now. */
    var at by mutableStateOf(frame.topLeft)
    /** The finger went somewhere: without, a hold is no drag. */
    var moved by mutableStateOf(false)
    /** Let go: on its way into the place it landed at. */
    var landing by mutableStateOf(false)
    /** A favorite's tile, which goes sideways too; else a row. */
    val tile get() = held is Held.Favorite
}

/**
 * What one space's page of the sidebar holds and carries: the item lifted,
 * its menu, and the order of the favorites and the pinned rows as a drag
 * has them for now. The list shows what a drop would leave; the chain hears
 * of it at the drop.
 */
internal class Carry(
    private val browser: Browser,
    private val scope: CoroutineScope,
    val scroll: ScrollState,
    private val haptics: HapticFeedback,
    density: Density,
) {
    /** The space of the page, and whether its favorites and pinned rows can be changed. */
    var space: Space = Browser.HOME
    var editable = false
    /** Opens a folder that is folded shut. */
    var unfold: (String) -> Unit = {}

    var lift by mutableStateOf<Lift?>(null)
        private set
    /** What the menu is up for. */
    var menu by mutableStateOf<Held?>(null)
        private set
    /** The pinned rows and the favorites as a drag has them for now. */
    var shownPinned by mutableStateOf<List<PinnedRow>?>(null)
    var shownFavorites by mutableStateOf<List<String>?>(null)

    /** The list's content, and where its rows stand in it, by id. */
    var content: LayoutCoordinates? = null
    val rows = HashMap<String, LayoutCoordinates>()
    /** How high the part of the list on screen is, in pixels. */
    var viewport = 0

    private var hovered: String? = null
    /** The finger that carries a row, in what is on screen of the list. */
    private var finger: Offset? = null
    /** When a carried row last landed. */
    private var landed = 0L
    private var menuSoon: Job? = null

    private val slop = with(density) { 8.dp.toPx() }
    private val edge = with(density) { 72.dp.toPx() }
    private val pace = with(density) { 12.dp.toPx() }

    /** Nothing is held and no finger just let a row go: a tap on a row is one. */
    val idle get() = lift == null && System.currentTimeMillis() - landed > 400

    /** Where row `id` stands in the list now; none: it is not shown. */
    fun frame(id: String): Rect? {
        val row = rows[id]?.takeIf { it.isAttached } ?: return null
        val list = content?.takeIf { it.isAttached } ?: return null
        return list.localBoundingBoxOf(row, clipBounds = false)
    }

    private fun rowAt(point: Offset) = rows.keys.firstOrNull { frame(it)?.contains(point) == true }

    /** What row `id` is, if it can be held: a tab always, the chain's items where they can be changed. */
    private fun held(id: String): Held? {
        if (editable) {
            space.favorites.firstOrNull { it.id == id }?.let { return Held.Favorite(it) }
            when (val item = (shownPinned ?: space.pinned).firstOrNull { it.item.id == id }?.item) {
                is RowItem.Folder -> return Held.Folder(item.id, item.title, item.smart)
                is RowItem.Page -> return Held.Pinned(item.page)
                null -> {}
            }
        }
        return browser.tabs.firstOrNull { it.id == id && it.space == space.id }?.let { Held.Open(it) }
    }

    /** The finger held the list at `point` long enough: the item there lifts, and soon shows its menu. */
    fun hold(point: Offset) {
        if (menu != null || lift?.landing == false) return
        val id = rowAt(point) ?: return
        val item = held(id) ?: return
        val frame = frame(id) ?: return
        val lifted = Lift(item, frame, point - frame.topLeft)
        lift = lifted
        hovered = id
        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
        // Still held where it was, a moment later: its menu.
        menuSoon?.cancel()
        menuSoon = scope.launch {
            delay(350)
            if (lift === lifted && !lifted.moved) menu = item
        }
    }

    /** The finger that holds an item is at `point` of the list. Returns whether it carries something. */
    fun move(point: Offset): Boolean {
        val lifted = lift?.takeIf { !it.landing } ?: return false
        if (!lifted.moved && (point - lifted.frame.topLeft - lifted.grab).getDistance() > slop) {
            lifted.moved = true
            menuSoon?.cancel()
            menu = null
        }
        if (!lifted.moved) return true
        lifted.at = point - lifted.grab
        // Where the finger is on screen: the list may scroll under it.
        finger = point - Offset(0f, scroll.value.toFloat())
        carried(point)
        return true
    }

    /** The finger let go, or the hold was taken away. */
    fun release() {
        val lifted = lift?.takeIf { !it.landing } ?: return
        // The finger comes up over a row: that is no tap on it.
        landed = System.currentTimeMillis()
        finger = null
        menuSoon?.cancel()
        if (!lifted.moved) {
            // Not moved: it stays lifted, with its menu.
            hovered = null
            menu = lifted.held
            return
        }
        dropped(lifted.held)
        // It settles into the place the rows left open for it, and only
        // then is the row there itself again.
        lifted.landing = true
        scope.launch {
            val to = frame(lifted.held.id)?.topLeft ?: lifted.at
            animate(Offset.VectorConverter, lifted.at, to, animationSpec = spring(0.85f, 440f)) { value, _ -> lifted.at = value }
            if (lift === lifted) lift = null
        }
    }

    /** The menu goes, and what it was for stands in the list again. */
    fun closeMenu() {
        menu = null
        lift = null
    }

    /**
     * The drag is at `point` of the list. Over another row than before,
     * what is carried takes that row's place, there and then.
     */
    private fun carried(point: Offset) {
        val item = lift?.held ?: return
        val id = rowAt(point)
        if (id == hovered) return
        hovered = id
        id ?: return
        when (item) {
            is Held.Favorite -> {
                val ids = (shownFavorites ?: space.favorites.map { it.id }).toMutableList()
                val from = ids.indexOf(item.id)
                val to = ids.indexOf(id)
                if (item.id == id || from < 0 || to < 0) return
                ids.add(to, ids.removeAt(from))
                shownFavorites = ids
            }
            is Held.Pinned, is Held.Folder -> {
                val rows = shownPinned ?: space.pinned
                val place = if (id == PINNED_END) {
                    // Below the last row: to the end of the tree, out of any folder.
                    val last = rows.lastOrNull()
                    if (last?.item?.id == item.id && last.depth == 0u) null else Place(null, null)
                } else {
                    rows.place(item.id, id)
                } ?: return
                // Into a folder that is folded shut: it opens, to show it.
                place.folder?.let(unfold)
                shownPinned = rows.moving(item.id, place.folder, place.before)
            }
            is Held.Open -> {
                val tab = browser.tabs.firstOrNull { it.id == item.id } ?: return
                val target = browser.tabs.firstOrNull { it.id == id } ?: return
                browser.move(tab, target)
            }
        }
    }

    /** Dropped: the chain is told where the item stands now. A tab stands where it was carried to already. */
    private fun dropped(item: Held) {
        hovered = null
        when (item) {
            is Held.Favorite -> {
                val ids = shownFavorites ?: return
                val at = ids.indexOf(item.id).takeIf { it >= 0 } ?: return
                // Before the favorite that follows it here; after the last
                // one here: before the one that follows that one among all.
                var before = ids.getOrNull(at + 1)
                if (before == null && at > 0) {
                    val all = browser.sync.sidebar?.favorites.orEmpty().map { it.page.id }.filter { it != item.id }
                    before = all.indexOf(ids[at - 1]).takeIf { it >= 0 }?.let { all.getOrNull(it + 1) }
                }
                browser.change { it.moveFavorite(item.id, before) }
            }
            is Held.Pinned, is Held.Folder -> {
                val rows = shownPinned ?: return
                val folder = rows.parent(item.id)
                val beside = rows.children(folder)
                val before = beside.indexOf(item.id).takeIf { it >= 0 }?.let { beside.getOrNull(it + 1) }
                browser.change { it.movePinned(item.id, folder, before) }
            }
            is Held.Open -> return
        }
        // The rows shown give way to the chain's once it has the change, or
        // after a moment if it took none.
        scope.launch {
            delay(3000)
            if (lift == null) {
                shownPinned = null
                shownFavorites = null
            }
        }
    }

    /**
     * While a row is carried near the list's upper or lower edge, the list
     * scrolls that way, faster the nearer the edge, and the row goes on over
     * the rows that come in. Runs as long as something is lifted.
     */
    suspend fun scrollAtEdges() {
        while (true) {
            withFrameNanos {}
            val lifted = lift?.takeIf { it.moved && !it.landing } ?: continue
            val finger = finger ?: continue
            val bottom = viewport - edge
            val step = when {
                finger.y < edge -> -minOf(1f, (edge - finger.y) / edge) * pace
                finger.y > bottom -> minOf(1f, (finger.y - bottom) / edge) * pace
                else -> continue
            }
            if (scroll.dispatchRawDelta(step) == 0f) continue
            val point = finger + Offset(0f, scroll.value.toFloat())
            lifted.at = point - lifted.grab
            carried(point)
        }
    }

    companion object {
        /** The strip below the last pinned row. */
        const val PINNED_END = "pinned.end"
    }
}

/** The list's content: where the rows' places are measured in, and where a hold and a carry are told to `carry`. */
internal fun Modifier.carries(carry: Carry): Modifier = this
    .onGloballyPositioned { carry.content = it }
    .pointerInput(carry) {
        detectDragGesturesAfterLongPress(
            onDragStart = carry::hold,
            onDrag = { change, _ -> if (carry.move(change.position)) change.consume() },
            onDragEnd = carry::release,
            onDragCancel = carry::release,
        )
    }

/**
 * A row that can be held and dragged over: where it stands in the list, as
 * `id`. Before `animatePlacement` in a chain, so that it is the place the
 * row is going to, not where it is on its way.
 */
internal fun Modifier.tracked(carry: Carry, id: String): Modifier = composed {
    DisposableEffect(carry, id) {
        onDispose { carry.rows.remove(id) }
    }
    onGloballyPositioned { carry.rows[id] = it }.testTag("row.$id")
}

/**
 * The row glides to where it stands now, whenever its place among the
 * others changes: under a carried row, and when the chain changed the
 * order. On what the reordered layout holds itself, under a `key`.
 */
internal fun Modifier.animatePlacement(): Modifier = composed {
    val scope = rememberCoroutineScope()
    var target by remember { mutableStateOf(IntOffset.Zero) }
    var moving by remember { mutableStateOf<Animatable<IntOffset, AnimationVector2D>?>(null) }
    onPlaced { target = it.positionInParent().round() }
        .offset {
            val now = moving ?: Animatable(target, IntOffset.VectorConverter).also { moving = it }
            if (now.targetValue != target) scope.launch { now.animateTo(target, spring(0.82f, 273f)) }
            // Drawn where it is on its way, short of where it is laid out.
            now.value - target
        }
}

/**
 * What is over the list while an item is held: its menu beside it, with a
 * tap anywhere else sending it away, and the item itself as it is carried.
 */
@Composable
internal fun BoxScope.HeldLayer(carry: Carry, acts: @Composable (Held) -> List<Act>) {
    LaunchedEffect(carry.lift != null) {
        if (carry.lift != null) carry.scrollAtEdges()
    }
    val lift = carry.lift ?: return
    // Under the lifted item, so that stays what it is.
    carry.menu?.let { item ->
        Box(Modifier.matchParentSize().pointerInput(carry) { detectTapGestures { carry.closeMenu() } })
        ActionPanel(carry, lift, acts(item))
    }
    Carried(carry, lift)
}

/** The carried item, over the list where the finger has it: a favorite's tile, or a row. */
@Composable
private fun Carried(carry: Carry, lift: Lift) {
    val held = lift.held
    val url = held.url
    val scale by animateFloatAsState(if (lift.landing) 1f else if (lift.tile) 1.08f else 1.03f, label = "lift")
    if (held is Held.Favorite) {
        val shape = RoundedCornerShape(58.dp * 0.28f)
        Box(
            Modifier
                .offset {
                    // In the middle of its place, below the room the tile leaves for the waiting mark.
                    IntOffset((lift.at.x + (lift.frame.width - 58.dp.toPx()) / 2).roundToInt(), (lift.at.y + 6.dp.toPx()).roundToInt())
                }
                .graphicsLayer {
                    scaleX = scale
                    scaleY = scale
                }
                .shadow(10.dp, shape),
        ) { SiteMark(held.title, held.page.url, 58.dp) }
        return
    }
    Surface(
        // As wide and as far in as the place it would land at.
        Modifier
            .layout { measurable, _ ->
                val place = carry.frame(held.id) ?: lift.frame
                val reach = 8.dp.roundToPx()
                val row = measurable.measure(Constraints.fixedWidth(place.width.roundToInt() + 2 * reach))
                layout(row.width, row.height) { row.place(place.left.roundToInt() - reach, lift.at.y.roundToInt()) }
            }
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            },
        shape = RoundedCornerShape(14.dp), color = MaterialTheme.colorScheme.surfaceContainerHigh, shadowElevation = 8.dp,
    ) {
        Row(Modifier.padding(horizontal = 8.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            if (url != null) {
                SiteMark(held.title, url, 32.dp)
                Column(Modifier.padding(start = 12.dp)) {
                    Text(held.title.ifEmpty { Address.site(url) }, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(
                        Address.site(url), maxLines = 1, overflow = TextOverflow.Ellipsis,
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            } else {
                Box(Modifier.width(32.dp).height(36.dp), contentAlignment = Alignment.Center) {
                    Icon(painterResource(R.drawable.ic_folder), null, tint = MaterialTheme.colorScheme.primary)
                }
                Text(held.title, Modifier.padding(start = 12.dp), maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}

/**
 * The menu of what is held, beside it: below, or above where there is no
 * room below on screen. A line per thing that can be done.
 */
@Composable
private fun ActionPanel(carry: Carry, lift: Lift, acts: List<Act>) {
    val shown = remember(lift) { Animatable(0f) }
    LaunchedEffect(lift) { shown.animateTo(1f, spring(0.9f, 600f)) }
    val density = LocalDensity.current
    var up by remember(lift) { mutableStateOf(false) }
    Surface(
        Modifier
            .layout { measurable, constraints ->
                val panel = measurable.measure(Constraints.fixedWidth(minOf(272.dp.roundToPx(), constraints.maxWidth)))
                val gap = 10.dp.toPx()
                val top = carry.scroll.value.toFloat()
                val bottom = top + carry.viewport
                val below = lift.frame.bottom + gap
                val above = lift.frame.top - gap - panel.height
                up = below + panel.height > bottom && above >= top
                val side = 18.dp.toPx()
                val most = (constraints.maxWidth - side - panel.width).coerceAtLeast(side)
                val x = (if (lift.tile) lift.frame.center.x - panel.width / 2 else lift.frame.left).coerceIn(side, most)
                layout(panel.width, panel.height) { panel.place(x.roundToInt(), (if (up) above else below).roundToInt()) }
            }
            .graphicsLayer {
                alpha = shown.value
                scaleX = 0.85f + 0.15f * shown.value
                scaleY = scaleX
                transformOrigin = TransformOrigin(0.5f, if (up) 1f else 0f)
            },
        shape = RoundedCornerShape(22.dp), color = MaterialTheme.colorScheme.surfaceContainerHigh,
        shadowElevation = with(density) { 10.dp },
    ) {
        Column {
            acts.forEachIndexed { i, act ->
                if (i > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                val color = if (act.danger) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface
                Row(
                    Modifier
                        .fillMaxWidth()
                        .clickable {
                            carry.closeMenu()
                            act.run()
                        }
                        .height(46.dp)
                        .padding(horizontal = 18.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(act.label, Modifier.weight(1f), color = color, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Icon(act.icon, null, Modifier.size(20.dp), tint = color)
                }
            }
        }
    }
}
