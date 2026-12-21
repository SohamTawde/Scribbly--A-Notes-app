package com.example.notes.ui.components

import androidx.compose.animation.*
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Check
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import kotlin.math.*

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.material.icons.outlined.Colorize
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.text.style.TextAlign

val DefaultSwatches = listOf(0xFF8149FF,0xFFFF9DCE,0xFFFFD742,0xFF7CDD78,0xFF58A4FF,0xFF513E8F).map { Color(it) }

@Composable
internal fun ColorDots(colors: List<Color>, selected: Color, pick: (Color) -> Unit) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
        colors.take(6).forEach { color ->
            val active = selected.toArgb() == color.toArgb()
            Box(Modifier.weight(1f).aspectRatio(1f).clickable { pick(color) }
                .padding(if (active) 0.dp else 3.dp)
                .border(if (active) 2.dp else 1.dp, if (active) Color.White else Color.Black.copy(alpha = .09f), CircleShape)
                .background(color, CircleShape), contentAlignment = Alignment.Center) {
                if (active) Icon(Icons.Default.Check, "Selected", tint = if (color.luminance() > .55f) Color.Black else Color.White)
            }
        }
    }
}

private val grid = listOf(
    "FFD6EB FFDCC5 FFF1B6 DFF6B1 B7F6DF BCEAFF D6D4FF E6C7FF",
    "FFAACA FFB680 FFE174 CFF07E 8DEFC6 86DAFF B3B4FF D598FF",
    "FF8785 FF9F51 FFDA43 ACE74F 5FE3AD 53C9FF 9191FF BD6FFF",
    "FF554E FF8A24 FFCC00 6BDC00 20CD96 189FFA 6763FF 7046F5",
    "C73731 EA7200 BBAA00 4AA535 109781 1177C3 4132CF 7226B8",
    "FFF9F3 D1CDCD B6B4B6 949395 727175 4B4950 37363F 19191B"
).map { row -> row.split(" ").map { Color(0xff000000L or it.toLong(16)) } }

