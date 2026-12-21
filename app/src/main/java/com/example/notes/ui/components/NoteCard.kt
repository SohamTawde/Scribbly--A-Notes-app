package com.example.notes.ui.components

import android.text.format.DateUtils
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Pause
import androidx.compose.runtime.*
import androidx.compose.foundation.Canvas
import androidx.compose.ui.geometry.Offset
import androidx.compose.material.icons.filled.CheckBox
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.outlined.Archive
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.outlined.CalendarToday
import androidx.compose.material.icons.outlined.CheckBoxOutlineBlank
import androidx.compose.material.icons.outlined.Draw
import androidx.compose.material.icons.outlined.GraphicEq
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.notes.data.local.NoteWithTags
import com.example.notes.theme.getNoteBackgroundColor
import com.example.notes.theme.getNoteOnColor
import java.io.File

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun NoteCard(
    noteWithTags: NoteWithTags,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    modifier: Modifier = Modifier,
    glassyUiEnabled: Boolean = false,
    onMoreClick: (() -> Unit)? = null,
    onPin: (() -> Unit)? = null,
    onArchiveCard: (() -> Unit)? = null,
    onDeleteCard: (() -> Unit)? = null
) {
    val note = noteWithTags.note
    val tags = noteWithTags.tags
    val isDark = isAppInDarkTheme()

    val sketch = if (!note.isLocked && note.imageUri == null) note.scribblePath?.let { sketchThumbnail(it) } else null
    val scene = sketch?.scene == true || note.imageUri != null
    val cardColor = when {
        note.color == 0 && scene -> paperCardColor(3L,isDark)
        note.color == 0 && sketch != null -> paperCardColor(2L,isDark)
        glassyUiEnabled && note.color == 0 -> cardSurfaceColor(true)
        glassyUiEnabled -> getNoteBackgroundColor(note.color).copy(alpha = if (isDark) 0.35f else 0.65f)
        note.color == 0 -> paperCardColor(note.id,isDark)
        else -> getNoteBackgroundColor(note.color)
    }
    val border = when {
        glassyUiEnabled -> BorderStroke(1.dp, Color.White.copy(alpha = if (isDark) 0.14f else 0.6f))
        isDark && note.color == 0 -> BorderStroke(1.dp, Color.White.copy(alpha = .24f))
        else -> null
    }
    val onColor = if (glassyUiEnabled) appContentColor(true) else getNoteOnColor(note.color)

    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val pinTilt = remember { androidx.compose.animation.core.Animatable(0f) }
    androidx.compose.runtime.LaunchedEffect(note.id, note.isPinned, isPressed) {
        if (note.isPinned && onPin != null) {
            if (isPressed || pinTilt.value == 0f) pinTilt.snapTo(if (note.id % 2 == 0L) 5f else -5f)
            pinTilt.animateTo(0f,spring(dampingRatio = .22f, stiffness = 90f))
        } else pinTilt.snapTo(0f)
    }
    val scale by animateFloatAsState(
        targetValue = if (isPressed) 0.97f else 1f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessHigh),
        label = "cardScale"
    )

    Card(
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = cardColor),
        border = border,
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        modifier = modifier
            .fillMaxWidth()
            .graphicsLayer {
                transformOrigin = androidx.compose.ui.graphics.TransformOrigin(.88f,.1f)
                rotationZ = pinTilt.value
                scaleX = scale
                scaleY = scale
            }
            .combinedClickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick,
                onLongClick = onLongClick
            )
    ) {
        CompositionLocalProvider(LocalContentColor provides onColor) {
            if (note.isLocked) {
                LockedNoteBody()
                return@CompositionLocalProvider
            }
            Column(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(start = 10.dp, end = 4.dp, top = 8.dp, bottom = 4.dp)) {
                    // Title row + more button
                    Row(verticalAlignment = Alignment.Top) {
                        if (note.isPinned && onPin == null) {
                            Icon(
                                Icons.Default.PushPin, contentDescription = "Pinned",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.padding(top = 3.dp, end = 4.dp).size(14.dp)
                            )
                        }
                        Text(
                            text = note.title.ifBlank { "Untitled" },
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Black, fontSize = 13.sp, lineHeight = 17.sp, letterSpacing = (-.35).sp),
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f).padding(top = 4.dp)
                        )
                        if (onPin != null) {
                            androidx.compose.material3.IconButton(onPin, Modifier.size(27.dp)) {
                                Icon(if (note.isPinned) Icons.Default.PushPin else Icons.Outlined.PushPin,
                                    if (note.isPinned) "Unpin" else "Pin", Modifier.rotate(42f).size(18.dp),
                                    tint = if (note.isPinned) MaterialTheme.colorScheme.primary else onColor.copy(alpha = .65f))
                            }
                        } else Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .padding(start = 4.dp)
                                .size(30.dp)
                                .clip(CircleShape)
                                .background(onColor.copy(alpha = 0.06f))
                                .clickable { (onMoreClick ?: onLongClick)() }
                        ) {
                            Icon(Icons.Default.MoreVert, contentDescription = "More", modifier = Modifier.size(16.dp))
                        }
                    }

                }
                if (note.imageUri != null) {
                    AsyncImage(
                        model = com.example.notes.data.local.VaultMedia.image(note.imageUri),
                        contentDescription = "Note photo", contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxWidth().aspectRatio(1.12f)
                    )
                } else if (note.scribblePath != null) {
                    if (sketch?.scene == true) {
                        val ratio = sketch.image.width.toFloat()/sketch.image.height
                        androidx.compose.foundation.Image(sketch.image, "Landscape sketch",
                            Modifier.fillMaxWidth().aspectRatio(ratio.coerceIn(.75f,1.65f)),
                            contentScale = ContentScale.Fit)
                    } else {
                        Box(Modifier.padding(horizontal = 10.dp,vertical = 5.dp).fillMaxWidth()
                            .aspectRatio(1.54f).drawWithContent {
                                val step = 11.dp.toPx()
                                val rule = onColor.copy(alpha = .11f)
                                for (x in 0..(size.width/step).toInt())
                                    drawLine(rule,Offset(x*step,0f),Offset(x*step,size.height))
                                for (y in 0..(size.height/step).toInt())
                                    drawLine(rule,Offset(0f,y*step),Offset(size.width,y*step))
                                drawContent()
                            }) {
                            if (sketch != null) androidx.compose.foundation.Image(sketch.image,"Sketch",
                                Modifier.fillMaxSize().padding(7.dp), contentScale = ContentScale.Fit)
                        }
                    }
                }
                Column(Modifier.padding(start = 10.dp,end = 4.dp,bottom = 4.dp)) {
                    note.audioFilePath?.let { VoicePreview(it) }
                    // Content preview with checklist rendering
                    val previewLines = remember(note.content) { buildPreview(note.content) }
                    if (previewLines.isNotEmpty()) {
                        Spacer(Modifier.height(6.dp))
                        Column(
                            verticalArrangement = Arrangement.spacedBy(3.dp),
                            modifier = Modifier.padding(end = 6.dp)
                        ) {
                            previewLines.forEach { line ->
                                when (line) {
                                    is PreviewLine.Task -> Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(
                                            if (line.done) Icons.Default.CheckBox else Icons.Outlined.CheckBoxOutlineBlank,
                                            contentDescription = null,
                                            tint = if (line.done) MaterialTheme.colorScheme.primary else onColor.copy(alpha = 0.6f),
                                            modifier = Modifier.size(15.dp)
                                        )
                                        Spacer(Modifier.width(6.dp))
                                        Text(
                                            line.text,
                                            style = MaterialTheme.typography.bodySmall.copy(
                                                fontSize = 13.sp,
                                                textDecoration = if (line.done) TextDecoration.LineThrough else null
                                            ),
                                            color = onColor.copy(alpha = 0.72f),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    is PreviewLine.Text -> Text(
                                        line.text,
                                        style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.sp, lineHeight = 18.sp),
                                        color = onColor.copy(alpha = .92f),
                                        maxLines = 3,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }

                    Spacer(Modifier.height(6.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.weight(1f)) {
                            val label = tags.firstOrNull()?.name ?: when {
                                scene -> "Artwork"
                                note.scribblePath != null -> "Sketchbook"
                                note.audioFilePath != null -> "Audio"
                                note.imageUri != null -> "Photo"
                                previewLines.any { it is PreviewLine.Task } -> "List"
                                else -> null
                            }
                            label?.let {
                                Text(it, maxLines = 2, overflow = TextOverflow.Ellipsis,
                                    fontSize = 9.sp, lineHeight = 12.sp, letterSpacing = (-.25).sp, fontWeight = FontWeight.Medium,
                                    modifier = Modifier.background(Color.White.copy(alpha = if (isDark) .16f else .65f), CircleShape)
                                        .padding(horizontal = 5.dp, vertical = 4.dp))
                            }
                        }
                        if (onArchiveCard != null && onDeleteCard != null) {
                            androidx.compose.material3.IconButton(onArchiveCard, Modifier.size(27.dp, 34.dp)) {
                                Icon(Icons.Outlined.Archive, "Archive", Modifier.size(16.dp))
                            }
                            androidx.compose.material3.IconButton(onDeleteCard, Modifier.size(27.dp, 34.dp)) {
                                Icon(Icons.Outlined.Delete, "Delete note", Modifier.size(16.dp))
                            }
                        } else {
                            Icon(
                                Icons.Outlined.CalendarToday, contentDescription = null,
                                tint = onColor.copy(alpha = 0.45f),
                                modifier = Modifier.size(12.dp)
                            )
                            Spacer(Modifier.width(4.dp))
                            Text(
                                text = relativeTime(note.updatedAt),
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Normal),
                                color = onColor.copy(alpha = 0.5f)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun LockedNoteBody() {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 28.dp, horizontal = 16.dp)
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(52.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.12f))
        ) {
            Icon(Icons.Default.Lock, contentDescription = "Locked", tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(24.dp))
        }
        Spacer(Modifier.height(10.dp))
        Text("Locked note", style = MaterialTheme.typography.titleSmall)
        Text(
            "Tap to unlock",
            style = MaterialTheme.typography.bodySmall,
            color = LocalContentColor.current.copy(alpha = 0.5f)
        )
    }
}

@Composable
private fun MediaDot(icon: ImageVector, onColor: Color) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .padding(end = 6.dp)
            .size(24.dp)
            .clip(CircleShape)
            .background(onColor.copy(alpha = 0.07f))
    ) {
        Icon(icon, contentDescription = null, tint = onColor.copy(alpha = 0.7f), modifier = Modifier.size(13.dp))
    }
}

private sealed class PreviewLine {
    data class Text(val text: String) : PreviewLine()
    data class Task(val text: String, val done: Boolean) : PreviewLine()
}

/** Turns markdown content into up to 4 clean preview lines (checklists rendered as tasks). */
private fun buildPreview(content: String): List<PreviewLine> {
    val result = mutableListOf<PreviewLine>()
    val textBuffer = StringBuilder()
    fun flush() {
        if (textBuffer.isNotBlank()) result += PreviewLine.Text(textBuffer.toString().trim())
        textBuffer.clear()
    }
    for (raw in content.lines()) {
        if (result.size >= 4) break
        val line = raw.trim()
        when {
            line.startsWith("- [ ]") -> { flush(); result += PreviewLine.Task(line.removePrefix("- [ ]").trim().ifBlank { "Task" }, false) }
            line.startsWith("- [x]", ignoreCase = true) -> { flush(); result += PreviewLine.Task(line.substring(5).trim().ifBlank { "Task" }, true) }
            line.startsWith("```") -> Unit
            line.isBlank() -> flush()
            else -> {
                val clean = line
                    .replace(Regex("^#{1,6}\\s*"), "")
                    .replace(Regex("^[-*>]\\s+"), "• ")
                    .replace("**", "").replace("~~", "").replace("`", "")
                    .replace(Regex("(?<!\\*)\\*(?!\\*)"), "")
                if (textBuffer.isNotEmpty()) textBuffer.append(' ')
                textBuffer.append(clean)
            }
        }
    }
    flush()
    return result.take(4)
}

private fun relativeTime(time: Long): String {
    val now = System.currentTimeMillis()
    return if (now - time < DateUtils.MINUTE_IN_MILLIS) "Just now"
    else DateUtils.getRelativeTimeSpanString(time, now, DateUtils.MINUTE_IN_MILLIS, DateUtils.FORMAT_ABBREV_RELATIVE).toString()
}

@Composable
private fun VoicePreview(path: String) {
    var player by remember(path) { mutableStateOf<android.media.MediaPlayer?>(null) }
    var playing by remember(path) { mutableStateOf(false) }
    var duration by remember(path) { mutableIntStateOf(0) }
    val context = androidx.compose.ui.platform.LocalContext.current
    androidx.lifecycle.compose.LifecycleEventEffect(androidx.lifecycle.Lifecycle.Event.ON_PAUSE) {
        if (playing) {
            player?.pause()
            playing = false
        }
    }
    DisposableEffect(path) {
        val audio = android.media.MediaPlayer()
        runCatching {
            com.example.notes.data.local.VaultMedia.play(audio, path)
            audio.setOnPreparedListener { duration = it.duration / 1000; player = it }
            audio.setOnCompletionListener { playing = false }
            audio.setOnErrorListener { _, _, _ -> playing = false; player = null; true }
            audio.prepareAsync()
        }
        onDispose { audio.release() }
    }
    val purple = MaterialTheme.colorScheme.primary
    Row(Modifier.fillMaxWidth().padding(vertical = 7.dp), verticalAlignment = Alignment.CenterVertically) {
        IconButton(onClick = {
            val audio = player
            if (audio == null) android.widget.Toast.makeText(context, "Recording unavailable", android.widget.Toast.LENGTH_SHORT).show()
            else {
                if (playing) audio.pause() else audio.start()
                playing = !playing
            }
        }, modifier = Modifier.size(29.dp).background(Color.White.copy(alpha = .55f), CircleShape)) {
            Icon(if (playing) Icons.Default.Pause else Icons.Default.PlayArrow, if (playing) "Pause" else "Play", tint = purple)
        }
        Canvas(Modifier.weight(1f).padding(horizontal = 7.dp).height(26.dp)) {
            val bars = listOf(3,6,9,6,12,7,4,5,9,11,7,5,3)
            bars.forEachIndexed { i, h ->
                val x = (i + .5f) * size.width / bars.size
                drawLine(purple, Offset(x,center.y-h.dp.toPx()), Offset(x,center.y+h.dp.toPx()),2.dp.toPx(), androidx.compose.ui.graphics.StrokeCap.Round)
            }
        }
        Text("%d:%02d".format(duration / 60, duration % 60), fontSize = 12.sp)
    }
}

private val dayPaper = listOf(0xFFFFEA91,0xFFE2D5FF,0xFFC7F0DB,0xFFFFD5E0,0xFFFFDEBF,0xFFD3EAFF)
private val nightPaper = listOf(0xFF866D40,0xFF655282,0xFF405D5D,0xFF75465B,0xFF754E42,0xFF426281)

internal fun paperCardColor(id: Long, dark: Boolean): Color {
    val colors = if (dark) nightPaper else dayPaper
    return Color(colors[Math.floorMod(id - 1L, colors.size.toLong()).toInt()])
}
