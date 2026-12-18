package com.presy.app.data

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

private val Context.presyDataStore by preferencesDataStore(name = "presy_settings")

enum class ThemeMode(val label: String) {
    SYSTEM("System"),
    LIGHT("Light"),
    DARK("Dark")
}

enum class VisualStyle(val label: String) {
    BOLD_COMIC("Spider Comic"),
    CLEAN_STUDIO("Clean Studio")
}

enum class WidgetThemeStyle(val label: String) {
    DARK_SPIDER("Dark Spider-Verse"),
    LIGHT_COMIC("Light Comic"),
    MINIMAL("Minimal")
}

data class UserPreferences(
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val visualStyle: VisualStyle = VisualStyle.BOLD_COMIC,
    val widgetThemeStyle: WidgetThemeStyle = WidgetThemeStyle.DARK_SPIDER,
    val userName: String = "Dev",
    val monthlyGoalMinutes: Int = 500,
    val gaplessPlayback: Boolean = true,
    val resumeLastTrack: Boolean = true,
    val autoPauseOnDisconnect: Boolean = true,
    val hideShortClips: Boolean = true,
    val eqEnabled: Boolean = false,
    val eqPresetIndex: Int = 0,
    val eqBandLevels: List<Int> = listOf(0, 0, 0, 0, 0),
    val bassBoostStrength: Int = 0,
    val virtualizerStrength: Int = 0,
    val lastSongId: Long = -1L,
    val lastPositionMs: Long = 0L,
    val queueSongIds: List<Long> = emptyList(),
    val queueIndex: Int = 0,
    val shuffleEnabled: Boolean = false,
    val repeatMode: Int = 0,
    val sortOrder: SongSortOrder = SongSortOrder.TITLE_ASC,
    val playbackSpeed: Float = 1.0f,
    // Reader settings
    val readerTheme: ReaderTheme = ReaderTheme.CREAM,
    val readerFont: ReaderFont = ReaderFont.SERIF,
    val readerFontSizeSp: Float = 18f,
    val readerLineHeight: Float = 1.55f,
    val readerBrightness: Float = -1f,
    // eBook TTS & Ambient Sound settings
    val ttsSpeed: Float = 1.0f,
    val ttsPitch: Float = 1.0f,
    val ttsVoiceName: String = "",
    val ambientSound: AmbientSoundType = AmbientSoundType.OFF,
    val ambientVolume: Float = 0.35f
)

