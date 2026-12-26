package ayx.whatsapp

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.snapping.rememberSnapFlingBehavior
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.AccessTime
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import kotlin.math.abs

/**
 * Custom AMOLED + Liquid Glass Date and Time pickers matching WhatsAyX and imayx.in.
 * Replaces white/teal android.app.DatePickerDialog and TimePickerDialog everywhere
 * (Status Scheduler, Message Scheduler, and Interactive Flow date forms).
 */
object AyxPickerRequests {
    sealed class Req {
        data class DateOnly(
            val year: Int,
            val month0: Int,
            val day: Int,
            val title: String,
            val onPick: (Int, Int, Int) -> Unit,
        ) : Req()

        data class DateTime(
            val initialMillis: Long,
            val title: String,
            val minFutureMs: Long,
            val onPick: (Long) -> Unit,
        ) : Req()
    }

    var active = mutableStateOf<Req?>(null)
        private set

    fun pickDate(
        year: Int,
        month0: Int,
        day: Int,
        title: String = "Select date",
        onPick: (Int, Int, Int) -> Unit,
    ) {
        active.value = Req.DateOnly(year, month0, day, title, onPick)
    }

    fun pickDateTime(
        initialMillis: Long = System.currentTimeMillis() + 5 * 60_000L,
        title: String = "Schedule send",
        minFutureMs: Long = 30_000L,
        onPick: (Long) -> Unit,
    ) {
        active.value = Req.DateTime(initialMillis, title, minFutureMs, onPick)
    }

    fun dismiss() {
        active.value = null
    }
}

private val GoldAccent = Color(0xFFF5C451)
private val SapphireGlow = Color(0xFF4C8DFF)
private val ObsidianSurface = Color(0xFF07090E)
private val CardGlassBg = Color(0xFF10141E)

@Composable
fun AyxDateTimePickerHost() {
    val req = AyxPickerRequests.active.value ?: return
    when (req) {
        is AyxPickerRequests.Req.DateOnly -> {
            AyxPickerDialog(
                modeDateOnly = true,
                title = req.title,
                initCal = Calendar.getInstance().apply {
                    set(req.year, req.month0, req.day, 12, 0, 0)
                    set(Calendar.MILLISECOND, 0)
                },
                minFutureMs = -1L,
                onDismiss = { AyxPickerRequests.dismiss() },
                onConfirm = { pickedCal ->
                    AyxPickerRequests.dismiss()
                    req.onPick(
                        pickedCal.get(Calendar.YEAR),
                        pickedCal.get(Calendar.MONTH),
                        pickedCal.get(Calendar.DAY_OF_MONTH),
                    )
                },
            )
        }
        is AyxPickerRequests.Req.DateTime -> {
            AyxPickerDialog(
                modeDateOnly = false,
                title = req.title,
                initCal = Calendar.getInstance().apply {
                    timeInMillis = maxOf(req.initialMillis, System.currentTimeMillis() + 60_000L)
                    set(Calendar.SECOND, 0)
                    set(Calendar.MILLISECOND, 0)
                },
                minFutureMs = req.minFutureMs,
                onDismiss = { AyxPickerRequests.dismiss() },
                onConfirm = { pickedCal ->
                    AyxPickerRequests.dismiss()
                    req.onPick(pickedCal.timeInMillis)
                },
            )
        }
    }
}

