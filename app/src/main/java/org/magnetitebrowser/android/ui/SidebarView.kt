package org.magnetitebrowser.android.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTagsAsResourceId
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.magnetitebrowser.android.R
import org.magnetitebrowser.android.model.Address
import org.magnetitebrowser.android.model.Browser
import org.magnetitebrowser.android.model.Favicons
import org.magnetitebrowser.android.model.Tab
import org.magnetitebrowser.android.model.folders
import org.magnetitebrowser.android.model.id
import org.magnetitebrowser.android.model.page
import org.magnetitebrowser.android.model.parent
import org.magnetitebrowser.android.model.subtree
import uniffi.magnetite_mobile_core.Page
import uniffi.magnetite_mobile_core.RowItem
import uniffi.magnetite_mobile_core.Space
import kotlin.math.abs
import uniffi.magnetite_mobile_core.Row as PinnedRow

/**
 * The sidebar: a page per space, swiped through as on the desktop, with the
 * spaces' icons below to pick one. A space's page holds its favorites, the
 * pinned tree, the tabs open here and the Today tabs of the other devices.
 * The start page (its pages keep clear of `insets`), a sheet over a page
 * (`onClose` closes it), and on a wide screen the column beside it.
 *
 * Holding an item and moving it sorts it: a favorite among the favorites, a
 * pinned row in its tree and into a folder, a tab among the open ones. Held
 * and not moved, it shows what else can be done with it (`SidebarDrag.kt`).
 * In a chain, "+" beside the spaces adds one. The change is written into
 * the chain (`Sync`); until then it shows with a mark that it waits.
 */
@Composable
fun SidebarView(
    browser: Browser,
    onSettings: () -> Unit,
    onJoin: () -> Unit,
    onLibrary: (Library) -> Unit,
    onClose: (() -> Unit)? = null,
    insets: WindowInsets = WindowInsets(0),
) {
    val spaces = browser.spaces
    val front = spaces.indexOfFirst { it.id == browser.space.id }.coerceAtLeast(0)
    val pager = rememberPagerState(front) { spaces.size }
    /** Folders folded shut, by id, in every space. Open is the usual state. */
    var folded by rememberSaveable { mutableStateOf(setOf<String>()) }
    /** What is being renamed. */
    var naming by remember { mutableStateOf<Naming?>(null) }
    var newSpaceShown by remember { mutableStateOf(false) }

    // A page swiped to is the space in front; a space picked otherwise is swiped to.
    LaunchedEffect(pager) {
        snapshotFlow { pager.settledPage }.collect { page ->
            browser.spaces.getOrNull(page)?.takeIf { it.id != browser.space.id }?.let(browser::show)
        }
    }
    LaunchedEffect(front) {
        if (front != pager.currentPage) pager.animateScrollToPage(front)
    }

    Column(Modifier.fillMaxSize().spaceWash(browser.space).windowInsetsPadding(insets)) {
        HorizontalPager(pager, Modifier.weight(1f), key = { spaces[it].id }) { index ->
            val space = spaces[index]
            MagnetiteTheme(space.tint) {
                SpacePage(
                    browser, space, folded,
                    fold = { id, shut -> folded = if (shut) folded + id else folded - id },
                    rename = { id, title -> naming = Naming(id, title) },
                    onSettings, onJoin, onLibrary, onClose,
                )
            }
        }
        SpaceSwitcher(browser, add = { newSpaceShown = true }, Modifier.align(Alignment.CenterHorizontally).padding(6.dp))
    }
    naming?.let { item -> NameDialog(browser, item) { naming = null } }
    if (newSpaceShown) NewSpaceSheet(browser, shows = true) { newSpaceShown = false }
}

/** An item being renamed, with its name so far. */
private data class Naming(val id: String, val title: String)

