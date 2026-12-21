package com.example.notes.ui.screens

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.*

internal fun Modifier.paperDots(ink: Color) = drawBehind {
    val step = 16.dp.toPx()
    val dot = ink.copy(alpha = .16f)
    for (x in 0..(size.width / step).toInt())
        for (y in 0..(size.height / step).toInt())
            drawCircle(dot, .8.dp.toPx(), Offset((x + .5f) * step, (y + .5f) * step))
}

internal fun Modifier.swoosh() = drawBehind {
    val y = size.height - 3.dp.toPx()
    drawPath(Path().apply {
        moveTo(0f,y)
        quadraticTo(size.width * .45f,y - 7.dp.toPx(),size.width,y - 4.dp.toPx())
        quadraticTo(size.width * .55f,y - 1.dp.toPx(),0f,y + 4.dp.toPx())
        close()
    }, Color(0xFFFFD453))
}

@Composable
internal fun PaperTitle(title: String) {
    Text(title, Modifier.swoosh().padding(bottom = 6.dp), fontSize = 31.sp,
        fontWeight = FontWeight.Black, letterSpacing = (-1).sp)
}

@Composable
internal fun PaperActions(create: (String) -> Unit) {
    val icons = listOf(Icons.Outlined.Edit, Icons.Outlined.CheckBox, Icons.Outlined.Brush, Icons.Outlined.Mic)
    val colors = listOf(Color(0xFF7845EF), Color(0xFF0CB994), Color(0xFFE85F48), Color(0xFFF43194))
    Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(7.dp)) {
        listOf("Text","List","Sketch","Audio").forEachIndexed { i, label ->
            Surface(onClick = { create(listOf("", "list", "draw", "voice")[i]) },
                modifier = Modifier.weight(if (i >= 2) 1.1f else 1f), shadowElevation = 2.dp, shape = RoundedCornerShape(11.dp),
                color = MaterialTheme.colorScheme.surface, border = BorderStroke(1.dp,colors[i].copy(alpha = .23f))) {
                Row(Modifier.heightIn(min = 38.dp), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
                    Icon(icons[i], null, Modifier.size(17.dp), tint = colors[i])
                    Spacer(Modifier.width(4.dp))
                    Text(label, fontWeight = FontWeight.SemiBold, fontSize = 12.sp, maxLines = 1)
                }
            }
        }
    }
}

@Composable
internal fun PaperBar(modifier: Modifier, page: Int, navigate: (Int) -> Unit, add: () -> Unit, vault: () -> Unit) {
    val icons = listOf(Icons.Outlined.Article, Icons.Outlined.CheckBox, Icons.Outlined.Add, Icons.Outlined.Lock, Icons.Outlined.Archive)
    Surface(modifier, shape = RoundedCornerShape(topStart = 26.dp, topEnd = 26.dp), shadowElevation = 10.dp) {
        Row(Modifier.fillMaxWidth().navigationBarsPadding().padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            listOf("Notes","Tasks","New","Vault","Archive").forEachIndexed { i, label ->
                val selected = i == if (page == 2) 4 else page
                val ink by animateColorAsState(if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface, label = "tab")
                if (i == 2) {
                    FilledIconButton(add, Modifier.offset(y = (-8).dp).size(53.dp), colors = IconButtonDefaults.filledIconButtonColors(containerColor = Color(0xFF7044EE))) {
                        Icon(icons[i], label, Modifier.size(30.dp), tint = Color.White)
                    }
                } else {
                    Column(Modifier.weight(1f).clickable { when (i) { 3 -> vault()
                        4 -> navigate(2)
                        else -> navigate(i) } }.padding(vertical = 4.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(icons[i], null, tint = ink)
                        Text(label, color = ink, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                        Spacer(Modifier.size(41.dp,2.dp).background(if (selected) ink else Color.Transparent, CircleShape))
                    }
                }
            }
        }
    }
}