@Composable
private fun AyxPickerDialog(
    modeDateOnly: Boolean,
    title: String,
    initCal: Calendar,
    minFutureMs: Long,
    onDismiss: () -> Unit,
    onConfirm: (Calendar) -> Unit,
) {
    val ctx = LocalContext.current
    val cfg = LocalView.current
    DisposableEffect(cfg) {
        (cfg.parent as? DialogWindowProvider)?.window?.setDimAmount(0.62f)
        onDispose {}
    }

    var selYear by remember { mutableIntStateOf(initCal.get(Calendar.YEAR)) }
    var selMonth0 by remember { mutableIntStateOf(initCal.get(Calendar.MONTH)) }
    var selDay by remember { mutableIntStateOf(initCal.get(Calendar.DAY_OF_MONTH)) }
    var displayYear by remember { mutableIntStateOf(selYear) }
    var displayMonth0 by remember { mutableIntStateOf(selMonth0) }

    val initHour24 = initCal.get(Calendar.HOUR_OF_DAY)
    var selHour12 by remember { mutableIntStateOf(((initHour24 % 12).let { if (it == 0) 12 else it })) }
    var selMinute by remember { mutableIntStateOf(initCal.get(Calendar.MINUTE)) }
    var selPm by remember { mutableStateOf(initHour24 >= 12) }

    var activeTab by remember { mutableIntStateOf(0) } // 0 = Date, 1 = Time

    fun buildResultCal(): Calendar = Calendar.getInstance().apply {
        val h24 = when {
            selPm && selHour12 == 12 -> 12
            selPm -> selHour12 + 12
            selHour12 == 12 -> 0
            else -> selHour12
        }
        set(selYear, selMonth0, selDay, h24, selMinute, 0)
        set(Calendar.MILLISECOND, 0)
    }

    val previewText = remember(selYear, selMonth0, selDay, selHour12, selMinute, selPm, modeDateOnly) {
        val cal = buildResultCal()
        if (modeDateOnly) {
            SimpleDateFormat("EEE, dd MMM yyyy", Locale.getDefault()).format(cal.time)
        } else {
            SimpleDateFormat("EEE, dd MMM • h:mm a", Locale.getDefault()).format(cal.time)
        }
    }

    val rimBrush = remember {
        Brush.linearGradient(
            listOf(
                Color.White.copy(alpha = 0.24f),
                GoldAccent.copy(alpha = 0.34f),
                SapphireGlow.copy(alpha = 0.26f),
                Color.White.copy(alpha = 0.12f),
            )
        )
    }
    val topGlow = remember {
        Brush.verticalGradient(
            listOf(
                Color(0xFF1A2030).copy(alpha = 0.55f),
                ObsidianSurface.copy(alpha = 0.98f),
            )
        )
    }

    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Box(
            Modifier
                .fillMaxSize()
                .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = onDismiss)
                .padding(horizontal = 16.dp, vertical = 22.dp),
            contentAlignment = Alignment.Center,
        ) {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 410.dp)
                    .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {},
                shape = RoundedCornerShape(30.dp),
                color = ObsidianSurface.copy(alpha = 0.96f),
                border = BorderStroke(1.dp, rimBrush),
                shadowElevation = 0.dp,
            ) {
                Column(
                    Modifier
                        .background(topGlow)
                        .padding(18.dp),
                ) {
                    // Header row matching Settings & website imayx.in dark glass style
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .background(AYX_GREEN.copy(alpha = 0.14f))
                                .border(1.dp, AYX_GREEN.copy(alpha = 0.45f), CircleShape),
                            contentAlignment = Alignment.Center,
                        ) {
                            AyxIcon(
                                if (activeTab == 0) Icons.Filled.CalendarMonth else Icons.Filled.AccessTime,
                                null,
                                tint = AYX_GREEN,
                                modifier = Modifier.size(19.dp),
                            )
                        }
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text(
                                Lang.t(title),
                                color = Color.White,
                                fontSize = 18.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                previewText,
                                color = GoldAccent,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        AyxDarkGlassCircle(onClick = onDismiss, size = 34.dp) {
                            AyxIcon(Icons.Filled.Close, "close", tint = Color.White, modifier = Modifier.size(17.dp))
                        }
                    }

                    if (!modeDateOnly) {
                        Spacer(Modifier.height(14.dp))
                        // Tab switcher pill: Date | Time
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(18.dp))
                                .background(CardGlassBg)
                                .border(1.dp, Color.White.copy(alpha = 0.10f), RoundedCornerShape(18.dp))
                                .padding(4.dp),
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            listOf(
                                Triple(0, Icons.Filled.CalendarMonth, Lang.t("Date")),
                                Triple(1, Icons.Filled.Schedule, Lang.t("Time")),
                            ).forEach { (tabIdx, icon, label) ->
                                val selected = activeTab == tabIdx
                                Box(
                                    Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(14.dp))
                                        .background(
                                            if (selected) Brush.horizontalGradient(
                                                listOf(Color(0xFF1A2538), Color(0xFF132620))
                                            ) else Brush.horizontalGradient(
                                                listOf(Color.Transparent, Color.Transparent)
                                            )
                                        )
                                        .then(
                                            if (selected) Modifier.border(1.dp, AYX_GREEN.copy(alpha = 0.50f), RoundedCornerShape(14.dp))
                                            else Modifier
                                        )
                                        .clickable { activeTab = tabIdx }
                                        .padding(vertical = 9.dp),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        AyxIcon(icon, null, tint = if (selected) AYX_GREEN else Color.White.copy(alpha = 0.55f), modifier = Modifier.size(16.dp))
                                        Text(
                                            label,
                                            color = if (selected) Color.White else Color.White.copy(alpha = 0.62f),
                                            fontSize = 13.sp,
                                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                        )
                                    }
                                }
                            }
                        }
                    }

                    Spacer(Modifier.height(14.dp))

                    AnimatedContent(
                        targetState = if (modeDateOnly) 0 else activeTab,
                        transitionSpec = { fadeIn() togetherWith fadeOut() },
                        label = "pickerBody",
                    ) { tab ->
                        if (tab == 0) {
                            AyxCalendarGrid(
                                displayYear = displayYear,
                                displayMonth0 = displayMonth0,
                                selectedYear = selYear,
                                selectedMonth0 = selMonth0,
                                selectedDay = selDay,
                                minFutureOnly = minFutureMs >= 0L,
                                onMonthShift = { delta ->
                                    val c = Calendar.getInstance().apply {
                                        set(displayYear, displayMonth0, 1)
                                        add(Calendar.MONTH, delta)
                                    }
                                    displayYear = c.get(Calendar.YEAR)
                                    displayMonth0 = c.get(Calendar.MONTH)
                                },
                                onSelectDay = { y, m0, d ->
                                    selYear = y
                                    selMonth0 = m0
                                    selDay = d
                                    if (!modeDateOnly) activeTab = 1
                                },
                                onQuickTodayTomorrow = { addDays ->
                                    val c = Calendar.getInstance().apply {
                                        if (addDays > 0) add(Calendar.DAY_OF_YEAR, addDays)
                                    }
                                    selYear = c.get(Calendar.YEAR)
                                    selMonth0 = c.get(Calendar.MONTH)
                                    selDay = c.get(Calendar.DAY_OF_MONTH)
                                    displayYear = selYear
                                    displayMonth0 = selMonth0
                                },
                            )
                        } else {
                            AyxTimeWheelPanel(
                                hour12 = selHour12,
                                minute = selMinute,
                                isPm = selPm,
                                onHourChange = { selHour12 = it },
                                onMinuteChange = { selMinute = it },
                                onPmChange = { selPm = it },
                                onQuickOffsetMin = { offsetMin ->
                                    val c = Calendar.getInstance().apply {
                                        timeInMillis = System.currentTimeMillis() + offsetMin * 60_000L
                                    }
                                    selYear = c.get(Calendar.YEAR)
                                    selMonth0 = c.get(Calendar.MONTH)
                                    selDay = c.get(Calendar.DAY_OF_MONTH)
                                    displayYear = selYear
                                    displayMonth0 = selMonth0
                                    val h24 = c.get(Calendar.HOUR_OF_DAY)
                                    selHour12 = (h24 % 12).let { if (it == 0) 12 else it }
                                    selMinute = c.get(Calendar.MINUTE)
                                    selPm = h24 >= 12
                                },
                            )
                        }
                    }

                    Spacer(Modifier.height(16.dp))
                    HorizontalDivider(color = Color.White.copy(alpha = 0.08f))
                    Spacer(Modifier.height(14.dp))

                    Row(
                        Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(
                            Modifier
                                .weight(1f)
                                .height(46.dp)
                                .clip(RoundedCornerShape(23.dp))
                                .background(CardGlassBg)
                                .border(1.dp, Color.White.copy(alpha = 0.14f), RoundedCornerShape(23.dp))
                                .clickable { onDismiss() },
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(Lang.t("Cancel"), color = Color.White.copy(alpha = 0.85f), fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                        }
                        Button(
                            onClick = {
                                val chosen = buildResultCal()
                                if (minFutureMs >= 0L && chosen.timeInMillis <= System.currentTimeMillis() + minFutureMs) {
                                    AyxToast.show(ctx, Lang.t("Pick a future date and time"), android.widget.Toast.LENGTH_LONG)
                                    if (!modeDateOnly) activeTab = 1
                                } else {
                                    onConfirm(chosen)
                                }
                            },
                            modifier = Modifier.weight(1.35f).height(46.dp),
                            shape = RoundedCornerShape(23.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = AYX_GREEN, contentColor = Color.Black),
                        ) {
                            Text(
                                Lang.t(if (modeDateOnly) "Confirm date" else if (activeTab == 0) "Confirm" else "Schedule"),
                                fontWeight = FontWeight.Bold,
                                fontSize = 14.sp,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AyxCalendarGrid(
    displayYear: Int,
    displayMonth0: Int,
    selectedYear: Int,
    selectedMonth0: Int,
    selectedDay: Int,
    minFutureOnly: Boolean,
    onMonthShift: (Int) -> Unit,
    onSelectDay: (Int, Int, Int) -> Unit,
    onQuickTodayTomorrow: (Int) -> Unit,
) {
    val todayCal = remember { Calendar.getInstance() }
    val tY = todayCal.get(Calendar.YEAR)
    val tM = todayCal.get(Calendar.MONTH)
    val tD = todayCal.get(Calendar.DAY_OF_MONTH)

    val monthCal = remember(displayYear, displayMonth0) {
        Calendar.getInstance().apply {
            set(Calendar.YEAR, displayYear)
            set(Calendar.MONTH, displayMonth0)
            set(Calendar.DAY_OF_MONTH, 1)
        }
    }
    val monthTitle = remember(displayYear, displayMonth0) {
        SimpleDateFormat("MMMM yyyy", Locale.getDefault()).format(monthCal.time)
    }
    val firstDowOffset = monthCal.get(Calendar.DAY_OF_WEEK) - Calendar.SUNDAY
    val daysInMonth = monthCal.getActualMaximum(Calendar.DAY_OF_MONTH)

    Column(Modifier.fillMaxWidth()) {
        // Quick Today / Tomorrow chips + Month navigation
        Row(
            Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            AyxDarkGlassCircle(onClick = { onMonthShift(-1) }, size = 34.dp) {
                AyxIcon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, "prev", tint = Color.White, modifier = Modifier.size(20.dp))
            }
            Text(
                monthTitle,
                color = Color.White,
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center,
                modifier = Modifier.weight(1f),
            )
            AyxDarkGlassCircle(onClick = { onMonthShift(1) }, size = 34.dp) {
                AyxIcon(Icons.AutoMirrored.Filled.KeyboardArrowRight, "next", tint = Color.White, modifier = Modifier.size(20.dp))
            }
        }

        Spacer(Modifier.height(10.dp))

        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            listOf(0 to Lang.t("Today"), 1 to Lang.t("Tomorrow")).forEach { (off, lbl) ->
                val target = Calendar.getInstance().apply { if (off > 0) add(Calendar.DAY_OF_YEAR, off) }
                val isChipSel = selectedYear == target.get(Calendar.YEAR) &&
                    selectedMonth0 == target.get(Calendar.MONTH) &&
                    selectedDay == target.get(Calendar.DAY_OF_MONTH)
                Box(
                    Modifier
                        .clip(RoundedCornerShape(12.dp))
                        .background(if (isChipSel) GoldAccent.copy(alpha = 0.16f) else CardGlassBg)
                        .border(1.dp, if (isChipSel) GoldAccent.copy(alpha = 0.55f) else Color.White.copy(alpha = 0.10f), RoundedCornerShape(12.dp))
                        .clickable { onQuickTodayTomorrow(off) }
                        .padding(horizontal = 12.dp, vertical = 5.dp),
                ) {
                    Text(lbl, color = if (isChipSel) GoldAccent else Color.White.copy(alpha = 0.78f), fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                }
            }
        }

        Spacer(Modifier.height(10.dp))

        val weekDays = listOf("S", "M", "T", "W", "T", "F", "S")
        Row(Modifier.fillMaxWidth()) {
            weekDays.forEach { d ->
                Text(
                    d,
                    color = Color.White.copy(alpha = 0.45f),
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.weight(1f),
                )
            }
        }

        Spacer(Modifier.height(6.dp))

        val totalCells = ((firstDowOffset + daysInMonth + 6) / 7) * 7
        val rowsCount = totalCells / 7
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            for (r in 0 until rowsCount) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    for (c in 0 until 7) {
                        val cellIdx = r * 7 + c
                        val dayNum = cellIdx - firstDowOffset + 1
                        if (dayNum < 1 || dayNum > daysInMonth) {
                            Spacer(Modifier.weight(1f).aspectRatio(1f))
                        } else {
                            val isSel = displayYear == selectedYear && displayMonth0 == selectedMonth0 && dayNum == selectedDay
                            val isToday = displayYear == tY && displayMonth0 == tM && dayNum == tD
                            val isPastDay = minFutureOnly && (
                                displayYear < tY ||
                                    (displayYear == tY && displayMonth0 < tM) ||
                                    (displayYear == tY && displayMonth0 == tM && dayNum < tD)
                                )
                            Box(
                                Modifier
                                    .weight(1f)
                                    .aspectRatio(1f)
                                    .clip(CircleShape)
                                    .background(
                                        when {
                                            isSel -> Brush.radialGradient(listOf(AYX_GREEN, Color(0xFF149E4A)))
                                            else -> Brush.radialGradient(listOf(Color.Transparent, Color.Transparent))
                                        }
                                    )
                                    .then(
                                        when {
                                            isSel -> Modifier.border(1.2.dp, Color.White.copy(alpha = 0.5f), CircleShape)
                                            isToday -> Modifier.border(1.dp, GoldAccent.copy(alpha = 0.7f), CircleShape)
                                            else -> Modifier
                                        }
                                    )
                                    .clickable(enabled = !isPastDay) { onSelectDay(displayYear, displayMonth0, dayNum) },
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    dayNum.toString(),
                                    color = when {
                                        isSel -> Color.Black
                                        isPastDay -> Color.White.copy(alpha = 0.24f)
                                        isToday -> GoldAccent
                                        else -> Color.White.copy(alpha = 0.92f)
                                    },
                                    fontSize = 13.sp,
                                    fontWeight = if (isSel || isToday) FontWeight.Bold else FontWeight.Medium,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AyxTimeWheelPanel(
    hour12: Int,
    minute: Int,
    isPm: Boolean,
    onHourChange: (Int) -> Unit,
    onMinuteChange: (Int) -> Unit,
    onPmChange: (Boolean) -> Unit,
    onQuickOffsetMin: (Int) -> Unit,
) {
    Column(Modifier.fillMaxWidth()) {
        // Quick time presets
        Row(
            Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            listOf(
                15 to "+15m",
                60 to "+1h",
                180 to "+3h",
                1440 to "+24h",
            ).forEach { (mins, lbl) ->
                Box(
                    Modifier
                        .clip(RoundedCornerShape(12.dp))
                        .background(CardGlassBg)
                        .border(1.dp, Color.White.copy(alpha = 0.12f), RoundedCornerShape(12.dp))
                        .clickable { onQuickOffsetMin(mins) }
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                ) {
                    Text(lbl, color = GoldAccent, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                }
            }
        }

        Spacer(Modifier.height(14.dp))

        Box(
            Modifier
                .fillMaxWidth()
                .height(156.dp)
                .clip(RoundedCornerShape(22.dp))
                .background(CardGlassBg.copy(alpha = 0.9f))
                .border(1.dp, Color.White.copy(alpha = 0.10f), RoundedCornerShape(22.dp)),
            contentAlignment = Alignment.Center,
        ) {
            // Center focus glass highlight bar
            Box(
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp)
                    .height(44.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(Color.White.copy(alpha = 0.08f))
                    .border(1.dp, GoldAccent.copy(alpha = 0.45f), RoundedCornerShape(14.dp))
            )

            Row(
                Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center,
            ) {
                val hours = remember { (1..12).map { "%02d".format(it) } }
                val minutes = remember { (0..59).map { "%02d".format(it) } }
                val ampm = remember { listOf("AM", "PM") }

                AyxWheelColumn(
                    items = hours,
                    selectedIdx = (hour12 - 1).coerceIn(0, 11),
                    onSelectIdx = { onHourChange(it + 1) },
                    modifier = Modifier.weight(1f),
                )
                Text(":", color = GoldAccent, fontSize = 24.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 4.dp))
                AyxWheelColumn(
                    items = minutes,
                    selectedIdx = minute.coerceIn(0, 59),
                    onSelectIdx = onMinuteChange,
                    modifier = Modifier.weight(1f),
                )
                Spacer(Modifier.width(8.dp))
                AyxWheelColumn(
                    items = ampm,
                    selectedIdx = if (isPm) 1 else 0,
                    onSelectIdx = { onPmChange(it == 1) },
                    modifier = Modifier.weight(0.85f),
                )
            }
        }
    }
}

@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
private fun AyxWheelColumn(
    items: List<String>,
    selectedIdx: Int,
    onSelectIdx: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val itemH = 44.dp
    val listState = rememberLazyListState(initialFirstVisibleItemIndex = selectedIdx.coerceIn(0, items.lastIndex))
    val fling = rememberSnapFlingBehavior(lazyListState = listState)
    val haptics = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()

    LaunchedEffect(selectedIdx) {
        if (!listState.isScrollInProgress) {
            val curCenter = listState.firstVisibleItemIndex
            if (curCenter != selectedIdx) {
                runCatching { listState.animateScrollToItem(selectedIdx.coerceIn(0, items.lastIndex)) }
            }
        }
    }

    val centeredIdx by remember {
        derivedStateOf {
            val info = listState.layoutInfo
            val vCenter = (info.viewportStartOffset + info.viewportEndOffset) / 2
            info.visibleItemsInfo.minByOrNull { abs((it.offset + it.size / 2) - vCenter) }?.index
                ?: listState.firstVisibleItemIndex
        }
    }

    LaunchedEffect(centeredIdx) {
        val clamped = centeredIdx.coerceIn(0, items.lastIndex)
        if (clamped != selectedIdx) {
            runCatching { haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove) }
            onSelectIdx(clamped)
        }
    }

    LazyColumn(
        state = listState,
        flingBehavior = fling,
        contentPadding = PaddingValues(vertical = 56.dp),
        modifier = modifier.height(156.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        items(items.size) { idx ->
            val dist = abs(idx - centeredIdx)
            val isFocus = dist == 0
            Box(
                Modifier
                    .fillMaxWidth()
                    .height(itemH)
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                    ) {
                        scope.launch { listState.animateScrollToItem(idx) }
                        onSelectIdx(idx)
                    }
                    .graphicsLayer {
                        val sc = if (isFocus) 1.08f else 0.86f
                        scaleX = sc
                        scaleY = sc
                        alpha = when (dist) {
                            0 -> 1f
                            1 -> 0.56f
                            else -> 0.25f
                        }
                    },
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    items[idx],
                    color = if (isFocus) Color.White else Color.White.copy(alpha = 0.7f),
                    fontSize = 21.sp,
                    fontWeight = if (isFocus) FontWeight.Bold else FontWeight.Medium,
                )
            }
        }
    }
}
