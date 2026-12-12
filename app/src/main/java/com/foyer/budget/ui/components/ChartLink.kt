package com.foyer.budget.ui.components

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.unit.dp

/** Start point of the line: the touched element in the chart (coordinates local to the chart). */
internal class LinkSource(
    val key: Any,
    val coords: LayoutCoordinates,
    val anchor: Offset,
    val elbow: Offset,
    val color: Color,
)

/**
 * Links the touched element of a chart (donut slice, bar) to the row that details it,
 * with an elbow line drawn in the area that contains both ([LinkedChartArea]).
 */
@Stable
class ChartLink {
    internal var container: LayoutCoordinates? = null
    internal var source by mutableStateOf<LinkSource?>(null)
    internal val targets = mutableStateMapOf<Any, LayoutCoordinates>()
    /** Incremented on every move (scroll, layout) to redraw the line. */
    internal var tick by mutableIntStateOf(0)
}

/** Area (chart + legend or detail) in which the link line is drawn, behind the content. */
@Composable
fun LinkedChartArea(modifier: Modifier = Modifier, content: @Composable ColumnScope.(ChartLink) -> Unit) {
    val link = remember { ChartLink() }
    Column(
        modifier
            .fillMaxWidth()
            .onGloballyPositioned { link.container = it; link.tick++ }
            .drawBehind {
                link.tick
                val s = link.source ?: return@drawBehind
                val t = link.targets[s.key] ?: return@drawBehind
                val c = link.container ?: return@drawBehind
                if (!c.isAttached || !t.isAttached || !s.coords.isAttached) return@drawBehind
                val a = c.localPositionOf(s.coords, s.anchor)
                val e = c.localPositionOf(s.coords, s.elbow)
                val end = c.localPositionOf(t, Offset(0f, t.size.height / 2f)) - Offset(3.dp.toPx(), 0f)
                val gx = end.x - 6.dp.toPx()
                val path = Path().apply {
                    moveTo(a.x, a.y)
                    lineTo(e.x, e.y)
                    lineTo(gx, e.y)
                    lineTo(gx, end.y)
                    lineTo(end.x, end.y)
                }
                clipRect {
                    drawPath(path, s.color, style = Stroke(1.5.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
                    drawCircle(s.color, 3.5.dp.toPx(), a)
                    drawCircle(s.color, 3.dp.toPx(), end)
                }
            },
    ) { content(link) }
}

/** Marks a row (legend, detail) as element [key] linked to the chart. */
@Composable
fun Modifier.chartLinkTarget(link: ChartLink?, key: Any): Modifier {
    if (link == null) return this
    val holder = remember { arrayOfNulls<LayoutCoordinates>(1) }
    // The key can change without the row moving (same place, different element).
    SideEffect { holder[0]?.let { link.targets[key] = it } }
    return onGloballyPositioned {
        holder[0] = it
        link.targets[key] = it
        link.tick++
    }
}

/** Publishes the line's start point for the selected element of a chart. */
@Composable
internal fun Modifier.chartLinkSource(
    link: ChartLink?,
    selected: Any?,
    color: Color,
    points: (LayoutCoordinates) -> Pair<Offset, Offset>?,
): Modifier {
    if (link == null) return this
    val holder = remember { arrayOfNulls<LayoutCoordinates>(1) }
    SideEffect {
        val coords = holder[0]
        link.source = if (selected == null || coords == null) null
            else points(coords)?.let { (a, e) -> LinkSource(selected, coords, a, e, color) }
    }
    return onGloballyPositioned {
        holder[0] = it
        if (selected != null) link.source = points(it)?.let { (a, e) -> LinkSource(selected, it, a, e, color) }
        link.tick++
    }
}
