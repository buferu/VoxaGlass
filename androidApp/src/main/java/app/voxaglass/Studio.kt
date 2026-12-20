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
import kotlinx.serialization.encodeToString
import android.view.KeyEvent

enum class Sheet {
    Add, New, Edit, Batch, Details, Tools, Word, Voice, Speed, Player, Export, Language, Themes,
    History, Source, Script, Folder, Dictionary, Find, ImportUrl, Sleep, Sound, Rehearse, None
}

@Stable
class Studio(val app: Application) : AndroidViewModel(app) {
    val releases = ReleaseCheck(app)
    fun checkUpdates(manual: Boolean = false) = releases.check(viewModelScope, manual)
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
    var speakHeadings by mutableStateOf(prefs.getBoolean("speakHeadings", false))
    var clickToPlay by mutableStateOf(prefs.getBoolean("clickToPlay", true))
    var bookSelection by mutableStateOf<Set<String>>(emptySet())
    var confirmation by mutableStateOf<Confirmation?>(null)
    var finding by mutableStateOf(false)
    var cellQuery by mutableStateOf("")
    var jumpTo by mutableIntStateOf(-1)
    var readingHeading by mutableStateOf(false)
    var haptic by mutableStateOf(prefs.getBoolean("haptic", true))
    var contrast by mutableStateOf(prefs.getBoolean("contrast", false))
    var voice by mutableStateOf(prefs.getString("voice", null) ?: if (ru) voices[0].key else voices[1].key)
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
    var publication by mutableStateOf(Publication())
    var includeCache by mutableStateOf(false)
    var incoming by mutableStateOf<Book?>(null)
    var shareFile by mutableStateOf<Uri?>(null)
    private var defaults: NotebookSettings? = null

    fun settings(b: Book) = NotebookSettings(sound, pace, voice, auto, speakHeadings, font, size, line,
        theme, b.rules, b.speed, optics, publication)

    private fun restore(config: NotebookSettings) {
        stop()
        voice = config.voice.ifBlank { voice }
        auto = config.auto
        speakHeadings = config.headings
        speech.headings = config.headings
        font = config.font
        size = config.size
        line = config.line
        theme = config.theme
        optics = config.optics
        publication = config.metadata
        applySound(config.sound)
        pacing(config.pacing)
    }

    fun acceptProject(b: Book, apply: Boolean) {
        incoming = null
        val copy = if (apply) b else b.copy(snapshot = "", voice = "", speed = 1f,
            cells = b.cells.map { it.copy(voice = "", speed = 1f, pause = 350, before = 0, pitch = 0f, gain = 0f, pan = 0f) })
        save(copy, true)
    }

