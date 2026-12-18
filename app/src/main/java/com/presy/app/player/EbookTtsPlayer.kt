package com.presy.app.player

import android.content.Context
import android.os.Bundle
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.speech.tts.Voice
import com.presy.app.data.ChapterContent
import com.presy.app.data.EbookEntity
import com.presy.app.data.LibraryDao
import com.presy.app.data.ListeningSessionEntity
import com.presy.app.data.ParsedBookDocument
import com.presy.app.data.SettingsStore
import com.presy.app.utils.TimeFormatters
import com.presy.app.widget.PresyWidgetStateUpdater
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import java.util.Locale
import javax.inject.Inject
import javax.inject.Singleton

data class TtsVoiceOption(
    val id: String,
    val label: String
)

data class EbookPlayerUiState(
    val book: EbookEntity? = null,
    val document: ParsedBookDocument? = null,
    val chapterIndex: Int = 0,
    val sentenceIndex: Int = 0,
    val highlightStart: Int = -1,
    val highlightEnd: Int = -1,
    val isPlaying: Boolean = false,
    val isReady: Boolean = false,
    val speed: Float = 1.0f,
    val pitch: Float = 1.0f,
    val selectedVoiceId: String = "",
    val availableVoices: List<TtsVoiceOption> = emptyList()
) {
    val currentChapter: ChapterContent?
        get() = document?.chapters?.getOrNull(chapterIndex)

    val currentSentence: String
        get() = currentChapter?.sentences?.getOrNull(sentenceIndex).orEmpty()

    val totalSentencesInChapter: Int
        get() = currentChapter?.sentences?.size ?: 0

    val progressFraction: Float
        get() {
            val totalChapters = (document?.chapters?.size ?: book?.totalChapters ?: 1).coerceAtLeast(1)
            val totalSentences = totalSentencesInChapter.coerceAtLeast(1)
            val chapterFrac = (sentenceIndex.toFloat() / totalSentences.toFloat()).coerceIn(0f, 1f)
            return ((chapterIndex + chapterFrac) / totalChapters.toFloat()).coerceIn(0f, 1f)
        }
}