/** A new name for `item`; the change is written into the chain. */
@Composable
private fun NameDialog(browser: Browser, item: Naming, close: () -> Unit) {
    var name by remember { mutableStateOf(TextFieldValue(item.title, TextRange(0, item.title.length))) }
    val field = remember { FocusRequester() }
    LaunchedEffect(Unit) { field.requestFocus() }
    val title = name.text.trim()
    fun save() {
        close()
        browser.change { it.rename(item.id, title) }
    }
    AlertDialog(
        onDismissRequest = close,
        title = { Text("Rename") },
        text = {
            // A dialog is a window of its own: its tags need saying again for UI tests.
            Column(Modifier.semantics { testTagsAsResourceId = true }, verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("Your other devices show the change when they sync.")
                OutlinedTextField(
                    name, { name = it }, Modifier.focusRequester(field).testTag("name"),
                    label = { Text("Name") }, singleLine = true,
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words, imeAction = ImeAction.Done),
                    keyboardActions = KeyboardActions(onDone = { if (title.isNotEmpty()) save() }),
                )
            }
        },
        confirmButton = { TextButton(onClick = ::save, enabled = title.isNotEmpty()) { Text("Rename") } },
        dismissButton = { TextButton(onClick = close) { Text("Cancel") } },
    )
}

/** A soft wash of the space's colour from the top, as the desktop tints its sidebar. */
@Composable
private fun Modifier.spaceWash(space: Space): Modifier {
    val ground = MaterialTheme.colorScheme.background
    val tint = space.tint ?: MaterialTheme.colorScheme.primary
    val wash by animateColorAsState(tint.copy(alpha = if (ground.isDark) 0.22f else 0.12f), label = "wash")
    return background(ground).background(Brush.verticalGradient(0f to wash, 0.45f to Color.Transparent))
}

/**
 * The spaces' icons, the one in front marked; a tap shows that space. The
 * phone's private space is the last. In a chain, "+" adds a space (`add`).
 */
