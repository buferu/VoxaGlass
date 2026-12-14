package app.voxaglass

import android.app.Application
import android.content.ComponentName
import android.content.Context
import android.net.Uri
import androidx.compose.runtime.*
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.media3.common.*
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import app.voxaglass.core.*
import java.io.File
import java.util.Locale
import java.util.concurrent.Executors
import kotlinx.coroutines.*

enum class Sheet {
    Add, New, Edit, Batch, Details, Tools, Word, Voice, Speed, Player, Export, Language, Themes,
    History, Source, Script, Folder, Dictionary, Find, ImportUrl, Sleep, Sound, None
}

@Stable
class Studio(val app: Application) : AndroidViewModel(app) {
    private val store = Executors.newSingleThreadExecutor().asCoroutineDispatcher()
    private val library = CompletableDeferred<Library>()
    private val prefs = app.getSharedPreferences("studio", Context.MODE_PRIVATE)
    val system = Locale.getDefault().language.let { if (it in languages.keys) it else "en" }
    var lang by mutableStateOf(prefs.getString("lang", system) ?: system)
    val ru get() = lang == "ru"
    var stage by mutableIntStateOf(if (prefs.contains("lang")) 4 else 0)
    var theme by mutableIntStateOf(prefs.getInt("theme", 0))
    var profile by mutableIntStateOf(prefs.getInt("profile", 1))
    var selection by mutableStateOf<Set<String>>(emptySet())
    var haptic by mutableStateOf(prefs.getBoolean("haptic", true))
    var contrast by mutableStateOf(prefs.getBoolean("contrast", false))
    var voice by mutableStateOf(prefs.getString("voice", null) ?: if (ru) voices[0].key else voices[3].key)
    var auto by mutableStateOf(prefs.getBoolean("auto", true))
    var font by mutableIntStateOf(prefs.getInt("font", 0))
    var size by mutableIntStateOf(prefs.getInt("size", 24))
    var line by mutableFloatStateOf(prefs.getFloat("line", 1.4f))
    var mirror by mutableStateOf(false)
    var zen by mutableStateOf(false)
    var returnToPlayer by mutableStateOf(false)
    var refreshRunning by mutableStateOf(false)
    var catalogStatus by mutableStateOf("")
    var tab by mutableIntStateOf(0)
    var sheet by mutableStateOf(Sheet.None)
    var books by mutableStateOf<List<Book>>(emptyList())
    var loaded by mutableStateOf(false)
    var currentId by mutableStateOf(prefs.getString("id", ""))
    val book get() = books.find { it.id == currentId && it.deleted == 0L }
    var selected by mutableIntStateOf(0)
    var selectedWord by mutableIntStateOf(0)
    val cell get() = book?.cells?.getOrNull(selected)
    var history by mutableStateOf<List<Book>>(emptyList())
    var draft by mutableStateOf("")
    var pending by mutableStateOf<String?>(null)
    var message by mutableStateOf("")
    var exporting by mutableIntStateOf(-1)
    var format by mutableStateOf(Format.WAV)
    var video by mutableStateOf(Video())
    var targetFolder by mutableStateOf(prefs.getString("saf", null))
    var search by mutableStateOf("")
    var matches by mutableStateOf<Set<String>>(emptySet())
    var activeFilter by mutableStateOf("")
    var preview by mutableStateOf<Book?>(null)
    var voicesList by mutableStateOf(voices)
    var sources by mutableStateOf(prefs.getStringSet("sources", null).orEmpty().toList())
    var catalog by mutableStateOf<List<Remote>>(emptyList())
    var download by mutableStateOf("")
    var percent by mutableIntStateOf(0)
    private var transfer: Job? = null
    var sound by mutableStateOf(Sound(
        bands = List(10) { prefs.getInt("eq$it", 0) },
        compress = prefs.getBoolean("compress", false),
        gate = prefs.getBoolean("gate", false),
        room = prefs.getInt("room", 0),
    ))
    val speech = Speech(app).also { it.sound = sound }
    val lensSource by lazy { app.resources.openRawResource(R.raw.liquid).bufferedReader().use { it.readText() } }
    var spectrum by mutableStateOf<List<Float>>(emptyList())

