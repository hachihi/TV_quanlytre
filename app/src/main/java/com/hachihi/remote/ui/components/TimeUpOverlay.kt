package com.hachihi.remote.ui.components

import androidx.compose.animation.core.EaseInOutSine
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.MenuBook
import androidx.compose.material.icons.rounded.SentimentVerySatisfied
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil3.compose.AsyncImage
import com.hachihi.remote.R
import com.hachihi.remote.data.PendingTimeUpEvent
import com.hachihi.remote.ui.theme.CozyMilkWhite
import com.hachihi.remote.ui.theme.CozyWarmCream
import com.hachihi.remote.ui.theme.SoftHoney
import com.hachihi.remote.ui.theme.SoftHoneySoft
import com.hachihi.remote.ui.theme.SoftIndigoMid
import com.hachihi.remote.ui.theme.SoftIndigoTop
import com.hachihi.remote.ui.theme.TextEspresso
import com.hachihi.remote.ui.theme.TextTaupe
import com.hachihi.remote.ui.theme.WarmApricot
import kotlin.math.cos
import kotlin.math.sin

/**
 * Starry bedtime "Hết giờ xem rồi!" screen matching the cozy pastel mockup:
 * - Soft indigo-lavender starry night sky fading smoothly into warm cream.
 * - Sleeping TV tucked under a patchwork quilt peeking over the rounded milk-white card.
 * - Soft honey badge for the next viewing slot.
 * - Prominent Warm Apricot "Cha mẹ mở khóa (PIN)" button with espresso text.
 */
