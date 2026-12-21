package com.example.ui.components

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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.FluentAmberChart
import com.example.ui.theme.FluentBlue
import com.example.ui.theme.FluentPurple
import com.example.ui.theme.FluentTeal
import com.example.ui.theme.FluentTheme

@Composable
fun TrendAreaChart(
    modifier: Modifier = Modifier
) {
    val values = listOf(0.22f, 0.45f, 0.34f, 0.68f, 0.60f, 0.90f, 1.0f)
    val days = listOf("Sen", "Sel", "Rab", "Kam", "Jum", "Sab", "Min")
    val gridColor = FluentTheme.colors.dividerColor
    val surfaceBg = FluentTheme.colors.cardBackground

    FluentCard(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Tren Penjualan (7 Hari)",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = "Grafik Area • Dalam juta Rp",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            StatusBadge(
                text = "Total Rp 78,4 Jt",
                textColor = FluentTheme.colors.accentBlue,
                backgroundColor = FluentTheme.colors.navPillActiveBg.copy(alpha = 0.7f)
            )
        }
        Spacer(modifier = Modifier.height(12.dp))
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(104.dp)
        ) {
            val leftPad = 14.dp.toPx()
            val rightPad = 14.dp.toPx()
            val topPad = 12.dp.toPx()
            val bottomPad = 10.dp.toPx()
            val chartW = size.width - leftPad - rightPad
            val chartH = size.height - topPad - bottomPad
            val dash = PathEffect.dashPathEffect(floatArrayOf(8f, 8f), 0f)

            drawLine(gridColor, Offset(0f, topPad + chartH * 0.1f), Offset(size.width, topPad + chartH * 0.1f), 2f, pathEffect = dash)
            drawLine(gridColor, Offset(0f, topPad + chartH * 0.55f), Offset(size.width, topPad + chartH * 0.55f), 2f, pathEffect = dash)
            drawLine(gridColor, Offset(0f, topPad + chartH), Offset(size.width, topPad + chartH), 2f)

            val stepX = chartW / (values.size - 1)
            val points = values.mapIndexed { idx, v ->
                Offset(leftPad + idx * stepX, topPad + chartH * (1f - v * 0.88f))
            }

            val fillPath = Path().apply {
                moveTo(points.first().x, topPad + chartH)
                points.forEach { lineTo(it.x, it.y) }
                lineTo(points.last().x, topPad + chartH)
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
                moveTo(points.first().x, points.first().y)
                for (i in 1 until points.size) lineTo(points[i].x, points[i].y)
            }
            drawPath(
                path = linePath,
                color = FluentBlue,
                style = Stroke(width = 2.6.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
            )

            points.forEachIndexed { idx, pt ->
                if (idx == points.lastIndex) {
                    drawCircle(color = surfaceBg, radius = 5.dp.toPx(), center = pt)
                    drawCircle(color = FluentBlue, radius = 5.dp.toPx(), center = pt, style = Stroke(width = 2.5.dp.toPx()))
                } else {
                    drawCircle(color = FluentBlue, radius = 3.2.dp.toPx(), center = pt)
                }
            }
        }
        Spacer(modifier = Modifier.height(6.dp))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 4.dp),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            days.forEachIndexed { idx, day ->
                Text(
                    text = day,
                    fontSize = 10.sp,
                    fontWeight = if (idx == days.lastIndex) FontWeight.Bold else FontWeight.Normal,
                    color = if (idx == days.lastIndex) FluentTheme.colors.accentBlue else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
fun ComboBarLineChart(
    modifier: Modifier = Modifier
) {
    val barValues = listOf(0.57f, 0.77f, 0.48f, 0.85f, 0.71f, 1.0f, 0.91f)
    val lineValues = listOf(0.55f, 0.64f, 0.45f, 0.83f, 0.72f, 0.96f, 0.88f)
    val labels = listOf("M1", "M2", "M3", "M4", "M5", "M6", "M7")

    FluentCard(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Omzet vs Transaksi",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = "Grafik Kombinasi • Performa mingguan",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                LegendDot(label = "Omzet", color = FluentBlue, isLine = false)
                LegendDot(label = "Trx", color = FluentAmberChart, isLine = true)
            }
        }
        Spacer(modifier = Modifier.height(12.dp))
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(98.dp)
        ) {
            val topPad = 10.dp.toPx()
            val bottomPad = 6.dp.toPx()
            val chartH = size.height - topPad - bottomPad
            val slotW = size.width / barValues.size
            val barW = (slotW * 0.48f).coerceAtMost(24.dp.toPx())

            barValues.forEachIndexed { idx, v ->
                val h = chartH * v * 0.9f
                val x = idx * slotW + (slotW - barW) / 2f
                drawRoundRect(
                    color = FluentBlue.copy(alpha = if (idx == 5) 1f else 0.82f),
                    topLeft = Offset(x, topPad + chartH - h),
                    size = Size(barW, h),
                    cornerRadius = CornerRadius(5.dp.toPx(), 5.dp.toPx())
                )
            }

            val linePoints = lineValues.mapIndexed { idx, v ->
                Offset(idx * slotW + slotW / 2f, topPad + chartH * (1f - v * 0.92f))
            }
            val linePath = Path().apply {
                moveTo(linePoints.first().x, linePoints.first().y)
                for (i in 1 until linePoints.size) lineTo(linePoints[i].x, linePoints[i].y)
            }
            drawPath(
                path = linePath,
                color = FluentAmberChart,
                style = Stroke(width = 2.3.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
            )
            linePoints.forEachIndexed { idx, pt ->
                drawCircle(
                    color = FluentAmberChart,
                    radius = if (idx == 5) 3.8.dp.toPx() else 3.dp.toPx(),
                    center = pt
                )
            }
        }
        Spacer(modifier = Modifier.height(6.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceAround
        ) {
            labels.forEach { label ->
                Text(
                    text = label,
                    fontSize = 10.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun LegendDot(label: String, color: Color, isLine: Boolean) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        Surface(
            modifier = if (isLine) Modifier.size(width = 10.dp, height = 3.dp) else Modifier.size(8.dp),
            color = color,
            shape = RoundedCornerShape(2.dp)
        ) {}
        Text(text = label, fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
fun CategoryDonutChart(
    modifier: Modifier = Modifier
) {
    val slices = listOf(
        Triple("Sembako", 45f, FluentBlue),
        Triple("Minuman", 28f, FluentTeal),
        Triple("Snack", 17f, FluentPurple),
        Triple("Lainnya", 10f, FluentAmberChart)
    )

    FluentCard(modifier = modifier.fillMaxWidth()) {
        Text(
            text = "Penjualan per Kategori",
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onSurface
        )
        Text(
            text = "Diagram Kategori • Bulan berjalan",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(modifier = Modifier.height(14.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            Box(
                modifier = Modifier.size(100.dp),
                contentAlignment = Alignment.Center
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val strokeW = 14.dp.toPx()
                    val inset = strokeW / 2f
                    val arcSize = Size(size.width - strokeW, size.height - strokeW)
                    var startAngle = -90f
                    slices.forEach { (_, pct, color) ->
                        val sweep = pct / 100f * 360f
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
                        text = "Total",
                        fontSize = 9.5.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                slices.forEach { (name, pct, color) ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Surface(
                                modifier = Modifier.size(9.dp),
                                shape = CircleShape,
                                color = color
                            ) {}
                            Text(
                                text = name,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                        Text(
                            text = "${pct.toInt()}%",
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