@Singleton
class SettingsStore @Inject constructor(
    @ApplicationContext private val context: Context
) {
    private object Keys {
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val VISUAL_STYLE = stringPreferencesKey("visual_style")
        val WIDGET_THEME_STYLE = stringPreferencesKey("widget_theme_style")
        val USER_NAME = stringPreferencesKey("user_name")
        val MONTHLY_GOAL_MINS = intPreferencesKey("monthly_goal_mins")
        val GAPLESS = booleanPreferencesKey("gapless_playback")
        val RESUME_LAST = booleanPreferencesKey("resume_last_track")
        val AUTO_PAUSE = booleanPreferencesKey("auto_pause_disconnect")
        val HIDE_SHORT = booleanPreferencesKey("hide_short_clips")
        val EQ_ENABLED = booleanPreferencesKey("eq_enabled")
        val EQ_PRESET = intPreferencesKey("eq_preset")
        val EQ_BANDS = stringPreferencesKey("eq_bands")
        val BASS_BOOST = intPreferencesKey("bass_boost")
        val VIRTUALIZER = intPreferencesKey("virtualizer")
        val LAST_SONG_ID = longPreferencesKey("last_song_id")
        val LAST_POSITION_MS = longPreferencesKey("last_position_ms")
        val QUEUE_SONG_IDS = stringPreferencesKey("queue_song_ids")
        val QUEUE_INDEX = intPreferencesKey("queue_index")
        val SHUFFLE = booleanPreferencesKey("shuffle_enabled")
        val REPEAT = intPreferencesKey("repeat_mode")
        val SORT_ORDER = stringPreferencesKey("sort_order")
        val PLAYBACK_SPEED = floatPreferencesKey("playback_speed")

        val READER_THEME = stringPreferencesKey("reader_theme")
        val READER_FONT = stringPreferencesKey("reader_font")
        val READER_FONT_SIZE = floatPreferencesKey("reader_font_size")
        val READER_LINE_HEIGHT = floatPreferencesKey("reader_line_height")
        val READER_BRIGHTNESS = floatPreferencesKey("reader_brightness")

        val TTS_SPEED = floatPreferencesKey("tts_speed")
        val TTS_PITCH = floatPreferencesKey("tts_pitch")
        val TTS_VOICE = stringPreferencesKey("tts_voice")
        val AMBIENT_SOUND = stringPreferencesKey("ambient_sound")
        val AMBIENT_VOLUME = floatPreferencesKey("ambient_volume")
    }

    val preferencesFlow: Flow<UserPreferences> = context.presyDataStore.data.map { prefs ->
        val bandString = prefs[Keys.EQ_BANDS] ?: "0,0,0,0,0"
        val bands = bandString.split(",").mapNotNull { it.trim().toIntOrNull() }
            .let { if (it.size == 5) it else listOf(0, 0, 0, 0, 0) }
        UserPreferences(
            themeMode = prefs[Keys.THEME_MODE]?.let { runCatching { ThemeMode.valueOf(it) }.getOrNull() } ?: ThemeMode.SYSTEM,
            visualStyle = prefs[Keys.VISUAL_STYLE]?.let { runCatching { VisualStyle.valueOf(it) }.getOrNull() } ?: VisualStyle.BOLD_COMIC,
            widgetThemeStyle = prefs[Keys.WIDGET_THEME_STYLE]?.let { runCatching { WidgetThemeStyle.valueOf(it) }.getOrNull() } ?: WidgetThemeStyle.DARK_SPIDER,
            userName = prefs[Keys.USER_NAME]?.takeIf { it.isNotBlank() } ?: "Dev",
            monthlyGoalMinutes = (prefs[Keys.MONTHLY_GOAL_MINS] ?: 500).coerceIn(30, 10_000),
            gaplessPlayback = prefs[Keys.GAPLESS] ?: true,
            resumeLastTrack = prefs[Keys.RESUME_LAST] ?: true,
            autoPauseOnDisconnect = prefs[Keys.AUTO_PAUSE] ?: true,
            hideShortClips = prefs[Keys.HIDE_SHORT] ?: true,
            eqEnabled = prefs[Keys.EQ_ENABLED] ?: false,
            eqPresetIndex = prefs[Keys.EQ_PRESET] ?: 0,
            eqBandLevels = bands,
            bassBoostStrength = prefs[Keys.BASS_BOOST] ?: 0,
            virtualizerStrength = prefs[Keys.VIRTUALIZER] ?: 0,
            lastSongId = prefs[Keys.LAST_SONG_ID] ?: -1L,
            lastPositionMs = (prefs[Keys.LAST_POSITION_MS] ?: 0L).coerceAtLeast(0L),
            queueSongIds = prefs[Keys.QUEUE_SONG_IDS]
                ?.split(",")
                ?.mapNotNull { it.trim().toLongOrNull() }
                .orEmpty(),
            queueIndex = (prefs[Keys.QUEUE_INDEX] ?: 0).coerceAtLeast(0),
            shuffleEnabled = prefs[Keys.SHUFFLE] ?: false,
            repeatMode = (prefs[Keys.REPEAT] ?: 0).coerceIn(0, 2),
            sortOrder = prefs[Keys.SORT_ORDER]?.let { runCatching { SongSortOrder.valueOf(it) }.getOrNull() } ?: SongSortOrder.TITLE_ASC,
            playbackSpeed = (prefs[Keys.PLAYBACK_SPEED] ?: 1.0f).coerceIn(0.5f, 2.5f),
            readerTheme = prefs[Keys.READER_THEME]?.let { runCatching { ReaderTheme.valueOf(it) }.getOrNull() } ?: ReaderTheme.CREAM,
            readerFont = prefs[Keys.READER_FONT]?.let { runCatching { ReaderFont.valueOf(it) }.getOrNull() } ?: ReaderFont.SERIF,
            readerFontSizeSp = (prefs[Keys.READER_FONT_SIZE] ?: 18f).coerceIn(13f, 30f),
            readerLineHeight = (prefs[Keys.READER_LINE_HEIGHT] ?: 1.55f).coerceIn(1.2f, 2.2f),
            readerBrightness = (prefs[Keys.READER_BRIGHTNESS] ?: -1f),
            ttsSpeed = (prefs[Keys.TTS_SPEED] ?: 1.0f).coerceIn(0.6f, 2.5f),
            ttsPitch = (prefs[Keys.TTS_PITCH] ?: 1.0f).coerceIn(0.6f, 1.6f),
            ttsVoiceName = prefs[Keys.TTS_VOICE].orEmpty(),
            ambientSound = prefs[Keys.AMBIENT_SOUND]?.let { runCatching { AmbientSoundType.valueOf(it) }.getOrNull() } ?: AmbientSoundType.OFF,
            ambientVolume = (prefs[Keys.AMBIENT_VOLUME] ?: 0.35f).coerceIn(0f, 1f)
        )
    }

    suspend fun setThemeMode(mode: ThemeMode) {
        context.presyDataStore.edit { it[Keys.THEME_MODE] = mode.name }
    }

    suspend fun setVisualStyle(style: VisualStyle) {
        context.presyDataStore.edit { it[Keys.VISUAL_STYLE] = style.name }
    }

    suspend fun setWidgetThemeStyle(style: WidgetThemeStyle) {
        context.presyDataStore.edit { it[Keys.WIDGET_THEME_STYLE] = style.name }
    }

    suspend fun setUserName(name: String) {
        context.presyDataStore.edit { it[Keys.USER_NAME] = name.trim().ifBlank { "Dev" } }
    }

    suspend fun setMonthlyGoalMinutes(minutes: Int) {
        context.presyDataStore.edit { it[Keys.MONTHLY_GOAL_MINS] = minutes.coerceIn(30, 10_000) }
    }

    suspend fun setGaplessPlayback(enabled: Boolean) {
        context.presyDataStore.edit { it[Keys.GAPLESS] = enabled }
    }

    suspend fun setResumeLastTrack(enabled: Boolean) {
        context.presyDataStore.edit { it[Keys.RESUME_LAST] = enabled }
    }

    suspend fun setAutoPauseOnDisconnect(enabled: Boolean) {
        context.presyDataStore.edit { it[Keys.AUTO_PAUSE] = enabled }
    }

    suspend fun setHideShortClips(enabled: Boolean) {
        context.presyDataStore.edit { it[Keys.HIDE_SHORT] = enabled }
    }

    suspend fun setEqSettings(
        enabled: Boolean,
        presetIndex: Int,
        bandLevels: List<Int>,
        bassBoost: Int,
        virtualizer: Int
    ) {
        context.presyDataStore.edit {
            it[Keys.EQ_ENABLED] = enabled
            it[Keys.EQ_PRESET] = presetIndex
            it[Keys.EQ_BANDS] = bandLevels.joinToString(",")
            it[Keys.BASS_BOOST] = bassBoost
            it[Keys.VIRTUALIZER] = virtualizer
        }
    }

    suspend fun saveLastPlayback(songId: Long, positionMs: Long, queueIndex: Int? = null) {
        context.presyDataStore.edit {
            it[Keys.LAST_SONG_ID] = songId
            it[Keys.LAST_POSITION_MS] = positionMs.coerceAtLeast(0L)
            if (queueIndex != null) {
                it[Keys.QUEUE_INDEX] = queueIndex.coerceAtLeast(0)
            }
        }
    }

    suspend fun savePlaybackQueue(
        queueIds: List<Long>,
        queueIndex: Int,
        songId: Long,
        positionMs: Long
    ) {
        context.presyDataStore.edit {
            it[Keys.QUEUE_SONG_IDS] = queueIds.joinToString(",")
            it[Keys.QUEUE_INDEX] = queueIndex.coerceAtLeast(0)
            it[Keys.LAST_SONG_ID] = songId
            it[Keys.LAST_POSITION_MS] = positionMs.coerceAtLeast(0L)
        }
    }

    suspend fun setShuffleEnabled(enabled: Boolean) {
        context.presyDataStore.edit { it[Keys.SHUFFLE] = enabled }
    }

    suspend fun setRepeatMode(mode: Int) {
        context.presyDataStore.edit { it[Keys.REPEAT] = mode.coerceIn(0, 2) }
    }

    suspend fun setSortOrder(order: SongSortOrder) {
        context.presyDataStore.edit { it[Keys.SORT_ORDER] = order.name }
    }

    suspend fun setPlaybackSpeed(speed: Float) {
        context.presyDataStore.edit { it[Keys.PLAYBACK_SPEED] = speed.coerceIn(0.5f, 2.5f) }
    }

    suspend fun setReaderTheme(theme: ReaderTheme) {
        context.presyDataStore.edit { it[Keys.READER_THEME] = theme.name }
    }

    suspend fun setReaderFont(font: ReaderFont) {
        context.presyDataStore.edit { it[Keys.READER_FONT] = font.name }
    }

    suspend fun setReaderFontSize(sizeSp: Float) {
        context.presyDataStore.edit { it[Keys.READER_FONT_SIZE] = sizeSp.coerceIn(13f, 30f) }
    }

    suspend fun setReaderLineHeight(lineHeight: Float) {
        context.presyDataStore.edit { it[Keys.READER_LINE_HEIGHT] = lineHeight.coerceIn(1.2f, 2.2f) }
    }

    suspend fun setReaderBrightness(brightness: Float) {
        context.presyDataStore.edit { it[Keys.READER_BRIGHTNESS] = brightness }
    }

    suspend fun setTtsSpeed(speed: Float) {
        context.presyDataStore.edit { it[Keys.TTS_SPEED] = speed.coerceIn(0.6f, 2.5f) }
    }

    suspend fun setTtsPitch(pitch: Float) {
        context.presyDataStore.edit { it[Keys.TTS_PITCH] = pitch.coerceIn(0.6f, 1.6f) }
    }

    suspend fun setTtsVoiceName(voiceName: String) {
        context.presyDataStore.edit { it[Keys.TTS_VOICE] = voiceName }
    }

    suspend fun setAmbientSound(type: AmbientSoundType) {
        context.presyDataStore.edit { it[Keys.AMBIENT_SOUND] = type.name }
    }

    suspend fun setAmbientVolume(volume: Float) {
        context.presyDataStore.edit { it[Keys.AMBIENT_VOLUME] = volume.coerceIn(0f, 1f) }
    }
}
