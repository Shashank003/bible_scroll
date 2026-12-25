package com.coderustlers.stillword

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp

internal enum class AppIcon { Home, Shorts, Sun, Leaf, Book, Back, Next, Down, Type, Check, Bookmark, Pencil, Settings, Search, Flame, ArrowRight }

/** One small, consistent outline icon set, without an additional icon dependency. */
@Composable
internal fun AppGlyph(icon: AppIcon, color: Color, modifier: Modifier = Modifier.size(24.dp)) {
    Canvas(modifier) {
        val s = size.minDimension / 24f
        fun point(x: Float, y: Float) = Offset(x * s, y * s)
        val stroke = Stroke(1.65f * s, cap = StrokeCap.Round, join = StrokeJoin.Round)
        fun line(vararg values: Float) {
            val p = Path().apply { moveTo(values[0] * s, values[1] * s)
                for (i in 2 until values.size step 2) lineTo(values[i] * s, values[i + 1] * s) }
            drawPath(p, color, style = stroke)
        }
        when (icon) {
            AppIcon.ArrowRight -> {line(4f,12f,20f,12f);line(14f,6f,20f,12f,14f,18f)}
            AppIcon.Search -> {drawCircle(color,6*s,point(10f,10f),style=stroke);line(15f,15f,21f,21f)}
            AppIcon.Settings -> {
                drawCircle(color,6.5f*s,point(12f,12f),style=stroke);drawCircle(color,2.5f*s,point(12f,12f),style=stroke)
                for(i in 0..7) {val a=i*Math.PI/4;drawLine(color,point(12+7*kotlin.math.cos(a).toFloat(),12+7*kotlin.math.sin(a).toFloat()),point(12+9*kotlin.math.cos(a).toFloat(),12+9*kotlin.math.sin(a).toFloat()),2.5f*s,StrokeCap.Round)}
            }
            AppIcon.Flame -> {val p=Path().apply {moveTo(12*s,2*s);cubicTo(17*s,8*s,22*s,12*s,18*s,19*s);cubicTo(15*s,24*s,4*s,22*s,5*s,14*s);cubicTo(5*s,10*s,9*s,8*s,9*s,5*s);lineTo(10*s,12*s);cubicTo(14*s,10*s,14*s,6*s,12*s,2*s)};drawPath(p,color)}
            AppIcon.Bookmark -> line(6f,3f,18f,3f,18f,21f,12f,17f,6f,21f,6f,3f)
            AppIcon.Pencil -> { line(4f,16f,16f,4f,20f,8f,8f,20f,4f,20f,4f,16f); line(13f,7f,17f,11f) }
            AppIcon.Home -> { line(3f, 10f, 12f, 3f, 21f, 10f); line(5f, 9f, 5f, 21f, 10f, 21f, 10f, 15f, 14f, 15f, 14f, 21f, 19f, 21f, 19f, 9f) }
            AppIcon.Shorts -> { drawRoundRect(color, point(3f, 5f), Size(18*s, 14*s), CornerRadius(3*s), style = stroke); line(10f, 9f, 15f, 12f, 10f, 15f, 10f, 9f) }
            AppIcon.Book -> {
                val p = Path().apply { moveTo(12*s, 6*s); cubicTo(8*s, 3*s, 4*s, 4*s, 3*s, 5*s)
                    lineTo(3*s, 20*s); cubicTo(7*s, 18*s, 9*s, 19*s, 12*s, 21*s)
                    cubicTo(15*s, 19*s, 18*s, 18*s, 21*s, 20*s); lineTo(21*s, 5*s)
                    cubicTo(18*s, 3*s, 15*s, 4*s, 12*s, 6*s); lineTo(12*s, 21*s) }
                drawPath(p, color, style = stroke)
            }
            AppIcon.Sun -> { drawCircle(color, 4*s, point(12f,12f), style=stroke)
                for (i in 0..7) { val a=i*Math.PI/4; drawLine(color, point(12+7*kotlin.math.cos(a).toFloat(),12+7*kotlin.math.sin(a).toFloat()),point(12+10*kotlin.math.cos(a).toFloat(),12+10*kotlin.math.sin(a).toFloat()),1.65f*s,StrokeCap.Round) } }
            AppIcon.Leaf -> { val p=Path().apply { moveTo(20*s, 5*s); cubicTo(9*s,0f,0f,8*s,7*s,16*s); cubicTo(14*s,24*s,23*s,16*s,20*s,5*s) }; drawPath(p,color,style=stroke); line(7f,16f,17f,9f); line(5f,21f,10f,15f) }
            AppIcon.Back -> line(14f,6f,8f,12f,14f,18f)
            AppIcon.Next -> line(10f,6f,16f,12f,10f,18f)
            AppIcon.Down -> line(6f,9f,12f,15f,18f,9f)
            AppIcon.Check -> line(5f,12f,10f,17f,19f,7f)
            AppIcon.Type -> { line(3f,18f,7f,6f,11f,18f); line(4f,14f,10f,14f); line(13f,7f,22f,7f); line(17.5f,7f,17.5f,18f) }
        }
    }
}
