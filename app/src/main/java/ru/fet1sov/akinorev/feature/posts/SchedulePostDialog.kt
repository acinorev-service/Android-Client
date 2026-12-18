package ru.fet1sov.akinorev.feature.posts

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.SelectableDates
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import ru.fet1sov.akinorev.R
import ru.fet1sov.akinorev.ui.format.formatScheduledAt
import ru.fet1sov.akinorev.ui.icons.AppIcon
import ru.fet1sov.akinorev.ui.icons.AppIconKind
import ru.fet1sov.akinorev.ui.navigation.navigationPalette
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZoneOffset
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SchedulePostDialog(
    initialMillis: Long?,
    onApply: (Long) -> Unit,
    onReset: () -> Unit,
    onDismiss: () -> Unit,
) {
    val palette = navigationPalette()
    var isTimeStep by rememberSaveable { mutableStateOf(false) }
    val zone = remember { ZoneId.systemDefault() }
    val today = remember { LocalDate.now(zone) }
    val todayStartUtc = remember(today) {
        today.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
    }
    val defaultMoment = remember(initialMillis) {
        if (initialMillis != null) {
            Instant.ofEpochMilli(initialMillis).atZone(zone).toLocalDateTime()
        } else {
            LocalDateTime.now(zone)
                .plusHours(1)
                .withMinute(0)
                .withSecond(0)
                .withNano(0)
        }
    }
    val dateState = rememberDatePickerState(
        initialSelectedDateMillis = defaultMoment
            .toLocalDate()
            .atStartOfDay(ZoneOffset.UTC)
            .toInstant()
            .toEpochMilli(),
        selectableDates = remember(todayStartUtc, today.year) {
            object : SelectableDates {
                override fun isSelectableDate(utcTimeMillis: Long): Boolean = utcTimeMillis >= todayStartUtc

                override fun isSelectableYear(year: Int): Boolean = year >= today.year
            }
        },
    )
    val timeState = rememberTimePickerState(
        initialHour = defaultMoment.hour,
        initialMinute = defaultMoment.minute,
        is24Hour = true,
    )

    val selectedDateTimeMillis = dateState.selectedDateMillis?.let { dateMillis ->
        val date = Instant.ofEpochMilli(dateMillis).atZone(ZoneOffset.UTC).toLocalDate()
        LocalDateTime.of(date, LocalTime.of(timeState.hour, timeState.minute))
            .atZone(zone)
            .toInstant()
            .toEpochMilli()
    }
    val preview = remember(selectedDateTimeMillis) {
        formatScheduledAt(selectedDateTimeMillis, Locale.getDefault())
    }

    Dialog(
        onDismissRequest = {
            if (isTimeStep) {
                isTimeStep = false
            } else {
                onDismiss()
            }
        },
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(20.dp),
            contentAlignment = Alignment.Center,
        ) {
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = palette.bar,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 720.dp)
                        .verticalScroll(rememberScrollState())
                        .padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = stringResource(R.string.community_posts_schedule_title),
                            color = palette.textPrimary,
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.weight(1f),
                        )
                        Surface(
                            onClick = onDismiss,
                            shape = CircleShape,
                            color = Color.Transparent,
                        ) {
                            Box(
                                modifier = Modifier.size(32.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                AppIcon(
                                    kind = AppIconKind.Close,
                                    tint = palette.textPrimary,
                                    contentDescription = null,
                                    size = 18.dp,
                                )
                            }
                        }
                    }

                    Text(
                        text = stringResource(
                            R.string.community_posts_schedule_step,
                            if (isTimeStep) 2 else 1,
                        ) + " · " + stringResource(
                            if (isTimeStep) {
                                R.string.community_posts_schedule_time
                            } else {
                                R.string.community_posts_schedule_date
                            },
                        ),
                        color = palette.textMuted,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium,
                    )

                    if (!isTimeStep) {
                        DatePicker(
                            state = dateState,
                            title = null,
                            headline = null,
                            showModeToggle = false,
                            colors = DatePickerDefaults.colors(
                                containerColor = palette.bar,
                                titleContentColor = palette.textPrimary,
                                headlineContentColor = palette.textPrimary,
                                weekdayContentColor = palette.textMuted,
                                subheadContentColor = palette.textPrimary,
                                navigationContentColor = palette.textPrimary,
                                yearContentColor = palette.textPrimary,
                                currentYearContentColor = palette.accent,
                                selectedYearContentColor = palette.bar,
                                selectedYearContainerColor = palette.idleContent,
                                dayContentColor = palette.textPrimary,
                                disabledDayContentColor = palette.textMuted.copy(alpha = 0.35f),
                                selectedDayContentColor = palette.bar,
                                disabledSelectedDayContentColor = palette.textMuted,
                                selectedDayContainerColor = palette.idleContent,
                                disabledSelectedDayContainerColor = palette.barBorder,
                                todayContentColor = palette.accent,
                                todayDateBorderColor = palette.accent,
                                dayInSelectionRangeContentColor = palette.bar,
                                dayInSelectionRangeContainerColor = palette.idleContent,
                            ),
                        )
                    } else {
                        Box(
                            modifier = Modifier.fillMaxWidth(),
                            contentAlignment = Alignment.Center,
                        ) {
                            TimePicker(state = timeState)
                        }

                        Text(
                            text = preview,
                            color = palette.textMuted,
                            fontSize = 13.sp,
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        if (!isTimeStep) {
                            DialogButton(
                                text = stringResource(R.string.community_posts_schedule_reset),
                                primary = false,
                                onClick = onReset,
                            )
                            Spacer(modifier = Modifier.size(8.dp))
                            DialogButton(
                                text = stringResource(R.string.community_posts_schedule_next),
                                primary = true,
                                enabled = dateState.selectedDateMillis != null,
                                onClick = { isTimeStep = true },
                            )
                        } else {
                            DialogButton(
                                text = stringResource(R.string.community_posts_schedule_back),
                                primary = false,
                                onClick = { isTimeStep = false },
                            )
                            Spacer(modifier = Modifier.size(8.dp))
                            DialogButton(
                                text = stringResource(R.string.community_posts_schedule_apply),
                                primary = true,
                                enabled = selectedDateTimeMillis != null,
                                onClick = {
                                    selectedDateTimeMillis?.let(onApply)
                                },
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DialogButton(
    text: String,
    primary: Boolean,
    onClick: () -> Unit,
    enabled: Boolean = true,
) {
    val palette = navigationPalette()
    Surface(
        onClick = onClick,
        enabled = enabled,
        shape = RoundedCornerShape(10.dp),
        color = if (primary) palette.idleContent else Color.Transparent,
    ) {
        Text(
            text = text,
            color = if (primary) palette.bar else palette.textPrimary,
            fontSize = 13.sp,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
        )
    }
}