@Composable
private fun SpaceSwitcher(browser: Browser, add: () -> Unit, modifier: Modifier) {
    Floating(modifier) {
        Row(Modifier.horizontalScroll(rememberScrollState()).padding(4.dp), horizontalArrangement = Arrangement.spacedBy(2.dp)) {
            for (space in browser.spaces) {
                val front = space.id == browser.space.id
                val tint = space.tint ?: MaterialTheme.colorScheme.primary
                Box(
                    Modifier
                        .size(40.dp, 36.dp)
                        .clip(CircleShape)
                        .background(if (front) tint.copy(alpha = 0.18f) else Color.Transparent)
                        .selectable(selected = front, role = Role.Tab) { browser.show(space) }
                        .semantics { contentDescription = space.title }
                        .testTag("space." + space.id),
                    contentAlignment = Alignment.Center,
                ) {
                    SpaceIcon(space, 20.dp)
                }
            }
            if (browser.sync.joined && browser.sync.sidebar != null) {
                IconButton(onClick = add, Modifier.size(40.dp, 36.dp)) {
                    Icon(Icons.Default.Add, "New Space", tint = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
}

/**
 * One space's page of the sidebar: its header, which stays, and its list
 * below. In a sheet (`onClose`), pulling the list down closes the sheet
 * rather than syncing.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SpacePage(
    browser: Browser,
    space: Space,
    folded: Set<String>,
    fold: (id: String, shut: Boolean) -> Unit,
    rename: (id: String, title: String) -> Unit,
    onSettings: () -> Unit,
    onJoin: () -> Unit,
    onLibrary: (Library) -> Unit,
    onClose: (() -> Unit)?,
) {
    val sync = browser.sync
    // Items can be changed: the space is a chain's, and its sidebar is here
    // to change (not before the first is read).
    val editable = sync.joined && sync.sidebar != null && browser.chainSpaces.any { it.id == space.id }
    val scope = rememberCoroutineScope()
    val scroll = rememberScrollState()
    val haptics = LocalHapticFeedback.current
    val density = LocalDensity.current
    val carry = remember { Carry(browser, scope, scroll, haptics, density) }
    carry.space = space
    carry.editable = editable
    carry.unfold = { fold(it, false) }
    // The chain has the change: its rows are the ones to show.
    LaunchedEffect(space.pinned) { carry.shownPinned = null }
    LaunchedEffect(space.favorites) { carry.shownFavorites = null }
    BackHandler(carry.menu != null) { carry.closeMenu() }
    var newFolderShown by remember { mutableStateOf(false) }
    /** A tap on a row, unless the finger that let a row go made it. */
    fun tap(action: () -> Unit): () -> Unit = { if (carry.idle) action() }
    fun dim(id: String) = Modifier.alpha(if (carry.lift?.held?.id == id) 0.3f else 1f)

    val favorites = carry.shownFavorites?.let { ids -> ids.mapNotNull { id -> space.favorites.firstOrNull { it.id == id } } } ?: space.favorites
    val pinned = visible(carry.shownPinned ?: space.pinned, folded)
    val open = browser.tabs(space)
    val sent = browser.sent.filter { it.space == space.id }

    val list = @Composable {
        BoxWithConstraints(Modifier.fillMaxSize().onSizeChanged { carry.viewport = it.height }) {
            val least = maxHeight
            Box(Modifier.fillMaxWidth().verticalScroll(scroll)) {
                Box(Modifier.fillMaxWidth().heightIn(min = least).carries(carry)) {
                    Column(Modifier.fillMaxWidth().padding(start = 18.dp, end = 18.dp, top = 4.dp, bottom = 24.dp)) {
                        sync.lastError?.takeIf { sync.joined }?.let { Failure(it, onSettings) }
                        // Pages open in this page's space: while the pager
                        // moves, the space in front may still be the one before.
                        when {
                            space.id == Browser.PRIVATE_SPACE.id -> PrivateNote()
                            !sync.joined -> Invitation(onJoin)
                        }
                        if (favorites.isNotEmpty()) {
                            FavoriteGrid(Modifier.padding(top = 18.dp)) {
                                for (page in favorites) key(page.id) {
                                    FavoriteTile(
                                        page, Modifier.tracked(carry, page.id).animatePlacement().then(dim(page.id)),
                                        tap { browser.open(page, space.id) },
                                    )
                                }
                            }
                        }
                        if (space.pinned.isNotEmpty()) {
                            Heading("Pinned") {
                                if (editable) {
                                    IconButton(onClick = { newFolderShown = true }, Modifier.size(36.dp)) {
                                        Icon(painterResource(R.drawable.ic_settings_new_folder), "New Folder", tint = MaterialTheme.colorScheme.primary)
                                    }
                                }
                            }
                            for (row in pinned) key(row.item.id) {
                                val id = row.item.id
                                Box(
                                    Modifier
                                        .tracked(carry, id)
                                        .animatePlacement()
                                        .padding(start = 20.dp * minOf(row.depth.toInt(), 6))
                                        .then(dim(id)),
                                ) {
                                    when (val item = row.item) {
                                        is RowItem.Folder -> FolderRow(
                                            item.title, item.smart, open = id !in folded, item.pending,
                                            tap { fold(id, id !in folded) },
                                        )
                                        is RowItem.Page -> PageRow(
                                            item.page.title, item.page.url, pending = item.page.pending,
                                            onOpen = tap { browser.open(item.page, space.id) },
                                        )
                                    }
                                }
                            }
                            // Below the last row: to the end of the tree, out of any folder.
                            Spacer(Modifier.fillMaxWidth().height(10.dp).tracked(carry, Carry.PINNED_END))
                        }
                        Heading("Open here") {
                            if (open.size > 1) {
                                TextButton(onClick = { browser.closeAll(space) }, contentPadding = PaddingValues(horizontal = 8.dp)) {
                                    Text("Close All", color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.labelLarge)
                                }
                            }
                            IconButton(onClick = { browser.newTab(space) }, Modifier.size(36.dp)) {
                                Icon(Icons.Default.Add, "New Tab", tint = MaterialTheme.colorScheme.primary)
                            }
                        }
                        for (tab in open) key(tab.id) {
                            PageRow(
                                tab.label, tab.url, Modifier.tracked(carry, tab.id).animatePlacement().then(dim(tab.id)),
                                marked = tab.id == browser.front,
                                onOpen = tap { browser.show(tab) }, onClose = { browser.close(tab) },
                            )
                        }
                        if (open.isEmpty()) Note("No tabs open in this space. Type an address below, or pick a page above.")
                        if (sent.isNotEmpty()) {
                            Heading("Sent to your desktop")
                            for (tab in sent) key("sent-" + tab.id) {
                                PageRow(tab.label, tab.url, onOpen = { browser.takeBack(tab) }, onClose = { browser.forgetSent(tab) })
                            }
                            Note("These wait for Magnetite on a computer to open them. Tap one to open it here again.")
                        }
                        if (space.today.isNotEmpty()) {
                            Heading("On your other devices")
                            for (page in space.today) key("today-" + page.id) {
                                PageRow(page.title, page.url, onOpen = { browser.open(page, space.id) })
                            }
                        }
                    }
                    HeldLayer(carry) { item -> acts(browser, space, editable, item, rename) }
                }
            }
        }
    }
    Column(Modifier.fillMaxSize()) {
        Header(space, onSettings, onLibrary, onClose)
        if (onClose != null) {
            list()
        } else {
            PullToRefreshBox(isRefreshing = sync.busy, onRefresh = browser::syncSoon) { list() }
        }
    }
    if (newFolderShown) {
        NewFolderSheet(space.pinned.folders, onClose = { newFolderShown = false }) { title, parent ->
            browser.change { it.newFolder(title, space.id, parent) }
        }
    }
}

/** What can be done with `item` of `space`, for its menu. */
@Composable
private fun acts(browser: Browser, space: Space, editable: Boolean, item: Held, rename: (id: String, title: String) -> Unit): List<Act> {
    val context = LocalContext.current
    val sync = browser.sync
    val pencil = rememberVectorPainter(Icons.Outlined.Edit)
    val trash = rememberVectorPainter(Icons.Outlined.Delete)
    val folder = painterResource(R.drawable.ic_folder)
    val moveTo = painterResource(R.drawable.ic_move_to)
    val unpin = painterResource(R.drawable.ic_unpin)
    val pin = painterResource(R.drawable.ic_pin)
    val link = painterResource(R.drawable.ic_link)
    val desktop = painterResource(R.drawable.ic_desktop)
    val newTab = painterResource(R.drawable.ic_open_new_tab)
    val shareIcon = rememberVectorPainter(Icons.Default.Share)
    val close = rememberVectorPainter(Icons.Default.Close)

    fun renaming(id: String, title: String) = Act("Rename…", pencil) { rename(id, title) }

    /** The folders pinned row `id` can move to, last in each. */
    fun moves(id: String): List<Act> {
        val rows = space.pinned
        val inside = rows.subtree(id).map { it.item.id }.toSet()
        val from = rows.parent(id)
        val top = if (from != null) {
            listOf(Act("Move to Top Level", moveTo) { browser.change { it.movePinned(id, null, null) } })
        } else {
            emptyList()
        }
        return top + rows.folders.map { it.first }.filter { it.id !in inside && it.id != from }.map { to ->
            Act("Move to “${to.title}”", folder) { browser.change { it.movePinned(id, to.id, null) } }
        }
    }
    return when (item) {
        is Held.Favorite -> listOf(
            renaming(item.id, item.title),
            Act("Remove from Favorites", trash, danger = true) { browser.change { it.remove(item.id) } },
        )
        is Held.Pinned -> listOf(renaming(item.id, item.title)) + moves(item.id) +
            Act("Unpin", unpin, danger = true) { browser.change { it.remove(item.id) } }
        // What a deleted folder holds stays pinned, where the folder was.
        is Held.Folder -> listOf(renaming(item.id, item.title)) + moves(item.id) + if (item.smart) {
            emptyList()
        } else {
            listOf(Act("Delete Folder", trash, danger = true) { browser.change { it.removeFolder(item.id) } })
        }
        is Held.Open -> buildList {
            val tab = item.tab
            add(Act("Duplicate Tab", newTab) { browser.duplicate(tab) })
            for (other in browser.spaces.filter { it.id != tab.space }) {
                add(Act("Move to “${other.title}”", moveTo) { browser.move(tab, other) })
            }
            add(Act("Share", shareIcon) { share(context, browser.links.shared(tab.url)) })
            add(Act("Copy Link", link) { copy(context, browser.links.shared(tab.url)) })
            if (sync.joined && !browser.isPrivate(tab)) {
                if (editable && Address.isWeb(tab.url) && space.pinned.none { it.item.page?.url == tab.url }) {
                    add(Act("Pin in “${space.title}”", pin) { browser.change { it.pin(tab.url, tab.title, space) } })
                }
                add(Act("Send to Desktop", desktop) { browser.sendToDesktop(tab) })
            }
            add(Act("Close Tab", close, danger = true) { browser.close(tab) })
        }
    }
}

/**
 * The space's icon and name, the library (bookmarks, history, archive and
 * downloads, as the desktop's library button has them), the way to Settings
 * and, in a sheet, out of it.
 */
@Composable
private fun Header(space: Space, onSettings: () -> Unit, onLibrary: (Library) -> Unit, onClose: (() -> Unit)?) {
    var libraryShown by remember { mutableStateOf(false) }
    Row(
        Modifier.padding(start = 18.dp, end = 12.dp, top = 12.dp, bottom = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) {
            SpaceIcon(space, 26.dp)
            Text(
                space.title, Modifier.weight(1f, fill = false).padding(start = 10.dp).semantics { heading() },
                style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold,
                maxLines = 1, overflow = TextOverflow.Ellipsis,
            )
            if (space.pending) Waiting(Modifier.padding(start = 8.dp))
        }
        Box {
            Floating {
                IconButton(onClick = { libraryShown = true }, Modifier.size(40.dp)) {
                    Icon(painterResource(R.drawable.ic_bookmarks), "Library", tint = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            DropdownMenu(expanded = libraryShown, onDismissRequest = { libraryShown = false }) {
                for (place in Library.entries) {
                    DropdownMenuItem(
                        text = { Text(place.title) },
                        leadingIcon = { Icon(place.icon(), null) },
                        onClick = {
                            libraryShown = false
                            onLibrary(place)
                        },
                    )
                }
            }
        }
        Floating {
            IconButton(onClick = onSettings, Modifier.size(40.dp)) {
                Icon(Icons.Outlined.Settings, "Settings", tint = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        if (onClose != null) {
            Floating { IconButton(onClick = onClose, Modifier.size(40.dp)) { Icon(Icons.Default.Close, "Done") } }
        }
    }
}

/** The rows without those inside a folder that is folded shut. */
private fun visible(rows: List<PinnedRow>, folded: Set<String>): List<PinnedRow> {
    var shut: UInt? = null
    return rows.filter { row ->
        shut?.let { depth ->
            if (row.depth > depth) return@filter false
            shut = null
        }
        val item = row.item
        if (item is RowItem.Folder && item.id in folded) shut = row.depth
        true
    }
}

/**
 * A part's small heading, maybe with actions at its end. TalkBack reads the
 * words as written, not the capitals.
 */
@Composable
private fun Heading(title: String, actions: @Composable () -> Unit = {}) {
    Row(Modifier.fillMaxWidth().padding(top = 22.dp, bottom = 4.dp).height(32.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(
            title.uppercase(),
            Modifier.weight(1f).semantics {
                heading()
                contentDescription = title
            },
            style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        actions()
    }
}

@Composable
private fun Note(text: String) {
    Text(
        text, Modifier.padding(vertical = 4.dp),
        style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

/** The favorites' tiles, four to a row, each as wide as the others. Its tiles are its own, so one can glide to another row. */
@Composable
private fun FavoriteGrid(modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    Layout(content, modifier.fillMaxWidth()) { tiles, constraints ->
        val gap = 10.dp.roundToPx()
        val between = 16.dp.roundToPx()
        val width = ((constraints.maxWidth - 3 * gap) / 4).coerceAtLeast(0)
        val placed = tiles.map { it.measure(Constraints.fixedWidth(width)) }
        val heights = placed.chunked(4).map { row -> row.maxOf { it.height } }
        layout(constraints.maxWidth, heights.sum() + between * (heights.size - 1).coerceAtLeast(0)) {
            var y = 0
            placed.chunked(4).forEachIndexed { i, row ->
                row.forEachIndexed { column, tile -> tile.place(column * (width + gap), y) }
                y += heights[i] + between
            }
        }
    }
}

/** A favorite: its mark with its name below. */
@Composable
private fun FavoriteTile(page: Page, modifier: Modifier, onOpen: () -> Unit) {
    Column(
        modifier
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onOpen)
            // Room above the tile for the waiting mark on its corner.
            .padding(top = 6.dp, bottom = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box {
            SiteMark(page.title, page.url, 58.dp)
            if (page.pending) Waiting(Modifier.align(Alignment.TopEnd).offset(5.dp, (-5).dp))
        }
        Text(
            page.title.ifEmpty { Address.site(page.url) }, Modifier.padding(top = 7.dp),
            style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1, overflow = TextOverflow.Ellipsis,
        )
    }
}

/** The last sync failed: what went wrong; a tap shows the settings, where it can be tried again. */
@Composable
private fun Failure(error: String, onSettings: () -> Unit) {
    Row(
        Modifier
            .padding(top = 14.dp)
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(MaterialTheme.colorScheme.error.copy(alpha = 0.1f))
            .clickable(onClick = onSettings)
            .padding(14.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(Icons.Default.Warning, null, tint = MaterialTheme.colorScheme.error)
        Column {
            Text("Could Not Sync", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
            Text(error, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

/** A card at the top of a space's page: a `title` with `text` below, and maybe a button. */
@Composable
private fun Card(title: String, text: String, action: @Composable () -> Unit = {}) {
    Column(
        Modifier
            .padding(top = 14.dp)
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surfaceContainer, RoundedCornerShape(22.dp))
            .padding(18.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Text(title, style = MaterialTheme.typography.titleMedium)
        Text(text, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        action()
    }
}

/** What the private space is, at its top. */
@Composable
private fun PrivateNote() = Card(
    "Private tabs",
    "Pages opened here leave no history, and their cookies and logins are gone when Magnetite quits. " +
        "Private tabs are not shown on your other devices, and not kept when the app ends.",
)

@Composable
private fun Invitation(onJoin: () -> Unit) = Card(
    "Your spaces from the desktop",
    "Join the sync chain of Magnetite on your computer to see its spaces, favorites and pinned tabs here.",
) { Button(onClick = onJoin) { Text("Join a Sync Chain") } }

/**
 * A page in a list: its mark, title and site; with `onClose`, a button to
 * close it. `marked`: the tab on screen, on a wash of the space's colour
 * that reaches past the rows' edge; `pending`: a change no desktop made
 * yet.
 */
@Composable
private fun PageRow(
    title: String,
    url: String,
    modifier: Modifier = Modifier,
    marked: Boolean = false,
    pending: Boolean = false,
    onOpen: () -> Unit,
    onClose: (() -> Unit)? = null,
) {
    val wash = MaterialTheme.colorScheme.primary.copy(alpha = 0.12f)
    Row(
        modifier
            .fillMaxWidth()
            .drawBehind {
                if (marked) {
                    val reach = 8.dp.toPx()
                    drawRoundRect(wash, Offset(-reach, 0f), Size(size.width + 2 * reach, size.height), CornerRadius(12.dp.toPx()))
                }
            }
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onOpen)
            .padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        SiteMark(title, url, 32.dp)
        Column(Modifier.weight(1f).padding(start = 12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    title.ifEmpty { Address.site(url) }, Modifier.weight(1f, fill = false), maxLines = 1, overflow = TextOverflow.Ellipsis,
                    fontWeight = if (marked) FontWeight.SemiBold else FontWeight.Normal,
                )
                if (pending) Waiting(Modifier.padding(start = 6.dp))
            }
            Text(
                Address.site(url), maxLines = 1, overflow = TextOverflow.Ellipsis,
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        if (onClose != null) {
            IconButton(onClick = onClose, Modifier.size(36.dp)) {
                Icon(Icons.Default.Close, "Close", Modifier.size(18.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

/** A folder of the pinned tree; a tap folds it. */
@Composable
private fun FolderRow(title: String, smart: Boolean, open: Boolean, pending: Boolean, toggle: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = toggle)
            .padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.width(32.dp), contentAlignment = Alignment.Center) {
            Icon(painterResource(R.drawable.ic_folder), null, tint = MaterialTheme.colorScheme.primary)
        }
        Column(Modifier.weight(1f).padding(start = 12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(title, Modifier.weight(1f, fill = false), maxLines = 1, overflow = TextOverflow.Ellipsis)
                if (pending) Waiting(Modifier.padding(start = 6.dp))
            }
            if (smart) {
                Text(
                    "Fills itself on the desktop",
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        if (!smart) {
            Icon(
                if (open) Icons.Default.KeyboardArrowDown else Icons.AutoMirrored.Filled.KeyboardArrowRight,
                if (open) "Open" else "Folded", tint = MaterialTheme.colorScheme.outline,
            )
        }
        Spacer(Modifier.width(6.dp))
    }
}

/** The mark of a change made here that no desktop of the chain made yet. */
@Composable
private fun Waiting(modifier: Modifier = Modifier) {
    Icon(
        painterResource(R.drawable.ic_waiting), "Waiting to sync",
        modifier
            .size(18.dp)
            .background(MaterialTheme.colorScheme.background, CircleShape)
            .padding(2.dp),
        tint = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

/**
 * A site's mark: its icon if one is kept (`Favicons`), else the first
 * letter of its name in a colour of its own, on a light wash of it.
 */
@Composable
fun SiteMark(title: String, url: String, size: Dp) {
    val shape = RoundedCornerShape(size * 0.28f)
    val icon = Favicons.image(url)
    if (icon != null) {
        Image(
            icon, null,
            // Icons are drawn for a light ground.
            Modifier
                .size(size)
                .background(Color.White, shape)
                .border(1.dp, MaterialTheme.colorScheme.outlineVariant, shape)
                .padding(size * 0.16f),
        )
    } else {
        val name = Address.site(url)
        val letter = (title.firstOrNull() ?: name.firstOrNull())?.uppercase() ?: "?"
        // The same site gets the same colour at every start, and the one
        // the iOS app gives it.
        val hue = abs(name.codePoints().asLongStream().reduce(5381L) { sum, char -> sum * 33 + char } % 360).toFloat()
        val dark = MaterialTheme.colorScheme.background.isDark
        Box(
            Modifier
                .size(size)
                .background(Color.hsv(hue, if (dark) 0.3f else 0.12f, if (dark) 0.28f else 0.97f), shape)
                .border(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f), shape),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                letter, color = Color.hsv(hue, if (dark) 0.35f else 0.55f, if (dark) 0.9f else 0.5f),
                fontSize = (size.value * 0.42f).sp, fontWeight = FontWeight.SemiBold,
            )
        }
    }
}