@Composable
fun RingColorPickerCard(initialColor: Color, recent: List<Color>, onPick: (Color) -> Unit,
                        onDismiss: () -> Unit, sample: () -> Unit) {
    var ring by remember { mutableStateOf(false) }
    val hsv = remember { FloatArray(3).also { android.graphics.Color.colorToHSV(initialColor.toArgb(), it) } }
    var hue by remember { mutableFloatStateOf(hsv[0]) }
    var sat by remember { mutableFloatStateOf(hsv[1]) }
    var brightness by remember { mutableFloatStateOf(hsv[2]) }
    val color = Color.hsv(hue,sat,brightness)
    fun select(c: Color) {
        android.graphics.Color.colorToHSV(c.toArgb(), hsv)
        hue = hsv[0]
        sat = hsv[1]
        brightness = hsv[2]
        onPick(c)
    }
    Surface(Modifier.widthIn(max = 430.dp).fillMaxWidth(), shape = RoundedCornerShape(29.dp),
        color = MaterialTheme.colorScheme.background, shadowElevation = 12.dp,
        border = androidx.compose.foundation.BorderStroke(1.dp,MaterialTheme.colorScheme.onSurface.copy(alpha = .12f))) {
        Column(Modifier.verticalScroll(rememberScrollState()).padding(horizontal = 22.dp, vertical = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally) {
            Box(Modifier.fillMaxWidth(),contentAlignment = Alignment.Center) {
                Row(Modifier.fillMaxWidth(.7f).background(MaterialTheme.colorScheme.onSurface.copy(alpha = .07f), CircleShape)
                    .padding(2.dp)) {
                    listOf("Grid","Ring").forEachIndexed { i, name ->
                        val active = ring == (i == 1)
                        val bg by animateColorAsState(if (active) Color(0xFF7841FF) else Color.Transparent, label = "picker tab")
                        Box(Modifier.weight(1f).height(33.dp).clip(CircleShape).background(bg).clickable { ring = i == 1 },
                            contentAlignment = Alignment.Center) {
                            Text(name, color = if (active) Color.White else LocalContentColor.current, fontWeight = FontWeight.Bold)
                        }
                    }
                }
                IconButton(onDismiss,Modifier.align(Alignment.CenterEnd).size(36.dp)) { Icon(Icons.Default.Close,"Close palette") }
            }
            Spacer(Modifier.height(12.dp))
            AnimatedContent(ring, label = "palette") { wheel ->
                if (!wheel) Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    grid.forEach { row ->
                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            row.forEach { c ->
                                val active = c.toArgb() == color.toArgb()
                                val shape = RoundedCornerShape(7.dp)
                                Box(Modifier.weight(1f).aspectRatio(1.23f).shadow(if (active) 4.dp else 0.dp,shape)
                                    .clip(shape).background(c).border(if (active) 2.dp else 1.dp,if (active) Color.White else Color.Black.copy(alpha = .06f),shape)
                                    .clickable { select(c) }, contentAlignment = Alignment.Center) {
                                    if (active) Icon(Icons.Default.Check,"Selected",tint = if (c.luminance() > .5f) Color.Black else Color.White)
                                }
                            }
                        }
                    }
                    HorizontalDivider(Modifier.padding(vertical = 8.dp))
                    Box(Modifier.padding(horizontal = 22.dp)) { ColorDots((recent + DefaultSwatches).distinct(), color, ::select) }
                } else Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Canvas(Modifier.size(189.dp).pointerInput(Unit) {
                        awaitEachGesture {
                            val down = awaitFirstDown()
                            val mid = Offset(size.width / 2f,size.height / 2f)
                            val radius = mid.x
                            val outer = (down.position - mid).getDistance() >= radius * .77f
                            fun update(point: Offset) {
                                val d = point - mid
                                if (outer) hue = (270f - atan2(d.y,d.x) * 180f / PI.toFloat() + 360f) % 360f
                                else {
                                    sat = (.5f + d.x / (radius * 1.08f)).coerceIn(0f,1f)
                                    brightness = (.5f - d.y / (radius * 1.08f)).coerceIn(0f,1f)
                                }
                                onPick(Color.hsv(hue,sat,brightness))
                            }
                            update(down.position)
                            down.consume()
                            do {
                                val change = awaitPointerEvent().changes.firstOrNull { it.id == down.id } ?: break
                                change.consume()
                                update(change.position)
                            } while (change.pressed)
                        }
                    }) {
                        val r = size.width / 2
                        rotate(-90f) {
                            drawCircle(Brush.sweepGradient((0..6).map { Color.hsv((360f-it*60f)%360f,1f,1f) }),r*.89f,style = Stroke(r*.21f))
                        }
                        val edge = r*1.08f
                        val top = center - Offset(edge/2,edge/2)
                        drawRoundRect(Brush.horizontalGradient(listOf(Color.White,Color.hsv(hue,1f,1f)),top.x,top.x+edge),
                            top,Size(edge,edge),CornerRadius(10.dp.toPx()))
                        drawRoundRect(Brush.verticalGradient(listOf(Color.Transparent,Color.Black),top.y,top.y+edge),
                            top,Size(edge,edge),CornerRadius(10.dp.toPx()))
                        val angle = (270f-hue)*PI.toFloat()/180f
                        listOf(center + Offset(cos(angle),sin(angle))*r*.89f,top + Offset(sat,1-brightness)*edge).forEach {
                            drawCircle(Color.Black.copy(alpha = .22f),10.dp.toPx(),it,style = Stroke(4.dp.toPx()))
                            drawCircle(Color.White,10.dp.toPx(),it,style = Stroke(2.5.dp.toPx()))
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Spacer(Modifier.size(40.dp).background(color,RoundedCornerShape(10.dp)))
                        val hex = "%06X".format(color.toArgb() and 0xffffff)
                        var entry by remember(hex) { mutableStateOf(hex) }
                        BasicTextField(entry, { input ->
                            val digits = input.removePrefix("#").uppercase()
                            if (digits.length <= 6 && digits.all { it in "0123456789ABCDEF" }) {
                                entry = digits
                                if (digits.length == 6) select(Color(0xff000000L or digits.toLong(16)))
                            }
                        }, Modifier.width(132.dp).border(1.dp,MaterialTheme.colorScheme.outlineVariant,CircleShape).padding(8.dp),
                            singleLine = true, textStyle = MaterialTheme.typography.bodyLarge.copy(textAlign = TextAlign.Center,
                                fontWeight = FontWeight.Bold,color = LocalContentColor.current),
                            decorationBox = { inner -> Box { Text("#"); inner() } })
                        IconButton(sample, Modifier.size(40.dp).border(1.dp, MaterialTheme.colorScheme.outlineVariant,RoundedCornerShape(12.dp))) {
                            Icon(Icons.Outlined.Colorize,"Pick from drawing")
                        }
                    }
                }
            }
        }
    }
}