    fun applySound(next: Sound) {
        sound = next
        speech.sound = next
        prefs.edit().apply {
            next.bands.forEachIndexed { i, db -> putInt("eq$i", db) }
            putBoolean("compress", next.compress)
            putBoolean("gate", next.gate)
            putInt("room", next.room)
        }.apply()
        if (playing && active?.id == book?.id) play(book, index, word.coerceAtLeast(0))
    }
    private val session = lazy {
        MediaController.Builder(app, SessionToken(app, ComponentName(app, PlaybackService::class.java))).buildAsync()
    }
    private val controller get() = session.value
    private var playingJob: Job? = null
    private var singleCell = false
    private var preparingPaused = false
    private var sleepJob: Job? = null
    var sleep by mutableIntStateOf(0)
    var active by mutableStateOf<Book?>(null)
    var playing by mutableStateOf(false)
    var loading by mutableStateOf(false)
    var index by mutableIntStateOf(0)
    var word by mutableIntStateOf(-1)
    var time by mutableIntStateOf(0)
    var duration by mutableIntStateOf(0)
    var loop by mutableStateOf(false)
    var speed by mutableFloatStateOf(1f)
    var rtf by mutableDoubleStateOf(0.0)
    private val player get() = if (session.isInitialized() && controller.isDone && !controller.isCancelled) controller.get() else null
    private val clips = mutableListOf<Clip>()

    fun t(en: String, rus: String) = if (ru) rus else en
    fun label(v: Voice) = t(v.en, v.ru)
    fun fail(e: Throwable) {
        if (e is CancellationException) throw e
        android.util.Log.w("VoxaGlass", e.javaClass.simpleName + " " + e.stackTrace.firstOrNull())
        message = t("Couldn’t finish. Check the file or connection and retry.", "Не удалось завершить. Проверьте файл или подключение и повторите.")
    }

    init {
        viewModelScope.launch {
            runCatching {
                val repo = withContext(store) { Library(app) }
                library.complete(repo)
                books = withContext(store) { repo.all() }
                if (book == null) currentId = books.firstOrNull { it.deleted == 0L && !it.archived }?.id
                speed = book?.speed ?: 1f
                setProfiles(withContext(store) { studioProfiles(app) + installed(app) })
                catalog = withContext(store) { sources.flatMap { sourceIndex(app, it, true) } }
                loaded = true
            }.onFailure { library.completeExceptionally(it); fail(it) }
        }
    }

    fun persist() {
        prefs.edit().apply {
            if (stage == 4) putString("lang", lang)
            putString("id", currentId)
            putString("voice", voice)
            putBoolean("auto", auto)
            putInt("theme", theme)
            putInt("font", font)
            putInt("size", size)
            putFloat("line", line)
            putInt("profile", profile)
            putBoolean("contrast", contrast)
            putBoolean("haptic", haptic)
            putString("saf", targetFolder)
            putStringSet("sources", sources.toSet())
        }.apply()
    }

    fun finishIntro() {
        stop()
        stage = 4
        persist()
        pending?.let { draft = it; pending = null; sheet = Sheet.New }
    }

    fun save(b: Book, open: Boolean = false) {
        val updated = b.copy(modified = System.currentTimeMillis())
        runCatching { updated.validate() }.onFailure { fail(it); return }
        books = (listOf(updated) + books.filterNot { it.id == b.id }).sortedByDescending { it.pinned }
        if (open) open(updated)
        if (updated.deleted != 0L && currentId == updated.id) {
            stop()
            currentId = books.firstOrNull { it.deleted == 0L && !it.archived }?.id
        }
        viewModelScope.launch {
            runCatching { withContext(store) { library.await().save(updated) } }.onFailure { fail(it) }
        }
    }

    fun open(b: Book) {
        if (active?.id != b.id) stop()
        currentId = b.id
        zen = false
        speed = b.speed
        selection = emptySet()
        selected = 0
        index = 0
        tab = 1
        sheet = Sheet.None
        persist()
    }

    fun query(q: String) {
        search = q
        viewModelScope.launch {
            val result = withContext(store) { library.await().search(q) }
            if (q == search) matches = result
        }
    }

    fun versions() {
        val id = currentId ?: return
        viewModelScope.launch {
            history = withContext(store) { library.await().history(id) }
            sheet = Sheet.History
        }
    }

    fun edit(cells: List<Cell>) {
        val b = book ?: return
        stop()
        save(b.copy(cells = cells))
        selection = emptySet()
        if (cells.isEmpty()) zen = false
        selected = selected.coerceIn(0, cells.lastIndex.coerceAtLeast(0))
        sheet = Sheet.None
    }

    private fun setProfiles(list: List<Voice>) {
        voicesList = list.distinctBy { it.key }
        speech.profiles = voicesList
    }

