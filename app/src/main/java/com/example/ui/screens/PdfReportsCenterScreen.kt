package com.example.ui.screens

import android.graphics.Bitmap
import androidx.activity.compose.BackHandler
import androidx.annotation.DrawableRes
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateCentroid
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.GeneratedPdfInfo
import com.example.data.MasterItemEntity
import com.example.data.ReportEngine
import com.example.data.ReportExporter
import com.example.data.ReportFilterState
import com.example.data.ReportKind
import com.example.data.SaleEntity
import com.example.ui.components.FluentIcon
import com.example.ui.components.FluentIcons
import com.example.ui.components.ReportFilterBottomSheet
import com.example.ui.theme.FluentBlue
import com.example.ui.theme.FluentTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt

@Composable
fun PdfReportsCenterScreen(
    filter: ReportFilterState,
    items: List<MasterItemEntity>,
    sales: List<SaleEntity>,
    onUpdateFilter: (ReportFilterState) -> Unit,
    onResetFilter: () -> Unit,
    onNotify: (String) -> Unit,
    onBack: () -> Unit,
    onFetchServerPdf: (suspend (ReportFilterState) -> GeneratedPdfInfo?)? = null
) {
    BackHandler(onBack = onBack)
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val alias = FluentTheme.alias
    val colors = FluentTheme.colors

    var showFilterSheet by remember { mutableStateOf(false) }
    var isGenerating by remember { mutableStateOf(false) }
    var pdfInfo by remember { mutableStateOf<GeneratedPdfInfo?>(null) }
    var pageBitmaps by remember { mutableStateOf<List<Bitmap>>(emptyList()) }

    val scrollState = rememberScrollState()
    var zoomScale by remember { mutableFloatStateOf(1f) }
    var panOffset by remember { mutableStateOf(Offset.Zero) }
    var viewportSize by remember { mutableStateOf(IntSize.Zero) }

    var refreshSpinTarget by remember { mutableFloatStateOf(0f) }
    val refreshRotation by animateFloatAsState(
        targetValue = refreshSpinTarget,
        animationSpec = tween(durationMillis = 550),
        label = "pdfRefreshSpin"
    )

    val snapshot = remember(filter, items, sales) {
        ReportEngine.compute(filter, items, sales)
    }
    val divisionOptions = remember(items) {
        listOf("Semua") + items.map { it.category }.filter { it.isNotBlank() }.distinct().sorted()
    }
    val groupOptions = remember(items, filter.division) {
        val scoped = if (filter.division == "Semua") items else items.filter { it.category == filter.division }
        listOf("Semua") + scoped.map { it.groupName }.filter { it.isNotBlank() }.distinct().sorted()
    }

    val currentVisiblePage by remember(pageBitmaps.size) {
        derivedStateOf {
            val count = pageBitmaps.size
            if (count <= 1 || scrollState.maxValue <= 0) {
                1
            } else {
                val fraction = (scrollState.value.toFloat() / scrollState.maxValue.toFloat()).coerceIn(0f, 1f)
                (fraction * (count - 1)).roundToInt().coerceIn(0, count - 1) + 1
            }
        }
    }

    fun clampPan(offset: Offset, scale: Float, size: IntSize): Offset {
        if (scale <= 1.001f || size.width <= 0 || size.height <= 0) return Offset.Zero
        val maxX = (size.width * (scale - 1f)) / 2f
        val maxY = (size.height * (scale - 1f)) / 2f
        return Offset(
            x = offset.x.coerceIn(-maxX, maxX),
            y = offset.y.coerceIn(-maxY, maxY)
        )
    }

    fun generateAndPreview(notify: Boolean) {
        scope.launch {
            isGenerating = true
            val serverInfo = onFetchServerPdf?.invoke(filter)
            val info = serverInfo ?: withContext(Dispatchers.IO) {
                ReportExporter.generateA4Pdf(context, snapshot)
            }
            val pages = withContext(Dispatchers.IO) {
                ReportExporter.renderAllPdfPages(info.file, scale = 2.2f)
            }
            pdfInfo = info
            pageBitmaps = pages
            zoomScale = 1f
            panOffset = Offset.Zero
            scrollState.scrollTo(0)
            isGenerating = false
            if (notify) {
                val srcLabel = if (serverInfo != null) "Server" else "Lokal"
                onNotify("PDF $srcLabel (${info.pageCount} hal.) diperbarui.")
            }
        }
    }

    LaunchedEffect(
        snapshot.kind,
        snapshot.periodLabel,
        filter.division,
        filter.group,
        filter.deadStockDays,
        filter.includeZeroSales,
        filter.searchQuery
    ) {
        isGenerating = true
        val serverInfo = onFetchServerPdf?.invoke(filter)
        val info = serverInfo ?: withContext(Dispatchers.IO) {
            ReportExporter.generateA4Pdf(context, snapshot)
        }
        val pages = withContext(Dispatchers.IO) {
            ReportExporter.renderAllPdfPages(info.file, scale = 2.2f)
        }
        pdfInfo = info
        pageBitmaps = pages
        zoomScale = 1f
        panOffset = Offset.Zero
        scrollState.scrollTo(0)
        isGenerating = false
    }

    Column(modifier = Modifier.fillMaxSize()) {
        // Satu baris ringkas: Kembali + Jenis Laporan + Filter (ikon) + Perbarui Pratinjau PDF (ikon)
        Surface(
            modifier = Modifier.fillMaxWidth(),
            color = colors.acrylicBarBackground,
            tonalElevation = 0.dp
        ) {
            Column(modifier = Modifier.windowInsetsPadding(WindowInsets.statusBars)) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 2.dp, end = 8.dp, top = 4.dp, bottom = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.testTag("pdf_back_button")
                    ) {
                        FluentIcon(
                            resId = FluentIcons.ChevronLeft,
                            contentDescription = "Kembali",
                            tint = alias.neutralForeground1,
                            modifier = Modifier.size(20.dp)
                        )
                    }

                    PdfReportSelector(
                        selectedLabel = filter.reportKind.label,
                        options = ReportKind.pdfReports.map { it.label },
                        onSelect = { label ->
                            val nextKind = ReportKind.fromLabel(label)
                            onUpdateFilter(
                                filter.copy(
                                    reportKind = nextKind,
                                    searchQuery = if (nextKind.hasSearchFilter) filter.searchQuery else ""
                                )
                            )
                        },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("pdf_report_kind_dropdown")
                    )

                    Spacer(modifier = Modifier.width(4.dp))

                    PdfHeaderIconButton(
                        iconRes = FluentIcons.Filter,
                        contentDescription = "Filter laporan PDF",
                        badgeCount = filter.activeFilterCount,
                        isActive = filter.activeFilterCount > 0,
                        onClick = { showFilterSheet = true },
                        modifier = Modifier.testTag("pdf_open_filter_button")
                    )

                    PdfHeaderIconButton(
                        iconRes = FluentIcons.ArrowSync,
                        contentDescription = "Perbarui pratinjau PDF",
                        enabled = !isGenerating,
                        iconRotation = refreshRotation,
                        onClick = {
                            refreshSpinTarget += 360f
                            generateAndPreview(notify = true)
                        },
                        modifier = Modifier.testTag("pdf_generate_button")
                    )
                }
                HorizontalDivider(color = colors.dividerColor)
            }
        }

        // Kanvas Dokumen PDF Penuh: Scroll Multi-Halaman + Cubit Zoom + Pan + Ketuk Ganda Zoom
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .background(alias.neutralBackground3)
                .clipToBounds()
                .onSizeChanged { viewportSize = it }
                .pointerInput(viewportSize) {
                    detectTapGestures(
                        onDoubleTap = { tapOffset ->
                            if (zoomScale > 1.05f) {
                                zoomScale = 1f
                                panOffset = Offset.Zero
                            } else {
                                val targetScale = 2.2f
                                val center = Offset(viewportSize.width / 2f, viewportSize.height / 2f)
                                val focus = tapOffset - center
                                val rawOffset = -focus * (targetScale - 1f)
                                zoomScale = targetScale
                                panOffset = clampPan(rawOffset, targetScale, viewportSize)
                            }
                        }
                    )
                }
                .pointerInput(viewportSize) {
                    awaitEachGesture {
                        awaitFirstDown(requireUnconsumed = false)
                        var pastTouchSlop = false
                        var accumulatedPan = Offset.Zero
                        val touchSlop = viewConfiguration.touchSlop

                        do {
                            val event = awaitPointerEvent()
                            val pressedCount = event.changes.count { it.pressed }

                            if (pressedCount >= 2) {
                                val zoomChange = event.calculateZoom()
                                val panChange = event.calculatePan()
                                val centroid = event.calculateCentroid(useCurrent = false)

                                if (zoomChange != 1f || panChange != Offset.Zero) {
                                    val oldScale = zoomScale
                                    val newScale = (oldScale * zoomChange).coerceIn(1f, 4f)
                                    val center = Offset(viewportSize.width / 2f, viewportSize.height / 2f)
                                    val focusFromCenter = centroid - center
                                    val scaleRatio = newScale / oldScale

                                    val nextOffset = if (newScale <= 1.01f) {
                                        Offset.Zero
                                    } else {
                                        (panOffset - focusFromCenter) * scaleRatio + focusFromCenter + panChange
                                    }

                                    zoomScale = if (newScale < 1.02f) 1f else newScale
                                    panOffset = clampPan(nextOffset, zoomScale, viewportSize)

                                    event.changes.forEach { change ->
                                        if (change.positionChanged()) change.consume()
                                    }
                                }
                            } else if (pressedCount == 1 && zoomScale > 1.01f) {
                                val panChange = event.calculatePan()
                                if (panChange != Offset.Zero) {
                                    accumulatedPan += panChange
                                    if (!pastTouchSlop && accumulatedPan.getDistance() > touchSlop) {
                                        pastTouchSlop = true
                                    }
                                    if (pastTouchSlop) {
                                        val maxX = (viewportSize.width * (zoomScale - 1f)) / 2f
                                        val maxY = (viewportSize.height * (zoomScale - 1f)) / 2f
                                        val targetX = (panOffset.x + panChange.x).coerceIn(-maxX, maxX)
                                        val rawTargetY = panOffset.y + panChange.y
                                        val targetY = rawTargetY.coerceIn(-maxY, maxY)
                                        val overflowY = rawTargetY - targetY

                                        panOffset = Offset(targetX, targetY)
                                        if (overflowY != 0f) {
                                            scrollState.dispatchRawDelta(-overflowY / zoomScale)
                                        }

                                        event.changes.forEach { change ->
                                            if (change.positionChanged()) change.consume()
                                        }
                                    }
                                }
                            }
                        } while (event.changes.any { it.pressed })
                    }
                }
        ) {
            when {
                pageBitmaps.isNotEmpty() -> {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScroll(
                                state = scrollState,
                                enabled = zoomScale <= 1.01f
                            )
                            .graphicsLayer {
                                scaleX = zoomScale
                                scaleY = zoomScale
                                translationX = panOffset.x
                                translationY = panOffset.y
                            }
                            .padding(start = 12.dp, end = 12.dp, top = 12.dp, bottom = 92.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        pageBitmaps.forEachIndexed { idx, bmp ->
                            val aspect = (bmp.width.toFloat() / bmp.height.toFloat()).coerceIn(0.5f, 1.5f)
                            Surface(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .aspectRatio(aspect),
                                shape = RoundedCornerShape(4.dp),
                                color = Color.White,
                                shadowElevation = 4.dp,
                                border = BorderStroke(0.5.dp, alias.neutralStroke2)
                            ) {
                                Image(
                                    bitmap = bmp.asImageBitmap(),
                                    contentDescription = "Halaman ${idx + 1} dari ${pageBitmaps.size} · ${filter.reportKind.label}",
                                    contentScale = ContentScale.FillWidth,
                                    modifier = Modifier.fillMaxSize()
                                )
                            }
                        }
                    }
                }

                !isGenerating -> {
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "Ketuk tombol muat ulang untuk menyusun dokumen PDF.",
                            style = MaterialTheme.typography.bodySmall,
                            color = alias.neutralForeground2
                        )
                    }
                }
            }

            // Indikator muat melayang saat menyusun dokumen
            androidx.compose.animation.AnimatedVisibility(
                visible = isGenerating,
                enter = fadeIn(),
                exit = fadeOut(),
                modifier = Modifier.align(Alignment.Center)
            ) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = alias.neutralBackground1.copy(alpha = 0.94f),
                    shadowElevation = 6.dp,
                    border = BorderStroke(alias.strokeWidthDefault, alias.neutralStroke1)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        CircularProgressIndicator(
                            color = alias.brandForeground1,
                            modifier = Modifier.size(20.dp),
                            strokeWidth = 2.5.dp
                        )
                        Text(
                            text = "Menyusun PDF A4...",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Medium,
                            color = alias.neutralForeground1
                        )
                    }
                }
            }

            // Pil status halaman & reset zoom tipis melayang di kiri bawah
            if (pageBitmaps.isNotEmpty()) {
                val isZoomed = zoomScale > 1.02f
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .windowInsetsPadding(WindowInsets.navigationBars)
                        .padding(start = 14.dp, bottom = 14.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = alias.neutralBackground1.copy(alpha = 0.92f),
                        shadowElevation = 3.dp,
                        border = BorderStroke(alias.strokeWidthDefault, alias.neutralStroke1),
                        modifier = Modifier
                            .then(
                                if (isZoomed) {
                                    Modifier
                                        .minimumInteractiveComponentSize()
                                        .clip(RoundedCornerShape(20.dp))
                                        .clickable {
                                            zoomScale = 1f
                                            panOffset = Offset.Zero
                                        }
                                        .testTag("pdf_reset_zoom_pill")
                                } else {
                                    Modifier
                                }
                            )
                    ) {
                        Text(
                            text = if (isZoomed) {
                                "${(zoomScale * 100).roundToInt()}% · Reset"
                            } else {
                                "Hal. $currentVisiblePage / ${pageBitmaps.size}"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = if (isZoomed) alias.brandForeground1 else alias.neutralForeground1,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
                        )
                    }
                }
            }

            // Aksi melayang ringkas di kanan bawah: Bagikan & Cetak
            val info = pdfInfo
            if (info != null) {
                Row(
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .windowInsetsPadding(WindowInsets.navigationBars)
                        .padding(end = 14.dp, bottom = 14.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        shape = CircleShape,
                        color = alias.neutralBackground1.copy(alpha = 0.96f),
                        shadowElevation = 4.dp,
                        border = BorderStroke(alias.strokeWidthDefault, alias.neutralStroke1)
                    ) {
                        IconButton(
                            enabled = !isGenerating,
                            onClick = {
                                ReportExporter.shareFile(
                                    context,
                                    info.file,
                                    "application/pdf",
                                    "Bagikan Laporan PDF"
                                )
                                onNotify("Membuka opsi berbagi ${info.fileName}")
                            },
                            modifier = Modifier.testTag("pdf_share_button")
                        ) {
                            FluentIcon(
                                resId = FluentIcons.Share,
                                contentDescription = "Bagikan PDF",
                                tint = alias.neutralForeground1,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }

                    Surface(
                        onClick = {
                            if (!isGenerating) {
                                val ok = ReportExporter.printPdf(context, info.file, filter.reportKind.label)
                                onNotify(
                                    if (ok) "Membuka dialog cetak Android..."
                                    else "Layanan cetak tidak tersedia."
                                )
                            }
                        },
                        enabled = !isGenerating,
                        shape = RoundedCornerShape(24.dp),
                        color = FluentBlue,
                        shadowElevation = 5.dp,
                        modifier = Modifier.testTag("pdf_print_button")
                    ) {
                        Row(
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .padding(horizontal = 16.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            FluentIcon(
                                resId = FluentIcons.Print,
                                contentDescription = "Cetak PDF",
                                tint = Color.White,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "Cetak",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.SemiBold,
                                color = Color.White
                            )
                        }
                    }
                }
            }
        }
    }

    if (showFilterSheet) {
        ReportFilterBottomSheet(
            filter = filter,
            divisionOptions = divisionOptions,
            groupOptions = groupOptions,
            matchedCount = snapshot.rows.size,
            onUpdateFilter = onUpdateFilter,
            onReset = onResetFilter,
            onDismiss = { showFilterSheet = false }
        )
    }
}

