package ayx.whatsapp

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.snapping.rememberSnapFlingBehavior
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
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.AccessTime
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Keyboard
import androidx.compose.material.icons.filled.ViewCarousel
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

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
        title: String = "Schedule message",
        minFutureMs: Long = 30_000L,
        onPick: (Long) -> Unit,
    ) {
        active.value = Req.DateTime(initialMillis, title, minFutureMs, onPick)
    }

    fun dismiss() {
        active.value = null
    }
}

private val ModalBg = Color(0xFF1A1B1E)
private val DrumBg = Color(0xFF101114)
private val MutedSurface = Color(0xFF282A2F)

@Composable
fun AyxDateTimePickerHost() {
    val req = AyxPickerRequests.active.value ?: return
    when (req) {
        is AyxPickerRequests.Req.DateOnly -> {
            XgramScheduleDialog(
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
            XgramScheduleDialog(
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

/**
 * Exact two-step Schedule Message modal matching Images 2 & 3:
 *  - Step 0 (Date): small header, huge "28 Dec 2026" + edit pencil, month dropdown + arrows,
 *    outlined today ring, solid white selected circle, Cancel + white Next pill.
 *  - Step 1 (Time): small header, 3-mode icon toggle (Wheel | Clock | Keyboard),
 *    tall hour/minute wheel drums + stacked am/pm pills, Back + dynamic white Send pill.
 */
@Composable
private fun XgramScheduleDialog(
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
        (cfg.parent as? DialogWindowProvider)?.window?.setDimAmount(0.55f)
        onDispose {}
    }

    var selYear by remember { mutableIntStateOf(initCal.get(Calendar.YEAR)) }
    var selMonth0 by remember { mutableIntStateOf(initCal.get(Calendar.MONTH)) }
    var selDay by remember { mutableIntStateOf(initCal.get(Calendar.DAY_OF_MONTH)) }
    var displayYear by remember { mutableIntStateOf(selYear) }
    var displayMonth0 by remember { mutableIntStateOf(selMonth0) }
    var dateInputMode by remember { mutableStateOf(false) }

    val initHour24 = initCal.get(Calendar.HOUR_OF_DAY)
    var selHour12 by remember { mutableIntStateOf((initHour24 % 12).let { if (it == 0) 12 else it }) }
    var selMinute by remember { mutableIntStateOf(initCal.get(Calendar.MINUTE)) }
    var selPm by remember { mutableStateOf(initHour24 >= 12) }

    var step by remember { mutableIntStateOf(0) } // 0 = Date, 1 = Time
    var timeMode by remember { mutableIntStateOf(0) } // 0 = Wheel, 1 = Clock, 2 = Keyboard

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

    val bigDateLabel = remember(selYear, selMonth0, selDay) {
        val cal = Calendar.getInstance().apply { set(selYear, selMonth0, selDay, 12, 0, 0) }
        SimpleDateFormat("d MMM yyyy", Locale.getDefault()).format(cal.time)
    }

    val sendLabel = remember(selYear, selMonth0, selDay, selHour12, selMinute, selPm) {
        val cal = buildResultCal()
        val timeStr = SimpleDateFormat("h:mm a", Locale.US).format(cal.time).lowercase(Locale.US)
        val today = Calendar.getInstance()
        val tomorrow = Calendar.getInstance().apply { add(Calendar.DAY_OF_YEAR, 1) }
        val dayLabel = when {
            selYear == today.get(Calendar.YEAR) && selMonth0 == today.get(Calendar.MONTH) && selDay == today.get(Calendar.DAY_OF_MONTH) -> "today"
            selYear == tomorrow.get(Calendar.YEAR) && selMonth0 == tomorrow.get(Calendar.MONTH) && selDay == tomorrow.get(Calendar.DAY_OF_MONTH) -> "tomorrow"
            else -> SimpleDateFormat("d MMM", Locale.getDefault()).format(cal.time)
        }
        "Send $dayLabel at $timeStr"
    }

    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Box(
            Modifier
                .fillMaxSize()
                .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = onDismiss)
                .padding(horizontal = 20.dp),
            contentAlignment = Alignment.Center,
        ) {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 372.dp)
                    .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {},
                shape = RoundedCornerShape(28.dp),
                color = ModalBg,
                shadowElevation = 0.dp,
            ) {
                AnimatedContent(
                    targetState = if (modeDateOnly) 0 else step,
                    transitionSpec = { fadeIn() togetherWith fadeOut() },
                    label = "schedStep",
                ) { activeStep ->
                    if (activeStep == 0) {
                        Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 18.dp)) {
                            Text(
                                Lang.t(if (modeDateOnly) title else "Schedule message"),
                                color = Color.White.copy(alpha = 0.85f),
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Medium,
                            )
                            Spacer(Modifier.height(10.dp))
                            Row(
                                Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Text(
                                    bigDateLabel,
                                    color = Color.White,
                                    fontSize = 28.sp,
                                    fontWeight = FontWeight.Normal,
                                )
                                Box(
                                    Modifier.size(36.dp).clip(CircleShape).clickable { dateInputMode = !dateInputMode },
                                    contentAlignment = Alignment.Center,
                                ) {
                                    AyxIcon(Icons.Filled.Edit, "edit date", tint = Color.White.copy(alpha = 0.82f), modifier = Modifier.size(20.dp))
                                }
                            }
                            Spacer(Modifier.height(14.dp))
                            Box(Modifier.fillMaxWidth().height(1.dp).background(Color.White.copy(alpha = 0.08f)))
                            Spacer(Modifier.height(14.dp))

                            if (dateInputMode) {
                                var rawDate by remember(selYear, selMonth0, selDay) {
                                    mutableStateOf(String.format(Locale.US, "%04d-%02d-%02d", selYear, selMonth0 + 1, selDay))
                                }
                                OutlinedTextField(
                                    value = rawDate,
                                    onValueChange = { next ->
                                        rawDate = next
                                        val parts = next.split("-")
                                        if (parts.size == 3) {
                                            val y = parts[0].toIntOrNull()
                                            val m = parts[1].toIntOrNull()
                                            val d = parts[2].toIntOrNull()
                                            if (y != null && y in 2024..2035 && m != null && m in 1..12 && d != null && d in 1..31) {
                                                selYear = y; selMonth0 = m - 1; selDay = d
                                                displayYear = y; displayMonth0 = m - 1
                                            }
                                        }
                                    },
                                    label = { Text("YYYY-MM-DD") },
                                    singleLine = true,
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                    colors = OutlinedTextFieldDefaults.colors(
                                        focusedTextColor = Color.White,
                                        unfocusedTextColor = Color.White,
                                        focusedBorderColor = Color.White,
                                        unfocusedBorderColor = Color.White.copy(alpha = 0.28f),
                                    ),
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp),
                                )
                            } else {
                                ScheduleCalendarGrid(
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
                                        selYear = y; selMonth0 = m0; selDay = d
                                    },
                                )
                            }

                            Spacer(Modifier.height(18.dp))
                            Row(
                                Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.End,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                TextButton(onClick = onDismiss) {
                                    Text(Lang.t("Cancel"), color = Color.White, fontWeight = FontWeight.Medium, fontSize = 14.sp)
                                }
                                Spacer(Modifier.width(8.dp))
                                Button(
                                    onClick = {
                                        if (modeDateOnly) onConfirm(buildResultCal())
                                        else step = 1
                                    },
                                    shape = RoundedCornerShape(24.dp),
                                    contentPadding = PaddingValues(horizontal = 24.dp, vertical = 11.dp),
                                    colors = ButtonDefaults.buttonColors(containerColor = Color.White, contentColor = Color(0xFF111214)),
                                ) {
                                    Text(Lang.t(if (modeDateOnly) "Confirm" else "Next"), fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                                }
                            }
                        }
                    } else {
                        // Step 1 — exact Image 3 Time Picker (Wheel | Clock | Keyboard)
                        Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 18.dp)) {
                            Row(
                                Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Text(
                                    Lang.t("Schedule message"),
                                    color = Color.White,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Medium,
                                )
                                // 3-mode pill bar: Wheel | Clock | Keyboard
                                Row(
                                    Modifier
                                        .clip(RoundedCornerShape(18.dp))
                                        .background(DrumBg)
                                        .padding(2.dp),
                                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                                ) {
                                    listOf(
                                        0 to Icons.Filled.ViewCarousel,
                                        1 to Icons.Filled.AccessTime,
                                        2 to Icons.Filled.Keyboard,
                                    ).forEach { (id, ico) ->
                                        val active = timeMode == id
                                        Box(
                                            Modifier
                                                .clip(RoundedCornerShape(14.dp))
                                                .background(if (active) Color(0xFF3E4046) else Color.Transparent)
                                                .clickable { timeMode = id }
                                                .padding(horizontal = 10.dp, vertical = 6.dp),
                                            contentAlignment = Alignment.Center,
                                        ) {
                                            AyxIcon(ico, null, tint = if (active) Color.White else Color.White.copy(alpha = 0.65f), modifier = Modifier.size(18.dp))
                                        }
                                    }
                                }
                            }

                            Spacer(Modifier.height(18.dp))

                            when (timeMode) {
                                0 -> Row(
                                    Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.Center,
                                ) {
                                    val hours = remember { (1..12).map { "%02d".format(it) } }
                                    val minutes = remember { (0..59).map { "%02d".format(it) } }
                                    ScheduleWheelDrum(
                                        items = hours,
                                        selectedIdx = (selHour12 - 1).coerceIn(0, 11),
                                        onSelectIdx = { selHour12 = it + 1 },
                                        modifier = Modifier.weight(1f),
                                    )
                                    Text(":", color = Color.White.copy(alpha = 0.8f), fontSize = 28.sp, fontWeight = FontWeight.Medium, modifier = Modifier.padding(horizontal = 8.dp))
                                    ScheduleWheelDrum(
                                        items = minutes,
                                        selectedIdx = selMinute.coerceIn(0, 59),
                                        onSelectIdx = { selMinute = it },
                                        modifier = Modifier.weight(1f),
                                    )
                                    Spacer(Modifier.width(12.dp))
                                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                        AmPmPill("am", !selPm) { selPm = false }
                                        AmPmPill("pm", selPm) { selPm = true }
                                    }
                                }
                                1 -> ClockDialTimePicker(
                                    hour12 = selHour12,
                                    minute = selMinute,
                                    isPm = selPm,
                                    onHourChange = { selHour12 = it },
                                    onMinuteChange = { selMinute = it },
                                    onPmChange = { selPm = it },
                                )
                                else -> KeyboardTimePicker(
                                    hour12 = selHour12,
                                    minute = selMinute,
                                    isPm = selPm,
                                    onHourChange = { selHour12 = it },
                                    onMinuteChange = { selMinute = it },
                                    onPmChange = { selPm = it },
                                )
                            }

                            Spacer(Modifier.height(20.dp))
                            Row(
                                Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.End,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                TextButton(onClick = { step = 0 }) {
                                    Text(Lang.t("Back"), color = Color.White, fontWeight = FontWeight.Medium, fontSize = 14.sp)
                                }
                                Spacer(Modifier.width(10.dp))
                                Button(
                                    onClick = {
                                        val chosen = buildResultCal()
                                        if (minFutureMs >= 0L && chosen.timeInMillis <= System.currentTimeMillis() + minFutureMs) {
                                            AyxToast.show(ctx, Lang.t("Pick a future date and time"), android.widget.Toast.LENGTH_LONG)
                                        } else {
                                            onConfirm(chosen)
                                        }
                                    },
                                    shape = RoundedCornerShape(24.dp),
                                    contentPadding = PaddingValues(horizontal = 20.dp, vertical = 12.dp),
                                    colors = ButtonDefaults.buttonColors(containerColor = Color.White, contentColor = Color(0xFF111214)),
                                ) {
                                    Text(sendLabel, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AmPmPill(label: String, selected: Boolean, onClick: () -> Unit) {
    Box(
        Modifier
            .width(64.dp)
            .height(54.dp)
            .clip(RoundedCornerShape(18.dp))
            .background(if (selected) Color.White else DrumBg)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            label,
            color = if (selected) Color(0xFF111214) else Color.White.copy(alpha = 0.85f),
            fontSize = 15.sp,
            fontWeight = FontWeight.SemiBold,
        )
    }
}

@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
private fun ScheduleWheelDrum(
    items: List<String>,
    selectedIdx: Int,
    onSelectIdx: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val itemH = 48.dp
    val listState = rememberLazyListState(initialFirstVisibleItemIndex = selectedIdx.coerceIn(0, items.lastIndex))
    val fling = rememberSnapFlingBehavior(lazyListState = listState)
    val haptics = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()

    LaunchedEffect(selectedIdx) {
        if (!listState.isScrollInProgress && listState.firstVisibleItemIndex != selectedIdx) {
            runCatching { listState.animateScrollToItem(selectedIdx.coerceIn(0, items.lastIndex)) }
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

    Box(
        modifier
            .height(144.dp)
            .clip(RoundedCornerShape(22.dp))
            .background(DrumBg),
        contentAlignment = Alignment.Center,
    ) {
        LazyColumn(
            state = listState,
            flingBehavior = fling,
            contentPadding = PaddingValues(vertical = 48.dp),
            modifier = Modifier.fillMaxSize(),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            items(items.size) { idx ->
                val dist = abs(idx - centeredIdx)
                val isFocus = dist == 0
                Box(
                    Modifier
                        .fillMaxWidth()
                        .height(itemH)
                        .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {
                            scope.launch { listState.animateScrollToItem(idx) }
                            onSelectIdx(idx)
                        }
                        .graphicsLayer {
                            alpha = when (dist) {
                                0 -> 1f
                                1 -> 0.50f
                                else -> 0.18f
                            }
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        items[idx],
                        color = Color.White,
                        fontSize = if (isFocus) 38.sp else 28.sp,
                        fontWeight = if (isFocus) FontWeight.Normal else FontWeight.Light,
                    )
                }
            }
        }
    }
}

@Composable
private fun ClockDialTimePicker(
    hour12: Int,
    minute: Int,
    isPm: Boolean,
    onHourChange: (Int) -> Unit,
    onMinuteChange: (Int) -> Unit,
    onPmChange: (Boolean) -> Unit,
) {
    var pickingHour by remember { mutableStateOf(true) }
    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Box(
                Modifier.clip(RoundedCornerShape(14.dp)).background(if (pickingHour) Color.White else DrumBg).clickable { pickingHour = true }.padding(horizontal = 14.dp, vertical = 8.dp),
            ) {
                Text("%02d".format(hour12), color = if (pickingHour) Color(0xFF111214) else Color.White, fontSize = 24.sp, fontWeight = FontWeight.SemiBold)
            }
            Text(":", color = Color.White, fontSize = 24.sp)
            Box(
                Modifier.clip(RoundedCornerShape(14.dp)).background(if (!pickingHour) Color.White else DrumBg).clickable { pickingHour = false }.padding(horizontal = 14.dp, vertical = 8.dp),
            ) {
                Text("%02d".format(minute), color = if (!pickingHour) Color(0xFF111214) else Color.White, fontSize = 24.sp, fontWeight = FontWeight.SemiBold)
            }
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("am", color = if (!isPm) Color.White else Color.White.copy(alpha = 0.45f), fontWeight = FontWeight.Bold, modifier = Modifier.clickable { onPmChange(false) }.padding(horizontal = 6.dp))
                Text("pm", color = if (isPm) Color.White else Color.White.copy(alpha = 0.45f), fontWeight = FontWeight.Bold, modifier = Modifier.clickable { onPmChange(true) }.padding(horizontal = 6.dp))
            }
        }
        Spacer(Modifier.height(12.dp))
        Box(
            Modifier
                .size(188.dp)
                .clip(CircleShape)
                .background(DrumBg)
                .pointerInput(pickingHour) {
                    detectTapGestures { offset ->
                        val cx = size.width / 2f
                        val cy = size.height / 2f
                        var deg = Math.toDegrees(atan2((offset.y - cy).toDouble(), (offset.x - cx).toDouble())) + 90.0
                        if (deg < 0) deg += 360.0
                        if (pickingHour) {
                            val h = (deg / 30.0).roundToInt().let { if (it == 0 || it == 12) 12 else it }
                            onHourChange(h)
                            pickingHour = false
                        } else {
                            onMinuteChange(((deg / 6.0).roundToInt()) % 60)
                        }
                    }
                },
            contentAlignment = Alignment.Center,
        ) {
            Canvas(Modifier.fillMaxSize().padding(18.dp)) {
                val r = size.minDimension / 2f
                val cx = size.width / 2f
                val cy = size.height / 2f
                val selDeg = if (pickingHour) (hour12 % 12) * 30.0 - 90.0 else minute * 6.0 - 90.0
                val tx = cx + (cos(Math.toRadians(selDeg)) * (r - 14f)).toFloat()
                val ty = cy + (sin(Math.toRadians(selDeg)) * (r - 14f)).toFloat()
                drawLine(Color.White, Offset(cx, cy), Offset(tx, ty), strokeWidth = 4f)
                drawCircle(Color.White, radius = 18f, center = Offset(tx, ty))
                drawCircle(Color.White, radius = 6f, center = Offset(cx, cy))
            }
            for (k in 1..12) {
                val ang = Math.toRadians(k * 30.0 - 90.0)
                val xOff = (cos(ang) * 72f).dp
                val yOff = (sin(ang) * 72f).dp
                val label = if (pickingHour) k.toString() else "%02d".format((k * 5) % 60)
                val isSel = if (pickingHour) k == hour12 else ((k * 5) % 60) == (minute / 5 * 5)
                Box(Modifier.offset(x = xOff, y = yOff)) {
                    Text(label, color = if (isSel) Color(0xFF111214) else Color.White.copy(alpha = 0.8f), fontSize = 12.sp, fontWeight = FontWeight.Medium)
                }
            }
        }
    }
}

@Composable
private fun KeyboardTimePicker(
    hour12: Int,
    minute: Int,
    isPm: Boolean,
    onHourChange: (Int) -> Unit,
    onMinuteChange: (Int) -> Unit,
    onPmChange: (Boolean) -> Unit,
) {
    var hText by remember(hour12) { mutableStateOf("%02d".format(hour12)) }
    var mText by remember(minute) { mutableStateOf("%02d".format(minute)) }
    Row(Modifier.fillMaxWidth().padding(vertical = 18.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center) {
        OutlinedTextField(
            value = hText,
            onValueChange = { next ->
                val d = next.filter { it.isDigit() }.take(2)
                hText = d
                d.toIntOrNull()?.let { if (it in 1..12) onHourChange(it) }
            },
            label = { Text("Hour") },
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            colors = OutlinedTextFieldDefaults.colors(focusedTextColor = Color.White, unfocusedTextColor = Color.White, focusedBorderColor = Color.White, unfocusedBorderColor = Color.White.copy(alpha = 0.3f)),
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier.width(86.dp),
        )
        Text(":", color = Color.White, fontSize = 26.sp, modifier = Modifier.padding(horizontal = 8.dp))
        OutlinedTextField(
            value = mText,
            onValueChange = { next ->
                val d = next.filter { it.isDigit() }.take(2)
                mText = d
                d.toIntOrNull()?.let { if (it in 0..59) onMinuteChange(it) }
            },
            label = { Text("Min") },
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            colors = OutlinedTextFieldDefaults.colors(focusedTextColor = Color.White, unfocusedTextColor = Color.White, focusedBorderColor = Color.White, unfocusedBorderColor = Color.White.copy(alpha = 0.3f)),
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier.width(86.dp),
        )
        Spacer(Modifier.width(12.dp))
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            AmPmPill("am", !isPm) { onPmChange(false) }
            AmPmPill("pm", isPm) { onPmChange(true) }
        }
    }
}

@Composable
private fun ScheduleCalendarGrid(
    displayYear: Int,
    displayMonth0: Int,
    selectedYear: Int,
    selectedMonth0: Int,
    selectedDay: Int,
    minFutureOnly: Boolean,
    onMonthShift: (Int) -> Unit,
    onSelectDay: (Int, Int, Int) -> Unit,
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
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Row(
                Modifier.clip(RoundedCornerShape(10.dp)).clickable { onMonthShift(1) }.padding(vertical = 4.dp, horizontal = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(monthTitle, color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Medium)
                AyxIcon(Icons.Filled.ArrowDropDown, null, tint = Color.White.copy(alpha = 0.8f), modifier = Modifier.size(18.dp))
            }
            Spacer(Modifier.weight(1f))
            Box(Modifier.size(34.dp).clip(CircleShape).clickable { onMonthShift(-1) }, contentAlignment = Alignment.Center) {
                AyxIcon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, "prev", tint = Color.White, modifier = Modifier.size(20.dp))
            }
            Box(Modifier.size(34.dp).clip(CircleShape).clickable { onMonthShift(1) }, contentAlignment = Alignment.Center) {
                AyxIcon(Icons.AutoMirrored.Filled.KeyboardArrowRight, "next", tint = Color.White, modifier = Modifier.size(20.dp))
            }
        }
        Spacer(Modifier.height(10.dp))
        Row(Modifier.fillMaxWidth()) {
            listOf("S", "M", "T", "W", "T", "F", "S").forEach { d ->
                Text(d, color = Color.White.copy(alpha = 0.72f), fontSize = 12.sp, fontWeight = FontWeight.Medium, textAlign = TextAlign.Center, modifier = Modifier.weight(1f))
            }
        }
        Spacer(Modifier.height(6.dp))
        val totalCells = ((firstDowOffset + daysInMonth + 6) / 7) * 7
        val rowsCount = totalCells / 7
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            for (r in 0 until rowsCount) {
                Row(Modifier.fillMaxWidth()) {
                    for (c in 0 until 7) {
                        val dayNum = (r * 7 + c) - firstDowOffset + 1
                        if (dayNum < 1 || dayNum > daysInMonth) {
                            Spacer(Modifier.weight(1f).aspectRatio(1f))
                        } else {
                            val isSel = displayYear == selectedYear && displayMonth0 == selectedMonth0 && dayNum == selectedDay
                            val isToday = displayYear == tY && displayMonth0 == tM && dayNum == tD
                            val isPast = minFutureOnly && (displayYear < tY || (displayYear == tY && displayMonth0 < tM) || (displayYear == tY && displayMonth0 == tM && dayNum < tD))
                            Box(
                                Modifier
                                    .weight(1f)
                                    .aspectRatio(1f)
                                    .padding(2.dp)
                                    .clip(CircleShape)
                                    .background(if (isSel) Color.White else Color.Transparent)
                                    .then(if (isToday && !isSel) Modifier.border(1.2.dp, Color.White, CircleShape) else Modifier)
                                    .clickable(enabled = !isPast) { onSelectDay(displayYear, displayMonth0, dayNum) },
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    dayNum.toString(),
                                    color = when {
                                        isSel -> Color(0xFF111214)
                                        isPast -> Color.White.copy(alpha = 0.25f)
                                        else -> Color.White
                                    },
                                    fontSize = 13.sp,
                                    fontWeight = if (isSel || isToday) FontWeight.SemiBold else FontWeight.Normal,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
