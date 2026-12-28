package com.example.notes.ui.screens

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.notes.R
import kotlin.math.sin

// One short, skippable launch. The notebook settles and a stroke draws the underline.
@Composable
fun NotebookLaunch(onSplashComplete: () -> Unit, modifier: Modifier = Modifier) {
    val progress = remember { Animatable(0f) }
    val complete by rememberUpdatedState(onSplashComplete)
    var done by remember { mutableStateOf(false) }
    fun finish() {
        if (!done) {
            done = true
            complete()
        }
    }
    LaunchedEffect(Unit) {
        progress.animateTo(1f, tween(1320, easing = LinearEasing))
        finish()
    }
    fun phase(from: Float, until: Float): Float {
        val x = ((progress.value - from) / (until - from)).coerceIn(0f, 1f)
        return x * x * (3 - 2 * x)
    }
    val dark = MaterialTheme.colorScheme.background.luminance() < .4f
    val ink = if (dark) Color(0xFFFFF9F2) else Color(0xFF231743)
    Box(modifier.background(if (dark) Color(0xFF261C36) else Color(0xFFFFFAF3))
        .clickable(remember { MutableInteractionSource() }, indication = null,
            onClickLabel = "Skip intro", onClick = { finish() }), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Image(painterResource(R.drawable.paper_mark), null, Modifier.size(104.dp).graphicsLayer {
                val enter = phase(0f, .5f)
                val spring = sin(phase(.14f, .6f) * Math.PI).toFloat()
                rotationZ = (enter - 1) * 18 + spring * 10
                translationY = (1 - enter) * 36.dp.toPx() - spring * 15.dp.toPx()
                scaleX = .83f + enter * .17f + spring * .13f
                scaleY = scaleX
            })
            Spacer(Modifier.height(8.dp))
            Text("Scribbly", fontSize = 34.sp, fontWeight = FontWeight.Black, color = ink,
                letterSpacing = (-1).sp, modifier = Modifier.graphicsLayer {
                    alpha = phase(.3f, .62f)
                    translationY = (1 - alpha) * 12.dp.toPx()
                })
            Canvas(Modifier.width(136.dp).height(13.dp)) {
                clipRect(right = size.width * phase(.48f, .86f)) {
                    val line = Path().apply {
                        moveTo(4.dp.toPx(), size.height * .66f)
                        quadraticTo(size.width * .54f, size.height * .12f, size.width - 4.dp.toPx(), size.height * .34f)
                    }
                    drawPath(line, Color(0xFFFFD74B), style = Stroke(5.dp.toPx(), cap = StrokeCap.Round))
                }
            }
        }
    }
}