private val PdfHeaderControlHeight = 40.dp
private val PdfHeaderControlShape = RoundedCornerShape(10.dp)

@Composable
private fun PdfReportSelector(
    selectedLabel: String,
    options: List<String>,
    onSelect: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    var expanded by remember { mutableStateOf(false) }
    val alias = FluentTheme.alias
    val colors = FluentTheme.colors

    Box(
        modifier = modifier,
        contentAlignment = Alignment.CenterStart
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .minimumInteractiveComponentSize()
                .height(PdfHeaderControlHeight)
                .clip(PdfHeaderControlShape)
                .background(if (expanded) alias.brandBackground2 else alias.neutralBackground1)
                .border(
                    width = alias.strokeWidthDefault,
                    color = if (expanded) alias.brandStroke1 else alias.neutralStroke1,
                    shape = PdfHeaderControlShape
                )
                .clickable { expanded = true }
                .padding(horizontal = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            FluentIcon(
                resId = FluentIcons.DocumentPdf,
                contentDescription = null,
                tint = alias.brandForeground1,
                modifier = Modifier.size(16.dp)
            )
            Text(
                text = selectedLabel,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold,
                color = alias.neutralForeground1,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            FluentIcon(
                resId = FluentIcons.ChevronDown,
                contentDescription = "Pilih jenis laporan",
                tint = alias.neutralForeground2,
                modifier = Modifier.size(14.dp)
            )
        }

        DropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
            containerColor = MaterialTheme.colorScheme.surface
        ) {
            options.forEach { option ->
                val isSelected = option == selectedLabel
                DropdownMenuItem(
                    text = {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .width(3.dp)
                                    .height(16.dp)
                                    .clip(CircleShape)
                                    .background(if (isSelected) FluentBlue else Color.Transparent)
                            )
                            Text(
                                text = option,
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                                color = if (isSelected) colors.accentBlue else MaterialTheme.colorScheme.onSurface
                            )
                        }
                    },
                    onClick = {
                        expanded = false
                        onSelect(option)
                    }
                )
            }
        }
    }
}