    private var lastRefresh = 0L
    fun syncProfiles(force: Boolean = false) {
        if (refreshRunning || !loaded || (!force && System.currentTimeMillis() - lastRefresh < 900000)) return
        refreshRunning = true
        viewModelScope.launch {
            try {
                setProfiles(withContext(Dispatchers.IO) { refreshStudio(app) + installed(app) })
                lastRefresh = System.currentTimeMillis()
                catalogStatus = "GitHub"
            } catch (e: Exception) {
                if (e is CancellationException) throw e
                catalogStatus = t("Offline", "Локально")
            } finally { refreshRunning = false }
        }
    }

    fun currentVoice(b: Book? = book): Voice? {
        val c = b?.cells?.getOrNull(index)
        val chosen = b?.voice.orEmpty().ifEmpty { voice }
        val id = c?.voice.orEmpty().ifEmpty { voiceFor(c?.text.orEmpty(), chosen, auto) }
        return voicesList.find { it.key == id }
    }

    fun openVoices(playerContext: Boolean) {
        returnToPlayer = playerContext
        sheet = Sheet.Voice
    }

    fun dismissPanel() {
        sheet = if (sheet == Sheet.Voice && returnToPlayer) Sheet.Player else Sheet.None
        returnToPlayer = false
    }

    fun chooseVoice(v: Voice?, fromPlayer: Boolean = false) {
        val b = book
        val at = index
        val start = word.coerceAtLeast(0)
        val resume = active?.id == b?.id && active != null &&
            (if (loading) !preparingPaused else player?.playWhenReady == true && word >= 0)
        val paused = active != null && active?.id == b?.id && !resume && word >= 0
        stop()
        auto = v == null
        if (v != null) voice = v.key
        persist()
        if (b != null) {
            val next = b.withReadingVoice(voice, at, fromPlayer || resume || paused)
            if (next != b) save(next)
            index = at.coerceIn(0, b.cells.lastIndex.coerceAtLeast(0))
            if (resume || paused) play(next, index, start, single = singleCell, startPaused = paused)
        }
    }

    fun newBlank(title: String = "") {
        activeFilter = ""
        query("")
        val name = title.trim().ifEmpty { t("Notebook", "Блокнот") + " " + (books.size + 1) }
        save(Book(name, emptyList()), true)
        draft = ""
    }

    fun stop() {
        playingJob?.cancel()
        player?.stop()
        player?.clearMediaItems()
        playing = false
        spectrum = emptyList()
        loading = false
        active = null
        word = -1
        time = 0
        index = 0
        clips.clear()
    }

    fun play(b: Book? = book, cell: Int = 0, from: Int = 0, single: Boolean = false, startPaused: Boolean = false) {
        if (b == null || b.cells.isEmpty()) return
        stop()
        val chosen = voice
        val detect = auto
        active = b
        singleCell = single
        preparingPaused = startPaused
        index = cell
        word = from
        speed = b.speed
        loading = true
        playingJob = viewModelScope.launch {
            try {
                while (!controller.isDone) delay(25)
                val p = requireNotNull(player)
                val parts = withContext(Dispatchers.Default) { b.segments(cell, from, single) }
                require(parts.isNotEmpty())
                // Running offsets keep each playhead update constant-time on long scripts.
                val offsets = IntArray(parts.size + 1)
                duration = b.duration
                var complete = false
                launch {
                    for ((i, part) in parts.withIndex()) {
                        val clip = speech.render(b, part, chosen, detect)
                        ensureActive()
                        rtf = speech.rtf
                        offsets[i + 1] = offsets[i] + clip.duration
                        clips.add(clip)
                        val metadata = MediaMetadata.Builder().setTitle(b.title).setArtist("VoxaGlass").build()
                        p.addMediaItem(MediaItem.Builder().setUri(Uri.fromFile(clip.file)).setMediaMetadata(metadata).build())
                        if (i == 0 || p.playbackState == Player.STATE_ENDED) {
                            p.seekTo(i, 0)
                            p.setPlaybackSpeed(speed)
                            p.prepare()
                            if (i == 0 && startPaused) p.pause() else p.play()
                        }
                        if (i == 0) loading = false
                    }
                    complete = true
                }
                while (isActive) {
                    p.playerError?.let { throw it }
                    playing = p.playWhenReady && p.playbackState != Player.STATE_ENDED
                    val pos = p.currentMediaItemIndex
                    clips.getOrNull(pos)?.let { clip ->
                        index = clip.segment.cell
                        val at = p.currentPosition.toInt()
                        if (sheet == Sheet.Player) spectrum = clip.spectrum.getOrNull((at - clip.segment.pre) / 50).orEmpty()
                        word = clip.cues.lastOrNull { it.ms <= at }?.index ?: clip.segment.from
                        time = offsets[pos] + at
                        duration = if (complete) offsets.last() else maxOf(time, b.duration)
                    }
                    if (complete && p.playbackState == Player.STATE_ENDED) {
                        if (loop) { p.seekTo(0, 0); p.play() } else {
                            index = parts.last().cell
                            duration = offsets.last()
                            time = duration
                            break
                        }
                    }
                    delay(if (playing) 50 else 120)
                }
                playing = false
                word = -1
            } catch (e: Exception) {
                if (e !is CancellationException) { loading = false; active = null; playing = false; fail(e) }
            }
        }
    }

