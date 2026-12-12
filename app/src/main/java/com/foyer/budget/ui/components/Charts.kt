package com.foyer.budget.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.max
import kotlin.math.min

/**
 * Graphique en anneau : chaque part est une couleur. Avec [onSelect], toucher une part la met en avant
 * (les autres s'estompent) et, avec [link], un trait la relie à sa ligne de légende ([chartLinkTarget]).
 */
@Composable
fun DonutChart(
    slices: List<Pair<Color, Long>>,
    modifier: Modifier = Modifier,
    thickness: Dp = 24.dp,
    selectedIndex: Int? = null,
    onSelect: ((Int?) -> Unit)? = null,
    link: ChartLink? = null,
) {
    val total = slices.sumOf { it.second }.toFloat()
    val track = MaterialTheme.colorScheme.surfaceVariant
    val density = LocalDensity.current
    // Angle de départ et balayage de chaque part (en degrés, 0 = en haut).
    val arcs = remember(slices) {
        var start = 0f
        slices.map { (_, v) -> val sweep = if (total > 0f) v / total * 360f else 0f; (start to sweep).also { start += sweep } }
    }
    val sel = selectedIndex?.takeIf { it in slices.indices }
    Canvas(
        modifier
            .chartLinkSource(link, sel, sel?.let { slices[it].first } ?: Color.Transparent) { c ->
                val i = sel ?: return@chartLinkSource null
                val (start, sweep) = arcs[i]
                val stroke = with(density) { thickness.toPx() }
                val w = c.size.width.toFloat(); val h = c.size.height.toFloat()
                val outer = (min(w, h) - stroke * 1.3f) / 2f + stroke * 0.65f
                val rad = Math.toRadians((start + sweep / 2f - 90f).toDouble())
                val dir = Offset(kotlin.math.cos(rad).toFloat(), kotlin.math.sin(rad).toFloat())
                val center = Offset(w / 2f, h / 2f)
                (center + dir * outer) to (center + dir * (outer + with(density) { 10.dp.toPx() }))
            }
            .then(
                if (onSelect == null) Modifier else Modifier.pointerInput(arcs, sel) {
                    detectTapGestures { pos ->
                        val stroke = thickness.toPx()
                        val center = Offset(size.width / 2f, size.height / 2f)
                        val r = (min(size.width, size.height) - stroke * 1.3f) / 2f
                        val d = (pos - center).getDistance()
                        val slop = 12.dp.toPx()
                        if (d < r - stroke - slop || d > r + stroke + slop) { onSelect(null); return@detectTapGestures }
                        val angle = (Math.toDegrees(kotlin.math.atan2((pos.y - center.y).toDouble(), (pos.x - center.x).toDouble())).toFloat() + 90f + 360f) % 360f
                        val i = arcs.indexOfFirst { (s, sw) -> sw > 0f && angle >= s && angle < s + sw }
                        onSelect(if (i < 0 || i == sel) null else i)
                    }
                },
            ),
    ) {
        val stroke = thickness.toPx()
        val diameter = size.minDimension - stroke * 1.3f
        val topLeft = Offset((size.width - diameter) / 2f, (size.height - diameter) / 2f)
        val arcSize = Size(diameter, diameter)
        drawArc(track, 0f, 360f, false, topLeft, arcSize, style = Stroke(stroke))
        if (total <= 0f) return@Canvas
        val gap = if (slices.count { it.second > 0 } > 1) 1.5f else 0f
        slices.forEachIndexed { i, (color, _) ->
            val (start, sweep) = arcs[i]
            if (sweep > gap) {
                val isSel = sel == i
                drawArc(
                    color.copy(alpha = if (sel == null || isSel) 1f else 0.35f),
                    start - 90f + gap / 2, sweep - gap, false, topLeft, arcSize,
                    style = Stroke(if (isSel) stroke * 1.3f else stroke, cap = StrokeCap.Butt),
                )
            }
        }
    }
}