    private suspend fun writeProject(tmp: File, b: Book, config: NotebookSettings, audio: Boolean) {
        val root = app.filesDir.resolve("projects/${b.id}")
        val files = root.resolve("media").listFiles().orEmpty().filter { it.isFile }.toMutableList()
        val folder = tmp.resolveSibling(tmp.name + "-parts")
        try {
            if (audio && android.os.Build.VERSION.SDK_INT >= 29) {
                val cache = folder.resolve("audio_cache")
                cache.mkdirs()
                val wave = folder.resolve("speech.wav")
                renderFile(wave, Format.WAV, b, speech, config.voice, config.auto, video) { exporting = it / 2 }
                val opus = cache.resolve("speech.opus")
                withTimeout(600000) { encodeOpus(wave, opus) }
                files.add(opus)
            }
            ProjectArchive.write(b.copy(snapshot = codec.encodeToString(config)), tmp.outputStream(), files)
        } finally { folder.deleteRecursively() }
    }
    var video by mutableStateOf(Video())
    var targetFolder by mutableStateOf(prefs.getString("saf", null))
    var search by mutableStateOf("")
    var matches by mutableStateOf<Set<String>>(emptySet())
    var activeFilter by mutableStateOf("")
    var preview by mutableStateOf<Book?>(null)
    var collection by mutableStateOf(voices)
        private set
    var voicesList by mutableStateOf(voices)
        private set
    val audition = Audition(app)
    private var available by mutableStateOf(emptySet<String>())
    var filters by mutableStateOf(VoiceFilters())
    var filterOpen by mutableStateOf(false)
    var sources by mutableStateOf(prefs.getStringSet("sources", null).orEmpty().toList())
    var catalog by mutableStateOf<List<Remote>>(emptyList())
    var download by mutableStateOf("")
    var percent by mutableIntStateOf(0)
    private var transfer: Job? = null
    var pace by mutableStateOf(runCatching { codec.decodeFromString<Pacing>(prefs.getString("pace", "{}")!!) }.getOrDefault(Pacing()))
        private set
    fun pacing(value: Pacing) {
        pace = value
        speech.pace = value
        persist()
        restartIfActive()
    }
    var sound by mutableStateOf(Sound(
        clarity = prefs.getBoolean("clarity", false),
        bands = List(10) { prefs.getInt("eq$it", 0) },
        compress = prefs.getBoolean("compress", false),
        gate = prefs.getBoolean("gate", false),
        room = prefs.getInt("room", 0),
    ))
    val speech = Speech(app).also { it.pace = pace; it.sound = sound; it.headings = speakHeadings }
    private val limitedGraphics by lazy {
        val manager = app.getSystemService(android.app.ActivityManager::class.java)
        val info = android.app.ActivityManager.MemoryInfo()
        manager.getMemoryInfo(info)
        manager.isLowRamDevice || info.totalMem < 3L * 1024 * 1024 * 1024
    }
    val useBackdrop get() = !contrast && (profile == 0 || (profile == 1 && !limitedGraphics))
    val lensSource by lazy { app.resources.openRawResource(R.raw.liquid).bufferedReader().use { it.readText() } }
    var spectrum by mutableStateOf<List<Float>>(emptyList())

    fun applySound(next: Sound) {
        sound = next
        speech.sound = next
        prefs.edit().apply {
            next.bands.forEachIndexed { i, db -> putInt("eq$i", db) }
            putBoolean("compress", next.compress)
            putBoolean("gate", next.gate)
            putBoolean("clarity", next.clarity)
            putInt("room", next.room)
        }.apply()
        restartIfActive()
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
        PlaybackService.buttons = ::button
        viewModelScope.launch {
            runCatching {
                val repo = withContext(store) { Library(app) }
                library.complete(repo)
                books = withContext(store) { repo.all() }
                if (book == null) currentId = books.firstOrNull { it.deleted == 0L && !it.archived }?.id
                speed = book?.speed ?: 1f
                catalog = withContext(store) { (listOf(INDEX_URL) + sources).distinct().flatMap { runCatching { sourceIndex(app, it, true) }.getOrDefault(emptyList()) } }
                setProfiles(loadProfiles())
                loaded = true
            }.onFailure { library.completeExceptionally(it); fail(it) }
        }
    }

