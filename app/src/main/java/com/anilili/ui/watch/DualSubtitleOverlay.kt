package com.anilili.ui.watch

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request

/** A single parsed cue for the secondary subtitle overlay. */
data class DualSubtitleCue(
    val startMs: Long,
    val endMs: Long,
    val text: String,
)

/**
 * Pure SRT/VTT parser and binary-search cue lookup for simultaneous dual subtitles.
 *
 * Media3 only renders a single `C.TRACK_TYPE_TEXT` track natively; parsing the secondary track
 * here lets Nix display two languages at once (e.g. English at the bottom, Japanese at the top).
 */
object DualSubtitleParser {

    private val TIME_LINE = Regex(
        """(\d{1,2}:)?(\d{2}):(\d{2})[.,](\d{3})\s*-->\s*(\d{1,2}:)?(\d{2}):(\d{2})[.,](\d{3})""",
    )
    private val HTML_OR_ASS_TAGS = Regex("""<[^>]+>|\{[^}]+\}""")

    fun parse(raw: String): List<DualSubtitleCue> {
        val normalized = raw.replace("\r\n", "\n").replace('\r', '\n')
        val blocks = normalized.split(Regex("""\n{2,}"""))
        val cues = ArrayList<DualSubtitleCue>(blocks.size)
        for (block in blocks) {
            val lines = block.lines().map { it.trimEnd() }.filter { it.isNotBlank() }
            if (lines.isEmpty()) continue
            val timeIdx = lines.indexOfFirst { TIME_LINE.containsMatchIn(it) }
            if (timeIdx < 0) continue
            val match = TIME_LINE.find(lines[timeIdx]) ?: continue
            val startMs = toMillis(
                match.groupValues[1],
                match.groupValues[2],
                match.groupValues[3],
                match.groupValues[4],
            )
            val endMs = toMillis(
                match.groupValues[5],
                match.groupValues[6],
                match.groupValues[7],
                match.groupValues[8],
            )
            if (endMs <= startMs) continue
            val body = lines.drop(timeIdx + 1)
                .joinToString("\n")
                .replace(HTML_OR_ASS_TAGS, "")
                .trim()
            if (body.isNotEmpty()) {
                cues.add(DualSubtitleCue(startMs, endMs, body))
            }
        }
        return cues.sortedBy { it.startMs }
    }

    fun activeTextAt(cues: List<DualSubtitleCue>, positionMs: Long): String? {
        if (cues.isEmpty()) return null
        val active = cues.filter { positionMs in it.startMs..it.endMs }
        if (active.isEmpty()) return null
        return active.joinToString("\n") { it.text }
    }

    suspend fun fetchAndParse(client: OkHttpClient, url: String): List<DualSubtitleCue> =
        withContext(Dispatchers.IO) {
            runCatching {
                val request = Request.Builder().url(url).build()
                client.newCall(request).execute().use { resp ->
                    if (!resp.isSuccessful) return@withContext emptyList()
                    val body = resp.body?.string().orEmpty()
                    parse(body)
                }
            }.getOrDefault(emptyList())
        }

    private fun toMillis(hoursGroup: String, min: String, sec: String, ms: String): Long {
        val h = hoursGroup.trimEnd(':').toLongOrNull() ?: 0L
        val m = min.toLongOrNull() ?: 0L
        val s = sec.toLongOrNull() ?: 0L
        val milli = ms.toLongOrNull() ?: 0L
        return ((h * 3600L) + (m * 60L) + s) * 1000L + milli
    }
}

/**
 * Renders the secondary subtitle track near the top of the video frame so it never collides
 * with Media3's primary bottom captions.
 */
@Composable
fun DualSubtitleOverlay(
    cues: List<DualSubtitleCue>,
    positionMs: Long,
    modifier: Modifier = Modifier,
) {
    val activeText = remember(cues, positionMs / 100L) {
        DualSubtitleParser.activeTextAt(cues, positionMs)
    } ?: return

    Box(
        contentAlignment = Alignment.TopCenter,
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp, vertical = 20.dp),
    ) {
        Text(
            text = activeText,
            color = Color(0xFFFFF5D6),
            fontSize = 15.sp,
            fontWeight = FontWeight.Medium,
            textAlign = TextAlign.Center,
            lineHeight = 20.sp,
            modifier = Modifier
                .background(Color.Black.copy(alpha = 0.65f), RoundedCornerShape(6.dp))
                .padding(horizontal = 10.dp, vertical = 4.dp),
        )
    }
}
