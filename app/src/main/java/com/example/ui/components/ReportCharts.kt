package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.ReportBreakdownItem
import com.example.data.ReportChartSpec
import com.example.data.ReportPieSlice
import com.example.ui.FormatUtils
import com.example.ui.theme.FluentAmberChart
import com.example.ui.theme.FluentBlue
import com.example.ui.theme.FluentEmerald
import com.example.ui.theme.FluentPurple
import com.example.ui.theme.FluentRose
import com.example.ui.theme.FluentTeal
import com.example.ui.theme.FluentTheme
import kotlin.math.atan2
import kotlin.math.hypot
import kotlin.math.roundToLong

private val ReportPalette = listOf(
    FluentBlue,
    FluentTeal,
    FluentPurple,
    FluentAmberChart,
    FluentEmerald,
    FluentRose
)

@Composable
fun DynamicComboBarLineChart(
    spec: ReportChartSpec,
    modifier: Modifier = Modifier
) {
    val points = spec.points
    if (points.isEmpty()) return

    val maxBar = points.maxOf { it.barValue }.coerceAtLeast(1.0)
    val maxLine = points.maxOf { it.lineValue }.coerceAtLeast(1.0)
    val peakIndex = points.indices.maxByOrNull { points[it].barValue } ?: 0
    var selectedIdx by remember(spec) { mutableIntStateOf(peakIndex) }
    val activePoint = points.getOrNull(selectedIdx) ?: points.first()
    val alias = FluentTheme.alias
    val gridColor = FluentTheme.colors.dividerColor

    FluentCard(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Top
        ) {
            Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                Text(
                    text = spec.title,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = spec.subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                ChartLegendChip(label = spec.primaryLabel, color = FluentBlue, isLine = false)
                if (spec.showLine) {
                    ChartLegendChip(label = spec.secondaryLabel, color = FluentAmberChart, isLine = true)
                }
            }
        }

        Spacer(modifier = Modifier.height(8.dp))
        // Readout interaktif untuk titik terpilih
        val barReadout = if (spec.isCurrency) FormatUtils.formatRupiahCompact(activePoint.barValue.roundToLong())
        else activePoint.barValue.roundToLong().toString()
        val lineReadout = if (spec.isCurrency && spec.secondaryLabel != "Transaksi") {
            FormatUtils.formatRupiahCompact(activePoint.lineValue.roundToLong())
        } else {
            activePoint.lineValue.roundToLong().toString()
        }
        Surface(
            shape = RoundedCornerShape(8.dp),
            color = alias.brandBackground2.copy(alpha = if (alias.isHighContrast) 1f else 0.55f)
        ) {
            Text(
                text = buildString {
                    append(activePoint.label)
                    append("  •  ")
                    append("${spec.primaryLabel}: $barReadout")
                    if (spec.showLine) {
                        append("  •  ${spec.secondaryLabel}: $lineReadout")
                    }
                },
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.SemiBold,
                color = alias.brandForeground1,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
            )
        }

        Spacer(modifier = Modifier.height(10.dp))
        val needsScroll = points.size > 6
        val contentModifier = if (needsScroll) {
            Modifier
                .horizontalScroll(rememberScrollState())
                .width((points.size * 52).dp)
        } else {
            Modifier.fillMaxWidth()
        }

        Column(modifier = contentModifier) {
            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(118.dp)
                    .pointerInput(points) {
                        detectTapGestures { tap ->
                            val slotW = size.width.toFloat() / points.size.coerceAtLeast(1)
                            val idx = (tap.x / slotW).toInt().coerceIn(0, points.lastIndex)
                            selectedIdx = idx
                        }
                    }
            ) {
                val topPad = 12.dp.toPx()
                val bottomPad = 6.dp.toPx()
                val chartH = size.height - topPad - bottomPad
                val slotW = size.width / points.size.coerceAtLeast(1)
                val barW = (slotW * 0.46f).coerceIn(10.dp.toPx(), 26.dp.toPx())

                drawLine(gridColor, Offset(0f, topPad), Offset(size.width, topPad), 1.5f)
                drawLine(gridColor, Offset(0f, topPad + chartH * 0.5f), Offset(size.width, topPad + chartH * 0.5f), 1.5f)
                drawLine(gridColor, Offset(0f, topPad + chartH), Offset(size.width, topPad + chartH), 2f)

                points.forEachIndexed { idx, pt ->
                    val ratio = (pt.barValue / maxBar).toFloat().coerceIn(0.04f, 1f)
                    val h = chartH * ratio * 0.9f
                    val x = idx * slotW + (slotW - barW) / 2f
                    val isSel = idx == selectedIdx
                    drawRoundRect(
                        color = if (isSel) FluentBlue else FluentBlue.copy(alpha = 0.48f),
                        topLeft = Offset(x, topPad + chartH - h),
                        size = Size(barW, h),
                        cornerRadius = CornerRadius(5.dp.toPx(), 5.dp.toPx())
                    )
                }

                if (spec.showLine && points.size >= 2) {
                    val linePoints = points.mapIndexed { idx, pt ->
                        val ratio = (pt.lineValue / maxLine).toFloat().coerceIn(0f, 1f)
                        Offset(idx * slotW + slotW / 2f, topPad + chartH * (1f - ratio * 0.88f))
                    }
                    val path = Path().apply {
                        moveTo(linePoints.first().x, linePoints.first().y)
                        for (i in 1 until linePoints.size) lineTo(linePoints[i].x, linePoints[i].y)
                    }
                    drawPath(
                        path = path,
                        color = FluentAmberChart,
                        style = Stroke(width = 2.4.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
                    )
                    linePoints.forEachIndexed { idx, pt ->
                        val isSel = idx == selectedIdx
                        drawCircle(
                            color = FluentAmberChart,
                            radius = if (isSel) 4.5.dp.toPx() else 3.dp.toPx(),
                            center = pt
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(6.dp))
            Row(modifier = Modifier.fillMaxWidth()) {
                points.forEachIndexed { idx, pt ->
                    val isSel = idx == selectedIdx
                    Text(
                        text = pt.label,
                        fontSize = 10.sp,
                        fontWeight = if (isSel) FontWeight.Bold else FontWeight.Normal,
                        color = if (isSel) alias.brandForeground1 else MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier
                            .weight(1f)
                            .clickable { selectedIdx = idx }
                            .padding(vertical = 2.dp)
                    )
                }
            }
        }
    }
}

@Composable
fun ReportDivisionBreakdownCard(
    title: String,
    breakdowns: List<ReportBreakdownItem>,
    modifier: Modifier = Modifier
) {
    if (breakdowns.isEmpty()) return
    val alias = FluentTheme.alias
    FluentCard(modifier = modifier.fillMaxWidth()) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onSurface
        )
        Spacer(modifier = Modifier.height(10.dp))
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            breakdowns.forEachIndexed { idx, item ->
                val barColor = ReportPalette[idx % ReportPalette.size]
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                            Text(
                                text = item.name,
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = item.subtitle,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text(
                                text = item.amountText,
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = item.percentText,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(6.dp)
                            .clip(CircleShape)
                            .background(alias.neutralStroke2)
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(item.progress.coerceIn(0.03f, 1f))
                                .height(6.dp)
                                .clip(CircleShape)
                                .background(barColor)
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun DynamicCategoryPieChart(
    title: String,
    slices: List<ReportPieSlice>,
    selectedKey: String,
    onSliceClick: ((String) -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    if (slices.isEmpty()) return
    val total = slices.sumOf { it.value }.coerceAtLeast(1.0)
    val alias = FluentTheme.alias
    val hasSelection = selectedKey.isNotBlank() && selectedKey != "Semua"

    FluentCard(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
                if (onSliceClick != null) {
                    Text(
                        text = if (hasSelection) "Filter aktif: $selectedKey (ketuk lagi untuk reset)" else "Ketuk kategori untuk menyaring laporan",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (hasSelection) alias.brandForeground1 else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(12.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Box(
                modifier = Modifier.size(108.dp),
                contentAlignment = Alignment.Center
            ) {
                Canvas(
                    modifier = Modifier
                        .fillMaxSize()
                        .then(
                            if (onSliceClick != null) {
                                Modifier.pointerInput(slices) {
                                    detectTapGestures { tap ->
                                        val cx = size.width / 2f
                                        val cy = size.height / 2f
                                        val dx = tap.x - cx
                                        val dy = tap.y - cy
                                        val dist = hypot(dx, dy)
                                        if (dist < size.width * 0.18f || dist > size.width * 0.52f) return@detectTapGestures
                                        var deg = Math.toDegrees(atan2(dy.toDouble(), dx.toDouble())).toFloat() + 90f
                                        if (deg < 0f) deg += 360f
                                        var acc = 0f
                                        for (s in slices) {
                                            val sweep = ((s.value / total) * 360.0).toFloat()
                                            if (deg in acc..(acc + sweep)) {
                                                onSliceClick(s.key)
                                                break
                                            }
                                            acc += sweep
                                        }
                                    }
                                }
                            } else Modifier
                        )
                ) {
                    val baseStroke = 15.dp.toPx()
                    var startAngle = -90f
                    slices.forEachIndexed { idx, slice ->
                        val sweep = ((slice.value / total) * 360.0).toFloat().coerceAtLeast(2f)
                        val isSel = hasSelection && slice.key == selectedKey
                        val strokeW = if (isSel) baseStroke + 4.dp.toPx() else baseStroke
                        val inset = strokeW / 2f + 2.dp.toPx()
                        val arcSize = Size(size.width - inset * 2f, size.height - inset * 2f)
                        val baseColor = ReportPalette[idx % ReportPalette.size]
                        val drawColor = if (!hasSelection || isSel) baseColor else baseColor.copy(alpha = 0.28f)
                        drawArc(
                            color = drawColor,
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
                        text = if (hasSelection) {
                            slices.firstOrNull { it.key == selectedKey }?.percentText ?: "100%"
                        } else {
                            "${slices.size}"
                        },
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = if (hasSelection) "Terpilih" else "Grup",
                        fontSize = 9.5.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                slices.forEachIndexed { idx, slice ->
                    val color = ReportPalette[idx % ReportPalette.size]
                    val isSel = hasSelection && slice.key == selectedKey
                    val rowShape = RoundedCornerShape(8.dp)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = if (onSliceClick != null) 40.dp else 28.dp)
                            .clip(rowShape)
                            .background(if (isSel) alias.brandBackground2.copy(alpha = 0.6f) else Color.Transparent)
                            .border(
                                width = if (isSel) 1.dp else 0.dp,
                                color = if (isSel) alias.brandForeground1.copy(alpha = 0.6f) else Color.Transparent,
                                shape = rowShape
                            )
                            .then(
                                if (onSliceClick != null) {
                                    Modifier.clickable(role = Role.Button) { onSliceClick(slice.key) }
                                } else Modifier
                            )
                            .padding(horizontal = 6.dp, vertical = 4.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(7.dp),
                            modifier = Modifier.weight(1f).padding(end = 6.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(9.dp)
                                    .clip(CircleShape)
                                    .background(color)
                            )
                            Text(
                                text = slice.label,
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = if (isSel) FontWeight.Bold else FontWeight.Normal,
                                color = if (isSel) alias.brandForeground1 else MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Text(
                            text = "${slice.percentText} · ${slice.amountText}",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ChartLegendChip(label: String, color: Color, isLine: Boolean) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        Surface(
            modifier = if (isLine) Modifier.size(width = 10.dp, height = 3.dp) else Modifier.size(8.dp),
            color = color,
            shape = RoundedCornerShape(2.dp)
        ) {}
        Text(text = label, fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
