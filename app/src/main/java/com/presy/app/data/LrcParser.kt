package com.presy.app.data

data class LyricLine(
    val timestampMs: Long,
    val text: String
)

data class ParsedLyrics(
    val lines: List<LyricLine>,
    val isSynced: Boolean
)

object LrcParser {
    private val TIMESTAMP_REGEX = Regex("""\[(\d{1,3}):(\d{2})(?:[.:](\d{1,3}))?]""")
    private val METADATA_TAG_REGEX = Regex("""^\[(?:ar|ti|al|by|offset|length|re|ve):.*]$""", RegexOption.IGNORE_CASE)

    fun parse(raw: String): ParsedLyrics {
        if (raw.isBlank()) return ParsedLyrics(emptyList(), isSynced = false)

        val syncedLines = mutableListOf<LyricLine>()
        val plainLines = mutableListOf<LyricLine>()

        raw.lines().forEach { line ->
            val trimmed = line.trim()
            if (trimmed.isEmpty() || METADATA_TAG_REGEX.matches(trimmed)) {
                return@forEach
            }
            val matches = TIMESTAMP_REGEX.findAll(trimmed).toList()
            if (matches.isNotEmpty()) {
                val lyricText = TIMESTAMP_REGEX.replace(trimmed, "").trim()
                if (lyricText.isNotEmpty()) {
                    matches.forEach { match ->
                        val min = match.groupValues[1].toLongOrNull() ?: 0L
                        val sec = match.groupValues[2].toLongOrNull() ?: 0L
                        val fracStr = match.groupValues[3]
                        val fracMs = when (fracStr.length) {
                            1 -> (fracStr.toLongOrNull() ?: 0L) * 100L
                            2 -> (fracStr.toLongOrNull() ?: 0L) * 10L
                            3 -> fracStr.toLongOrNull() ?: 0L
                            else -> 0L
                        }
                        val totalMs = min * 60_000L + sec * 1_000L + fracMs
                        syncedLines.add(LyricLine(timestampMs = totalMs, text = lyricText))
                    }
                }
            } else {
                plainLines.add(LyricLine(timestampMs = -1L, text = trimmed))
            }
        }

        return if (syncedLines.isNotEmpty()) {
            ParsedLyrics(lines = syncedLines.sortedBy { it.timestampMs }, isSynced = true)
        } else {
            ParsedLyrics(lines = plainLines, isSynced = false)
        }
    }

    fun findActiveLineIndex(lines: List<LyricLine>, positionMs: Long): Int {
        if (lines.isEmpty()) return -1
        var active = -1
        for (i in lines.indices) {
            val ts = lines[i].timestampMs
            if (ts < 0L) return -1
            if (ts <= positionMs) {
                active = i
            } else {
                break
            }
        }
        return active
    }
}
