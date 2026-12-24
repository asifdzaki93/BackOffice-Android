package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.ui.theme.FluentBlue
import com.example.ui.theme.FluentTheme
import java.util.Calendar
import java.util.Locale

/**
 * Kerangka standar drawer Fluent 2 mobile-first:
 * Sticky Header -> Compact Scrollable Body -> Sticky Bottom Action Bar.
 */
@Composable
fun FluentDrawerStickyLayout(
    header: @Composable ColumnScope.() -> Unit,
    body: @Composable ColumnScope.() -> Unit,
    footer: @Composable ColumnScope.() -> Unit,
    modifier: Modifier = Modifier,
    fillBody: Boolean = false,
    applyHeaderPadding: Boolean = true
) {
    val colors = FluentTheme.colors
    Column(
        modifier = modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .imePadding()
    ) {
        if (applyHeaderPadding) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 6.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
                content = header
            )
            HorizontalDivider(color = colors.dividerColor)
        } else {
            Column(
                modifier = Modifier.fillMaxWidth(),
                content = header
            )
        }
        Column(
            modifier = Modifier
                .weight(1f, fill = fillBody)
                .fillMaxWidth(),
            content = body
        )
        HorizontalDivider(color = colors.dividerColor)
        Surface(
            color = MaterialTheme.colorScheme.surface,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                content = footer
            )
        }
    }
}

