package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.api.HomeGroupSlice
import com.example.data.api.HomeTrendPoint
import com.example.ui.FormatUtils
import com.example.ui.theme.FluentAmberChart
import com.example.ui.theme.FluentBlue
import com.example.ui.theme.FluentEmerald
import com.example.ui.theme.FluentIndigo
import com.example.ui.theme.FluentPurple
import com.example.ui.theme.FluentRose
import com.example.ui.theme.FluentSlateChart
import com.example.ui.theme.FluentTeal
import com.example.ui.theme.FluentTheme
import kotlin.math.ceil
import kotlin.math.roundToInt

@Composable
fun TrendAreaChart(
    points: List<HomeTrendPoint>,
    totalRevenue: Long,
    subtitle: String,
    modifier: Modifier = Modifier
) {
    val gridColor = FluentTheme.colors.dividerColor
    val surfaceBg = FluentTheme.colors.cardBackground
    val hasData = points.isNotEmpty() && points.any { it.revenue > 0L }
    val axisLabels = remember(points) { pickAxisLabels(points, maxLabels = 12) }

    FluentCard(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Tren Penjualan",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            StatusBadge(
                text = "Total ${FormatUtils.formatRupiahCompact(totalRevenue)}",
                textColor = FluentTheme.colors.accentBlue,
                backgroundColor = FluentTheme.colors.navPillActiveBg.copy(alpha = 0.7f)
            )
        }
        Spacer(modifier = Modifier.height(12.dp))

        if (!hasData) {
            ChartEmptyPlaceholder(message = "Belum ada data penjualan pada periode ini")
        } else {
            val maxRev = points.maxOf { it.revenue }.coerceAtLeast(1L)
            val normalized = points.map { (it.revenue.toFloat() / maxRev.toFloat()).coerceIn(0f, 1f) }
            val peakIdx = points.indices.maxByOrNull { points[it].revenue } ?: 0

            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(106.dp)
            ) {
                val leftPad = 12.dp.toPx()
                val rightPad = 12.dp.toPx()
                val topPad = 12.dp.toPx()
                val bottomPad = 10.dp.toPx()
                val chartW = (size.width - leftPad - rightPad).coerceAtLeast(1f)
                val chartH = (size.height - topPad - bottomPad).coerceAtLeast(1f)
                val dash = PathEffect.dashPathEffect(floatArrayOf(8f, 8f), 0f)

                drawLine(gridColor, Offset(0f, topPad + chartH * 0.1f), Offset(size.width, topPad + chartH * 0.1f), 2f, pathEffect = dash)
                drawLine(gridColor, Offset(0f, topPad + chartH * 0.55f), Offset(size.width, topPad + chartH * 0.55f), 2f, pathEffect = dash)
                drawLine(gridColor, Offset(0f, topPad + chartH), Offset(size.width, topPad + chartH), 2f)

                if (normalized.size == 1) {
                    val centerX = leftPad + chartW / 2f
                    val ptY = topPad + chartH * (1f - normalized[0] * 0.88f)
                    val pt = Offset(centerX, ptY)
                    drawLine(
                        brush = Brush.verticalGradient(
                            colors = listOf(FluentBlue.copy(alpha = 0.42f), FluentBlue.copy(alpha = 0.04f)),
                            startY = ptY,
                            endY = topPad + chartH
                        ),
                        start = pt,
                        end = Offset(centerX, topPad + chartH),
                        strokeWidth = 18.dp.toPx(),
                        cap = StrokeCap.Round
                    )
                    drawCircle(color = surfaceBg, radius = 5.dp.toPx(), center = pt)
                    drawCircle(color = FluentBlue, radius = 5.dp.toPx(), center = pt, style = Stroke(width = 2.5.dp.toPx()))
                } else {
                    val stepX = chartW / (normalized.size - 1)
                    val coords = normalized.mapIndexed { idx, v ->
                        Offset(leftPad + idx * stepX, topPad + chartH * (1f - v * 0.88f))
                    }

                    val fillPath = Path().apply {
                        moveTo(coords.first().x, topPad + chartH)
                        coords.forEach { lineTo(it.x, it.y) }
                        lineTo(coords.last().x, topPad + chartH)
                        close()
                    }
                    drawPath(
                        path = fillPath,
                        brush = Brush.verticalGradient(
                            colors = listOf(FluentBlue.copy(alpha = 0.34f), FluentBlue.copy(alpha = 0.02f)),
                            startY = topPad,
                            endY = topPad + chartH
                        )
                    )

                    val linePath = Path().apply {
                        moveTo(coords.first().x, coords.first().y)
                        for (i in 1 until coords.size) lineTo(coords[i].x, coords[i].y)
                    }
                    drawPath(
                        path = linePath,
                        color = FluentBlue,
                        style = Stroke(width = 2.5.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
                    )

                    val drawAllDots = coords.size <= 12
                    coords.forEachIndexed { idx, pt ->
                        val isHighlight = points[idx].isHighlighted || idx == peakIdx
                        if (isHighlight) {
                            drawCircle(color = surfaceBg, radius = 4.6.dp.toPx(), center = pt)
                            drawCircle(color = FluentBlue, radius = 4.6.dp.toPx(), center = pt, style = Stroke(width = 2.3.dp.toPx()))
                        } else if (drawAllDots) {
                            drawCircle(color = FluentBlue, radius = 2.8.dp.toPx(), center = pt)
                        }
                    }
                }
            }
            Spacer(modifier = Modifier.height(6.dp))
            val labelFontSize = if (axisLabels.size >= 10) 8.5.sp else 10.sp
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 2.dp),
                horizontalArrangement = if (axisLabels.size == 1) Arrangement.Center else Arrangement.SpaceBetween
            ) {
                axisLabels.forEach { (label, isHighlighted) ->
                    Text(
                        text = label,
                        fontSize = labelFontSize,
                        fontWeight = if (isHighlighted) FontWeight.Bold else FontWeight.Normal,
                        color = if (isHighlighted) FluentTheme.colors.accentBlue else MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1
                    )
                }
            }
        }
    }
}

