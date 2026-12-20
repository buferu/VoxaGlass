package app.voxaglass

import android.app.Application
import android.content.ComponentName
import android.content.Context
import android.net.Uri
import android.view.KeyEvent
import androidx.compose.runtime.*
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.media3.common.*
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import app.voxaglass.core.*
import kotlinx.coroutines.*
import kotlinx.serialization.encodeToString
import java.io.File
import java.util.Locale
import java.util.concurrent.Executors

enum class Sheet {
    Add,
    New,
    Edit,
    Batch,
    Details,
    Tools,
    Word,
    Voice,
    Speed,
    Player,
    Export,
    Language,
    Themes,
    History,
    Source,
    Script,
    Folder,
    Dictionary,
    Find,
    ImportUrl,
    Sleep,
    Sound,
    Rehearse,
    None,
}

@Stable
class Studio(val app: Application) : AndroidViewModel(app) {
    val organizer = Organizer(app)
    var symbolsOpen by mutableStateOf(false)
    var globalPanel by mutableStateOf(false)
    var selectedFolder by mutableStateOf("")
    var foldersOpen by mutableStateOf(false)
    var editingVoice by mutableStateOf<Voice?>(null)
    fun syncDelivery() {
        speech.globalSymbols = organizer.data.globalSymbols
        speech.deliveries = organizer.data.characters.mapValues { it.value.delivery }
        if (active?.id == book?.id) restartIfActive()
    }
    val releases = ReleaseCheck(app)
    fun checkUpdates(manual: Boolean = false) = releases.check(viewModelScope, manual)
    private val store = Executors.newSingleThreadExecutor().asCoroutineDispatcher()
    private val library = CompletableDeferred<Library>()
    private val prefs = app.getSharedPreferences("studio", Context.MODE_PRIVATE)
    val system = Locale.getDefault().language.let { if (it in languages.keys) it else "en" }
    var lang by mutableStateOf(prefs.getString("lang", system) ?: system)
    val ru get() = lang == "ru"
    var stage by mutableIntStateOf(if (prefs.contains("lang")) 4 else 0)
    var theme by mutableIntStateOf(prefs.getInt("theme", 0).coerceIn(palettes.indices))
    var optics by mutableStateOf(codec.decodeFromString<Optics>(prefs.getString("optics", "{}")!!))
    var recipes by mutableStateOf(codec.decodeFromString<List<ThemeRecipe>>(prefs.getString("recipes", "[]")!!))
    var hot by mutableStateOf(false)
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
    var reduced by mutableStateOf(prefs.getBoolean("reduced", false))
    var haptic by mutableStateOf(prefs.getBoolean("haptic", true))
    var contrast by mutableStateOf(prefs.getBoolean("contrast", false))
    var voice by mutableStateOf(prefs.getString("voice", null) ?: if (ru) voices[0].key else voices[1].key)
    var auto by mutableStateOf(prefs.getBoolean("auto", true))
    var font by mutableIntStateOf(prefs.getInt("font", 0))
    var size by mutableFloatStateOf(prefs.getFloat("fontSp", prefs.getInt("size", 24).toFloat()))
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
    var undo by mutableStateOf<(() -> Unit)?>(null)
    var previewText by mutableStateOf(prefs.getString("preview", "").orEmpty())
    var message by mutableStateOf("")
    fun offerUndo(action: () -> Unit) {
        undo = action
        message = t("Reset", "Сброшено")
    }
    var exporting by mutableIntStateOf(-1)
    var format by mutableStateOf(Format.WAV)
    var publication by mutableStateOf(Publication())
    var includeCache by mutableStateOf(false)
    var incoming by mutableStateOf<Book?>(null)
    var shareFile by mutableStateOf<Uri?>(null)
    private var defaults: NotebookSettings? = null

