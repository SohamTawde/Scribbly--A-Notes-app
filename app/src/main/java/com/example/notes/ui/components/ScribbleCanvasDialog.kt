package com.example.notes.ui.components

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import com.example.notes.ui.screens.paperDots
import com.example.notes.ui.screens.swoosh
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import java.io.File
import java.io.FileOutputStream
import java.util.UUID
import kotlin.math.sqrt

// ── Data models ────────────────────────────────────────────────────────────────

data class ScribbleLine(
    val points: List<Offset>,
    val widths: List<Float>,          // per-point widths (pressure simulation)
    val color: Color,
    val opacity: Float,
    val brushType: BrushType,
    val isEraser: Boolean = false
)

data class CanvasPhoto(
    val bitmap: ImageBitmap,
    val offset: Offset,
    val size: Size,
    val isBackground: Boolean
)

enum class CanvasTool { BRUSH, ERASER, PHOTO_MOVE }

// ── ScribbleCanvasDialog ───────────────────────────────────────────────────────

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ScribbleCanvasDialog(
    onDismiss: () -> Unit,
    onSave: (String, String?) -> Unit,
    initialScribblePath: String? = null
) {
    val context = LocalContext.current
    val isDark = isAppInDarkTheme()
    val canvasBgColor = MaterialTheme.colorScheme.background
    val studioBgColor = canvasBgColor
    val surfaceBarColor = if (isDark) Color(0xFF39294D) else canvasBgColor
    val contentTextColor = if (isDark) Color.White else MaterialTheme.colorScheme.onSurface
    val iconActiveTint = if (isDark) Color(0xFFD1D1D6) else MaterialTheme.colorScheme.onSurfaceVariant
    val iconDisabledTint = if (isDark) Color(0xFF48484A) else MaterialTheme.colorScheme.outlineVariant
    val dividerColor = if (isDark) Color(0xFF2C2C2E) else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)

    val undone = remember { mutableStateListOf<ScribbleLine>() }
    val recent = remember { mutableStateListOf<Color>() }
    var quickColors by remember { mutableStateOf(false) }
    val lines = remember { mutableStateListOf<ScribbleLine>() }
    var starter by remember { mutableStateOf<SketchStarter?>(null) }
    val photos = remember { mutableStateListOf<CanvasPhoto>() }
    val currentPoints = remember { mutableStateListOf<Offset>() }
    val currentWidths = remember { mutableStateListOf<Float>() }

    var selectedColor by remember { mutableStateOf(if (isDark) Color.White else Color.Black) }
    var brushOpacity by remember { mutableFloatStateOf(1f) }
    var selectedBrush by remember { mutableStateOf(BrushType.PENCIL) }
    var strokeWidth by remember { mutableFloatStateOf(6f) }
    var currentTool by remember { mutableStateOf(CanvasTool.BRUSH) }
    var canvasSize by remember { mutableStateOf(IntSize.Zero) }
    var confirmClear by remember { mutableStateOf(false) }
    var sampling by remember { mutableStateOf(false) }
    var showColorPicker by remember { mutableStateOf(false) }
    var showBrushPanel by remember { mutableStateOf(false) }
    val settings = remember { mutableMapOf<BrushType, Pair<Float, Float>>() }
    var eraserWidth by remember { mutableFloatStateOf(24f) }
    fun switchTo(next: BrushType?) {
        if (currentTool == CanvasTool.ERASER) eraserWidth = strokeWidth
        else settings[selectedBrush] = strokeWidth to brushOpacity
        currentPoints.clear()
        currentWidths.clear()
        sampling = false
        quickColors = false
        showColorPicker = false
        if (next == null) {
            currentTool = CanvasTool.ERASER
            strokeWidth = eraserWidth
            brushOpacity = 1f
            showBrushPanel = false
        } else {
            val saved = settings[next]
            selectedBrush = next
            currentTool = CanvasTool.BRUSH
            strokeWidth = saved?.first ?: next.defaultStrokeWidth
            brushOpacity = saved?.second ?: next.defaultOpacity
            showBrushPanel = true
        }
    }
    var showPhotoSheet by remember { mutableStateOf(false) }
    var draggingPhotoIndex by remember { mutableIntStateOf(-1) }
    var dragStartOffset by remember { mutableStateOf(Offset.Zero) }
    var photoStartOffset by remember { mutableStateOf(Offset.Zero) }

    // Velocity tracking for pressure
    var lastPointerPos by remember { mutableStateOf(Offset.Zero) }
    var smoothedWidth by remember { mutableFloatStateOf(strokeWidth) }

    // Toolbar stagger animation
    var toolbarVisible by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { toolbarVisible = true }

    // Photo launchers
    val bgPhotoLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia()
    ) { uri: Uri? ->
        uri?.let { loadBitmapFromUri(context, it)?.let { bmp ->
            photos.removeAll { p -> p.isBackground }
            photos.add(0, CanvasPhoto(
                bmp.asImageBitmap(), Offset.Zero,
                Size(canvasSize.width.toFloat().coerceAtLeast(100f), canvasSize.height.toFloat().coerceAtLeast(100f)),
                isBackground = true
            ))
        }}
    }

    val floatPhotoLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia()
    ) { uri: Uri? ->
        uri?.let { loadBitmapFromUri(context, it)?.let { bmp ->
            val aspect = bmp.width.toFloat() / bmp.height.toFloat()
            val w = (canvasSize.width * 0.5f).coerceAtLeast(120f)
            photos.add(CanvasPhoto(
                bmp.asImageBitmap(),
                Offset(canvasSize.width * 0.15f, canvasSize.height * 0.15f),
                Size(w, w / aspect),
                isBackground = false
            ))
        }}
    }

    val cameraLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.TakePicturePreview()
    ) { bmp: Bitmap? ->
        bmp?.let {
            val aspect = it.width.toFloat() / it.height.toFloat()
            val w = (canvasSize.width * 0.5f).coerceAtLeast(120f)
            photos.add(CanvasPhoto(
                it.asImageBitmap(),
                Offset(canvasSize.width * 0.15f, canvasSize.height * 0.15f),
                Size(w, w / aspect),
                isBackground = false
            ))
        }
    }


    // Photo source bottom sheet
    if (showPhotoSheet) {
        ModalBottomSheet(onDismissRequest = { showPhotoSheet = false }) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()).padding(horizontal = 24.dp, vertical = 8.dp)
                    .padding(bottom = 32.dp)
            ) {
                Text(
                    "Add to canvas",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    modifier = Modifier.padding(bottom = 20.dp)
                )
                Row(Modifier.fillMaxWidth().padding(bottom = 12.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    SketchStarter.entries.forEach { choice ->
                        val art = remember(choice) { choice.render().asImageBitmap() }
                        Surface(modifier = Modifier.weight(1f), shape = RoundedCornerShape(15.dp),
                            color = paperCardColor(if (choice == SketchStarter.CAT) 2L else 3L,isDark),
                            onClick = {
                                val width = canvasSize.width.toFloat()
                                val height = canvasSize.height.toFloat()
                                val ratio = art.width.toFloat()/art.height
                                val w = minOf(width * (if (choice == SketchStarter.CAT) .68f else 1f),height*ratio)
                                if (w > 0) {
                                    starter = choice
                                    photos.add(CanvasPhoto(art,Offset((width-w)/2,(height-w/ratio)/2),Size(w,w/ratio),false))
                                    showPhotoSheet = false
                                }
                            }) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                androidx.compose.foundation.Image(art,null,Modifier.fillMaxWidth().height(89.dp),
                                    contentScale = if (choice == SketchStarter.CAT) androidx.compose.ui.layout.ContentScale.Fit
                                        else androidx.compose.ui.layout.ContentScale.Crop)
                                Text(choice.title,Modifier.padding(6.dp),fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
                // Stagger animation for sheet items
                val items = listOf(
                    Triple(Icons.Default.PhotoCamera, "Take Photo", {
                        showPhotoSheet = false; cameraLauncher.launch(null)
                    }),
                    Triple(Icons.Default.PhotoLibrary, "Choose from Album", {
                        showPhotoSheet = false
                        floatPhotoLauncher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                    }),
                    Triple(Icons.Default.Wallpaper, "Set as Background", {
                        showPhotoSheet = false
                        bgPhotoLauncher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                    }),
                )
                items.forEachIndexed { index, (icon, label, action) ->
                    var visible by remember { mutableStateOf(false) }
                    LaunchedEffect(Unit) {
                        kotlinx.coroutines.delay(index * 80L)
                        visible = true
                    }
                    AnimatedVisibility(
                        visible = visible,
                        enter = fadeIn(tween(200)) + slideInHorizontally(tween(200)) { -40 }
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .clickable { action() }
                                .padding(horizontal = 16.dp, vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(44.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(MaterialTheme.colorScheme.primaryContainer),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(icon, null, tint = MaterialTheme.colorScheme.onPrimaryContainer)
                            }
                            Spacer(Modifier.width(16.dp))
                            Text(label, style = MaterialTheme.typography.bodyLarge)
                        }
                    }
                    if (index < items.size - 1) {
                        HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp))
                    }
                }
            }
        }
    }

    val artworkDensity = androidx.compose.ui.platform.LocalDensity.current
    fun DrawScope.renderArtwork() {
        photos.firstOrNull { it.isBackground }?.let { photo ->
            drawIntoCanvas { c ->
                c.drawImageRect(photo.bitmap,
                    dstOffset = androidx.compose.ui.unit.IntOffset.Zero,
                    dstSize = androidx.compose.ui.unit.IntSize(size.width.toInt(), size.height.toInt()),
                    paint = androidx.compose.ui.graphics.Paint())
            }
        }
        photos.filter { !it.isBackground }.forEach { photo ->
            drawIntoCanvas { c ->
                c.drawImageRect(photo.bitmap,
                    dstOffset = androidx.compose.ui.unit.IntOffset(photo.offset.x.toInt(), photo.offset.y.toInt()),
                    dstSize = androidx.compose.ui.unit.IntSize(photo.size.width.toInt(), photo.size.height.toInt()),
                    paint = androidx.compose.ui.graphics.Paint())
            }
        }
        lines.forEach { drawBrushStroke(it) }
    }

    fun rememberColor(color: Color) {
        selectedColor = color
        recent.remove(color)
        recent.add(0,color)
        if (recent.size > 6) recent.removeAt(6)
    }

    Dialog(
        onDismissRequest = {
            when {
                sampling -> sampling = false
                showColorPicker -> { rememberColor(selectedColor); showColorPicker = false }
                showBrushPanel -> showBrushPanel = false
                quickColors -> quickColors = false
                else -> onDismiss()
            }
        },
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        val canvasView = androidx.compose.ui.platform.LocalView.current
        SideEffect {
            (canvasView.parent as? androidx.compose.ui.window.DialogWindowProvider)?.window?.let { window ->
                @Suppress("DEPRECATION")
                window.statusBarColor = surfaceBarColor.toArgb()
                androidx.core.view.WindowCompat.getInsetsController(window,canvasView).isAppearanceLightStatusBars = !isDark
            }
        }
        if (confirmClear) AlertDialog(onDismissRequest = { confirmClear = false },
            title = { Text("Clear strokes?") },
            confirmButton = { TextButton(onClick = {
                undone.addAll(lines.reversed())
                lines.clear()
                confirmClear = false
            }) { Text("Clear") } },
            dismissButton = { TextButton(onClick = { confirmClear = false }) { Text("Cancel") } })
        Surface(modifier = Modifier.fillMaxSize(), color = studioBgColor) {
            Box(modifier = Modifier.fillMaxSize()) {
                Column(modifier = Modifier.fillMaxSize()) {

                    // ── Top Bar (Theme adaptive) ──────────────────────────────
                    Surface(
                        color = surfaceBarColor,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .statusBarsPadding()
                                .padding(horizontal = 4.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            IconButton(modifier = Modifier.width(if (photos.any { !it.isBackground }) 38.dp else 41.dp), onClick = onDismiss) {
                                Icon(Icons.Default.ChevronLeft, "Close", tint = contentTextColor)
                            }

                            Box(Modifier.weight(1f)) {
                            Text(
                                "Canvas", maxLines = 1,
                                style = MaterialTheme.typography.titleLarge.copy(
                                    fontWeight = FontWeight.Bold,
                                    fontSize = if (photos.any { !it.isBackground }) 16.sp else 20.sp
                                ),
                                color = contentTextColor,
                                modifier = Modifier.swoosh().padding(bottom = 5.dp)
                            )
                            }

                            Spacer(Modifier.width(2.dp))

                            // Move photos (shown when floating photos exist)
                            if (photos.any { !it.isBackground }) {
                                IconButton(modifier = Modifier.width(if (photos.any { !it.isBackground }) 38.dp else 41.dp), onClick = {
                                    if (currentTool == CanvasTool.PHOTO_MOVE) {
                                        switchTo(selectedBrush)
                                    } else {
                                        if (currentTool == CanvasTool.ERASER) switchTo(selectedBrush)
                                        showBrushPanel = false
                                        quickColors = false
                                        currentTool = CanvasTool.PHOTO_MOVE
                                    }
                                }) {
                                    Icon(
                                        Icons.Default.OpenWith, "Move photo",
                                        tint = if (currentTool == CanvasTool.PHOTO_MOVE) MaterialTheme.colorScheme.primary
                                        else iconActiveTint
                                    )
                                }
                            }

                            // Add photo button
                            IconButton(modifier = Modifier.width(if (photos.any { !it.isBackground }) 38.dp else 41.dp), onClick = { showPhotoSheet = true }) {
                                Icon(Icons.Default.Image, "Photo", tint = iconActiveTint)
                            }

                            IconButton(modifier = Modifier.width(if (photos.any { !it.isBackground }) 38.dp else 41.dp), onClick = { undone.add(lines.removeAt(lines.lastIndex)) }, enabled = lines.isNotEmpty()) {
                                Icon(Icons.Default.Undo, "Undo")
                            }
                            IconButton(modifier = Modifier.width(if (photos.any { !it.isBackground }) 38.dp else 41.dp), onClick = { lines.add(undone.removeAt(undone.lastIndex)) }, enabled = undone.isNotEmpty()) {
                                Icon(Icons.Default.Redo, "Redo")
                            }
                            Spacer(Modifier.width(4.dp))

                            // Save checkmark
                            IconButton(modifier = Modifier.width(if (photos.any { !it.isBackground }) 38.dp else 41.dp),
                                onClick = {
                                    val path = saveCanvasToBitmap(context, canvasSize, artworkDensity) {
                                        drawRect(canvasBgColor)
                                        renderArtwork()
                                    }
                                    if (path != null) onSave(path,starter?.title)
                                    else android.widget.Toast.makeText(context, "Could not save drawing", android.widget.Toast.LENGTH_SHORT).show()
                                },
                                enabled = lines.isNotEmpty() || photos.isNotEmpty()
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(36.dp)
                                        .clip(CircleShape)
                                        .background(
                                            Color(0xFF8042FF)
                                        ),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(Icons.Default.Done, "Save", tint = Color.White, modifier = Modifier.size(20.dp))
                                }
                            }
                        }
                    }

                    HorizontalDivider(color = dividerColor, thickness = 0.5.dp)

                    // ── Canvas drawing area ──────────────────────────────────
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .background(canvasBgColor).paperDots(contentTextColor)
                            .onSizeChanged { canvasSize = it }
                    ) {
                        Canvas(
                            modifier = Modifier
                                .fillMaxSize()
                                .pointerInput(Unit) {
                                    awaitEachGesture {
                                        awaitPointerEvent(androidx.compose.ui.input.pointer.PointerEventPass.Initial)
                                        showBrushPanel = false
                                        quickColors = false
                                    }
                                }
                                .pointerInput(currentTool, selectedBrush, selectedColor, strokeWidth, brushOpacity) {
                                    when (currentTool) {
                                        CanvasTool.BRUSH, CanvasTool.ERASER -> {
                                            detectDragGestures(
                                                onDragStart = { offset ->
                                                    showBrushPanel = false
                                                    quickColors = false
                                                    currentPoints.clear()
                                                    currentWidths.clear()
                                                    currentPoints.add(offset)
                                                    currentWidths.add(strokeWidth)
                                                    lastPointerPos = offset
                                                    smoothedWidth = strokeWidth
                                                },
                                                onDragCancel = {
                                                    currentPoints.clear()
                                                    currentWidths.clear()
                                                },
                                                onDragEnd = {
                                                    if (currentPoints.isNotEmpty()) {
                                                        undone.clear()
                                                        lines.add(ScribbleLine(
                                                            points = currentPoints.toList(),
                                                            widths = currentWidths.toList(),
                                                            color = if (currentTool == CanvasTool.ERASER) canvasBgColor else selectedColor,
                                                            opacity = if (currentTool == CanvasTool.ERASER) 1f else brushOpacity,
                                                            brushType = selectedBrush,
                                                            isEraser = currentTool == CanvasTool.ERASER
                                                        ))
                                                        currentPoints.clear()
                                                        currentWidths.clear()
                                                    }
                                                },
                                                onDrag = { change, _ ->
                                                    change.consume()
                                                    val curr = change.position
                                                    val velocity = sqrt(
                                                        (curr.x - lastPointerPos.x) * (curr.x - lastPointerPos.x) +
                                                        (curr.y - lastPointerPos.y) * (curr.y - lastPointerPos.y)
                                                    )
                                                    val targetWidth = when {
                                                        currentTool == CanvasTool.ERASER -> strokeWidth
                                                        selectedBrush == BrushType.CALLIGRAPHY -> {
                                                            val dx = kotlin.math.abs(curr.x - lastPointerPos.x)
                                                            val dy = kotlin.math.abs(curr.y - lastPointerPos.y)
                                                            if (dx > dy) strokeWidth * 1.8f else strokeWidth * 0.5f
                                                        }
                                                        else -> (strokeWidth * (1f - (velocity / 80f).coerceIn(0f, 0.6f)))
                                                            .coerceIn(strokeWidth * 0.4f, strokeWidth * 1.4f)
                                                    }
                                                    smoothedWidth = smoothedWidth * 0.7f + targetWidth * 0.3f
                                                    currentPoints.add(curr)
                                                    currentWidths.add(smoothedWidth)
                                                    lastPointerPos = curr
                                                }
                                            )
                                        }
                                        CanvasTool.PHOTO_MOVE -> {
                                            detectDragGestures(
                                                onDragStart = { offset ->
                                                    val idx = photos.indexOfLast { p ->
                                                        !p.isBackground &&
                                                        offset.x >= p.offset.x && offset.x <= p.offset.x + p.size.width &&
                                                        offset.y >= p.offset.y && offset.y <= p.offset.y + p.size.height
                                                    }
                                                    draggingPhotoIndex = idx
                                                    if (idx >= 0) { dragStartOffset = offset; photoStartOffset = photos[idx].offset }
                                                },
                                                onDragEnd = { draggingPhotoIndex = -1 },
                                                onDrag = { change, _ ->
                                                    change.consume()
                                                    if (draggingPhotoIndex >= 0) {
                                                        val delta = change.position - dragStartOffset
                                                        photos[draggingPhotoIndex] = photos[draggingPhotoIndex].copy(
                                                            offset = Offset(
                                                                (photoStartOffset.x + delta.x).coerceIn(0f, (canvasSize.width - photos[draggingPhotoIndex].size.width).coerceAtLeast(0f)),
                                                                (photoStartOffset.y + delta.y).coerceIn(0f, (canvasSize.height - photos[draggingPhotoIndex].size.height).coerceAtLeast(0f))
                                                            )
                                                        )
                                                    }
                                                }
                                            )
                                        }
                                    }
                                }
                        ) {
                            renderArtwork()
                            if (currentPoints.isNotEmpty()) {
                                drawBrushStroke(ScribbleLine(
                                    points = currentPoints.toList(),
                                    widths = currentWidths.toList(),
                                    color = if (currentTool == CanvasTool.ERASER) canvasBgColor else selectedColor,
                                    opacity = if (currentTool == CanvasTool.ERASER) 1f else brushOpacity,
                                    brushType = selectedBrush,
                                    isEraser = currentTool == CanvasTool.ERASER
                                ))
                            }
                        }

                        if (sampling) {
                            Box(Modifier.fillMaxSize().pointerInput(Unit) {
                                detectTapGestures { point ->
                                    val image = ImageBitmap(1,1)
                                    androidx.compose.ui.graphics.drawscope.CanvasDrawScope().draw(
                                        this, androidx.compose.ui.unit.LayoutDirection.Ltr, androidx.compose.ui.graphics.Canvas(image),
                                        Size(size.width.toFloat(),size.height.toFloat())
                                    ) {
                                        drawRect(canvasBgColor)
                                        translate(-point.x, -point.y) { renderArtwork() }
                                    }
                                    rememberColor(image.toPixelMap()[0,0])
                                    sampling = false
                                    showColorPicker = true
                                }
                            }) {
                                Text("Tap the drawing to pick a color", Modifier.align(Alignment.TopCenter)
                                    .padding(12.dp).background(surfaceBarColor,CircleShape).padding(10.dp))
                            }
                        }
                        if (currentTool == CanvasTool.PHOTO_MOVE) {
                            photos.filter { !it.isBackground }.forEach { photo ->
                                Box(modifier = Modifier
                                    .offset { androidx.compose.ui.unit.IntOffset(photo.offset.x.toInt(), photo.offset.y.toInt()) }
                                    .size(with(artworkDensity) { photo.size.width.toDp() }, with(artworkDensity) { photo.size.height.toDp() })
                                    .border(2.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.7f), RoundedCornerShape(4.dp)))
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth().shadow(4.dp,RoundedCornerShape(topStart = 26.dp, topEnd = 26.dp))
                            .background(surfaceBarColor).padding(horizontal = 20.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        ToolSample(selectedBrush, selectedColor, strokeWidth, brushOpacity, currentTool == CanvasTool.ERASER, Modifier.size(50.dp, 46.dp).clickable(onClickLabel = "Brush size and opacity") {
                            quickColors = false
                            showColorPicker = false
                            showBrushPanel = !showBrushPanel
                        })
                        Spacer(Modifier.width(14.dp))
                        Slider(
                            value = strokeWidth,
                            onValueChange = { strokeWidth = it },
                            valueRange = 2f..48f,
                            modifier = Modifier.weight(1f),
                            thumb = { Box(Modifier.size(17.dp).shadow(3.dp, CircleShape).background(Color.White, CircleShape)
                                .border(1.dp, Color(0xFFB495FA), CircleShape)) },
                            track = {
                                Box(Modifier.fillMaxWidth().height(7.dp).clip(CircleShape).background(Color(0x447450A0))) {
                                    Box(Modifier.fillMaxWidth(((strokeWidth-2)/46).coerceIn(0f,1f)).fillMaxHeight().background(Color(0xFF8247FF)))
                                }
                            }
                        )
                        Spacer(Modifier.width(10.dp))
                        Text(strokeWidth.toInt().toString() + " px", fontWeight = FontWeight.Bold, fontSize = 14.sp)
                    }



                    // Stationery dock
                    Surface(
                        color = surfaceBarColor,
                        tonalElevation = 0.dp,
                        modifier = Modifier
                            .fillMaxWidth()
                            .navigationBarsPadding()
                    ) {
                        Row(
                            verticalAlignment = Alignment.Bottom,
                            horizontalArrangement = Arrangement.SpaceEvenly,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(120.dp).clipToBounds()
                                .padding(horizontal = 7.dp)
                        ) {
                            // 2. Rainbow Color Swatch Circle (Image 1)
                            RainbowColorSwatch(
                                selectedColor = selectedColor,
                                opacity = brushOpacity,
                                onClick = {
                                    showBrushPanel = false
                                    if (showColorPicker) { showColorPicker = false; rememberColor(selectedColor) }
                                    else if (quickColors) {
                                        quickColors = false
                                        showColorPicker = true
                                    } else quickColors = true
                                },
                                modifier = Modifier.padding(bottom = 26.dp, end = 5.dp)
                            )

                            listOf(
                                PenInstrument.FOUNTAIN to BrushType.CALLIGRAPHY,
                                PenInstrument.BALLPOINT to BrushType.PEN,
                                PenInstrument.PENCIL to BrushType.PENCIL,
                                PenInstrument.HIGHLIGHTER to BrushType.MARKER,
                                PenInstrument.PAINT to BrushType.WATERCOLOR
                            ).forEach { (instrument, brush) ->
                                val active = currentTool == CanvasTool.BRUSH && selectedBrush == brush
                                Stationery(instrument, active, isDark) {
                                    switchTo(brush)
                                }
                            }
                            // 7. Eraser Tool (ERASER)
                            Stationery(
                                pen = PenInstrument.ERASER,
                                active = (currentTool == CanvasTool.ERASER),
                                dark = isDark,
                                click = {
                                    if (currentTool == CanvasTool.ERASER && lines.isNotEmpty()) {
                                        confirmClear = true
                                    } else {
                                        switchTo(null)
                                    }
                                }
                            )
                        }
                    }
                }

                AnimatedVisibility(
                    visible = quickColors || showBrushPanel,
                    enter = fadeIn() + slideInVertically { it / 6 },
                    exit = androidx.compose.animation.ExitTransition.None, modifier = Modifier.align(Alignment.BottomCenter)
                ) {
                    val dismiss = { quickColors = false; showBrushPanel = false }
                    val anchor = when {
                        !showBrushPanel -> .105f
                        currentTool == CanvasTool.ERASER -> .91f
                        selectedBrush == BrushType.CALLIGRAPHY -> .24f
                        selectedBrush == BrushType.PEN -> .375f
                        selectedBrush == BrushType.PENCIL -> .51f
                        selectedBrush == BrushType.MARKER -> .645f
                        else -> .775f
                    }
                    BoxWithConstraints(Modifier.fillMaxSize(), contentAlignment = Alignment.BottomStart) {
                        val panelWidth = minOf(if (showBrushPanel) 235.dp else 262.dp, maxWidth - 22.dp)
                        val animatedAnchor by androidx.compose.animation.core.animateFloatAsState(anchor,
                            animationSpec = tween(135), label = "tool popup position")
                        val tip = maxWidth * animatedAnchor
                        val left = (tip - panelWidth / 2).coerceIn(11.dp, maxWidth - panelWidth - 11.dp)

                        Surface(modifier = Modifier.offset(x = left)
                            .navigationBarsPadding().padding(bottom = 181.dp)
                            .width(panelWidth),
                            color = surfaceBarColor, shape = RoundedCornerShape(23.dp), shadowElevation = 9.dp, onClick = {}) {
                            if (showBrushPanel) {
                                Column(Modifier.verticalScroll(rememberScrollState()).padding(horizontal = 14.dp, vertical = 8.dp)) {
                                    ToolSample(selectedBrush,selectedColor,strokeWidth,brushOpacity,currentTool == CanvasTool.ERASER)
                                    key(selectedBrush,currentTool) {
                                        BrushControl("Size", strokeWidth, 2f..48f, strokeWidth.toInt().toString()+" px") { strokeWidth = it }
                                        BrushControl("Opacity", brushOpacity, .05f..1f, (brushOpacity*100).toInt().toString()+"%") { brushOpacity = it }
                                    }
                                }
                            } else {
                                Box(Modifier.padding(11.dp)) {
                                    ColorDots((listOf(selectedColor) + recent + DefaultSwatches.drop(1) + DefaultSwatches).distinct(), selectedColor) {
                                        if (it == selectedColor) showColorPicker = true else rememberColor(it)
                                        dismiss()
                                    }
                                }
                            }
                        }
                        Canvas(Modifier.offset(x = tip - 11.dp).navigationBarsPadding().padding(bottom = 170.dp).size(22.dp,12.dp)) {
                            drawPath(Path().apply {
                                moveTo(0f,0f)
                                lineTo(size.width,0f)
                                lineTo(size.width/2,size.height)
                                close()
                            },surfaceBarColor)
                        }
                    }
                }
                // ── Color Picker Card Overlay (Floating above pen dock, Image 5) ──
                AnimatedVisibility(
                    visible = showColorPicker,
                    enter = fadeIn(tween(200)) + slideInVertically(tween(250)) { it / 2 },
                    exit = androidx.compose.animation.ExitTransition.None,
                    modifier = Modifier.align(Alignment.BottomCenter)
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .navigationBarsPadding().padding(bottom = 106.dp)
                            .clickable(
                                interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() },
                                indication = null,
                                onClick = { rememberColor(selectedColor); showColorPicker = false }
                            ),
                        contentAlignment = Alignment.BottomCenter
                    ) {
                        Box(
                            modifier = Modifier
                                .imePadding()
                                .clickable(
                                    interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() },
                                    indication = null,
                                    onClick = {}
                                )
                        ) {
                            RingColorPickerCard(selectedColor, recent, { selectedColor = it }, {
                                rememberColor(selectedColor)
                                showColorPicker = false
                            }, {
                                showColorPicker = false
                                sampling = true
                            })
                        }
                    }
                }
            }
        }
    }
}

