package com.example.util

import androidx.compose.runtime.Immutable
import java.io.File

@Immutable
data class SubtitleCue(
    val startMs: Long,
    val endMs: Long,
    val text: String
)

/**
 * Lightweight parser and O(log n) lookup for SRT and WebVTT files so external subtitles can be
 * switched, turned off, and scrubbed instantaneously without reloading the ExoPlayer video stream.
 */
object SubtitleCueParser {

    private val TIMESTAMP_LINE_REGEX = Regex(
        """^\s*((?:\d{1,2}:)?\d{2}:\d{2}[.,]\d{3})\s*-->\s*((?:\d{1,2}:)?\d{2}:\d{2}[.,]\d{3})(?:\s.*)?$"""
    )
    private val HTML_TAG_REGEX = Regex("""<[^>]+>""")
    private val ASS_OVERRIDE_REGEX = Regex("""\{\\[^}]*}""")
    private val MULTI_BLANK_REGEX = Regex("""\n{3,}""")

    fun parseFile(filePath: String): List<SubtitleCue> {
        val file = File(filePath)
        if (!file.exists() || file.length() <= 0L) return emptyList()
        val raw = runCatching { file.readText(Charsets.UTF_8) }.getOrNull() ?: return emptyList()
        return parse(raw)
    }

    fun parse(rawContent: String): List<SubtitleCue> {
        if (rawContent.isBlank()) return emptyList()
        val normalized = rawContent
            .removePrefix("\uFEFF")
            .replace("\r\n", "\n")
            .replace("\r", "\n")

        val cues = ArrayList<SubtitleCue>(256)
        val lines = normalized.split('\n')
        var i = 0
        while (i < lines.size) {
            val line = lines[i].trim()
            if (line.isEmpty() ||
                line.startsWith("WEBVTT", ignoreCase = true) ||
                line.startsWith("NOTE", ignoreCase = true) ||
                line.startsWith("STYLE", ignoreCase = true) ||
                line.startsWith("REGION", ignoreCase = true)
            ) {
                i++
                // Skip header/note block lines until blank line
                if (line.startsWith("NOTE", ignoreCase = true) ||
                    line.startsWith("STYLE", ignoreCase = true) ||
                    line.startsWith("REGION", ignoreCase = true)
                ) {
                    while (i < lines.size && lines[i].isNotBlank()) i++
                }
                continue
            }

            val match = TIMESTAMP_LINE_REGEX.matchEntire(line)
            if (match == null) {
                i++
                continue
            }

            val startMs = parseTimestampMs(match.groupValues[1])
            val endMs = parseTimestampMs(match.groupValues[2])
            i++

            val textBuilder = StringBuilder()
            while (i < lines.size && lines[i].isNotBlank()) {
                val cleanLine = cleanCueLine(lines[i])
                if (cleanLine.isNotEmpty()) {
                    if (textBuilder.isNotEmpty()) textBuilder.append('\n')
                    textBuilder.append(cleanLine)
                }
                i++
            }

            val text = textBuilder.toString()
                .replace(MULTI_BLANK_REGEX, "\n\n")
                .trim()
            if (text.isNotEmpty() && startMs >= 0L && endMs > startMs) {
                cues.add(SubtitleCue(startMs = startMs, endMs = endMs, text = text))
            }
        }

        if (cues.size > 1) {
            cues.sortWith(compareBy<SubtitleCue> { it.startMs }.thenBy { it.endMs })
        }
        return cues
    }

    fun findActiveCueText(cues: List<SubtitleCue>, positionMs: Long): String? {
        if (cues.isEmpty() || positionMs < 0L) return null
        // Binary search for the rightmost cue with startMs <= positionMs
        var low = 0
        var high = cues.lastIndex
        var candidate = -1
        while (low <= high) {
            val mid = (low + high) ushr 1
            if (cues[mid].startMs <= positionMs) {
                candidate = mid
                low = mid + 1
            } else {
                high = mid - 1
            }
        }
        if (candidate < 0) return null

        // Collect up to a small window of overlapping cues active at positionMs
        val windowStart = (candidate - 4).coerceAtLeast(0)
        var firstMatch: String? = null
        var combined: StringBuilder? = null
        for (idx in windowStart..candidate) {
            val cue = cues[idx]
            if (positionMs in cue.startMs..cue.endMs) {
                if (firstMatch == null) {
                    firstMatch = cue.text
                } else {
                    if (combined == null) {
                        combined = StringBuilder(firstMatch)
                    }
                    combined.append('\n').append(cue.text)
                }
            }
        }
        return combined?.toString() ?: firstMatch
    }

    private fun parseTimestampMs(raw: String): Long {
        val clean = raw.trim().replace(',', '.')
        val parts = clean.split(':')
        val (hours, minutes, secondsAndMs) = when (parts.size) {
            3 -> Triple(parts[0].toLongOrNull() ?: 0L, parts[1].toLongOrNull() ?: 0L, parts[2])
            2 -> Triple(0L, parts[0].toLongOrNull() ?: 0L, parts[1])
            else -> return -1L
        }
        val secParts = secondsAndMs.split('.')
        val seconds = secParts.getOrNull(0)?.toLongOrNull() ?: 0L
        val millisRaw = secParts.getOrNull(1).orEmpty().padEnd(3, '0').take(3)
        val millis = millisRaw.toLongOrNull() ?: 0L
        return ((hours * 3600L) + (minutes * 60L) + seconds) * 1000L + millis
    }

    private fun cleanCueLine(raw: String): String {
        return raw
            .replace(ASS_OVERRIDE_REGEX, "")
            .replace(HTML_TAG_REGEX, "")
            .replace("&nbsp;", " ")
            .replace("&amp;", "&")
            .replace("&lt;", "<")
            .replace("&gt;", ">")
            .replace("&quot;", "\"")
            .replace("&#39;", "'")
            .trim()
    }
}