    fun settings(b: Book) = NotebookSettings(
        sound, pace, voice, auto, speakHeadings, font, size, line,
        theme, b.rules, b.speed, optics, publication,
    )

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
        val copy = if (apply) {
            b
        } else {
            b.copy(
                snapshot = "",
                symbols = null,
                cast = emptyMap(),
                voice = "",
                speed = 1f,
                cells = b.cells.map { it.copy(voice = "", speed = 1f, pause = 350, before = 0, pitch = 0f, gain = 0f, pan = 0f) },
            )
        }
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
        } finally {
            folder.deleteRecursively()
        }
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
    var sound by mutableStateOf(
        Sound(
            clarity = prefs.getBoolean("clarity", false),
            bands = List(10) { prefs.getInt("eq$it", 0) },
            compress = prefs.getBoolean("compress", false),
            gate = prefs.getBoolean("gate", false),
            room = prefs.getInt("room", 0),
        ),
    )
    val speech = Speech(app).also {
        it.globalSymbols = organizer.data.globalSymbols
        it.deliveries = organizer.data.characters.mapValues { row -> row.value.delivery }
        it.pace = pace
        it.sound = sound
        it.headings = speakHeadings
    }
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
    fun boundCard(key: String): CharacterCard? {
        val state = organizer.data
        return state.folders.find { it.id == state.bindings[currentId] }?.cards?.get(key)
    }
    fun label(v: Voice) = organizer.data.characters[v.key]?.alias.orEmpty().ifBlank { t(v.en, v.ru) }
    fun playerName(v: Voice) = boundCard(v.key)?.alias.orEmpty().ifBlank { label(v) }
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
                book?.snapshot?.takeIf { it.isNotBlank() }?.let { raw ->
                    defaults = prefs.getString("beforeNotebook", null)?.let { codec.decodeFromString<NotebookSettings>(it) }
                    restore(codec.decodeFromString<NotebookSettings>(raw))
                }
                catalog = withContext(store) { (listOf(INDEX_URL) + sources).distinct().flatMap { runCatching { sourceIndex(app, it, true) }.getOrDefault(emptyList()) } }
                setProfiles(loadProfiles())
                loaded = true
            }.onFailure {
                library.completeExceptionally(it)
                fail(it)
            }
        }
    }

    fun persist() {
        prefs.edit().apply {
            if (stage == 4) putString("lang", lang)
            putString("pace", codec.encodeToString(pace))
            putString("beforeNotebook", defaults?.let { codec.encodeToString(it) })
            putString("id", currentId)
            putString("voice", voice)
            putBoolean("auto", auto)
            putInt("theme", theme)
            putString("optics", codec.encodeToString(optics))
            putString("recipes", codec.encodeToString(recipes))
            putInt("font", font)
            putFloat("fontSp", size)
            putString("preview", previewText)
            putFloat("line", line)
            putInt("profile", profile)
            putBoolean("contrast", contrast)
            putBoolean("speakHeadings", speakHeadings)
            putBoolean("clickToPlay", clickToPlay)
            putBoolean("haptic", haptic)
            putBoolean("reduced", reduced)
            putString("saf", targetFolder)
            putStringSet("sources", sources.toSet())
        }.apply()
    }

    fun finishIntro() {
        stop()
        stage = 4
        persist()
        pending?.let {
            draft = it
            pending = null
            sheet = Sheet.New
        }
    }

    fun save(b: Book, open: Boolean = false) {
        val now = System.currentTimeMillis()
        val updated = b.copy(
            modified = now,
            created = b.created.takeIf { it > 0 } ?: b.modified.takeIf { it > 0 } ?: now,
            snapshot = if (b.snapshot.isNotEmpty() && b.id == currentId) codec.encodeToString(settings(b)) else b.snapshot,
        )
        runCatching { updated.validate() }.onFailure {
            fail(it)
            return
        }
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
            book?.takeIf { it.snapshot.isNotEmpty() }?.let { save(it) }
            shareFile = null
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
        if (word >= 0) play(book?.takeIf { it.id == b.id } ?: b, index, word.coerceAtLeast(0), singleCell, paused)
    }

    private fun undoState(section: Int): () -> Unit {
        val audio = sound
        val timing = pace
        val savedTheme = theme
        val savedLens = optics
        val savedSpeed = speed
        val savedFolder = targetFolder
        val savedSources = sources
        val savedCatalog = catalog
        val savedPreview = previewText
        val savedMotion = reduced
        val savedSize = size
        val savedFont = font
        val savedLine = line
        val savedLanguage = lang
        val savedVoice = voice
        val savedDetect = auto
        val savedHeadings = speakHeadings
        val savedClick = clickToPlay
        val savedProfile = profile
        val savedContrast = contrast
        val savedHaptic = haptic
        val updates = releases.enabled
        val savedFilters = filters
        val savedSymbols = organizer.data.globalSymbols
        val previousFormat = format
        val previousVideo = video
        val previousLoop = loop
        val previousMirror = mirror
        val previousZen = zen
        return {
            if (section == -1) {
                lang = savedLanguage
                voice = savedVoice
                auto = savedDetect
                speakHeadings = savedHeadings
                speech.headings = speakHeadings
                clickToPlay = savedClick
                profile = savedProfile
                contrast = savedContrast
                haptic = savedHaptic
                releases.configure(updates)
                filters = savedFilters
                organizer.save(organizer.data.copy(globalSymbols = savedSymbols))
                syncDelivery()
                format = previousFormat
                video = previousVideo
                loop = previousLoop
                mirror = previousMirror
                zen = previousZen
            }
            if (section == -1 || section == 2) applySound(audio)
            if (section == 3) applySound(sound.copy(clarity = audio.clarity))
            if (section == 2) changeSpeed(savedSpeed)
            when (section) {
                -1 -> pacing(timing)
                0 -> pacing(pace.copy(gaps = timing.gaps, scale = timing.scale, repeatMs = timing.repeatMs))
                1 -> pacing(pace.copy(numbers = timing.numbers))
                3 -> pacing(pace.copy(shadow = timing.shadow, words = timing.words, wait = timing.wait, clauses = timing.clauses, repeatMs = timing.repeatMs))
                6 -> pacing(pace.copy(ear = timing.ear, mono = timing.mono))
            }
            if (section == -1 || section == 4) {
                theme = savedTheme
                optics = savedLens
            }
            if (section == -1 || section == 5) reduced = savedMotion
            if (section == -1 || section == 7) targetFolder = savedFolder
            if (section == -1 || section == 8) {
                sources = savedSources
                catalog = savedCatalog
                viewModelScope.launch { setProfiles(loadProfiles()) }
            }
            if (section == -1 || section == 9) previewText = savedPreview
            if (section == -1 || section == 10) {
                font = savedFont
                size = savedSize
                line = savedLine
            }
            persist()
        }
    }

    fun resetSection(section: Int) {
        val revert = undoState(section)
        val p = Pacing()
        when (section) {
            0 -> pacing(pace.copy(gaps = p.gaps, scale = p.scale, repeatMs = p.repeatMs))
            1 -> pacing(pace.copy(numbers = p.numbers))
            2 -> {
                applySound(Sound(clarity = sound.clarity))
                changeSpeed(1f)
            }
            3 -> {
                disconnect()
                applySound(sound.copy(clarity = false))
                pacing(pace.copy(shadow = false, words = p.words, wait = false, clauses = true, repeatMs = p.repeatMs))
            }
            4 -> {
                theme = 0
                optics = Optics()
            }
            5 -> reduced = false
            6 -> pacing(pace.copy(ear = 0, mono = false))
            7 -> targetFolder = null
            8 -> {
                sources = emptyList()
                catalog = catalog.filter { it.source == INDEX_URL }
                viewModelScope.launch { setProfiles(loadProfiles()) }
            }
            9 -> previewText = ""
            10 -> {
                font = 0
                size = 24f
                line = 1.4f
            }
        }
        persist()
        offerUndo(revert)
    }

    fun resetSettings() {
        val revert = undoState(-1)
        reduced = false
        disconnect()
        stop()
        timer(0)
        transfer?.cancel()
        prefs.edit().clear().apply()
        organizer.save(organizer.data.copy(globalSymbols = SymbolProfile()))
        selectedFolder = ""
        syncDelivery()
        releases.reset()
        lang = system
        voice = if (ru) voices[0].key else voices[1].key
        theme = 0
        optics = Optics()
        profile = 1
        font = 0
        size = 24f
        previewText = ""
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
        catalog = catalog.filter { it.source == INDEX_URL }
        viewModelScope.launch { setProfiles(loadProfiles()) }
        activeFilter = ""
        query("")
        pacing(Pacing())
        applySound(Sound())
        persist()
        offerUndo(revert)
    }

    fun removeVoice(v: Voice) {
        if (v.model in voices.map { it.model } || exporting != -1) return
        val affected = collection.filter { it.model == v.model }.map { it.key }.toSet()
        confirmation = Confirmation(
            t("Remove model?", "Удалить модель?"),
            t("Voices on this model", "Связанных голосов") + " · " + affected.size,
            t("Remove", "Удалить"),
        ) {
            stop()
            viewModelScope.launch {
                runCatching {
                    speech.clear()
                    withContext(Dispatchers.IO) {
                        require(v.model.matches(Regex("[a-zA-Z0-9_-]{1,72}")))
                        for (root in listOf(app.filesDir.resolve("packs"), app.noBackupFilesDir.resolve("speech-1"))) {
                            val file = root.resolve(v.model)
                            if (file.exists()) check(file.deleteRecursively())
                        }
                    }
                    if (voice in affected) voice = voices[if (ru) 0 else 1].key
                    setProfiles(loadProfiles())
                    persist()
                }.onFailure(::fail)
            }
        }
    }

    fun purge(b: Book) {
        if (b.deleted == 0L) return
        confirmation = Confirmation(t("Delete forever?", "Удалить навсегда?"), b.title, t("Delete", "Удалить")) {
            viewModelScope.launch {
                runCatching {
                    if (books.none { it.id == b.id && it.deleted > 0 }) return@runCatching
                    withContext(store) {
                        require(b.id.matches(Regex("[a-zA-Z0-9_-]{1,100}")))
                        val dir = app.filesDir.resolve("projects/${b.id}")
                        if (dir.exists()) check(dir.deleteRecursively())
                        library.await().purge(b.id)
                    }
                    books = books.filterNot { it.id == b.id }
                    organizer.save(organizer.data.copy(bindings = organizer.data.bindings - b.id, links = organizer.data.links.filterKeys { it != "book:${b.id}" && !it.startsWith("cell:${b.id}:") }))
                    query(search)
                }.onFailure(::fail)
            }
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
        if (download == pack.url) {
            if (percent < 100) transfer?.cancel()
            return
        }
        if (download.isNotEmpty()) {
            message = t("A download is in progress", "Дождитесь загрузки")
            return
        }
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
                    } finally {
                        archive.delete()
                    }
                }
                setProfiles(loadProfiles())
                message = label(v) + t(" is ready", " · Установлено")
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (e: Exception) {
                android.util.Log.w("VoxaGlass", e.javaClass.simpleName)
                message = t("Download failed. Tap the arrow to retry.", "Загрузка не удалась. Нажмите стрелку ещё раз.")
            } finally {
                download = ""
            }
        }
    }

    fun listen(v: Voice) {
        if (previewText.isNotBlank() && hasVoice(v)) {
            play(Book(label(v), listOf(Cell(previewText, voice = v.key))))
            return
        }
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
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (e: Exception) {
                android.util.Log.w("VoxaGlass", e.javaClass.simpleName)
                catalogStatus = t("Offline", "Локально")
            } finally {
                refreshRunning = false
            }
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
        val resume = active?.id == b?.id &&
            active != null &&
            (if (loading) !preparingPaused else player?.playWhenReady == true && word >= 0)
        val paused = active != null && active?.id == b?.id && !resume && word >= 0
        stop()
        auto = v == null
        if (v != null) voice = v.key
        persist()
        if (b != null) {
            val chosen = b.withReadingVoice(voice, at, fromPlayer || resume || paused)
            val custom = folderCard(voice)
            val next = if (v == null) chosen else chosen.copy(cast = if (custom != null) b.cast + (voice to custom.delivery) else b.cast - voice)
            if (next != b) save(next)
            val state = organizer.data
            organizer.save(state.copy(bindings = if (custom != null) state.bindings + (b.id to selectedFolder) else state.bindings - b.id))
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
            KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE, KeyEvent.KEYCODE_HEADSETHOOK, KeyEvent.KEYCODE_MEDIA_NEXT,
            KeyEvent.KEYCODE_PAGE_DOWN,
            -> trigger()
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
        if (b.id == book?.id) {
            val d = organizer.data
            organizer.save(
                d.copy(
                    played = d.played + (b.id to System.currentTimeMillis()),
                    progress = d.progress + (b.id to cell.toFloat() / b.cells.size),
                ),
            )
        }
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
                coroutineScope {
                    launch {
                        for ((i, part) in parts.withIndex()) {
                            while (i > p.currentMediaItemIndex + 2) delay(300)
                            val clip = withContext(Dispatchers.IO) {
                                speech.render(b, part, chosen, detect).forEar(config, b.cells[part.cell].pan)
                            }
                            ensureActive()
                            rtf = speech.rtf
                            if (i == 0) {
                                val id = speech.renderedVoice
                                val d = organizer.data
                                organizer.save(d.copy(uses = d.uses + (id to (d.uses.getOrDefault(id, 0) + 1)), benchmarks = d.benchmarks + (id to rtf)))
                            }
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
                            if (lastPhrase?.cell != clip.segment.cell && b.id == book?.id) {
                                val d = organizer.data
                                organizer.save(d.copy(progress = d.progress + (b.id to (clip.segment.cell + 1f) / b.cells.size)))
                            }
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
                            if (loop && !manual && nextPhrase == null) {
                                p.seekTo(0, 0)
                                p.play()
                            } else {
                                index = parts.last().cell
                                waiting = nextPhrase != null
                                duration = offsets.last()
                                time = duration
                                break
                            }
                        }
                        delay(if (playing) 50 else 300)
                    }
                }
                playing = false
                readingHeading = false
                word = -1
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (e: Exception) {
                loading = false
                active = null
                playing = false
                fail(e)
            }
        }
    }

    fun toggle() {
        when {
            waiting -> trigger()
            loading -> Unit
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
                android.util.Log.w("RemoteDesk", e.javaClass.simpleName)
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
        if (min > 0) {
            sleepJob = viewModelScope.launch {
                while (sleep > 0) {
                    delay(60000)
                    sleep--
                }
                player?.pause()
            }
        }
    }

    fun export(uri: Uri, b: Book, type: Format) {
        if (exporting >= 0) return
        exporting = 0
        val config = settings(b)
        val audio = includeCache
        val usedKeys = (b.cells.map { it.voice } + b.voice + voice + voices.map { it.key }).filter { it.isNotBlank() }.distinct()
        val resolved = usedKeys.associateWith { key ->
            val delivery = b.cast[key] ?: speech.deliveries[key] ?: Delivery()
            delivery.copy(symbols = delivery.symbols ?: speech.globalSymbols)
        }
        val portable = b.copy(cast = b.cast + resolved)
        viewModelScope.launch {
            runCatching {
                withContext(Dispatchers.IO) {
                    val tmp = File.createTempFile("vox", "." + type.name.lowercase(), app.cacheDir)
                    try {
                        if (type == Format.ASUF) {
                            writeProject(tmp, portable, config, audio)
                        } else {
                            renderFile(tmp, type, b, speech, voice, auto, video) { exporting = it }
                        }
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
                    is Voice -> {
                        setProfiles(loadProfiles())
                        sheet = Sheet.Voice
                    }
                    is String -> {
                        draft = result
                        sheet = Sheet.New
                    }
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
        if (download.isNotEmpty()) {
            if (download == entry.url) transfer?.cancel()
            return
        }
        percent = 0
        download = entry.url
        transfer = viewModelScope.launch {
            try {
                val file = withContext(Dispatchers.IO) { fetchVerified(app, entry) { percent = it } }
                import(Uri.fromFile(file))
            } catch (e: Exception) {
                fail(e)
            } finally {
                download = ""
            }
        }
    }

    override fun onCleared() {
        disconnect()
        PlaybackService.buttons = null
        audition.stop()
        if (session.isInitialized()) MediaController.releaseFuture(controller)
        speech.dispose()
        if (library.isCompleted && !library.isCancelled) {
            CoroutineScope(store).launch {
                library.await().close()
                store.close()
            }
        } else {
            store.close()
        }
    }
}