/** Ligne « libellé — % — montant » avec une barre de proportion. */
@Composable
fun PercentBarRow(
    label: String,
    color: Color,
    value: Long,
    total: Long,
    modifier: Modifier = Modifier,
    caption: String? = null,
    onClick: (() -> Unit)? = null,
    /** Ligne mise en avant (part sélectionnée dans le graphique). */
    highlighted: Boolean = false,
) {
    val fraction = if (total > 0) (value.toFloat() / total).coerceIn(0f, 1f) else 0f
    Column(
        modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.small)
            .then(if (highlighted) Modifier.background(color.copy(alpha = 0.14f)) else Modifier)
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(vertical = 6.dp, horizontal = if (highlighted) 6.dp else 0.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            ColorDot(color)
            Spacer(Modifier.width(8.dp))
            Column(Modifier.weight(1f)) {
                Text(label, style = MaterialTheme.typography.bodyMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                if (caption != null) {
                    Text(caption, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            Text(
                "${percent(value, total)} %",
                Modifier.width(48.dp),
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.End,
            )
            Text(
                formatMoney(value),
                Modifier.width(112.dp),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.End,
            )
        }
        Spacer(Modifier.height(5.dp))
        ProgressTrack(fraction, color)
    }
}

/** Barre de progression arrondie. */
@Composable
fun ProgressTrack(fraction: Float, color: Color, modifier: Modifier = Modifier, height: Dp = 8.dp) {
    Box(
        modifier.fillMaxWidth().height(height).clip(CircleShape).background(MaterialTheme.colorScheme.surfaceVariant),
    ) {
        Box(Modifier.fillMaxWidth(fraction.coerceIn(0f, 1f)).fillMaxHeight().clip(CircleShape).background(color))
    }
}

/** Barre horizontale découpée en parts (ex. charges fixes / variables). */
@Composable
fun SplitBar(parts: List<Pair<Color, Long>>, modifier: Modifier = Modifier, height: Dp = 14.dp) {
    val total = parts.sumOf { it.second }
    Row(
        modifier.fillMaxWidth().height(height).clip(CircleShape).background(MaterialTheme.colorScheme.surfaceVariant),
        horizontalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        if (total > 0) parts.filter { it.second > 0 }.forEach { (color, v) ->
            Box(Modifier.weight(v.toFloat()).fillMaxHeight().background(color))
        }
    }
}

@Composable
fun LegendItem(color: Color, label: String, dashed: Boolean = false) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        if (dashed) {
            Canvas(Modifier.width(14.dp).height(10.dp)) {
                drawLine(color, Offset(0f, size.height / 2), Offset(size.width, size.height / 2), 2.dp.toPx(),
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 4f)))
            }
        } else ColorDot(color)
        Spacer(Modifier.width(6.dp))
        Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

data class ChartSeries(val color: Color, val values: List<Long>)

/**
 * Histogramme mensuel : une ou plusieurs séries de barres, une courbe facultative
 * (ex. solde) et une ligne de moyenne facultative. Défile horizontalement s'il y a beaucoup de mois.
 */
@Composable
fun BarChart(
    labels: List<String>,
    series: List<ChartSeries>,
    modifier: Modifier = Modifier,
    line: List<Long>? = null,
    lineColor: Color = MaterialTheme.colorScheme.onSurface,
    average: Long? = null,
    averageColor: Color = MaterialTheme.colorScheme.secondary,
    selectedIndex: Int? = null,
    onSelect: (Int) -> Unit = {},
    height: Dp = 200.dp,
    /** Barre à amener en vue à l'ouverture (à droite de l'écran) ; null = la dernière. */
    scrollToIndex: Int? = null,
    /** Relie la barre sélectionnée à son détail (marqué avec [chartLinkTarget] et la même clé : l'index). */
    link: ChartLink? = null,
    linkColor: Color = MaterialTheme.colorScheme.primary,
) {
    val n = labels.size
    if (n == 0) {
        EmptyState("Pas encore de données.", modifier)
        return
    }
    val measurer = rememberTextMeasurer()
    val labelStyle = MaterialTheme.typography.labelSmall.copy(color = MaterialTheme.colorScheme.onSurfaceVariant)
    val selectedLabelStyle = labelStyle.copy(color = MaterialTheme.colorScheme.onSurface, fontWeight = FontWeight.Bold)
    val gridColor = MaterialTheme.colorScheme.outlineVariant
    val highlight = MaterialTheme.colorScheme.primary.copy(alpha = 0.08f)
    val surface = MaterialTheme.colorScheme.surfaceContainerLowest

    BoxWithConstraints(modifier.fillMaxWidth()) {
        val minGroup = (series.size * 14 + 22).dp
        val contentWidth = max(maxWidth.value, minGroup.value * n).dp
        val scroll = rememberScrollState()
        val viewportPx = with(LocalDensity.current) { maxWidth.toPx() }
        val density = LocalDensity.current.density
        LaunchedEffect(scroll.maxValue, scrollToIndex) {
            val target = if (scrollToIndex == null) scroll.maxValue else {
                val groupPx = (scroll.maxValue + viewportPx) / n
                ((scrollToIndex + 1) * groupPx - viewportPx).toInt()
            }
            scroll.scrollTo(target.coerceIn(0, scroll.maxValue))
        }

        Box(Modifier.horizontalScroll(scroll)) {
            Canvas(
                Modifier
                    .width(contentWidth)
                    .height(height)
                    .chartLinkSource(link, selectedIndex?.takeIf { it in 0 until n }, linkColor) { c ->
                        val i = selectedIndex ?: return@chartLinkSource null
                        val groupW = c.size.width.toFloat() / n
                        val x = i * groupW + groupW / 2f
                        val bottom = c.size.height.toFloat()
                        Offset(x, bottom) to Offset(x, bottom + 6.dp.value * density)
                    }
                    .pointerInput(n) {
                        detectTapGestures { pos ->
                            onSelect((pos.x / (size.width.toFloat() / n)).toInt().coerceIn(0, n - 1))
                        }
                    },
            ) {
                val labelH = 22.dp.toPx()
                val top = 4.dp.toPx()
                val chartBottom = size.height - labelH
                val all = series.flatMap { it.values } + line.orEmpty() + listOfNotNull(average)
                val maxV = max(0L, all.maxOrNull() ?: 0L)
                val minV = min(0L, all.minOrNull() ?: 0L)
                val range = (maxV - minV).toFloat().takeIf { it > 0f } ?: 1f
                fun y(v: Long) = top + (maxV - v) / range * (chartBottom - top)

                // Lignes de repère avec leur valeur
                for (k in 0..3) {
                    val gy = top + k * (chartBottom - top) / 3f
                    drawLine(gridColor, Offset(0f, gy), Offset(size.width, gy), 1f)
                }
                drawLine(gridColor.copy(alpha = 1f), Offset(0f, y(0)), Offset(size.width, y(0)), 2f)

                val groupW = size.width / n
                val barW = min(groupW * 0.72f / series.size, 22.dp.toPx())
                val corner = CornerRadius(5.dp.toPx())
                for (i in 0 until n) {
                    val gx = i * groupW
                    val isSel = selectedIndex == i
                    if (isSel) drawRoundRect(highlight, Offset(gx + 2f, 0f), Size(groupW - 4f, size.height), CornerRadius(12.dp.toPx()))
                    val startX = gx + (groupW - barW * series.size) / 2f
                    series.forEachIndexed { s, ser ->
                        val v = ser.values.getOrElse(i) { 0L }
                        if (v == 0L) return@forEachIndexed
                        val t = y(max(v, 0)); val b = y(min(v, 0))
                        val alpha = if (selectedIndex == null || isSel) 1f else 0.55f
                        drawRoundRect(
                            ser.color.copy(alpha = alpha),
                            Offset(startX + s * barW + barW * 0.08f, t),
                            Size(barW * 0.84f, max(b - t, 2f)),
                            corner,
                        )
                    }
                    val layout = measurer.measure(labels[i], if (isSel) selectedLabelStyle else labelStyle)
                    drawText(layout, topLeft = Offset(gx + (groupW - layout.size.width) / 2f, chartBottom + 4.dp.toPx()))
                }

                // Valeurs de l'échelle, dessinées par-dessus les barres sur un petit fond
                for (k in 0..2) {
                    val gy = top + k * (chartBottom - top) / 3f
                    val v = maxV - ((maxV - minV) * k / 3)
                    val axis = measurer.measure(formatCompact(v), labelStyle)
                    val pos = Offset(scroll.value.toFloat() + 2f, gy + 2f)
                    drawRoundRect(
                        surface.copy(alpha = 0.85f),
                        pos - Offset(2f, 0f),
                        Size(axis.size.width + 8f, axis.size.height.toFloat()),
                        CornerRadius(4.dp.toPx()),
                    )
                    drawText(axis, topLeft = pos + Offset(2f, 0f))
                }

                average?.let { a ->
                    drawLine(averageColor, Offset(0f, y(a)), Offset(size.width, y(a)), 2.dp.toPx(),
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(14f, 10f)))
                }

                line?.let { values ->
                    val path = Path()
                    values.forEachIndexed { i, v ->
                        val px = i * groupW + groupW / 2f
                        if (i == 0) path.moveTo(px, y(v)) else path.lineTo(px, y(v))
                    }
                    drawPath(path, lineColor, style = Stroke(2.5.dp.toPx(), cap = StrokeCap.Round))
                    values.forEachIndexed { i, v ->
                        val c = Offset(i * groupW + groupW / 2f, y(v))
                        drawCircle(surface, 5.dp.toPx(), c)
                        drawCircle(lineColor, 3.5.dp.toPx(), c)
                    }
                }
            }
        }
    }
}