// ── Realistic Stationery Pen Types (Image 1) ──────────────────────────────────

enum class PenInstrument {
    BALLPOINT,
    FOUNTAIN,
    PENCIL,
    HIGHLIGHTER,
    PAINT,
    ERASER
}

// ── Rainbow Color Swatch (Matches Image 1) ────────────────────────────────────

@Composable
private fun RainbowColorSwatch(
    selectedColor: Color,
    opacity: Float,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .size(43.dp).shadow(4.dp, CircleShape).background(Color.White, CircleShape).padding(4.dp)
            .clip(CircleShape)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        // Rainbow sweep gradient ring
        Canvas(modifier = Modifier.fillMaxSize()) {
            val rainbowColors = listOf(
                Color(0xFFFF0000), Color(0xFFFF8800), Color(0xFFFFFF00),
                Color(0xFF00FF00), Color(0xFF00FFFF), Color(0xFF0000FF),
                Color(0xFFFF00FF), Color(0xFFFF0000)
            )
            drawCircle(
                brush = Brush.sweepGradient(rainbowColors),
                radius = size.minDimension / 2f - 1.dp.toPx(),
                style = Stroke(width = 7.dp.toPx())
            )
        }
        // Inner selected color circle
        Box(
            modifier = Modifier
                .size(21.dp)
                .clip(CircleShape)
                .background(selectedColor.copy(alpha = opacity))
                .border(1.dp, if (isAppInDarkTheme()) Color.White.copy(alpha = 0.7f) else Color.Black.copy(alpha = 0.25f), CircleShape)
        )
    }
}

