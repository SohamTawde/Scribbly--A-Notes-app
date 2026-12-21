package com.example.notes.ui.components

import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Shader
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.graphics.*
import androidx.compose.ui.semantics.*
import androidx.compose.ui.unit.dp
import androidx.core.graphics.PathParser

// Each instrument is drawn in a 64 × 180 design space. Extend the barrels
// below the clipping edge so a raised tool stays seated in the dock.
@Composable
internal fun RowScope.Stationery(pen: PenInstrument, active: Boolean, dark: Boolean, click: () -> Unit) {
    val lift = animateFloatAsState(if (active) 1f else 0f, spring(.66f, 370f), label = "tool lift")
    val name = when (pen) {
        PenInstrument.FOUNTAIN -> "Fountain pen"
        PenInstrument.BALLPOINT -> "Fineliner"
        PenInstrument.PENCIL -> "Pencil"
        PenInstrument.HIGHLIGHTER -> "Highlighter"
        PenInstrument.PAINT -> "Watercolor"
        PenInstrument.ERASER -> "Eraser"
    }
    Spacer(Modifier.weight(1f).fillMaxHeight().semantics {
        contentDescription = name
        selected = active
    }.clickable(onClick = click).drawWithCache {
        val art = android.graphics.Picture()
        val c = art.beginRecording(64, 230)
        val p = Paint(Paint.ANTI_ALIAS_FLAG).apply { strokeJoin = Paint.Join.ROUND }
        fun shape(path: String, left: Int, right: Int, edge: String, vararg stops: String) {
            val outline = PathParser.createPathFromPathData(path)!!
            p.style = Paint.Style.FILL
            p.shader = LinearGradient(left.toFloat(), 0f, right.toFloat(), 0f,
                stops.map { android.graphics.Color.parseColor("#" + it) }.toIntArray(), null, Shader.TileMode.CLAMP)
            c.drawPath(outline, p)
            p.shader = null
            p.style = Paint.Style.STROKE
            p.strokeWidth = 1.25f
            p.color = android.graphics.Color.parseColor("#" + edge)
            c.drawPath(outline, p)
        }
        fun line(path: String, color: String, width: Float = 1f) {
            p.style = Paint.Style.STROKE
            p.color = android.graphics.Color.parseColor("#" + color)
            p.strokeWidth = width
            c.drawPath(PathParser.createPathFromPathData(path)!!, p)
        }
        val gold = arrayOf("C27C1E","FFFADE","FFD374","FFEEAC","AC6017")
        val steel = arrayOf("564E61","D4CBD6","FFFFFF","B1ADB7","625A69")
        val ink = arrayOf("1E1B26","595563","33313F","272431","161421")
        val lilac = arrayOf("A875EF","EFDFFF","DAC0FF","C399FF","A672EB")
        when (pen) {
            PenInstrument.FOUNTAIN -> {
                shape("M32 2 Q26 17 17 28 Q24 43 22 58 H42 Q40 43 47 28 Q38 17 32 2Z",17,47,"763A16",*gold)
                line("M32 3 V33","51291A",1.7f)
                c.drawCircle(32f,33f,2.3f,p)
                shape("M17 64 Q15 54 22 54 H42 Q49 54 47 64Z",17,47,"743A1F",*gold)
                shape("M9 224 L17 64 Q17 60 22 60 H42 Q47 60 47 64 L55 224Z",11,53,"251650","33226F","9881FF","6551C3","463294","291663")
                line("M24 63 L20 170","85FFFFFF",1.5f)
            }
            PenInstrument.BALLPOINT -> {
                shape("M29 18 L30 4 Q32 0 34 4 L35 18Z",29,35,"191728",*steel)
                listOf(15,31,54,66).forEachIndexed { i,y ->
                    val x = listOf(26,22,19,14)[i]
                    val end = listOf(35,58,70,224)[i]
                    shape("M$x $end V" + (y+3) + " Q$x $y " + (x+3) + " $y H" + (61-x) + " Q" + (64-x) + " $y " + (64-x) + " " + (y+3) + " V$end Z",x,64-x,"14111C",*ink)
                    line("M" + (x+2) + " " + (y+1) + " H" + (62-x),"A8A5AF",1.2f)
                }
            }
            PenInstrument.PENCIL -> {
                shape("M13 59 L31 3 Q32 0 33 3 L51 59 V70 H13Z",13,51,"D69D54","F1BD79","FFF5DA","FFE1AD","FFF3C9","EFA85C")
                line("M23 58 L29 26 M36 26 L43 58","BFFFFFFF",1.5f)
                shape("M25 23 L31 3 Q32 0 33 3 L39 23 Q32 25 25 23Z",25,39,"191524",*ink)
                shape("M13 224 V59 Q18 49 23 59 Q32 48 41 59 Q46 49 51 59 V224Z",13,51,"E49C1B","FFC222","FFDE51","FFDC36","FFC21A","F29910")
                line("M23 59 V224 M41 59 V224","FFF8C4",1.6f)
            }
            PenInstrument.HIGHLIGHTER -> {
                shape("M20 31 V11 L44 2 V31Z",20,44,"5A299F","AD7AFF","7842CE","9D66F3")
                line("M22 25 V12 L43 4","EEDCFF",1.5f)
                shape("M6 69 Q6 61 12 55 Q17 45 17 30 Q17 26 21 26 H43 Q47 26 47 30 Q47 46 52 55 Q58 61 58 69Z",6,58,"8B56DB",*lilac)
                shape("M2 224 V70 Q2 63 9 63 H55 Q62 63 62 70 V224Z",2,62,"9862EB",*lilac)
                line("M6 65 H58 M10 61 H54 M21 28 H44","F9EFFF",2f)
            }
            PenInstrument.PAINT -> {
                shape("M23 56 C9 28 24 15 32 2 C43 17 55 31 41 56Z",16,48,"632D15","753115","C27637","EFA45A","A95322","572716")
                for (i in -3..3) line("M32 5 Q" + (32+i*7) + " 29 " + (32+i*3) + " 55","90522613",1.2f)
                shape("M16 224 Q15 115 21 96 H43 Q49 115 48 224Z",16,48,"AC373C","E14344","FF9890","FF7064","EE5550","BE3634")
                shape("M19 99 L23 56 H41 L45 99Z",19,45,"453946",*steel)
                line("M20 93 H44 M19 99 H45","503F49",2f)
                line("M24 105 L23 145","97FFFFFF",1.6f)
            }
            PenInstrument.ERASER -> {
                shape("M5 224 V18 Q5 3 20 3 H44 Q59 3 59 18 V224Z",5,59,"D7BFAE","EAD8CC","FFFBF2","FFF6E9","EFDFD4")
                shape("M5 224 V45 H59 V224Z",5,59,"9569DF",*lilac)
                line("M6 82 L52 46 M6 101 L58 61","99FFFFFF",7f)
                line("M6 46 H58","FFFFFF",1.5f)
            }
        }
        art.endRecording()
        val scale = minOf(size.width / 64f, size.height / 180f)
        val rest = when (pen) {
            PenInstrument.ERASER -> 72f
            PenInstrument.BALLPOINT, PenInstrument.HIGHLIGHTER -> 53f
            PenInstrument.PAINT -> 23f
            else -> 45f
        }
        val glow = Brush.verticalGradient(listOf(if (dark) Color(0xBD874AFF) else Color(0x50DC8BFF),Color.Transparent), endY = size.height * .74f)
        onDrawBehind {
            val t = lift.value
            drawRoundRect(glow, cornerRadius = androidx.compose.ui.geometry.CornerRadius(size.width/2), alpha = t.coerceIn(0f,1f))
            val canvas = drawContext.canvas.nativeCanvas
            canvas.save()
            canvas.translate(size.width/2 - 32*scale, size.height - (180 - rest + (rest-11)*t)*scale)
            canvas.scale(scale,scale)
            canvas.drawPicture(art)
            canvas.restore()
        }
    })
}