@Singleton
class EbookTtsPlayer @Inject constructor(
    @ApplicationContext private val context: Context,
    private val libraryDao: LibraryDao,
    private val settingsStore: SettingsStore
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var tts: TextToSpeech? = null
    private var isEngineReady = false
    private var hasStartedEngineInit = false
    private val readyDeferred = CompletableDeferred<Boolean>()
    private var activeTokenId = 0L
    private var sessionLogJob: Job? = null
    private var accumulatedListenMs = 0L
    private var lastWidgetBookId = -1L
    private var lastWidgetPlaying: Boolean? = null
    private var lastWidgetCh = -1
    private var lastWidgetSen = -1

    private val _state = MutableStateFlow(EbookPlayerUiState())
    val state: StateFlow<EbookPlayerUiState> = _state.asStateFlow()

    init {
        scope.launch {
            runCatching {
                val prefs = settingsStore.preferencesFlow.first()
                applyTtsSettings(prefs.ttsSpeed, prefs.ttsPitch, prefs.ttsVoiceName, restartSpeechIfPlaying = false)
            }
        }
        scope.launch {
            delay(3_500L)
            ensureTtsEngineStarted()
        }
    }

    private fun ensureTtsEngineStarted() {
        if (hasStartedEngineInit) return
        hasStartedEngineInit = true
        initTtsEngine()
    }

    suspend fun awaitReady(timeoutMs: Long = 2_500L): Boolean {
        if (isEngineReady) return true
        ensureTtsEngineStarted()
        return withTimeoutOrNull(timeoutMs) {
            readyDeferred.await()
        } ?: isEngineReady
    }

    private fun initTtsEngine() {
        tts = TextToSpeech(context) { status ->
            scope.launch {
                if (status == TextToSpeech.SUCCESS) {
                    isEngineReady = true
                    runCatching { tts?.language = Locale.getDefault() }
                    val voices = discoverOfflineVoices()
                    tts?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                        override fun onStart(utteranceId: String?) {
                            scope.launch {
                                _state.value = _state.value.copy(highlightStart = -1, highlightEnd = -1)
                            }
                        }

                        override fun onRangeStart(utteranceId: String?, start: Int, end: Int, frame: Int) {
                            if (utteranceId == "u_$activeTokenId") {
                                scope.launch {
                                    _state.value = _state.value.copy(highlightStart = start, highlightEnd = end)
                                }
                            }
                        }

                        override fun onDone(utteranceId: String?) {
                            if (utteranceId == "u_$activeTokenId") {
                                scope.launch {
                                    advanceSentence()
                                }
                            }
                        }

                        override fun onError(utteranceId: String?, errorCode: Int) {
                            if (utteranceId == "u_$activeTokenId") {
                                scope.launch {
                                    stopSessionTimerAndFlush()
                                    _state.value = _state.value.copy(isPlaying = false, highlightStart = -1, highlightEnd = -1)
                                    persistBookPosition(forceWidgetSync = true)
                                }
                            }
                        }

                        @Deprecated("Deprecated in Java")
                        override fun onError(utteranceId: String?) {
                            if (utteranceId == "u_$activeTokenId") {
                                scope.launch {
                                    stopSessionTimerAndFlush()
                                    _state.value = _state.value.copy(isPlaying = false, highlightStart = -1, highlightEnd = -1)
                                    persistBookPosition(forceWidgetSync = true)
                                }
                            }
                        }
                    })
                    _state.value = _state.value.copy(
                        isReady = true,
                        availableVoices = voices
                    )
                    applyTtsSettings(_state.value.speed, _state.value.pitch, _state.value.selectedVoiceId, restartSpeechIfPlaying = false)
                    if (!readyDeferred.isCompleted) {
                        readyDeferred.complete(true)
                    }
                    if (_state.value.isPlaying) {
                        startSessionTimer()
                        speakCurrentSentence()
                    }
                } else {
                    isEngineReady = false
                    stopSessionTimerAndFlush()
                    _state.value = _state.value.copy(isReady = false, isPlaying = false)
                    if (!readyDeferred.isCompleted) {
                        readyDeferred.complete(false)
                    }
                    PresyWidgetStateUpdater.scheduleEbookSync(context, debounceMs = 0L)
                }
            }
        }
    }

    private fun discoverOfflineVoices(): List<TtsVoiceOption> {
        val engineVoices: Set<Voice> = runCatching { tts?.voices }.getOrNull().orEmpty()
        return engineVoices
            .filter { !it.isNetworkConnectionRequired }
            .sortedWith(compareBy<Voice> { it.locale.language != Locale.getDefault().language }.thenBy { it.name })
            .take(15)
            .mapIndexed { idx, voice ->
                val lang = voice.locale.displayLanguage.ifBlank { voice.locale.language }
                val tag = voice.name.substringAfterLast('-').take(10)
                TtsVoiceOption(
                    id = voice.name,
                    label = "Voice ${idx + 1} ($lang • $tag)"
                )
            }
    }

    fun applyTtsSettings(
        speed: Float,
        pitch: Float,
        voiceId: String,
        restartSpeechIfPlaying: Boolean = true
    ) {
        val cleanSpeed = speed.coerceIn(0.6f, 2.5f)
        val cleanPitch = pitch.coerceIn(0.6f, 1.6f)
        _state.value = _state.value.copy(speed = cleanSpeed, pitch = cleanPitch, selectedVoiceId = voiceId)
        if (!isEngineReady) return
        runCatching {
            tts?.setSpeechRate(cleanSpeed)
            tts?.setPitch(cleanPitch)
            if (voiceId.isNotBlank()) {
                tts?.voices?.firstOrNull { it.name == voiceId }?.let { tts?.voice = it }
            }
        }
        if (restartSpeechIfPlaying && _state.value.isPlaying) {
            speakCurrentSentence()
        }
    }

    fun openBookAndSpeak(
        book: EbookEntity,
        doc: ParsedBookDocument,
        chapterIndex: Int,
        sentenceIndex: Int,
        autoPlay: Boolean
    ) {
        ensureTtsEngineStarted()
        val safeCh = chapterIndex.coerceIn(0, (doc.chapters.size - 1).coerceAtLeast(0))
        val chSentences = doc.chapters.getOrNull(safeCh)?.sentences.orEmpty()
        val safeSen = sentenceIndex.coerceIn(0, (chSentences.size - 1).coerceAtLeast(0))
        _state.value = _state.value.copy(
            book = book,
            document = doc,
            chapterIndex = safeCh,
            sentenceIndex = safeSen,
            highlightStart = -1,
            highlightEnd = -1,
            isPlaying = autoPlay
        )
        persistBookPosition()
        if (autoPlay) {
            startSessionTimer()
            speakCurrentSentence()
        } else {
            pause()
        }
    }

    fun togglePlayPause() {
        val cur = _state.value
        if (cur.book == null || cur.document == null) return
        ensureTtsEngineStarted()
        if (cur.isPlaying) {
            pause()
        } else {
            _state.value = cur.copy(isPlaying = true)
            startSessionTimer()
            speakCurrentSentence()
        }
    }

    fun pause() {
        activeTokenId++
        runCatching { tts?.stop() }
        stopSessionTimerAndFlush()
        _state.value = _state.value.copy(isPlaying = false, highlightStart = -1, highlightEnd = -1)
        persistBookPosition()
    }

    fun skipBackward15s() {
        val cur = _state.value
        val chapters = cur.document?.chapters ?: return
        var chIdx = cur.chapterIndex
        var senIdx = cur.sentenceIndex - 1
        if (senIdx < 0) {
            if (chIdx > 0) {
                chIdx--
                senIdx = (chapters[chIdx].sentences.size - 1).coerceAtLeast(0)
            } else {
                senIdx = 0
            }
        }
        _state.value = cur.copy(chapterIndex = chIdx, sentenceIndex = senIdx, highlightStart = -1, highlightEnd = -1)
        persistBookPosition()
        if (_state.value.isPlaying) speakCurrentSentence()
    }

    fun skipForward30s() {
        val cur = _state.value
        val chapters = cur.document?.chapters ?: return
        var chIdx = cur.chapterIndex
        var senIdx = cur.sentenceIndex + 2
        val maxSen = (chapters.getOrNull(chIdx)?.sentences?.size ?: 1) - 1
        if (senIdx > maxSen) {
            if (chIdx < chapters.lastIndex) {
                chIdx++
                senIdx = 0
            } else {
                senIdx = maxSen.coerceAtLeast(0)
            }
        }
        _state.value = cur.copy(chapterIndex = chIdx, sentenceIndex = senIdx, highlightStart = -1, highlightEnd = -1)
        persistBookPosition()
        if (_state.value.isPlaying) speakCurrentSentence()
    }

    fun seekToSentence(sentenceIndex: Int) {
        val cur = _state.value
        val total = cur.totalSentencesInChapter
        if (total <= 0) return
        _state.value = cur.copy(
            sentenceIndex = sentenceIndex.coerceIn(0, total - 1),
            highlightStart = -1,
            highlightEnd = -1
        )
        persistBookPosition()
        if (_state.value.isPlaying) speakCurrentSentence()
    }

    fun selectChapter(chapterIndex: Int) {
        val chapters = _state.value.document?.chapters ?: return
        val safeCh = chapterIndex.coerceIn(0, chapters.lastIndex)
        _state.value = _state.value.copy(
            chapterIndex = safeCh,
            sentenceIndex = 0,
            highlightStart = -1,
            highlightEnd = -1
        )
        persistBookPosition()
        if (_state.value.isPlaying) speakCurrentSentence()
    }

    private fun advanceSentence() {
        val cur = _state.value
        val chapters = cur.document?.chapters ?: return
        val chSentences = chapters.getOrNull(cur.chapterIndex)?.sentences.orEmpty()
        if (cur.sentenceIndex + 1 < chSentences.size) {
            _state.value = cur.copy(
                sentenceIndex = cur.sentenceIndex + 1,
                highlightStart = -1,
                highlightEnd = -1
            )
            persistBookPosition()
            if (_state.value.isPlaying) speakCurrentSentence()
        } else if (cur.chapterIndex + 1 < chapters.size) {
            _state.value = cur.copy(
                chapterIndex = cur.chapterIndex + 1,
                sentenceIndex = 0,
                highlightStart = -1,
                highlightEnd = -1
            )
            persistBookPosition()
            if (_state.value.isPlaying) speakCurrentSentence()
        } else {
            // Finished book
            pause()
            cur.book?.let { b ->
                scope.launch(Dispatchers.IO) {
                    libraryDao.updateEbookProgress(
                        bookId = b.id,
                        chapterIndex = cur.chapterIndex,
                        sentenceIndex = cur.sentenceIndex,
                        pageIndex = cur.chapterIndex,
                        readAtMs = System.currentTimeMillis(),
                        isFinished = true
                    )
                }
            }
        }
    }

    private fun speakCurrentSentence() {
        val engine = tts ?: return
        if (!isEngineReady) return
        val text = _state.value.currentSentence
        if (text.isBlank()) {
            advanceSentence()
            return
        }
        activeTokenId++
        val utteranceId = "u_$activeTokenId"
        val params = Bundle()
        runCatching {
            engine.speak(text, TextToSpeech.QUEUE_FLUSH, params, utteranceId)
        }
    }

    private fun startSessionTimer() {
        if (sessionLogJob?.isActive == true) return
        sessionLogJob = scope.launch {
            while (_state.value.isPlaying) {
                delay(2_000L)
                if (_state.value.isPlaying) {
                    accumulatedListenMs += 2_000L
                    if (accumulatedListenMs >= 10_000L) {
                        flushListeningSession()
                    }
                }
            }
        }
    }

    private fun stopSessionTimerAndFlush() {
        sessionLogJob?.cancel()
        sessionLogJob = null
        flushListeningSession()
    }

    private fun flushListeningSession() {
        val ms = accumulatedListenMs
        accumulatedListenMs = 0L
        val b = _state.value.book ?: return
        if (ms < 2_000L) return
        scope.launch(Dispatchers.IO) {
            libraryDao.insertListeningSession(
                ListeningSessionEntity(
                    songId = -b.id,
                    artist = b.author,
                    genre = b.genre,
                    dayKey = TimeFormatters.todayDayKey(),
                    listenedMs = ms,
                    mediaType = "EBOOK"
                )
            )
        }
    }

    private fun persistBookPosition(forceWidgetSync: Boolean = false) {
        val cur = _state.value
        val b = cur.book ?: return
        val doc = cur.document
        val totalCh = doc?.chapters?.size ?: b.totalChapters
        val isAtEnd = cur.chapterIndex >= (totalCh - 1).coerceAtLeast(0) &&
            cur.sentenceIndex >= (cur.totalSentencesInChapter - 1).coerceAtLeast(0)
        scope.launch(Dispatchers.IO) {
            libraryDao.updateEbookProgress(
                bookId = b.id,
                chapterIndex = cur.chapterIndex,
                sentenceIndex = cur.sentenceIndex,
                pageIndex = cur.chapterIndex,
                readAtMs = System.currentTimeMillis(),
                isFinished = b.isFinished || isAtEnd
            )
        }
        if (forceWidgetSync ||
            b.id != lastWidgetBookId ||
            cur.isPlaying != lastWidgetPlaying ||
            cur.chapterIndex != lastWidgetCh ||
            cur.sentenceIndex != lastWidgetSen
        ) {
            lastWidgetBookId = b.id
            lastWidgetPlaying = cur.isPlaying
            lastWidgetCh = cur.chapterIndex
            lastWidgetSen = cur.sentenceIndex
            PresyWidgetStateUpdater.scheduleEbookSync(context)
        }
    }

    fun release() {
        stopSessionTimerAndFlush()
        runCatching {
            tts?.stop()
            tts?.shutdown()
        }
        tts = null
    }
}