@Composable
private fun PdfHeaderIconButton(
    @DrawableRes iconRes: Int,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    isActive: Boolean = false,
    badgeCount: Int = 0,
    iconRotation: Float = 0f
) {
    val alias = FluentTheme.alias
    Box(
        modifier = modifier,
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .minimumInteractiveComponentSize()
                .size(PdfHeaderControlHeight)
                .clip(PdfHeaderControlShape)
                .background(if (isActive) alias.brandBackground2 else alias.neutralBackground1)
                .border(
                    width = alias.strokeWidthDefault,
                    color = if (isActive) alias.brandStroke1 else alias.neutralStroke1,
                    shape = PdfHeaderControlShape
                )
                .clickable(enabled = enabled, onClick = onClick),
            contentAlignment = Alignment.Center
        ) {
            FluentIcon(
                resId = iconRes,
                contentDescription = contentDescription,
                tint = when {
                    !enabled -> alias.neutralForeground2.copy(alpha = 0.4f)
                    isActive -> alias.brandForeground1
                    else -> alias.neutralForeground1
                },
                modifier = Modifier
                    .size(18.dp)
                    .rotate(iconRotation)
            )
        }
        if (badgeCount > 0) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(top = 1.dp, end = 1.dp)
                    .size(16.dp)
                    .clip(CircleShape)
                    .background(FluentBlue),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = if (badgeCount > 9) "9+" else badgeCount.toString(),
                    color = Color.White,
                    fontSize = 9.sp,
                    fontWeight = FontWeight.Bold,
                    lineHeight = 10.sp
                )
            }
        }
    }
}
