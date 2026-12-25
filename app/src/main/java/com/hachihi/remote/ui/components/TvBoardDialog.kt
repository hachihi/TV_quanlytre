package com.hachihi.remote.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CastConnected
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.MenuBook
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.hachihi.remote.data.TvBoardEvent
import com.hachihi.remote.scheduling.FriendlyAppAndTimetable
import com.hachihi.remote.ui.theme.CozyMilkWhite
import com.hachihi.remote.ui.theme.CozyOutline
import com.hachihi.remote.ui.theme.CozyWarmCream
import com.hachihi.remote.ui.theme.SageGreen
import com.hachihi.remote.ui.theme.SageGreenSoft
import com.hachihi.remote.ui.theme.SoftHoney
import com.hachihi.remote.ui.theme.SoftHoneySoft
import com.hachihi.remote.ui.theme.SoftHoneyText
import com.hachihi.remote.ui.theme.SoftIndigoMid
import com.hachihi.remote.ui.theme.SoftIndigoTop
import com.hachihi.remote.ui.theme.TextEspresso
import com.hachihi.remote.ui.theme.TextTaupe
import com.hachihi.remote.ui.theme.WarmApricot
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

/**
 * Full-screen cozy TV preview board for quick family messages or weekly school timetable.
 * Replaces harsh dark-green/crimson screens with warm cream, sage green, and soft honey.
 */
@Composable
fun TvBoardDialog(
    event: TvBoardEvent,
    onDismiss: () -> Unit
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            dismissOnBackPress = true,
            dismissOnClickOutside = true
        )
    ) {
        if (event.isTimetableBoard) {
            TimetableBoardBody(event = event, onDismiss = onDismiss)
        } else {
            QuickMessageBoardBody(event = event, onDismiss = onDismiss)
        }
    }
}