// ── Stagger animation wrapper ──────────────────────────────────────────────────

@Composable
private fun StaggeredToolbarItem(
    visible: Boolean,
    delayMs: Int,
    content: @Composable () -> Unit
) {
    var show by remember { mutableStateOf(false) }
    LaunchedEffect(visible) {
        if (visible) {
            kotlinx.coroutines.delay(delayMs.toLong())
            show = true
        }
    }
    AnimatedVisibility(
        visible = show,
        enter = fadeIn(tween(200)) + scaleIn(tween(200, easing = FastOutSlowInEasing), initialScale = 0.7f)
    ) {
        content()
    }
}

// ── Draw brush stroke ──────────────────────────────────────────────────────────

// ── Bitmap helpers ─────────────────────────────────────────────────────────────

private fun loadBitmapFromUri(context: Context, uri: Uri): Bitmap? {
    return try {
        context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it) }
    } catch (e: Exception) { null }
}

private fun saveCanvasToBitmap(
    context: Context,
    dimensions: IntSize,
    density: androidx.compose.ui.unit.Density,
    render: DrawScope.() -> Unit
): String? {
    return try {
        val image = ImageBitmap(dimensions.width, dimensions.height)
        androidx.compose.ui.graphics.drawscope.CanvasDrawScope().draw(
            density, androidx.compose.ui.unit.LayoutDirection.Ltr,
            androidx.compose.ui.graphics.Canvas(image),
            Size(dimensions.width.toFloat(), dimensions.height.toFloat()), render
        )
        val bitmap = image.asAndroidBitmap()
        val dir = File(context.filesDir, "scribbles").also { if (!it.exists()) it.mkdirs() }
        val file = File(dir, "scribble_${UUID.randomUUID()}.png")
        FileOutputStream(file).use { out -> bitmap.compress(Bitmap.CompressFormat.PNG, 100, out) }
        file.absolutePath
    } catch (e: Exception) { e.printStackTrace(); null }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun BrushControl(label: String, amount: Float, limits: ClosedFloatingPointRange<Float>, readout: String, change: (Float) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(label,Modifier.width(56.dp),fontSize = 13.sp,fontWeight = FontWeight.SemiBold)
        Slider(amount,change,Modifier.weight(1f).height(36.dp),valueRange = limits,
            thumb = { Box(Modifier.size(17.dp).shadow(3.dp,CircleShape).background(Color.White,CircleShape)
                .border(1.dp,Color(0xFFBB95FF),CircleShape)) },
            track = {
                Box(Modifier.fillMaxWidth().height(6.dp).clip(CircleShape).background(Color(0x447450A0))) {
                    Box(Modifier.fillMaxWidth(((amount-limits.start)/(limits.endInclusive-limits.start)).coerceIn(0f,1f))
                        .fillMaxHeight().background(Color(0xFF8147FF)))
                }
            })
        Text(readout,Modifier.padding(start = 5.dp).width(41.dp), fontSize = 12.sp,fontWeight = FontWeight.Bold)
    }
}
