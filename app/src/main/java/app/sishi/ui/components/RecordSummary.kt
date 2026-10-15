package app.sishi.ui.components

import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.contentDescription
import app.sishi.domain.recordSummary
import android.icu.text.BreakIterator

@Composable
fun RecordSummary(record: String, titleStyle: TextStyle, modifier: Modifier = Modifier, compact: Boolean = true, maxLines: Int = 1) {
    require(maxLines > 0)
    if (record.isBlank()) return
    val style = if (compact) titleStyle.copy(fontSize = titleStyle.fontSize * 0.5f, lineHeight = titleStyle.fontSize * 0.7f) else titleStyle
    val measurer = rememberTextMeasurer()
    val density = LocalDensity.current
    BoxWithConstraints(modifier.fillMaxWidth().semantics { contentDescription = record }) {
        val width = with(density) { maxWidth.roundToPx() }
        val plain = remember(record) { recordSummary(record) }
        val text = remember(plain, width, style, density.fontScale, maxLines) {
            fun fits(value: String) = measurer.measure(AnnotatedString(value), style, softWrap = maxLines > 1,
                maxLines = maxLines, constraints = Constraints(maxWidth = width.coerceAtLeast(0))).hasVisualOverflow.not()
            if (fits(plain)) plain else {
                val breaks = BreakIterator.getCharacterInstance().apply { setText(plain) }
                val ends = mutableListOf(0)
                var end = breaks.next()
                while (end != BreakIterator.DONE) { ends.add(end); end = breaks.next() }
                var low = 0; var high = ends.lastIndex
                while (low < high) {
                    val mid = (low + high + 1) / 2
                    if (fits(plain.substring(0, ends[mid]) + "...")) low = mid else high = mid - 1
                }
                plain.substring(0, ends[low]) + "..."
            }
        }
        Text(text, style = style, maxLines = maxLines, softWrap = maxLines > 1, overflow = TextOverflow.Clip)
    }
}