@Composable
private fun QuickMessageBoardBody(
    event: TvBoardEvent,
    onDismiss: () -> Unit
) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    0f to SoftIndigoTop,
                    0.35f to SoftIndigoMid,
                    1f to CozyWarmCream
                )
            )
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .padding(20.dp)
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .widthIn(max = 520.dp)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
        ) {
            Surface(
                color = CozyMilkWhite.copy(alpha = 0.97f),
                shape = RoundedCornerShape(28.dp),
                shadowElevation = 8.dp,
                border = BorderStroke(2.dp, Color.White),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                    modifier = Modifier.padding(24.dp)
                ) {
                    Surface(
                        color = SoftHoneySoft,
                        shape = RoundedCornerShape(999.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
                        ) {
                            Icon(Icons.Rounded.AutoAwesome, contentDescription = null, tint = SoftHoneyText, modifier = Modifier.size(18.dp))
                            Text(
                                "Lời nhắn yêu thương",
                                style = MaterialTheme.typography.labelLarge,
                                color = SoftHoneyText,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }

                    Text(
                        text = event.title,
                        style = MaterialTheme.typography.headlineSmall,
                        color = TextEspresso,
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center
                    )

                    Text(
                        text = event.message,
                        style = MaterialTheme.typography.headlineMedium.copy(fontSize = 24.sp, lineHeight = 32.sp),
                        color = TextEspresso,
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center
                    )

                    if (event.watchedSummary.isNotBlank()) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            LinearProgressIndicator(
                                progress = { event.progressFraction.coerceIn(0f, 1f) },
                                color = if (event.progressFraction >= 0.85f) SoftHoney else SageGreen,
                                trackColor = CozyOutline,
                                strokeCap = StrokeCap.Round,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(14.dp)
                                    .clip(RoundedCornerShape(999.dp))
                            )
                            Text(
                                text = event.watchedSummary,
                                style = MaterialTheme.typography.bodySmall,
                                color = TextTaupe,
                                fontWeight = FontWeight.Medium
                            )
                        }
                    }

                    if (event.timetableSubjects.isNotBlank()) {
                        Surface(
                            color = SageGreenSoft,
                            shape = RoundedCornerShape(18.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                modifier = Modifier.padding(14.dp)
                            ) {
                                Icon(Icons.Rounded.MenuBook, contentDescription = null, tint = Color(0xFF235227), modifier = Modifier.size(22.dp))
                                Column {
                                    Text(
                                        event.timetableTitle.ifBlank { "Lịch học sắp tới" },
                                        style = MaterialTheme.typography.labelLarge,
                                        color = Color(0xFF235227),
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        event.timetableSubjects,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = TextEspresso
                                    )
                                }
                            }
                        }
                    }

                    if (event.castNote.isNotBlank()) {
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                            ) {
                                Icon(Icons.Rounded.CastConnected, contentDescription = null, tint = TextTaupe, modifier = Modifier.size(16.dp))
                                Text(event.castNote, style = MaterialTheme.typography.labelMedium, color = TextTaupe)
                            }
                        }
                    }

                    Spacer(Modifier.height(4.dp))

                    Button(
                        onClick = onDismiss,
                        shape = RoundedCornerShape(16.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = WarmApricot, contentColor = TextEspresso),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp)
                            .testTag("tv_board_close_button")
                    ) {
                        Icon(Icons.Rounded.Close, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Đóng lời nhắn", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

@Composable
private fun TimetableBoardBody(
    event: TvBoardEvent,
    onDismiss: () -> Unit
) {
    val now = remember { Date() }
    val timeStr = remember(now) { SimpleDateFormat("HH:mm", Locale.US).format(now) }
    val dateStr = remember(now) { SimpleDateFormat("dd/MM/yyyy", Locale.US).format(now) }
    val todayIdx = remember { (Calendar.getInstance().get(Calendar.DAY_OF_WEEK) + 5) % 7 }

    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .fillMaxSize()
            .background(CozyWarmCream)
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .padding(16.dp)
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(14.dp),
            modifier = Modifier
                .widthIn(max = 680.dp)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
        ) {
            // Cozy clock & daily quota header (replaces harsh dark-green TV panel)
            Surface(
                color = SageGreenSoft,
                shape = RoundedCornerShape(24.dp),
                border = BorderStroke(1.5.dp, SageGreen.copy(alpha = 0.45f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                    modifier = Modifier.padding(18.dp)
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Bảng của ${event.childName}",
                            style = MaterialTheme.typography.titleMedium,
                            color = Color(0xFF235227),
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "${FriendlyAppAndTimetable.dayName(todayIdx)}, $dateStr",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextEspresso.copy(alpha = 0.78f)
                        )
                        if (event.watchedSummary.isNotBlank()) {
                            Spacer(Modifier.height(8.dp))
                            LinearProgressIndicator(
                                progress = { event.progressFraction.coerceIn(0f, 1f) },
                                color = if (event.progressFraction >= 0.85f) SoftHoney else SageGreen,
                                trackColor = CozyMilkWhite,
                                strokeCap = StrokeCap.Round,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(10.dp)
                                    .clip(RoundedCornerShape(999.dp))
                            )
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = event.watchedSummary,
                                style = MaterialTheme.typography.labelSmall,
                                color = TextEspresso
                            )
                        }
                    }

                    Surface(
                        color = CozyMilkWhite,
                        shape = RoundedCornerShape(20.dp)
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)
                        ) {
                            Icon(Icons.Rounded.Schedule, contentDescription = null, tint = WarmApricot, modifier = Modifier.size(18.dp))
                            Text(
                                text = timeStr,
                                style = MaterialTheme.typography.headlineLarge.copy(fontSize = 30.sp),
                                color = TextEspresso,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }

            // Timetable rows (T2..T7)
            Surface(
                color = CozyMilkWhite,
                shape = RoundedCornerShape(24.dp),
                border = BorderStroke(1.dp, CozyOutline),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.padding(16.dp)
                ) {
                    Text(
                        text = "Thời khóa biểu trong tuần",
                        style = MaterialTheme.typography.titleMedium,
                        color = TextEspresso,
                        fontWeight = FontWeight.Bold
                    )
                    (0..5).forEach { idx ->
                        val isToday = idx == todayIdx
                        val subjects = event.timetableMap[idx]?.trim().orEmpty()
                        Surface(
                            color = if (isToday) SoftHoneySoft else MaterialTheme.colorScheme.surfaceVariant,
                            shape = RoundedCornerShape(16.dp),
                            border = if (isToday) BorderStroke(1.5.dp, SoftHoney) else null,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp)
                            ) {
                                Surface(
                                    color = if (isToday) SoftHoney else CozyMilkWhite,
                                    shape = CircleShape,
                                    modifier = Modifier.size(40.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Text(
                                            FriendlyAppAndTimetable.SHORT_DAY_LABELS[idx],
                                            style = MaterialTheme.typography.labelMedium,
                                            color = TextEspresso,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        FriendlyAppAndTimetable.dayName(idx) + if (isToday) " · Hôm nay" else "",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = if (isToday) SoftHoneyText else TextTaupe,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        subjects.ifBlank { "Chưa nhập môn học" },
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = if (subjects.isBlank()) TextTaupe else TextEspresso
                                    )
                                }
                            }
                        }
                    }
                }
            }

            if (event.castNote.isNotBlank()) {
                Text(
                    text = event.castNote,
                    style = MaterialTheme.typography.bodySmall,
                    color = TextTaupe,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth()
                )
            }

            Button(
                onClick = onDismiss,
                shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.buttonColors(containerColor = WarmApricot, contentColor = TextEspresso),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("tv_board_close_button")
            ) {
                Icon(Icons.Rounded.Close, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("Đóng bảng Thời khóa biểu", fontWeight = FontWeight.Bold)
            }
        }
    }
}