@Composable
fun TimeUpOverlay(
    event: PendingTimeUpEvent,
    onDismiss: () -> Unit,
    onRequestExtend: () -> Unit
) {
    val infiniteTransition = rememberInfiniteTransition(label = "tv_cozy_nap")
    val floatOffset by infiniteTransition.animateFloat(
        initialValue = -5f,
        targetValue = 5f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2800, easing = EaseInOutSine),
            repeatMode = RepeatMode.Reverse
        ),
        label = "float_dp"
    )
    val twinkle by infiniteTransition.animateFloat(
        initialValue = 0.55f,
        targetValue = 1.0f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1900, easing = EaseInOutSine),
            repeatMode = RepeatMode.Reverse
        ),
        label = "twinkle"
    )

    val previewPainter = if (LocalInspectionMode.current) {
        painterResource(R.drawable.img_cozy_tv_nap_1798211746132)
    } else null

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            dismissOnBackPress = true,
            dismissOnClickOutside = false
        )
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        0.0f to SoftIndigoTop,
                        0.32f to SoftIndigoMid,
                        0.56f to Color(0xFFF3E9DF),
                        1.0f to CozyWarmCream
                    )
                )
        ) {
            // Dreamy crescent moon, twinkling stars and fluffy pastel clouds
            Canvas(modifier = Modifier.fillMaxSize()) {
                val w = size.width
                val h = size.height

                // Fluffy soft clouds across upper horizon
                val cloudColor = Color.White.copy(alpha = 0.28f)
                drawCircle(cloudColor, radius = w * 0.14f, center = Offset(w * 0.08f, h * 0.21f))
                drawCircle(cloudColor, radius = w * 0.11f, center = Offset(w * 0.20f, h * 0.22f))
                drawCircle(cloudColor, radius = w * 0.16f, center = Offset(w * 0.92f, h * 0.21f))
                drawCircle(cloudColor, radius = w * 0.11f, center = Offset(w * 0.78f, h * 0.23f))
                drawCircle(cloudColor.copy(alpha = 0.22f), radius = w * 0.10f, center = Offset(w * 0.34f, h * 0.11f))
                drawCircle(cloudColor.copy(alpha = 0.22f), radius = w * 0.08f, center = Offset(w * 0.42f, h * 0.12f))

                // Lower soft side clouds framing the card
                val lowCloud = CozyWarmCream.copy(alpha = 0.65f)
                drawCircle(lowCloud, radius = w * 0.18f, center = Offset(w * 0.02f, h * 0.35f))
                drawCircle(lowCloud, radius = w * 0.16f, center = Offset(w * 0.98f, h * 0.36f))

                // Crescent moon in upper right
                val moonCenter = Offset(w * 0.73f, h * 0.12f)
                val moonR = w * 0.085f
                drawCircle(color = SoftHoney.copy(alpha = 0.95f), radius = moonR, center = moonCenter)
                drawCircle(color = Color(0xFFFFE59E), radius = moonR * 0.86f, center = Offset(moonCenter.x - moonR * 0.06f, moonCenter.y - moonR * 0.04f))
                drawCircle(
                    color = Color(0xFF9EA6DA),
                    radius = moonR * 0.78f,
                    center = Offset(moonCenter.x - moonR * 0.38f, moonCenter.y - moonR * 0.12f)
                )

                // Twinkling stars
                val starPoints = listOf(
                    Triple(0.16f, 0.07f, 11f),
                    Triple(0.28f, 0.17f, 7f),
                    Triple(0.56f, 0.06f, 9f),
                    Triple(0.87f, 0.09f, 12f),
                    Triple(0.12f, 0.24f, 10f),
                    Triple(0.90f, 0.25f, 8f),
                    Triple(0.45f, 0.15f, 6f),
                    Triple(0.64f, 0.18f, 6f)
                )
                starPoints.forEachIndexed { idx, (fx, fy, r) ->
                    val alpha = if (idx % 2 == 0) twinkle else (1.4f - twinkle).coerceIn(0.45f, 1f)
                    val cx = w * fx
                    val cy = h * fy
                    val outer = r.dp.toPx() * 0.45f
                    val inner = outer * 0.42f
                    val path = Path().apply {
                        for (i in 0 until 8) {
                            val angle = Math.toRadians((i * 45 - 90).toDouble())
                            val rad = if (i % 2 == 0) outer else inner
                            val px = cx + (rad * cos(angle)).toFloat()
                            val py = cy + (rad * sin(angle)).toFloat()
                            if (i == 0) moveTo(px, py) else lineTo(px, py)
                        }
                        close()
                    }
                    drawPath(path, color = SoftHoney.copy(alpha = alpha))
                }
            }

            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Bottom,
                modifier = Modifier
                    .fillMaxSize()
                    .windowInsetsPadding(WindowInsets.safeDrawing)
                    .navigationBarsPadding()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 24.dp, vertical = 18.dp)
            ) {
                Spacer(Modifier.height(92.dp))

                Box(
                    contentAlignment = Alignment.TopCenter,
                    modifier = Modifier
                        .widthIn(max = 460.dp)
                        .fillMaxWidth()
                ) {
                    // Main rounded cream-white card
                    Surface(
                        color = CozyMilkWhite.copy(alpha = 0.96f),
                        shape = RoundedCornerShape(30.dp),
                        shadowElevation = 8.dp,
                        border = BorderStroke(2.dp, Color.White),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 128.dp)
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(start = 24.dp, end = 24.dp, top = 84.dp, bottom = 28.dp)
                        ) {
                            Text(
                                text = event.title,
                                style = MaterialTheme.typography.headlineLarge.copy(
                                    fontSize = 30.sp,
                                    lineHeight = 36.sp
                                ),
                                color = TextEspresso,
                                fontWeight = FontWeight.Bold,
                                textAlign = TextAlign.Center
                            )

                            Spacer(Modifier.height(12.dp))

                            Text(
                                text = event.message,
                                style = MaterialTheme.typography.bodyLarge.copy(
                                    fontSize = 16.sp,
                                    lineHeight = 24.sp
                                ),
                                color = TextEspresso.copy(alpha = 0.85f),
                                textAlign = TextAlign.Center
                            )

                            Spacer(Modifier.height(18.dp))

                            // Soft honey yellow next-slot pill badge
                            Surface(
                                color = SoftHoneySoft,
                                shape = RoundedCornerShape(16.dp),
                                border = BorderStroke(1.dp, SoftHoney.copy(alpha = 0.55f))
                            ) {
                                Text(
                                    text = event.nextSlotText,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = TextEspresso,
                                    fontWeight = FontWeight.Bold,
                                    textAlign = TextAlign.Center,
                                    modifier = Modifier.padding(horizontal = 18.dp, vertical = 10.dp)
                                )
                            }

                            if (event.timetableSubjects.isNotBlank()) {
                                Spacer(Modifier.height(12.dp))
                                Surface(
                                    color = com.hachihi.remote.ui.theme.SageGreenSoft,
                                    shape = RoundedCornerShape(16.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.MenuBook,
                                            contentDescription = null,
                                            tint = Color(0xFF235227),
                                            modifier = Modifier.size(20.dp)
                                        )
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = event.timetableTitle.ifBlank { "Chuẩn bị bài vở nhé" },
                                                style = MaterialTheme.typography.labelMedium,
                                                color = Color(0xFF235227),
                                                fontWeight = FontWeight.Bold
                                            )
                                            Text(
                                                text = event.timetableSubjects,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = TextEspresso
                                            )
                                        }
                                    }
                                }
                            }

                            if (event.tvStatusNote.isNotBlank()) {
                                Spacer(Modifier.height(10.dp))
                                Text(
                                    text = event.tvStatusNote,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = TextTaupe,
                                    textAlign = TextAlign.Center
                                )
                            }
                        }
                    }

                    // Sleeping TV illustration resting over the top edge of the card
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .offset(y = floatOffset.dp)
                            .size(width = 236.dp, height = 198.dp)
                            .clip(RoundedCornerShape(36.dp))
                    ) {
                        AsyncImage(
                            model = R.drawable.img_cozy_tv_nap_1798211746132,
                            contentDescription = stringResource(R.string.cd_sleeping_tv),
                            placeholder = previewPainter,
                            error = previewPainter,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .fillMaxSize()
                                .clip(RoundedCornerShape(36.dp))
                        )
                    }
                }

                Spacer(Modifier.height(22.dp))

                // Prominent Warm Apricot PIN unlock button matching mockup
                Button(
                    onClick = onRequestExtend,
                    shape = RoundedCornerShape(20.dp),
                    elevation = ButtonDefaults.buttonElevation(defaultElevation = 3.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = WarmApricot,
                        contentColor = TextEspresso
                    ),
                    modifier = Modifier
                        .widthIn(max = 460.dp)
                        .fillMaxWidth()
                        .height(58.dp)
                        .testTag("timeup_extend_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Lock,
                        contentDescription = null,
                        tint = TextEspresso,
                        modifier = Modifier.size(22.dp)
                    )
                    Spacer(Modifier.width(10.dp))
                    Text(
                        text = "Cha mẹ mở khóa (PIN)",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = TextEspresso
                    )
                }

                Spacer(Modifier.height(8.dp))

                // Subtle calm dismiss button for the child
                TextButton(
                    onClick = onDismiss,
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("timeup_dismiss_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.SentimentVerySatisfied,
                        contentDescription = null,
                        tint = TextTaupe,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = "Bé đi chơi đây!",
                        style = MaterialTheme.typography.labelLarge,
                        color = TextTaupe,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }
    }
}
