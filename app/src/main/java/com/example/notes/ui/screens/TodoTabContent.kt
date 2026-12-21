/*
 * Copyright (c) 2026 Soham Tawde. All rights reserved.
 * Scribbly - Notes & Tasks for Android
 */

package com.example.notes.ui.screens

import android.Manifest
import android.app.DatePickerDialog
import android.app.TimePickerDialog
import android.content.pm.PackageManager
import android.os.Build
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.*
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.StartOffset
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.staggeredgrid.LazyVerticalStaggeredGrid
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridCells
import androidx.compose.foundation.lazy.staggeredgrid.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.AccessTime
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import androidx.compose.ui.graphics.*
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.notes.data.local.TodoEntity
import com.example.notes.ui.components.isAppInDarkTheme
import com.example.notes.ui.viewmodel.NoteViewModel
import java.text.SimpleDateFormat
import java.util.*
import kotlin.math.absoluteValue

// ─────────────────────────────────────────────────────────────────────────────
// Sticky Notes Pinboard ("Today's Notes")
// ─────────────────────────────────────────────────────────────────────────────

@Composable
fun TodoTabContent(
    viewModel: NoteViewModel,
    modifier: Modifier = Modifier,
    onBack: () -> Unit = {},
    onAdd: () -> Unit = {}
) {
    val cat = LocalCat.current
    val todos by viewModel.todos.collectAsStateWithLifecycle()
    val isDark = isAppInDarkTheme()

    var searchQuery by remember { mutableStateOf("") }
    var isSearchActive by remember { mutableStateOf(false) }
    var todoToDelete by remember { mutableStateOf<TodoEntity?>(null) }

    // Stable order (newest first). The DB sorts completed tasks to the bottom, which made
    // cards jump between columns on every tap, so the user would hit the wrong note.
    val filteredTodos = remember(todos, searchQuery) {
        val base = todos.sortedByDescending { it.id }
        if (searchQuery.isBlank()) base
        else base.filter {
            it.title.contains(searchQuery, ignoreCase = true) ||
            (it.locationName?.contains(searchQuery, ignoreCase = true) == true)
        }
    }

    val completedCount = remember(todos) { todos.count { it.isCompleted } }
    val totalCount = todos.size

    var grid by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf(true) }
    val ink = MaterialTheme.colorScheme.onBackground
    Box(modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).paperDots(ink)) {
        Column(Modifier.fillMaxSize().padding(horizontal = 15.dp)) {
            Row(Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.background).padding(vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back") }
                Text("Tasks", fontSize = 23.sp, fontWeight = FontWeight.Black, color = ink)
                Spacer(Modifier.weight(1f))
                IconButton(onClick = {
                    isSearchActive = !isSearchActive
                    if (!isSearchActive) searchQuery = ""
                }) { Icon(if (isSearchActive) Icons.Default.Close else Icons.Default.Search, "Search tasks") }
                IconButton(onClick = { grid = !grid }) {
                    Icon(if (grid) Icons.Default.GridView else Icons.Default.ViewAgenda, "Change layout")
                }
            }
            if (isSearchActive) {
                OutlinedTextField(value = searchQuery, onValueChange = { searchQuery = it },
                    placeholder = { Text("Search tasks and places") }, singleLine = true,
                    modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(22.dp))
            }
            if (totalCount > 0) {
                Row(Modifier.fillMaxWidth().padding(vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text("Pinned", fontSize = 17.sp, fontWeight = FontWeight.Black)
                    Text("  " + totalCount + "  ",lineHeight = 17.sp,modifier =  Modifier.padding(start = 7.dp)
                        .background(ink.copy(alpha = .08f),CircleShape),fontSize = 12.sp)
                    Spacer(Modifier.weight(1f))
                    Text("$completedCount of $totalCount done", fontSize = 12.sp, color = ink.copy(alpha = .72f))
                }
            }
            // ── Pinboard Canvas (Organic Sticky Notes) ─────────────────────
            if (filteredTodos.isEmpty()) {
                // Empty Pinboard State
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(Icons.Default.PushPin, null, Modifier.size(36.dp).rotate(38f), tint = MaterialTheme.colorScheme.primary)
                        Spacer(Modifier.height(12.dp))
                        Text(if (isSearchActive) "No matching tasks" else "No pinned tasks yet",
                            fontWeight = FontWeight.Black, fontSize = 19.sp)
                        Spacer(Modifier.height(12.dp))
                        Button(onClick = onAdd) { Text("Add a task") }
                    }
                }
            } else {
                LazyVerticalStaggeredGrid(
                    columns = StaggeredGridCells.Fixed(if (grid) 2 else 1),
                    horizontalArrangement = Arrangement.spacedBy(11.dp),
                    verticalItemSpacing = 18.dp,
                    contentPadding = PaddingValues(top = 8.dp, bottom = 120.dp),
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                ) {
                    itemsIndexed(filteredTodos, key = { _, todo -> todo.id }) { index, todo ->
                        StickyNoteCard(
                            todo = todo,
                            index = index,
                            isDark = isDark,
                            onToggleComplete = { viewModel.toggleTodoCompletion(todo)
                                cat.react(if (todo.isCompleted) "Mrrp! Another go?" else "Purrr… one down! High paw!")
                            },
                            onDelete = { todoToDelete = todo }
                        )
                    }
                }
            }
        }

        // Delete confirmation dialog
        todoToDelete?.let { todo ->
            AlertDialog(
                onDismissRequest = { todoToDelete = null },
                title = { Text("Delete task?") },
                text = { Text("Are you sure you want to remove \"${todo.title}\" from your board?") },
                confirmButton = {
                    TextButton(
                        onClick = {
                            viewModel.deleteTodo(todo)
                            todoToDelete = null
                        }
                    ) {
                        Text("Delete", color = MaterialTheme.colorScheme.error)
                    }
                },
                dismissButton = {
                    TextButton(onClick = { todoToDelete = null }) {
                        Text("Cancel")
                    }
                }
            )
        }
    }
}

