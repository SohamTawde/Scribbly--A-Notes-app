package com.example.notes.ui.components

import androidx.compose.foundation.layout.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.unit.dp
import kotlin.math.*

@Composable
internal fun ToolSample(tool: BrushType, color: Color, width: Float, opacity: Float, eraser: Boolean,
                        modifier: Modifier = Modifier.fillMaxWidth().height(43.dp)) {
    Spacer(modifier.drawWithCache {
        val w = size.width
        val h = size.height
        val small = w < h*2
        val path = Path().apply {
            moveTo(w*.1f,h*.62f)
            if (small) cubicTo(w*.38f,h*.15f,w*.53f,h*.88f,w*.9f,h*.4f)
            else {
                cubicTo(w*.27f,h*.23f,w*.45f,h*.13f,w*.33f,h*.62f)
                cubicTo(w*.29f,h*.84f,w*.61f,h*.12f,w*.89f,h*.43f)
            }
        }
        val measure = PathMeasure().apply { setPath(path,false) }
        val points = List(101) { measure.getPosition(measure.length*it/100f) }
        val thickness = (width * (if (small) 1f else 1.6f)).coerceAtMost(minOf(w,h)*.35f)
        val line = ScribbleLine(points,List(101){thickness},color,opacity,tool)
        onDrawBehind {
            if (eraser) {
                drawPath(path,Color.Gray.copy(alpha=.5f),style=Stroke(thickness,cap=StrokeCap.Round))
                drawCircle(Color.White,thickness*.55f,points[50])
            } else drawBrushStroke(line)
        }
    })
}

// One renderer for the palette, live canvas, sampled pixels and PNG output.
internal fun DrawScope.drawBrushStroke(line: ScribbleLine) {
    val pts = line.points
    if (pts.size < 2) return
    val width = line.widths.firstOrNull() ?: line.brushType.defaultStrokeWidth
    val ink = line.color.copy(alpha=line.opacity)
    val path = Path().apply {
        moveTo(pts.first().x,pts.first().y)
        for (i in 1 until pts.size) lineTo(pts[i].x,pts[i].y)
    }
    fun trace(c: Color, w: Float, cap: StrokeCap = StrokeCap.Round) =
        drawPath(path,c,style=Stroke(width=w,cap=cap,join=StrokeJoin.Round))
    if (line.isEraser) {
        trace(line.color,width*3f)
        return
    }
    when (line.brushType) {
        BrushType.PEN -> trace(ink,width)
        BrushType.MARKER -> {
            trace(ink,width,StrokeCap.Square)
            translate(0f,-width*.38f) { trace(ink.copy(alpha=line.opacity*.26f),width*.2f,StrokeCap.Square) }
        }
        BrushType.WATERCOLOR -> {
            for (i in 4 downTo 0) trace(ink.copy(alpha=line.opacity*(.12f+.06f*(4-i))),width*(.65f+.25f*i))
            translate(0f,width*.26f) { trace(ink.copy(alpha=line.opacity*.18f),width*.19f) }
        }
        BrushType.CALLIGRAPHY -> {
            val ribbon = Path()
            for (i in 1 until pts.size) {
                val a = pts[i-1]
                val b = pts[i]
                val nib = Offset(width*.42f,-width*.42f)
                ribbon.moveTo(a.x-nib.x,a.y-nib.y)
                ribbon.lineTo(a.x+nib.x,a.y+nib.y)
                ribbon.lineTo(b.x+nib.x,b.y+nib.y)
                ribbon.lineTo(b.x-nib.x,b.y-nib.y)
                ribbon.close()
            }
            drawPath(ribbon,ink)
            trace(ink,width*.18f)
        }
        BrushType.PENCIL -> {
            trace(ink.copy(alpha=line.opacity*.38f),width*.75f)
            // Deterministic flecks follow the same stroke through redraw and undo.
            var seed = 37
            fun noise(): Float {
                seed = seed * 1664525 + 1013904223
                return (seed ushr 8) / 16777216f
            }
            val grain = max(1f,width*.075f)
            val marks = ArrayList<Offset>()
            for (i in 1 until pts.size) {
                val a = pts[i-1]
                val delta = pts[i]-a
                val count = (delta.getDistance()*width/(grain*grain)*.35f).toInt().coerceIn(1,320)
                repeat(count) {
                    val point = a + delta*noise() + Offset(noise()-.5f,noise()-.5f)*width
                    marks.add(point)
                    marks.add(point+Offset(grain,-grain*1.55f))
                }
            }
            drawPoints(marks,PointMode.Lines,ink.copy(alpha=line.opacity*.62f),grain,StrokeCap.Round)
        }
    }
}
