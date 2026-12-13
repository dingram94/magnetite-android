package org.magnetitebrowser.android.model

import android.content.Context
import android.os.Handler
import android.os.Looper
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import uniffi.magnetite_mobile_core.History
import uniffi.magnetite_mobile_core.Visit
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.withContext
import java.util.concurrent.Executors

/**
 * The pages visited on this device (the core's `History`): address, title
 * and time, kept for the period Settings chooses and never synced. Pages of
 * private spaces are not recorded (`Browser.page`).
 *
 * The core runs on a thread of its own, from reading the visits kept on,
 * so its reads and writes stay off the main thread and in order; a read
 * comes after the changes before it.
 */
class BrowsingHistory(context: Context) {
    private val queue = Executors.newSingleThreadExecutor()
    private val thread = queue.asCoroutineDispatcher()
    /** Made first on the queue: what runs there after it has it. */
    private val made = queue.submit<History> { History(context.filesDir.path) }
    private val core: History get() = made.get()
    private val main = Handler(Looper.getMainLooper())

    /** How many days visits stay; 0: none are recorded (the core then records nothing). */
    var keepDays by mutableIntStateOf(DEFAULT_DAYS)
        private set
    /** Goes up with every change: what lists visits reads them again when it does. */
    var changes by mutableIntStateOf(0)
        private set

    /** A period was chosen since the start: the one kept is not read over it. */
    private var chosen = false

    init {
        queue.execute {
            val days = core.keepDays().toInt()
            main.post { if (!chosen) keepDays = days }
        }
    }

    /** A page went to `url` (`title`: the one it has then, if any). */
    fun visit(url: String, title: String) {
        if (keepDays > 0) run { it.visit(url, title) }
    }

    /** The page at `url` named itself. */
    fun name(url: String, title: String) {
        if (keepDays > 0 && title.isNotEmpty()) run { it.name(url, title) }
    }

    /** The visits whose title or address holds `query`, newest first. */
    suspend fun visits(query: String = "", limit: Int = 500): List<Visit> =
        withContext(thread) { core.visits(query, limit.toUInt()) }

    /** Visited pages for the address field, best match first. */
    suspend fun suggestions(query: String, limit: Int = 4): List<Visit> =
        withContext(thread) { core.suggest(query, limit.toUInt()) }

    fun remove(visit: Visit) = run { it.remove(visit.id) }

    /** Remove the visits from `since` on (milliseconds since 1970), or all of them. */
    fun clear(since: Long?) = run { it.clear(since?.div(1000)) }

    fun keep(days: Int) {
        chosen = true
        keepDays = days
        run { it.setKeepDays(days.toUInt()) }
    }

    /** Write what is not written yet (the app goes to the background). */
    fun save() {
        queue.execute { core.save() }
    }

    private fun run(change: (History) -> Unit) {
        queue.execute { change(core) }
        changes++
    }

    companion object {
        /** The periods Settings offers, in days. */
        val periods = listOf(7, 30, 90, 365, 0)
        /** The core's, until it has read what was chosen. */
        private const val DEFAULT_DAYS = 90
    }
}

/** What a row shows: the page's title, or its site while it has none. */
val Visit.label get() = title.ifEmpty { Address.site(url) }