// ─────────────────────────────────────────────────────────────────────────────
// Sticky Note Card (Matches organic reference image)
// ─────────────────────────────────────────────────────────────────────────────

@Composable
fun StickyNoteCard(
    todo: TodoEntity,
    index: Int,
    isDark: Boolean,
    onToggleComplete: () -> Unit,
    onDelete: () -> Unit
) {
    val idNum = todo.id.toInt().absoluteValue
    val paperColor = com.example.notes.ui.components.paperCardColor(todo.id,isDark)
    val textColor = MaterialTheme.colorScheme.onBackground
    val timeFormat = remember { SimpleDateFormat("hh:mm a", Locale.getDefault()) }
    val dateFormat = remember { SimpleDateFormat("dd MMM", Locale.getDefault()) }

    val interaction = remember { MutableInteractionSource() }
    val isPressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (isPressed) 0.95f else 1f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium),
        label = "stickyScale"
    )

    // ── Floppy paper physics ─────────────────────────────────────────
    val pivot = TransformOrigin(.88f,.1f)
    val swayAmp = if (todo.isCompleted) 0.6f else 1.6f
    val infinite = rememberInfiniteTransition(label = "stickyFlop")
    val sway by infinite.animateFloat(
        initialValue = -1f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(2000 + (idNum % 5) * 350, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse,
            initialStartOffset = StartOffset((idNum % 7) * 230)
        ),
        label = "stickySway"
    )
    val wobble = remember { Animatable(0f) }
    val drop = remember { Animatable(0f) }
    val scope = rememberCoroutineScope()

    // Entry: note drops in and flops on its pin until it settles
    LaunchedEffect(todo.id) {
        delay((index % 8) * 70L)
        launch { drop.animateTo(1f, spring(dampingRatio = 0.55f, stiffness = Spring.StiffnessLow)) }
        wobble.snapTo(if (idNum % 2 == 0) 12f else -12f)
        wobble.animateTo(0f, spring(dampingRatio = 0.22f, stiffness = 90f))
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .graphicsLayer {
                transformOrigin = pivot
                cameraDistance = 14f * density
                scaleX = scale
                scaleY = scale
                rotationZ = sway * swayAmp + wobble.value
                rotationX = sway * 2.5f + wobble.value * 0.9f
                translationY = (1f - drop.value) * -60.dp.toPx()
                alpha = drop.value.coerceIn(0f, 1f)
            }
            .clickable(
                interactionSource = interaction,
                indication = null,
                onClick = {
                    scope.launch {
                        wobble.snapTo(if (sway > 0f) -9f else 9f)
                        wobble.animateTo(0f, spring(dampingRatio = 0.2f, stiffness = 110f))
                    }
                    onToggleComplete()
                }
            )
    ) {
        Card(
            shape = RoundedCornerShape(14.dp),
            colors = CardDefaults.cardColors(containerColor = paperColor, contentColor = textColor),
            elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
            border = androidx.compose.foundation.BorderStroke(1.dp,textColor.copy(alpha = .10f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(Modifier.padding(start = 11.dp, end = 8.dp, top = 12.dp, bottom = 5.dp)) {
                Row(verticalAlignment = Alignment.Top) {
                    Text(todo.title, Modifier.weight(1f), fontWeight = FontWeight.Black, fontSize = 14.sp, letterSpacing = (-.3).sp,
                        lineHeight = 19.sp, textDecoration = if (todo.isCompleted) TextDecoration.LineThrough else TextDecoration.None)
                    Icon(Icons.Default.PushPin, null, Modifier.size(18.dp).rotate(40f), tint = MaterialTheme.colorScheme.primary)
                }
                Spacer(Modifier.height(15.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(if (todo.isCompleted) Icons.Default.CheckBox else Icons.Default.CheckBoxOutlineBlank,
                        if (todo.isCompleted) "Completed" else "Incomplete", Modifier.size(18.dp),
                        tint = if (todo.isCompleted) MaterialTheme.colorScheme.primary else textColor)
                    Text(if (todo.isCompleted) "Done" else "To do", Modifier.padding(start = 6.dp), fontSize = 13.sp)
                }
                todo.dueDate?.let { due ->
                    val date = Date(due)
                    val stamp = if (isSameDay(date,Date())) timeFormat.format(date)
                        else dateFormat.format(date) + " · " + timeFormat.format(date)
                    Text(stamp, Modifier.padding(top = 6.dp), fontSize = 12.sp, lineHeight = 16.sp)
                }
                Row(Modifier.fillMaxWidth().padding(top = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.weight(1f)) {
                        Text(todo.locationName?.takeIf { it.isNotBlank() } ?: "Task",
                            Modifier.background(Color.White.copy(alpha = if (isDark) .15f else .65f),CircleShape)
                                .padding(horizontal = 8.dp, vertical = 4.dp), maxLines = 2,
                            overflow = TextOverflow.Ellipsis, fontSize = 11.sp, lineHeight = 14.sp)
                    }
                    IconButton(onDelete,Modifier.size(34.dp)) {
                        Icon(Icons.Default.DeleteOutline, "Delete task", Modifier.size(17.dp))
                    }
                }
            }
        }
    }
}

private fun isSameDay(d1: Date, d2: Date): Boolean {
    val cal1 = Calendar.getInstance().apply { time = d1 }
    val cal2 = Calendar.getInstance().apply { time = d2 }
    return cal1.get(Calendar.YEAR) == cal2.get(Calendar.YEAR) &&
           cal1.get(Calendar.DAY_OF_YEAR) == cal2.get(Calendar.DAY_OF_YEAR)
}

// ─────────────────────────────────────────────────────────────────────────────
// Add Task Dialog (Sticky Note Creator)
// ─────────────────────────────────────────────────────────────────────────────

@Composable
fun AddTaskDialog(
    onDismiss: () -> Unit,
    onSave: (String, Long?, String?, Double?, Double?) -> Unit,
    viewModel: NoteViewModel
) {
    val context = LocalContext.current
    var title by remember { mutableStateOf("") }
    var dueDate by remember { mutableStateOf<Long?>(null) }
    var locationQuery by remember { mutableStateOf("") }

    val geocodingState = viewModel.geocodingState
    var selectedAddress by remember { mutableStateOf<String?>(null) }
    var latitude by remember { mutableStateOf<Double?>(null) }
    var longitude by remember { mutableStateOf<Double?>(null) }

    fun notifyUser(message: String) = Toast.makeText(context,message,Toast.LENGTH_LONG).show()
    fun granted(permission: String) = ContextCompat.checkSelfPermission(context,permission) == PackageManager.PERMISSION_GRANTED
    fun hasLocation() = granted(Manifest.permission.ACCESS_FINE_LOCATION) &&
        (Build.VERSION.SDK_INT < 29 || granted(Manifest.permission.ACCESS_BACKGROUND_LOCATION))
    val backgroundLocationLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        if (hasLocation()) viewModel.geocodeAddress(locationQuery)
        else notifyUser("For nearby reminders, choose Allow all the time in location settings.")
    }
    fun checkBackground() {
        if (hasLocation()) viewModel.geocodeAddress(locationQuery)
        else if (Build.VERSION.SDK_INT >= 29) backgroundLocationLauncher.launch(Manifest.permission.ACCESS_BACKGROUND_LOCATION)
    }
    val locationPermissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        if (granted(Manifest.permission.ACCESS_FINE_LOCATION)) checkBackground()
        else notifyUser("Nearby reminders need precise location.")
    }
    fun saveTask() = onSave(title.trim(),dueDate,selectedAddress,latitude,longitude)
    val notifications = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { allowed ->
        if (!allowed) notifyUser("Task saved without alerts. Enable notifications in app settings.")
        saveTask()
    }

    LaunchedEffect(geocodingState) {
        if (geocodingState is NoteViewModel.GeocodingResult.Success) {
            selectedAddress = geocodingState.address
            latitude = geocodingState.latitude
            longitude = geocodingState.longitude
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(Icons.Default.PushPin, null, Modifier.size(22.dp).rotate(40f), tint = MaterialTheme.colorScheme.primary)
                Text(
                    text = "Pin a task",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                )
            }
        },
        text = {
            Column(
                verticalArrangement = Arrangement.spacedBy(14.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                // Task / Note Name
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("What's on your mind?") },
                    placeholder = { Text("e.g. Call Boss 06:30 PM, Lunch time...") },
                    singleLine = false,
                    maxLines = 3,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                )

                // Date & Time Picker trigger
                OutlinedCard(
                    onClick = {
                        val calendar = Calendar.getInstance()
                        DatePickerDialog(
                            context,
                            { _, year, month, dayOfMonth ->
                                val pickedDate = Calendar.getInstance().apply {
                                    set(Calendar.YEAR, year)
                                    set(Calendar.MONTH, month)
                                    set(Calendar.DAY_OF_MONTH, dayOfMonth)
                                }
                                // Follow up with TimePicker
                                TimePickerDialog(
                                    context,
                                    { _, hourOfDay, minute ->
                                        pickedDate.set(Calendar.HOUR_OF_DAY, hourOfDay)
                                        pickedDate.set(Calendar.MINUTE, minute)
                                        pickedDate.set(Calendar.SECOND,0)
                                        pickedDate.set(Calendar.MILLISECOND,0)
                                        dueDate = pickedDate.timeInMillis
                                    },
                                    calendar.get(Calendar.HOUR_OF_DAY),
                                    calendar.get(Calendar.MINUTE),
                                    false
                                ).show()
                            },
                            calendar.get(Calendar.YEAR),
                            calendar.get(Calendar.MONTH),
                            calendar.get(Calendar.DAY_OF_MONTH)
                        ).show()
                    },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = if (dueDate == null) "Set Time / Due Date (Optional)" else {
                                SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.getDefault()).format(Date(dueDate!!))
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = if (dueDate == null) MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f) else MaterialTheme.colorScheme.onSurface
                        )
                        Icon(Icons.Outlined.AccessTime, contentDescription = "Pick Date & Time", tint = MaterialTheme.colorScheme.primary)
                    }
                }

                // Geolocation input
                Column(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedTextField(
                            value = locationQuery,
                            onValueChange = {
                                locationQuery = it
                                selectedAddress = null
                                latitude = null
                                longitude = null
                                viewModel.clearGeocodingState()
                            },
                            label = { Text("Location Reminder") },
                            singleLine = true,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.weight(1f)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        FilledTonalButton(
                            onClick = {
                                if (locationQuery.isBlank()) notifyUser("Enter a place first.")
                                else if (granted(Manifest.permission.ACCESS_FINE_LOCATION)) checkBackground()
                                else locationPermissionLauncher.launch(arrayOf(
                                    Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION))
                            },
                            contentPadding = PaddingValues(horizontal = 12.dp)
                        ) {
                            Text("Find")
                        }
                    }

                    Spacer(modifier = Modifier.height(6.dp))

                    when (geocodingState) {
                        is NoteViewModel.GeocodingResult.Loading -> {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Searching address...", style = MaterialTheme.typography.bodySmall)
                            }
                        }
                        is NoteViewModel.GeocodingResult.Success -> {
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(10.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Check,
                                        contentDescription = "Success",
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = geocodingState.address,
                                        style = MaterialTheme.typography.bodySmall,
                                        maxLines = 2,
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                            }
                        }
                        is NoteViewModel.GeocodingResult.Error -> {
                            Text(
                                text = geocodingState.message,
                                color = MaterialTheme.colorScheme.error,
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                        else -> {}
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (title.isNotBlank()) {
                        when {
                            locationQuery.isNotBlank() && (latitude == null || !hasLocation()) ->
                                notifyUser("Find the location or clear it before saving.")
                            dueDate != null && dueDate!! <= System.currentTimeMillis() ->
                                notifyUser("Choose a future time.")
                            (dueDate != null || latitude != null) && Build.VERSION.SDK_INT >= 33 &&
                                !granted(Manifest.permission.POST_NOTIFICATIONS) ->
                                notifications.launch(Manifest.permission.POST_NOTIFICATIONS)
                            else -> saveTask()
                        }
                    }
                },
                enabled = title.isNotBlank()
            ) {
                Text("Pin task")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}