    fun toggle() {
        when {
            loading -> stop()
            active == null || active?.id != book?.id || player?.playbackState == Player.STATE_ENDED -> play()
            player?.playWhenReady == true -> player?.pause()
            else -> player?.play()
        }
    }

    fun seek(at: Int) {
        var rest = at.coerceAtLeast(0)
        for ((i, clip) in clips.withIndex()) {
            if (rest < clip.duration || i == clips.lastIndex) {
                player?.seekTo(i, rest.coerceAtMost(clip.duration).toLong())
                return
            }
            rest -= clip.duration
        }
    }

    fun changeSpeed(v: Float, commit: Boolean = true) {
        if (!v.isFinite()) return
        speed = v.coerceIn(.1f, 5f)
        player?.setPlaybackSpeed(speed)
        if (commit) book?.let { save(it.copy(speed = speed)) }
    }

    fun timer(min: Int) {
        sleepJob?.cancel()
        sleep = min
        if (min > 0) sleepJob = viewModelScope.launch {
            while (sleep > 0) { delay(60000); sleep-- }
            player?.pause()
        }
    }

    fun export(uri: Uri, b: Book, type: Format) {
        if (exporting >= 0) return
        exporting = 0
        viewModelScope.launch {
            runCatching {
                withContext(Dispatchers.IO) {
                    val tmp = File.createTempFile("vox", "." + type.name.lowercase(), app.cacheDir)
                    try {
                        renderFile(tmp, type, b, speech, voice, auto, video) { exporting = it }
                        requireNotNull(app.contentResolver.openOutputStream(uri, "wt")).use { out ->
                            tmp.inputStream().use { it.copyTo(out) }
                        }
                    } finally {
                        tmp.delete()
                    }
                }
                message = t("File saved", "Файл сохранён")
            }.onFailure(::fail)
            exporting = -1
        }
    }

    fun import(uri: Uri) {
        viewModelScope.launch {
            runCatching {
                val result = withContext(Dispatchers.IO) { importFile(app, uri) }
                when (result) {
                    is Book -> save(result.copy(id = newId(), deleted = 0L, archived = false), true)
                    is Voice -> { setProfiles(withContext(Dispatchers.IO) { studioProfiles(app) + installed(app) }); sheet = Sheet.Voice }
                    is String -> { draft = result; sheet = Sheet.New }
                }
            }.onFailure(::fail)
        }
    }

    fun source(url: String, article: Boolean = false) {
        viewModelScope.launch {
            runCatching {
                if (article) {
                    draft = withContext(Dispatchers.IO) { readArticle(url) }
                    sheet = Sheet.New
                } else {
                    val entries = withContext(Dispatchers.IO) { sourceIndex(app, url, false) }
                    sources = (sources + url).distinct()
                    catalog = catalog.filterNot { it.source == url } + entries
                    persist()
                    sheet = Sheet.None
                }
            }.onFailure(::fail)
        }
    }

    fun fetch(entry: Remote) {
        if (download.isNotEmpty()) { transfer?.cancel(); return }
        percent = 0
        download = entry.url
        transfer = viewModelScope.launch {
            try {
                val file = withContext(Dispatchers.IO) { fetchVerified(app, entry) { percent = it } }
                import(Uri.fromFile(file))
            } catch (e: Exception) {
                if (e !is CancellationException) fail(e)
            } finally { download = "" }
        }
    }

    override fun onCleared() {
        if (session.isInitialized()) MediaController.releaseFuture(controller)
        if (library.isCompleted && !library.isCancelled) {
            CoroutineScope(store).launch { library.await().close(); store.close() }
        } else store.close()
    }
}