/**
 * Pemilih opsi mobile-first dalam ModalBottomSheet Fluent 2
 * (pengganti DropdownMenu melayang agar nyaman dijangkau ibu jari & tidak terpotong).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FluentOptionPickerSheet(
    title: String,
    options: List<String>,
    selectedOption: String,
    onSelect: (String) -> Unit,
    onDismiss: () -> Unit,
    searchPlaceholder: String = "Cari opsi..."
) {
    val colors = FluentTheme.colors
    val alias = FluentTheme.alias
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val showSearch = options.size > 8
    var query by remember { mutableStateOf("") }

    val filtered = remember(options, query) {
        val q = query.trim().lowercase(Locale.ROOT)
        if (q.isEmpty()) options else options.filter { it.lowercase(Locale.ROOT).contains(q) }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(topStart = 18.dp, topEnd = 18.dp),
        dragHandle = { FluentSheetHandle() }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .imePadding()
        ) {
            // Sticky Header
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 16.dp, end = 6.dp, top = 2.dp, bottom = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${filtered.size} pilihan",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                IconButton(onClick = onDismiss) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "Tutup pemilih",
                        modifier = Modifier.size(20.dp)
                    )
                }
            }

            if (showSearch) {
                Box(modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)) {
                    FluentTextBox(
                        value = query,
                        onValueChange = { query = it },
                        placeholder = searchPlaceholder,
                        leadingIcon = FluentIcons.Search,
                        modifier = Modifier.testTag("option_picker_search")
                    )
                }
            }

            HorizontalDivider(color = colors.dividerColor)

            if (filtered.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 28.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "Tidak ada pilihan yang cocok dengan \"$query\".",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 380.dp)
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    items(filtered) { option ->
                        val isSelected = option == selectedOption
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = if (isSelected) alias.brandBackground2.copy(alpha = 0.65f) else Color.Transparent,
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .clickable {
                                    onSelect(option)
                                    onDismiss()
                                }
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 10.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .width(3.dp)
                                        .height(20.dp)
                                        .clip(CircleShape)
                                        .background(if (isSelected) FluentBlue else Color.Transparent)
                                )
                                Text(
                                    text = option,
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                                    color = if (isSelected) colors.accentBlue else MaterialTheme.colorScheme.onSurface,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                if (isSelected) {
                                    Icon(
                                        imageVector = Icons.Rounded.Check,
                                        contentDescription = "Terpilih",
                                        tint = colors.accentBlue,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
            Spacer(modifier = Modifier.height(8.dp))
        }
    }
}

/**
 * Pemilih tanggal Fluent 2 dalam ModalBottomSheet
 * (pengganti DatePickerDialog native Android agar selaras di seluruh aplikasi).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FluentDatePickerSheet(
    title: String,
    initialIso: String,
    onConfirmIso: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val colors = FluentTheme.colors
    val alias = FluentTheme.alias
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    val todayCal = remember { Calendar.getInstance() }
    val todayIso = remember { formatIsoCalendar(todayCal) }

    val initialCal = remember(initialIso) { parseIsoToCalendar(initialIso) ?: Calendar.getInstance() }
    var selectedYear by remember(initialIso) { mutableIntStateOf(initialCal.get(Calendar.YEAR)) }
    var selectedMonth by remember(initialIso) { mutableIntStateOf(initialCal.get(Calendar.MONTH)) }
    var selectedDay by remember(initialIso) { mutableIntStateOf(initialCal.get(Calendar.DAY_OF_MONTH)) }

    var viewYear by remember(initialIso) { mutableIntStateOf(initialCal.get(Calendar.YEAR)) }
    var viewMonth by remember(initialIso) { mutableIntStateOf(initialCal.get(Calendar.MONTH)) }

    val selectedIso = remember(selectedYear, selectedMonth, selectedDay) {
        String.format(Locale.US, "%04d-%02d-%02d", selectedYear, selectedMonth + 1, selectedDay)
    }

    val monthNames = remember {
        listOf(
            "Januari", "Februari", "Maret", "April", "Mei", "Juni",
            "Juli", "Agustus", "September", "Oktober", "November", "Desember"
        )
    }
    val dayHeaders = remember { listOf("Min", "Sen", "Sel", "Rab", "Kam", "Jum", "Sab") }

    val calendarCells = remember(viewYear, viewMonth) {
        val cal = Calendar.getInstance().apply {
            clear()
            set(viewYear, viewMonth, 1)
        }
        val firstDayOffset = cal.get(Calendar.DAY_OF_WEEK) - 1 // Sunday = 0
        val maxDay = cal.getActualMaximum(Calendar.DAY_OF_MONTH)
        buildList<Int?> {
            repeat(firstDayOffset) { add(null) }
            for (d in 1..maxDay) add(d)
            while (size % 7 != 0) add(null)
        }
    }

    fun selectCalendar(cal: Calendar) {
        selectedYear = cal.get(Calendar.YEAR)
        selectedMonth = cal.get(Calendar.MONTH)
        selectedDay = cal.get(Calendar.DAY_OF_MONTH)
        viewYear = selectedYear
        viewMonth = selectedMonth
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(topStart = 18.dp, topEnd = 18.dp),
        dragHandle = { FluentSheetHandle() }
    ) {
        FluentDrawerStickyLayout(
            header = {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = title,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "Terpilih: $selectedIso",
                            style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                            color = colors.accentBlue,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Tutup kalender",
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            },
            body = {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    // Preset cepat 1 ketuk
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        FluentPillButton(
                            text = "Hari Ini",
                            selected = selectedIso == todayIso,
                            onClick = { selectCalendar(Calendar.getInstance()) }
                        )
                        FluentPillButton(
                            text = "Kemarin",
                            selected = false,
                            onClick = {
                                val c = Calendar.getInstance().apply { add(Calendar.DAY_OF_MONTH, -1) }
                                selectCalendar(c)
                            }
                        )
                        FluentPillButton(
                            text = "Awal Bulan",
                            selected = false,
                            onClick = {
                                val c = Calendar.getInstance().apply { set(Calendar.DAY_OF_MONTH, 1) }
                                selectCalendar(c)
                            }
                        )
                        FluentPillButton(
                            text = "Akhir Bulan",
                            selected = false,
                            onClick = {
                                val c = Calendar.getInstance().apply {
                                    set(Calendar.DAY_OF_MONTH, getActualMaximum(Calendar.DAY_OF_MONTH))
                                }
                                selectCalendar(c)
                            }
                        )
                    }

                    // Navigasi Bulan / Tahun
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = colors.inputBackground.copy(alpha = 0.6f),
                        border = BorderStroke(0.5.dp, alias.neutralStroke2),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                IconButton(
                                    onClick = {
                                        if (viewMonth == 0) {
                                            viewMonth = 11
                                            viewYear -= 1
                                        } else {
                                            viewMonth -= 1
                                        }
                                    }
                                ) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowLeft,
                                        contentDescription = "Bulan sebelumnya"
                                    )
                                }
                                Text(
                                    text = "${monthNames[viewMonth]} $viewYear",
                                    style = MaterialTheme.typography.titleSmall.copy(fontFeatureSettings = "tnum"),
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                IconButton(
                                    onClick = {
                                        if (viewMonth == 11) {
                                            viewMonth = 0
                                            viewYear += 1
                                        } else {
                                            viewMonth += 1
                                        }
                                    }
                                ) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                                        contentDescription = "Bulan berikutnya"
                                    )
                                }
                            }

                            // Header nama hari
                            Row(modifier = Modifier.fillMaxWidth()) {
                                dayHeaders.forEach { h ->
                                    Text(
                                        text = h,
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        textAlign = TextAlign.Center,
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                            }

                            // Kisi tanggal compact
                            val weeks = calendarCells.chunked(7)
                            weeks.forEach { week ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                                ) {
                                    week.forEach { day ->
                                        if (day == null) {
                                            Spacer(
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .aspectRatio(1.15f)
                                            )
                                        } else {
                                            val cellIso = String.format(
                                                Locale.US, "%04d-%02d-%02d", viewYear, viewMonth + 1, day
                                            )
                                            val isSelected = cellIso == selectedIso
                                            val isToday = cellIso == todayIso
                                            Box(
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .aspectRatio(1.15f)
                                                    .clip(CircleShape)
                                                    .background(
                                                        when {
                                                            isSelected -> alias.brandBackground1
                                                            isToday -> alias.brandBackground2
                                                            else -> Color.Transparent
                                                        }
                                                    )
                                                    .clickable {
                                                        selectedYear = viewYear
                                                        selectedMonth = viewMonth
                                                        selectedDay = day
                                                    },
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Text(
                                                    text = day.toString(),
                                                    style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                                                    fontWeight = if (isSelected || isToday) FontWeight.Bold else FontWeight.Normal,
                                                    color = when {
                                                        isSelected -> alias.brandForegroundOnBrand
                                                        isToday -> alias.brandForeground1
                                                        else -> MaterialTheme.colorScheme.onSurface
                                                    }
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            },
            footer = {
                FluentPrimaryButton(
                    text = "Pilih Tanggal ($selectedIso)",
                    onClick = {
                        onConfirmIso(selectedIso)
                        onDismiss()
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("fluent_date_picker_confirm_btn")
                )
            }
        )
    }
}

private fun parseIsoToCalendar(iso: String): Calendar? {
    val parts = iso.trim().split("-")
    if (parts.size != 3) return null
    val y = parts[0].toIntOrNull() ?: return null
    val m = (parts[1].toIntOrNull() ?: return null) - 1
    val d = parts[2].toIntOrNull() ?: return null
    return Calendar.getInstance().apply {
        clear()
        set(y, m.coerceIn(0, 11), d.coerceIn(1, 31))
    }
}

private fun formatIsoCalendar(cal: Calendar): String = String.format(
    Locale.US,
    "%04d-%02d-%02d",
    cal.get(Calendar.YEAR),
    cal.get(Calendar.MONTH) + 1,
    cal.get(Calendar.DAY_OF_MONTH)
)
