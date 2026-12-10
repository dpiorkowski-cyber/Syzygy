package pl.syzygy.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import pl.syzygy.domain.model.Occurrence
import java.time.LocalDateTime
import java.time.temporal.ChronoUnit

/**
 * Horizontal time axis from [from] to [to]: each occurrence is a block in its phase color.
 * Optional [now] draws a vertical line. Used in the form preview, the main screen and cycle details.
 */
@Composable
fun TimelineBar(
    occurrences: List<Occurrence>,
    from: LocalDateTime,
    to: LocalDateTime,
    colorOf: (phaseId: String) -> Color,
    modifier: Modifier = Modifier,
    now: LocalDateTime? = null,
    height: Dp = 28.dp,
) {
    val background = MaterialTheme.colorScheme.surfaceContainerHighest
    val separator = MaterialTheme.colorScheme.surface
    val nowColor = MaterialTheme.colorScheme.onSurface
    val total = ChronoUnit.MINUTES.between(from, to).toFloat()

    Canvas(
        modifier
            .fillMaxWidth()
            .height(height)
            .clip(RoundedCornerShape(6.dp)),
    ) {
        drawRect(background)
        if (total <= 0f) return@Canvas
        fun x(time: LocalDateTime): Float =
            (ChronoUnit.MINUTES.between(from, time) / total).coerceIn(0f, 1f) * size.width

        occurrences.forEach { occurrence ->
            val left = x(occurrence.start)
            val right = x(occurrence.end)
            if (right > left) {
                drawRect(colorOf(occurrence.phaseId), topLeft = Offset(left, 0f), size = Size(right - left, size.height))
                if (left > 0f) {
                    drawRect(separator, topLeft = Offset(left, 0f), size = Size(1.dp.toPx(), size.height))
                }
            }
        }
        if (now != null && now >= from && now < to) {
            val nowX = x(now)
            drawRect(nowColor, topLeft = Offset(nowX - 1.dp.toPx(), 0f), size = Size(2.dp.toPx(), size.height))
        }
    }
}