/**
 * Grafik Batang Berdampingan: Omzet & Laba (sama-sama dalam satuan Rp pada skala Y bersama).
 * Mengikuti sumbu waktu yang seragam dengan Tren Penjualan (Sen-Min, W1-W4, Jan-Des, Custom).
 */
@Composable
fun RevenueProfitBarChart(
    points: List<HomeTrendPoint>,
    totalProfit: Long,
    marginPct: Int,
    subtitle: String,
    modifier: Modifier = Modifier
) {
    val colors = FluentTheme.colors
    val gridColor = colors.dividerColor
    val hasData = points.isNotEmpty() && points.any { it.revenue > 0L || it.profit != 0L }
    val bucketed = remember(points) { bucketPointsForBars(points, maxBars = 12) }

    FluentCard(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Omzet & Laba",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            StatusBadge(
                text = buildString {
                    append("Laba ")
                    append(FormatUtils.formatRupiahCompact(totalProfit))
                    if (marginPct > 0) append(" · $marginPct%")
                },
                textColor = if (totalProfit >= 0L) colors.emeraldText else colors.roseText,
                backgroundColor = if (totalProfit >= 0L) colors.emeraldBg else colors.roseBg
            )
        }

        Spacer(modifier = Modifier.height(8.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                LegendDot(label = "Omzet (Rp)", color = FluentBlue)
                LegendDot(label = "Laba (Rp)", color = FluentEmerald)
            }
            if (hasData && bucketed.isNotEmpty()) {
                val maxScale = maxOf(
                    bucketed.maxOf { it.revenue },
                    bucketed.maxOf { it.profit.coerceAtLeast(0L) }
                ).coerceAtLeast(1L)
                Text(
                    text = "Maks ${FormatUtils.formatRupiahCompact(maxScale)}",
                    fontSize = 9.5.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        if (!hasData || bucketed.isEmpty()) {
            ChartEmptyPlaceholder(message = "Belum ada data omzet & laba pada periode ini")
        } else {
            val maxRp = maxOf(
                bucketed.maxOf { it.revenue },
                bucketed.maxOf { it.profit.coerceAtLeast(0L) }
            ).coerceAtLeast(1L)
            val peakIdx = bucketed.indices.maxByOrNull { bucketed[it].revenue } ?: 0

            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(104.dp)
            ) {
                val topPad = 8.dp.toPx()
                val bottomPad = 6.dp.toPx()
                val chartH = (size.height - topPad - bottomPad).coerceAtLeast(1f)
                val dash = PathEffect.dashPathEffect(floatArrayOf(8f, 8f), 0f)

                drawLine(gridColor, Offset(0f, topPad), Offset(size.width, topPad), 1.5f, pathEffect = dash)
                drawLine(gridColor, Offset(0f, topPad + chartH * 0.5f), Offset(size.width, topPad + chartH * 0.5f), 1.5f, pathEffect = dash)
                drawLine(gridColor, Offset(0f, topPad + chartH), Offset(size.width, topPad + chartH), 2f)

                val slotW = size.width / bucketed.size
                val innerGap = (slotW * 0.08f).coerceIn(1.5.dp.toPx(), 4.dp.toPx())
                val pairW = (slotW * 0.72f).coerceAtMost(32.dp.toPx())
                val singleBarW = ((pairW - innerGap) / 2f).coerceAtLeast(3.dp.toPx())
                val radius = CornerRadius(3.5.dp.toPx(), 3.5.dp.toPx())

                bucketed.forEachIndexed { idx, pt ->
                    val revFrac = (pt.revenue.toFloat() / maxRp.toFloat()).coerceIn(0f, 1f)
                    val profFrac = (pt.profit.coerceAtLeast(0L).toFloat() / maxRp.toFloat()).coerceIn(0f, 1f)
                    val isFocus = pt.isHighlighted || idx == peakIdx

                    val startX = idx * slotW + (slotW - (singleBarW * 2f + innerGap)) / 2f

                    // Batang Omzet (Rp)
                    val revH = (chartH * revFrac * 0.94f).coerceAtLeast(if (pt.revenue > 0L) 3.dp.toPx() else 0f)
                    if (revH > 0f) {
                        drawRoundRect(
                            color = FluentBlue.copy(alpha = if (isFocus) 1f else 0.78f),
                            topLeft = Offset(startX, topPad + chartH - revH),
                            size = Size(singleBarW, revH),
                            cornerRadius = radius
                        )
                    }

                    // Batang Laba (Rp)
                    val profH = (chartH * profFrac * 0.94f).coerceAtLeast(if (pt.profit > 0L) 3.dp.toPx() else 0f)
                    if (profH > 0f) {
                        drawRoundRect(
                            color = FluentEmerald.copy(alpha = if (isFocus) 1f else 0.84f),
                            topLeft = Offset(startX + singleBarW + innerGap, topPad + chartH - profH),
                            size = Size(singleBarW, profH),
                            cornerRadius = radius
                        )
                    }
                }
            }
            Spacer(modifier = Modifier.height(6.dp))
            val labelFontSize = if (bucketed.size >= 10) 8.5.sp else 9.5.sp
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceAround
            ) {
                bucketed.forEachIndexed { idx, point ->
                    val isFocus = point.isHighlighted || idx == peakIdx
                    Text(
                        text = point.label,
                        fontSize = labelFontSize,
                        fontWeight = if (isFocus) FontWeight.Bold else FontWeight.Normal,
                        color = if (isFocus) FluentTheme.colors.accentBlue else MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Clip
                    )
                }
            }
        }
    }
}

