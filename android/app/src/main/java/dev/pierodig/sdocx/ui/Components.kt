package dev.pierodig.sdocx.ui

import android.graphics.Bitmap
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import dev.pierodig.sdocx.render.PdfPages
import dev.pierodig.sdocx.ui.theme.Sdocx

enum class ChipKind { NEUTRAL, ACCENT, GOOD, MID, BAD }

@Composable
fun Chip(text: String, kind: ChipKind = ChipKind.NEUTRAL) {
    val c = Sdocx.colors
    val color = when (kind) {
        ChipKind.NEUTRAL -> c.muted; ChipKind.ACCENT -> c.accent; ChipKind.GOOD -> c.good; ChipKind.MID -> c.warn; ChipKind.BAD -> c.bad
    }
    val border = if (kind == ChipKind.NEUTRAL) c.line else color
    Box(Modifier.border(1.dp, border, Sdocx.pill).padding(horizontal = 6.dp, vertical = 3.dp)) {
        Text(text, style = Sdocx.chip, color = color)
    }
}

fun scoreKind(v: Float?) = when {
    v == null -> ChipKind.NEUTRAL
    v >= 0.85f -> ChipKind.GOOD
    v >= 0.6f -> ChipKind.MID
    else -> ChipKind.BAD
}

@Composable
fun PrimaryButton(text: String, onClick: () -> Unit, enabled: Boolean = true, modifier: Modifier = Modifier) {
    Button(
        onClick, modifier.heightIn(min = 36.dp), enabled = enabled, shape = Sdocx.radius,
        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
        colors = ButtonDefaults.buttonColors(containerColor = Sdocx.colors.accent, contentColor = Sdocx.colors.accentInk),
    ) { Text(text) }
}

@Composable
fun PlainButton(text: String, onClick: () -> Unit, enabled: Boolean = true, modifier: Modifier = Modifier) {
    OutlinedButton(
        onClick, modifier.heightIn(min = 36.dp), enabled = enabled, shape = Sdocx.radius,
        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
        border = BorderStroke(1.dp, Sdocx.colors.line),
        colors = ButtonDefaults.outlinedButtonColors(containerColor = Sdocx.colors.surface, contentColor = Sdocx.colors.ink),
    ) { Text(text) }
}

/** Una pagina del PDF disegnata alla larghezza disponibile, con il numero in alto a destra. */
@Composable
fun PdfPageView(
    pages: PdfPages,
    index: Int,
    label: String,
    modifier: Modifier = Modifier,
    onRendered: (Bitmap) -> Unit = {},
) {
    var widthPx by remember { mutableIntStateOf(0) }
    val bmp by produceState<Bitmap?>(null, pages, index, widthPx) {
        if (widthPx > 0) value = pages.render(index, widthPx)?.also(onRendered)
    }
    val ratio = pages.ratios.getOrElse(index) { 0.707f }
    Box(
        modifier
            .fillMaxWidth()
            .shadow(2.dp, RoundedCornerShape(0.dp))
            .background(Color.White)
            .aspectRatio(ratio)
            .onSizeChanged { widthPx = it.width },
    ) {
        val b = bmp
        if (b != null) {
            Image(b.asImageBitmap(), contentDescription = label, contentScale = ContentScale.FillWidth, modifier = Modifier.fillMaxWidth())
        } else {
            CircularProgressIndicator(Modifier.align(Alignment.Center).padding(24.dp), color = Sdocx.colors.accent, strokeWidth = 2.dp)
        }
        Box(
            Modifier.align(Alignment.TopEnd).padding(6.dp)
                .background(Color(0xBF18202E), RoundedCornerShape(4.dp))
                .padding(horizontal = 6.dp, vertical = 2.dp),
        ) { Text(label, style = Sdocx.chip, color = Color.White) }
    }
}

@Composable
fun MissingBox(text: String, modifier: Modifier = Modifier) {
    Box(
        modifier.fillMaxWidth().heightIn(min = 120.dp)
            .border(1.dp, Sdocx.colors.line, Sdocx.radius).padding(12.dp),
        contentAlignment = Alignment.Center,
    ) { Text(text, color = Sdocx.colors.muted, style = androidx.compose.material3.MaterialTheme.typography.bodySmall, textAlign = TextAlign.Center) }
}

@Composable
fun EmptyCard(title: String, modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    Column(
        modifier.fillMaxWidth()
            .background(Sdocx.colors.surface, Sdocx.radiusXl)
            .border(1.dp, Sdocx.colors.line, Sdocx.radiusXl)
            .padding(horizontal = 22.dp, vertical = 20.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(title, style = androidx.compose.material3.MaterialTheme.typography.titleLarge, color = Sdocx.colors.ink)
        content()
    }
}

@Composable
fun Tile(value: String, label: String, modifier: Modifier = Modifier) {
    Column(
        modifier.background(Sdocx.colors.surface, Sdocx.radiusLg).border(1.dp, Sdocx.colors.line, Sdocx.radiusLg)
            .padding(horizontal = 12.dp, vertical = 10.dp),
    ) {
        Text(value, style = Sdocx.mono.copy(fontSize = 22.sp, fontWeight = androidx.compose.ui.text.font.FontWeight.Medium), color = Sdocx.colors.ink)
        Text(label, style = androidx.compose.material3.MaterialTheme.typography.bodySmall, color = Sdocx.colors.muted)
    }
}

@Composable
fun RowGap(content: @Composable () -> Unit) {
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) { content() }
}