    fun persist() {
        prefs.edit().apply {
            if (stage == 4) putString("lang", lang)
            putString("pace", codec.encodeToString(pace))
            putString("id", currentId)
            putString("voice", voice)
            putBoolean("auto", auto)
            putInt("theme", theme)
            putInt("font", font)
            putInt("size", size)
            putFloat("line", line)
            putInt("profile", profile)
            putBoolean("contrast", contrast)
            putBoolean("speakHeadings", speakHeadings)
            putBoolean("clickToPlay", clickToPlay)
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
        val now = System.currentTimeMillis()
        val updated = b.copy(modified = now, created = b.created.takeIf { it > 0 } ?: b.modified.takeIf { it > 0 } ?: now,
            snapshot = if (b.snapshot.isNotEmpty() && b.id == currentId) codec.encodeToString(settings(b)) else b.snapshot)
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
        if (b.id != currentId) {
            disconnect()
            defaults?.let(::restore)
            defaults = null
            publication = Publication(language = lang, tags = b.tags.take(1024))
            if (b.snapshot.isNotEmpty()) {
                defaults = settings(b)
                restore(codec.decodeFromString<NotebookSettings>(b.snapshot))
            }
        }
        if (active?.id != b.id) stop()
        currentId = b.id
        bookSelection = emptySet()
        finding = false
        cellQuery = ""
        jumpTo = -1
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

    fun trashSelected() {
        val now = System.currentTimeMillis()
        val ids = bookSelection
        val changed = books.filter { it.deleted == 0L && it.id in ids }.map { it.copy(deleted = now, modified = now) }
        if (changed.isEmpty()) return
        bookSelection = emptySet()
        if (currentId in ids) disconnect()
        if (active?.id in ids) stop()
        viewModelScope.launch {
            runCatching {
                withContext(store) { library.await().saveTogether(changed) }
                books = books.map { if (it.id in ids) it.copy(deleted = now, modified = now) else it }
                if (currentId in ids) {
                    currentId = books.firstOrNull { it.deleted == 0L && !it.archived }?.id
                    persist()
                }
                message = t("Moved to trash", "Перемещено в корзину")
            }.onFailure(::fail)
        }
    }

    fun restartIfActive() {
        val b = active ?: return
        val paused = if (loading) preparingPaused else player?.playWhenReady != true
        if (word >= 0) play(b, index, word.coerceAtLeast(0), singleCell, paused)
    }

    fun resetSettings() {
        disconnect()
        stop()
        timer(0)
        transfer?.cancel()
        prefs.edit().clear().apply()
        releases.reset()
        lang = system
        voice = if (ru) voices[0].key else voices[1].key
        theme = 0
        profile = 1
        font = 0
        size = 24
        line = 1.4f
        clickToPlay = true
        speakHeadings = false
        speech.headings = false
        filters = VoiceFilters()
        contrast = false
        auto = true
        haptic = true
        loop = false
        mirror = false
        zen = false
        video = Video()
        format = Format.WAV
        targetFolder = null
        sources = emptyList()
        catalog = emptyList()
        viewModelScope.launch { setProfiles(loadProfiles()) }
        activeFilter = ""
        query("")
        pacing(Pacing())
        applySound(Sound())
        persist()
        message = t("Settings restored", "Настройки сброшены")
    }

    fun versions() {
        val id = currentId ?: return
        viewModelScope.launch {
            history = withContext(store) { library.await().history(id) }
            sheet = Sheet.History
        }
    }

    fun edit(cells: List<Cell>) {
        disconnect()
        val b = book ?: return
        stop()
        save(b.copy(cells = cells))
        selection = emptySet()
        if (cells.isEmpty()) zen = false
        selected = selected.coerceIn(0, cells.lastIndex.coerceAtLeast(0))
        sheet = Sheet.None
    }

    private suspend fun loadProfiles(refresh: Boolean = false) = withContext(Dispatchers.IO) {
        val bank = if (refresh) refreshStudio(app) else studioProfiles(app)
        val list = (bank + catalog.mapNotNull { it.profile } + installed(app)).distinctBy { it.key }
        list to list.filter { it.pack == null || localModel(app, it.model) != null }.map { it.key }.toSet()
    }

    private fun setProfiles(data: Pair<List<Voice>, Set<String>>) {
        collection = data.first
        available = data.second
        voicesList = collection.filter { it.key in available }
        speech.profiles = voicesList
    }

    fun hasVoice(v: Voice) = v.key in available

    fun installVoice(v: Voice) {
        val pack = v.pack ?: return
        if (download == pack.url) { if (percent < 100) transfer?.cancel(); return }
        if (download.isNotEmpty()) { message = t("A download is in progress", "Дождитесь загрузки"); return }
        percent = 0
        download = pack.url
        transfer = viewModelScope.launch {
            try {
                withContext(Dispatchers.IO) {
                    val entry = Remote("bank-2", pack.url, pack.sha, v.en, v.ru, true)
                    val archive = fetchVerified(app, entry) { percent = it.coerceAtMost(99) }
                    try {
                        ensureActive()
                        check(pack.size == 0L || archive.length() == pack.size)
                        percent = 100
                        java.util.zip.ZipInputStream(archive.inputStream().buffered()).use { install(app, it, v.model) }
                    } finally { archive.delete() }
                }
                setProfiles(loadProfiles())
                message = label(v) + t(" is ready", " · Установлено")
            } catch (e: Exception) {
                if (e is CancellationException) throw e
                message = t("Download failed. Tap the arrow to retry.", "Загрузка не удалась. Нажмите стрелку ещё раз.")
            } finally { download = "" }
        }
    }

    fun listen(v: Voice) {
        if (v.sample.isEmpty()) {
            play(Book(label(v), listOf(Cell(if (v.key.startsWith("ru")) "Проверка голоса." else "This is a sound check.", voice = v.key))))
            return
        }
        if (player?.playWhenReady == true) player?.pause()
        audition.toggle(v, viewModelScope) {
            message = t("Preview unavailable. Check your connection.", "Пример недоступен. Проверьте соединение.")
        }
    }

    private var lastRefresh = 0L
    fun syncProfiles(force: Boolean = false) {
        if (refreshRunning || !loaded || (!force && System.currentTimeMillis() - lastRefresh < 900000)) return
        refreshRunning = true
        viewModelScope.launch {
            try {
                val latest = withContext(Dispatchers.IO) { sourceIndex(app, INDEX_URL, false) }
                catalog = latest + catalog.filterNot { it.source == INDEX_URL }
                setProfiles(loadProfiles(refresh = true))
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
        return collection.find { it.key == id }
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

    private var nextPhrase: Segment? = null
    private var resumeBook: Book? = null
    private var lastPhrase: Segment? = null
    var waiting by mutableStateOf(false)
        private set
    fun repeatPhrase() {
        val b = active ?: return
        val last = clips.getOrNull(player?.currentMediaItemIndex ?: -1)?.segment ?: lastPhrase ?: return
        play(b, last.cell, last.from, singleCell)
    }

    fun trigger() {
        val phrase = nextPhrase
        val b = resumeBook ?: active
        when {
            waiting && phrase != null && b != null -> play(b, phrase.cell, phrase.from, singleCell, skipHeading = !phrase.heading)
            !loading -> toggle()
        }
    }

    fun button(code: Int): Boolean {
        if (!pace.shadow || book == null || stage != 4) return false
        when (code) {
            KeyEvent.KEYCODE_MEDIA_PREVIOUS, KeyEvent.KEYCODE_PAGE_UP -> repeatPhrase()
            KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE, KeyEvent.KEYCODE_HEADSETOOK, KeyEvent.KEYCODE_MEDIA_NEXT,
            KeyEvent.KEYCODE_PAGE_DOWN -> trigger()
            else -> return false
        }
        return true
    }

    fun whisper(text: String) {
        if (text.isBlank()) return
        val previous = active?.takeIf { it.id == book?.id }
        val resume = nextPhrase ?: clips.getOrNull(player?.currentMediaItemIndex ?: -1)?.segment
        play(Book("VoxaGlass", listOf(Cell(text.take(400), pause = 0))))
        if (previous != null) {
            resumeBook = previous
            nextPhrase = resume
        }
    }

    fun stop() {
        nextPhrase = null
        lastPhrase = null
        resumeBook = null
        waiting = false
        audition.stop()
        playingJob?.cancel()
        player?.stop()
        player?.clearMediaItems()
        playing = false
        spectrum = emptyList()
        readingHeading = false
        loading = false
        active = null
        word = -1
        time = 0
        index = 0
        clips.clear()
    }

    fun play(b: Book? = book, cell: Int = 0, from: Int = 0, single: Boolean = false, startPaused: Boolean = false, skipHeading: Boolean = false) {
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
                val config = if (b.id == book?.id) pace else Pacing(numbers = pace.numbers)
                val queue = withContext(Dispatchers.Default) {
                    b.segments(cell, from, single, speakHeadings, config).dropWhile { skipHeading && it.heading }
                }
                val manual = config.shadow && config.wait
                val parts = if (manual) queue.take(1) else queue
                if (manual) nextPhrase = queue.getOrNull(1)
                require(parts.isNotEmpty())
                val missing = parts.firstNotNullOfOrNull { part ->
                    val key = b.cells[part.cell].voice.ifEmpty { voiceFor(part.text, b.voice.ifEmpty { chosen }, detect) }
                    collection.firstOrNull { it.key == key && !hasVoice(it) }
                }
                if (missing != null) {
                    stop()
                    message = t("Install the voice in Catalog", "Установите голос в каталоге") + " · " + label(missing)
                    return@launch
                }
                // Running offsets keep each playhead update constant-time on long scripts.
                val offsets = IntArray(parts.size + 1)
                duration = b.duration
                var complete = false
                launch {
                    for ((i, part) in parts.withIndex()) {
                        while (i > p.currentMediaItemIndex + 2) delay(300)
                        val clip = withContext(Dispatchers.IO) {
                            speech.render(b, part, chosen, detect).forEar(config, b.cells[part.cell].pan)
                        }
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
                            if (i == 0 && preparingPaused) p.pause() else p.play()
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
                        lastPhrase = clip.segment
                        index = clip.segment.cell
                        val at = p.currentPosition.toInt()
                        if (sheet == Sheet.Player) spectrum = clip.spectrum.getOrNull((at - clip.segment.pre) / 50).orEmpty()
                        readingHeading = clip.segment.heading
                        word = if (readingHeading) 0 else clip.cues.lastOrNull { it.ms <= at }?.index ?: clip.segment.from
                        time = offsets[pos] + at
                        duration = if (complete) offsets.last() else maxOf(time, b.duration)
                    }
                    if (complete && p.playbackState == Player.STATE_ENDED) {
                        if (loop && !manual && nextPhrase == null) { p.seekTo(0, 0); p.play() } else {
                            index = parts.last().cell
                            waiting = nextPhrase != null
                            duration = offsets.last()
                            time = duration
                            break
                        }
                    }
                    delay(if (playing) 50 else 120)
                }
                playing = false
                readingHeading = false
                word = -1
            } catch (e: Exception) {
                if (e !is CancellationException) { loading = false; active = null; playing = false; fail(e) }
            }
        }
    }

    fun toggle() {
        when {
            waiting -> trigger()
            loading -> { preparingPaused = !preparingPaused }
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

    var deskUrl by mutableStateOf("")
        private set
    private var desk: RemoteDesk? = null
    fun disconnect() {
        desk?.close()
        desk = null
        deskUrl = ""
    }

    fun connect() {
        val b = book ?: return
        disconnect()
        val host = RemoteDesk(this, b.id)
        desk = host
        viewModelScope.launch {
            try {
                val url = host.start()
                if (desk === host) deskUrl = url else host.close()
            } catch (e: Exception) {
                host.close()
                if (desk === host) {
                    disconnect()
                    message = t("Connect to trusted Wi-Fi first", "Подключитесь к доверенной сети Wi-Fi")
                }
            }
        }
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
        val config = settings(b)
        val audio = includeCache
        viewModelScope.launch {
            runCatching {
                withContext(Dispatchers.IO) {
                    val tmp = File.createTempFile("vox", "." + type.name.lowercase(), app.cacheDir)
                    try {
                        if (type == Format.ASUF) writeProject(tmp, b, config, audio)
                        else renderFile(tmp, type, b, speech, voice, auto, video) { exporting = it }
                        requireNotNull(app.contentResolver.openOutputStream(uri, "wt")).use { out ->
                            tmp.inputStream().use { it.copyTo(out) }
                        }
                    } finally {
                        tmp.delete()
                    }
                }
                if (type == Format.ASUF) shareFile = uri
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
                    is Book -> if (result.snapshot.isEmpty()) save(result, true) else incoming = result
                    is Voice -> { setProfiles(loadProfiles()); sheet = Sheet.Voice }
                    is String -> { draft = result; sheet = Sheet.New }
                }
            }.onFailure(::fail)
        }
    }

    fun removeSource(src: String) {
        sources = sources - src
        catalog = catalog.filterNot { it.source == src }
        persist()
        viewModelScope.launch { setProfiles(loadProfiles()) }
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
                    setProfiles(loadProfiles())
                    persist()
                    sheet = Sheet.None
                }
            }.onFailure(::fail)
        }
    }

    fun fetch(entry: Remote) {
        if (download.isNotEmpty()) { if (download == entry.url) transfer?.cancel(); return }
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
        disconnect()
        PlaybackService.buttons = null
        audition.stop()
        if (session.isInitialized()) MediaController.releaseFuture(controller)
        if (library.isCompleted && !library.isCancelled) {
            CoroutineScope(store).launch { library.await().close(); store.close() }
        } else store.close()
    }
}
