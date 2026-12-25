package com.coderustlers.stillword

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
internal fun LockedSocialApps() {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
        listOf("Instagram", "Facebook", "TikTok").forEach { name ->
            Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                Box(Modifier.size(80.dp).semantics { contentDescription = "$name, locked" }) {
                    Canvas(Modifier.fillMaxSize().shadow(10.dp, RoundedCornerShape(22.dp))
                        .clip(RoundedCornerShape(22.dp))) {
                        withTransform({ scale(size.width / 100, size.height / 100, Offset.Zero) }) {
                            when (name) {
                                "Instagram" -> {
                                    drawRect(Brush.linearGradient(listOf(Color(0xFF5B37B7), Color(0xFFB53391), Color(0xFFEF6651), Color(0xFFF6C35A)), Offset.Zero, Offset(100f, 110f)), size = Size(100f, 100f))
                                    drawRoundRect(Color.White, Offset(20f, 20f), Size(60f, 60f), CornerRadius(18f), style = Stroke(5f))
                                    drawCircle(Color.White, 15f, Offset(50f, 50f), style = Stroke(5f))
                                    drawCircle(Color.White, 4f, Offset(68f, 32f))
                                }
                                "Facebook" -> {
                                    drawRect(Brush.verticalGradient(listOf(Color(0xFF3979D6), Color(0xFF2350A4)), endY = 100f), size = Size(100f, 100f))
                                    val mark = Path().apply {
                                        moveTo(57f, 100f); lineTo(41f, 100f); lineTo(41f, 57f)
                                        lineTo(29f, 57f); lineTo(29f, 42f); lineTo(41f, 42f); lineTo(41f, 32f)
                                        cubicTo(41f, 14f, 51f, 10f, 69f, 12f)
                                        lineTo(69f, 26f); lineTo(61f, 26f); cubicTo(57f, 26f, 57f, 28f, 57f, 33f)
                                        lineTo(57f, 42f); lineTo(71f, 42f); lineTo(69f, 57f); lineTo(57f, 57f); close()
                                    }
                                    drawPath(mark, Color.White)
                                }
                                else -> {
                                    drawRect(Color(0xFF121214), size = Size(100f, 100f))
                                    val note = Path().apply {
                                        moveTo(53f, 18f); lineTo(66f, 18f)
                                        cubicTo(67f, 30f, 72f, 34f, 83f, 35f); lineTo(83f, 48f)
                                        cubicTo(76f, 48f, 70f, 46f, 66f, 42f); lineTo(66f, 65f)
                                        cubicTo(66f, 92f, 24f, 94f, 24f, 67f)
                                        cubicTo(24f, 51f, 38f, 44f, 48f, 48f); lineTo(48f, 61f)
                                        cubicTo(35f, 56f, 32f, 74f, 44f, 75f)
                                        cubicTo(51f, 76f, 53f, 71f, 53f, 65f); close()
                                    }
                                    withTransform({ translate(-3f, -1f) }) { drawPath(note, Color(0xFF35D6D9)) }
                                    withTransform({ translate(3f, 2f) }) { drawPath(note, Color(0xFFFF507C)) }
                                    drawPath(note, Color.White)
                                }
                            }
                            drawRect(Color.Black.copy(alpha = .12f), size = Size(100f, 100f))
                        }
                    }
                    Canvas(Modifier.align(Alignment.BottomEnd).offset(x = 5.dp, y = 5.dp).size(30.dp)
                        .shadow(3.dp, CircleShape).background(Color(0xFFFFF7EC), CircleShape).padding(7.dp)) {
                        val line = 2.dp.toPx()
                        drawRoundRect(Color(0xFF793C1B), Offset(size.width * .22f, 0f), Size(size.width * .56f, size.height * .65f), CornerRadius(size.width * .28f), style = Stroke(line))
                        drawRoundRect(Color(0xFF793C1B), Offset(0f, size.height * .4f), Size(size.width, size.height * .6f), CornerRadius(2.dp.toPx()))
                        drawCircle(Color.White, 1.dp.toPx(), Offset(size.width / 2, size.height * .7f))
                    }
                }
                Text(name, fontSize = 12.sp, color = Color(0xFF877C73), modifier = Modifier.padding(top = 17.dp))
            }
        }
    }
}