@Composable
private fun LegendDot(label: String, color: Color) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
        Surface(
            modifier = Modifier.size(8.dp),
            color = color,
            shape = RoundedCornerShape(2.dp)
        ) {}
        Text(text = label, fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/**
 * Diagram Penjualan per Kelompok (7 Kelompok Teratas + 1 Irisan Lainnya).
 */
@Composable
fun GroupDonutChart(
    slices: List<HomeGroupSlice>,
    subtitle: String,
    modifier: Modifier = Modifier
) {
    val palette = listOf(
        FluentBlue,
        FluentTeal,
        FluentPurple,
        FluentAmberChart,
        FluentEmerald,
        FluentIndigo,
        FluentRose
    )
    val colors = FluentTheme.colors

    FluentCard(modifier = modifier.fillMaxWidth()) {
        Text(
            text = "Penjualan per Kelompok",
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onSurface
        )
        Text(
            text = subtitle,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Spacer(modifier = Modifier.height(14.dp))

        if (slices.isEmpty()) {
            ChartEmptyPlaceholder(message = "Belum ada penjualan per kelompok pada periode ini")
        } else {
            val totalPct = slices.sumOf { it.percentage.toDouble() }.coerceAtLeast(1.0)
            val totalRev = slices.sumOf { it.revenue }
            val topSlice = slices.first()

            fun sliceColor(idx: Int, slice: HomeGroupSlice): Color {
                return if (slice.name.equals("Lainnya", ignoreCase = true)) {
                    FluentSlateChart
                } else {
                    palette[idx % palette.size]
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Box(
                    modifier = Modifier.size(98.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val strokeW = 14.dp.toPx()
                        val inset = strokeW / 2f
                        val arcSize = Size(size.width - strokeW, size.height - strokeW)
                        var startAngle = -90f
                        slices.forEachIndexed { idx, slice ->
                            val color = sliceColor(idx, slice)
                            val sweep = ((slice.percentage / totalPct) * 360.0).toFloat()
                            drawArc(
                                color = color,
                                startAngle = startAngle,
                                sweepAngle = sweep,
                                useCenter = false,
                                topLeft = Offset(inset, inset),
                                size = arcSize,
                                style = Stroke(width = strokeW, cap = StrokeCap.Butt)
                            )
                            startAngle += sweep
                        }
                    }
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = "100%",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "${slices.size} Klp",
                            fontSize = 9.5.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = "Total Omzet Kelompok",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = FormatUtils.formatRupiahCompact(totalRev),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    StatusBadge(
                        text = "Tertinggi: ${topSlice.name} (${topSlice.percentage.roundToInt()}%)",
                        textColor = colors.accentBlue,
                        backgroundColor = colors.navPillActiveBg.copy(alpha = 0.72f)
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))
            HorizontalDivider(color = colors.dividerColor)
            Spacer(modifier = Modifier.height(10.dp))

            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(7.dp)
            ) {
                slices.forEachIndexed { idx, slice ->
                    val color = sliceColor(idx, slice)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            modifier = Modifier.weight(1f),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Surface(
                                modifier = Modifier.size(9.dp),
                                shape = CircleShape,
                                color = color
                            ) {}
                            Text(
                                text = slice.name,
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = if (idx == 0) FontWeight.SemiBold else FontWeight.Normal,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = FormatUtils.formatRupiahCompact(slice.revenue),
                                fontSize = 11.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1
                            )
                            Text(
                                text = "${slice.percentage.roundToInt()}%",
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ChartEmptyPlaceholder(message: String) {
    val colors = FluentTheme.colors
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(10.dp),
        color = colors.inputBackground.copy(alpha = 0.65f),
        border = BorderStroke(1.dp, colors.dividerColor)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 22.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            FluentIcon(
                resId = FluentIcons.DataTrending,
                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.65f),
                modifier = Modifier.size(22.dp)
            )
            Text(
                text = message,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
        }
    }
}

private fun pickAxisLabels(points: List<HomeTrendPoint>, maxLabels: Int): List<Pair<String, Boolean>> {
    if (points.size <= maxLabels) return points.map { it.label to it.isHighlighted }
    val result = mutableListOf<Pair<String, Boolean>>()
    val lastIdx = points.lastIndex
    val step = lastIdx.toDouble() / (maxLabels - 1).toDouble()
    for (i in 0 until maxLabels) {
        val idx = (i * step).roundToInt().coerceIn(0, lastIdx)
        result += points[idx].label to points[idx].isHighlighted
    }
    return result
}

private fun bucketPointsForBars(points: List<HomeTrendPoint>, maxBars: Int): List<HomeTrendPoint> {
    if (points.size <= maxBars) return points
    val bucketSize = ceil(points.size.toDouble() / maxBars.toDouble()).toInt().coerceAtLeast(1)
    return points.chunked(bucketSize).map { chunk ->
        HomeTrendPoint(
            label = chunk.first().label,
            revenue = chunk.sumOf { it.revenue },
            profit = chunk.sumOf { it.profit },
            txCount = chunk.sumOf { it.txCount },
            isHighlighted = chunk.any { it.isHighlighted }
        )
    }
}
