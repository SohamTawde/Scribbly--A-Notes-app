package com.example.notes.ui.screens

import android.content.Context
import androidx.compose.foundation.gestures.detectDragGestures
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.*
import androidx.compose.ui.semantics.*
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.animation.core.*
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.layout.layout
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.*
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.notes.ui.components.SketchStarter
import kotlin.math.*

internal class CatState(context: Context) {
    private val prefs = context.getSharedPreferences("little-guy", Context.MODE_PRIVATE)
    var mode by mutableStateOf(prefs.getString("mode","Hide") ?: "Hide")
        private set
    var target by mutableStateOf(Offset.Unspecified)
    val reactions = kotlinx.coroutines.flow.MutableSharedFlow<String>(extraBufferCapacity = 4)
    private var lastReaction = 0L
    fun react(line: String, casual: Boolean = false) {
        if (mode == "Hide" || mode == "Nap") return
        val now = android.os.SystemClock.elapsedRealtime()
        if (casual && now-lastReaction < 3400) return
        lastReaction = now
        reactions.tryEmit(line)
    }
    fun command(action: String) {
        mode = action
        prefs.edit().putString("mode",action).apply()
    }
}

internal val LocalCat = staticCompositionLocalOf<CatState> { error("Missing companion state") }

@Composable
internal fun CatSetting() {
    val cat = LocalCat.current
    Row(Modifier.fillMaxWidth().padding(16.dp),verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text("Little Guy",style = MaterialTheme.typography.titleMedium)
            Text("A cat that follows your touch. Tap for commands or drag to park.",style = MaterialTheme.typography.bodySmall)
        }
        Switch(cat.mode != "Hide", { cat.command(if (it) "Follow" else "Hide") })
    }
}

// Observe touches on the notes workspace without consuming scroll, swipe or tap events.
internal fun Modifier.followTouches(cat: CatState) = pointerInput(cat) {
    awaitPointerEventScope {
        while (true) {
            val change = awaitPointerEvent(PointerEventPass.Final).changes.firstOrNull() ?: continue
            if (change.previousPressed && !change.pressed && !change.isConsumed) {
                cat.react(listOf("Mrrp! What’s over there?", "Meow! I saw that tap.", "Prrrp… I’m watching.", "Mew! Another clue?").random(), casual = true)
            }
            if (cat.mode == "Follow" && !change.isConsumed && change.pressed) {
                cat.target = change.position
            }
        }
    }
}

@Composable
internal fun LittleGuy(cat: CatState) {
    if (cat.mode == "Hide") return
    val density = LocalDensity.current
    var menu by remember { mutableStateOf(false) }
    var sound by remember { mutableStateOf("") }
    var prompt by remember { mutableStateOf("") }
    var jumping by remember { mutableStateOf(false) }
    val jump = remember { Animatable(0f) }
    val asleep = cat.mode == "Nap"
    val seated = remember { SketchStarter.CAT.render(scale = 2).asImageBitmap() }
    LaunchedEffect(sound) {
        if (sound.isNotEmpty()) { delay(3100); sound = "" }
    }
    LaunchedEffect(cat,menu,jumping) {
        if (!menu && !jumping) cat.reactions.collect { sound = it }
    }
    val breath = if (asleep) rememberInfiniteTransition(label="Nap").animateFloat(
        0f, 1f, infiniteRepeatable(tween(2100), RepeatMode.Reverse), label="Breathing"
    ).value else 0f
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val right = with(density) { (maxWidth-76.dp).toPx().coerceAtLeast(0f) }
        val floor = with(density) { (maxHeight-145.dp).toPx().coerceAtLeast(0f) }
        val top = min(floor,with(density) { 72.dp.toPx() })
        fun bounded(pt: Offset) = Offset(pt.x.coerceIn(0f,right),pt.y.coerceIn(top,floor))
        var pos by remember { mutableStateOf(Offset(right,floor)) }
        var west by remember { mutableStateOf(false) }
        var walking by remember { mutableStateOf(false) }
        var phase by remember { mutableFloatStateOf(0f) }
        var dragging by remember { mutableStateOf(false) }
        val unit = density.density
        var stride by remember { mutableFloatStateOf(0f) }
        LaunchedEffect(jumping,right,floor) {
            jump.snapTo(0f)
            if (jumping) {
                west = pos.x > right/2
                stride = (if (west) -1 else 1) * min(130*unit, max(pos.x,right-pos.x))
                jump.animateTo(1f, tween(820, easing = LinearEasing))
                pos = bounded(pos + Offset(stride,0f))
                jumping = false
            }
        }
        fun move(next: Offset) {
            val delta = next-pos
            pos = next
            if (delta.getDistance() > .1f*unit) {
                walking = true
                phase = (phase + delta.getDistance()*.065f/unit) % (2*PI.toFloat())
            }
        }
        LaunchedEffect(right,floor) { pos = bounded(pos) }
        LaunchedEffect(cat.target,cat.mode,menu,jumping) {
            if (cat.mode == "Follow" && !menu && !jumping && cat.target != Offset.Unspecified) {
                delay(2100)
                cat.target = Offset.Unspecified
            }
        }
        LaunchedEffect(cat.mode,menu,jumping,right,floor,dragging) {
            if (dragging) return@LaunchedEffect
            walking = false
            if (cat.mode != "Follow" || menu || jumping) return@LaunchedEffect
            // Update the destination between frames without restarting the gait.
            var last = 0L
            var resting = 0L
            while (true) {
                val now = withFrameNanos { it }
                val dt = if (last==0L) 16f else ((now-last)/1e6f).coerceIn(1f,40f)
                last = now
                val target = cat.target
                val goal = if (target == Offset.Unspecified) Offset(right,floor) else {
                    val delta = target - pos - Offset(36f,26f)*unit
                    val distance = delta.getDistance()
                    if (distance <= 62*unit) pos else bounded(pos + delta*(1-60*unit/distance))
                }
                val delta = goal-pos
                if (delta.getDistance()>unit) {
                    resting = 0L
                    if (abs(delta.x)>8*unit) west = delta.x<0
                    move(pos + delta*min(1-exp(-dt/65f),dt*.46f*unit/delta.getDistance()))
                } else {
                    if (resting==0L) resting = now
                    if (!walking || now-resting>=150_000_000L) {
                        walking = false
                        last = 0L
                        snapshotFlow { cat.target }.first { it != target }
                    }
                }
            }
        }
        fun command(action: String) {
            menu = false
            prompt = ""
            jumping = action == "Jump"
            if (jumping) {
                if (asleep) cat.command("Stay")
            } else if (action in listOf("Follow","Stay","Nap","Hide")) {
                cat.target = Offset.Unspecified
                cat.command(action)
            }
            sound = when(action) {
                "Follow" -> "Mrrp! Lead the way."
                "Stay" -> "Prrr… I’ll guard this spot."
                "purr", "pet", "cuddle" -> "Purrr… behind the ears, please."
                "Nap" -> "Mew… five more minutes."
                "Jump" -> "Mrrrow! Got it!"
                "chirp", "bird" -> "Ekekek! A bird on the sill!"
                "hiss" -> "Hssss… was that a vacuum?"
                "meow", "hello", "hi", "hey" -> "Meow! What are we making?"
                "help" -> "Mrrp! Try jump, nap, stay or follow."
                else -> when {
                    asleep -> "Mmmrr… talk after my nap?"
                    "love" in action -> "Prrrr… I love you too."
                    "how are" in action -> "Mew! A little hungry. You?"
                    "draw" in action || "sketch" in action -> "Chirrup! Draw me chasing a star."
                    "sad" in action || "tired" in action -> "Purr… I’ll sit with you."
                    "food" in action || "treat" in action -> "MEOW! Did you open a can?"
                    "thank" in action -> "Mrrp! Always happy to lend a paw."
                    else -> listOf("Meow? Tell me more.", "Mrrp… I’m all ears.", "Mew! What happens next?").random()
                }
            }
        }
        val t = if (jumping) jump.value else 0f
        val flight = ((t-.16f)/.65f).coerceIn(0f,1f)
        val lift = 4*flight*(1-flight)
        val squash = max(0f,1-abs(t-.16f)/.16f)*.22f +
            max(0f,1-abs(t-.81f)/.11f)*.21f - max(0f,1-abs(t-.92f)/.08f)*.05f
        val rise = lift*min(68*unit,(pos.y-10*unit).coerceAtLeast(0f))
        val left = pos.x + stride*flight
        val pitch = -24f*sin(2*PI.toFloat()*flight)
        val facing = if ((walking || jumping) && west) -1f else 1f
        Box(Modifier.offset { IntOffset(left.roundToInt(),pos.y.roundToInt()) }.size(72.dp,52.dp)) {
            Canvas(Modifier.fillMaxSize()) {
                val w = size.width*(.6f-.28f*lift)
                drawOval(Color(0x28291849), Offset((size.width-w)/2,size.height-5.dp.toPx()),Size(w,5.dp.toPx()))
            }
            val sprite = Modifier.fillMaxSize().graphicsLayer {
                transformOrigin = TransformOrigin(.5f,1f)
                translationY = -rise
                rotationZ = pitch*facing
                scaleX = (1 + .19f*lift - .08f*squash)*facing
                scaleY = 1-squash-lift*.08f-breath*.075f
            }
            if (asleep || walking || jumping) {
                CatPose(sprite,asleep,jumping,phase,flight)
            } else Image(seated,null,sprite)
            if (asleep) Text("z Z",Modifier.align(Alignment.TopEnd).graphicsLayer {
                translationY = -breath*8.dp.toPx()
                alpha = .4f+breath*.6f
            },fontSize=12.sp)
            if (sound.isNotEmpty() && !menu) {
                Surface(Modifier.align(Alignment.TopCenter).layout { measurable, constraints ->
                    val child = measurable.measure(constraints.copy(maxWidth=min(192.dp.roundToPx(),(right+64*unit).toInt()),maxHeight=100.dp.roundToPx()))
                    layout(constraints.maxWidth,constraints.maxHeight) {
                        val start = ((constraints.maxWidth-child.width)/2f).coerceIn(-left,right-left+constraints.maxWidth-child.width)
                        val above = child.height + 10*unit + if (jumping) 80*unit else 0f
                        child.place(start.roundToInt(),if (pos.y < above) (54*unit).roundToInt() else -above.roundToInt())
                    }
                },shape=RoundedCornerShape(14.dp),shadowElevation=2.dp) {
                    Text(sound,Modifier.padding(horizontal=11.dp,vertical=8.dp),fontSize=13.sp,lineHeight=17.sp)
                }
            }
            Box(Modifier.fillMaxSize().semantics { contentDescription = "Little Guy commands" }
                .pointerInput(right,floor,top) {
                    detectDragGestures(
                        onDragStart = {
                            jumping = false
                            dragging = true
                            cat.command("Stay")
                        },
                        onDragEnd = { dragging = false; sound = "Mrrp! Nice view from here." },
                        onDragCancel = { dragging = false },
                        onDrag = { change,delta ->
                            change.consume()
                            if (abs(delta.x)>unit) west = delta.x<0
                            move(bounded(pos+delta))
                        }
                    )
                }.clickable { menu = true })
            DropdownMenu(menu,{menu=false},shape=RoundedCornerShape(24.dp)) {
                val actions = listOf("Follow","Stay","Jump","Nap","Hide")
                fun submit() {
                    val q = prompt.trim().lowercase().trimEnd('!','?','.')
                    command(actions.find { it.lowercase()==q } ?: when(q) {
                        "wake", "wake up", "follow me" -> "Follow"
                        "sleep" -> "Nap"
                        "sit" -> "Stay"
                        else -> q
                    })
                }
                OutlinedTextField(prompt,{prompt=it.take(64)},Modifier.width(216.dp).padding(horizontal=12.dp),
                    placeholder={ Text("Say meow…") },singleLine=true,shape=RoundedCornerShape(18.dp),
                    keyboardOptions=androidx.compose.foundation.text.KeyboardOptions(imeAction=androidx.compose.ui.text.input.ImeAction.Send),
                    keyboardActions=androidx.compose.foundation.text.KeyboardActions(onSend={submit()}),
                    trailingIcon={ TextButton(onClick={submit()}) { Text("Send") } })
                actions.forEach { action ->
                    DropdownMenuItem(text={Text(if (action==cat.mode) "✓  "+action else action)},onClick={command(action)})
                }
            }
        }
    }
}

private data class CatLayer(val path: Path,val part: String,val fill: Color,val ink: Color)
private object CatArt {
    private fun layer(d:String,part:String,fill:String,ink:String) = CatLayer(
        PathParser().parsePathString(d).toPath(),part,
        if (fill=="none") Color.Transparent else Color(android.graphics.Color.parseColor(fill)),
        Color(android.graphics.Color.parseColor(ink))
    )
    val nap = listOf(
        layer("M10 55C6 17 62 12 76 49Q86 72 35 68Q12 68 10 55Z", "", "#fffaf0", "#292136"),
        layer("M45 48L45 25L57 34Q66 31 74 34L86 24L88 46C94 70 41 70 45 48Z", "", "#fffaf0", "#292136"),
        layer("M49 37v-5l5 5M78 37l5-5v5M53 53l-1 2M80 53l-1 2", "", "#fffaf0", "#ff9194"),
        layer("M54 47q4 5 8 0M72 47q4 5 8 0M66 52h2M63 54q4 4 8 0M49 49l-11-2M49 54l-10 2M85 49l11-2M85 54l10 2", "", "none", "#292136"),
        layer("M21 42C16 61 46 55 59 59C68 62 64 70 54 70C28 71 1 69 10 43", "", "#fffaf0", "#292136"),
    )
    val walk = listOf(
        layer("M29 47C8 48 2 27 10 16Q16 10 18 17C19 21 11 38 31 37Z", "cat-tail", "#fffaf0", "#292136"),
        layer("M32 48L31 66Q33 70 44 68Q47 63 40 61L43 48Z", "paw0", "#e6d7c9", "#292136"),
        layer("M56 48L56 66Q58 70 69 68Q72 63 65 61L67 48Z", "paw1", "#e6d7c9", "#292136"),
        layer("M21 46Q22 28 47 30L70 31Q83 40 71 55Q50 61 28 56Q21 55 21 46Z", "", "#fffaf0", "#292136"),
        layer("M23 48L22 66Q25 70 36 68Q39 64 31 61L36 50", "paw2", "#fffaf0", "#292136"),
        layer("M50 50L49 66Q52 70 63 68Q66 64 58 61L63 49", "paw3", "#fffaf0", "#292136"),
        layer("M51 28L52 8L64 16Q72 13 79 16L90 7L92 29C96 52 47 52 51 28Z", "cat-head", "#fffaf0", "#292136"),
        layer("M56 18V15L60 19M84 18L87 15V19M60 33l-1 2M86 33l-1 2", "cat-head", "#fffaf0", "#ff9194"),
        layer("M67 26v3M84 25v3M74 31h3M71 33q3 4 5 0q3 3 5 0M55 30l-9-2M55 35l-9 1M90 30l8-2M90 35l8 1", "cat-head", "none", "#292136"),
    )

}

@Composable
private fun CatPose(modifier: Modifier, asleep: Boolean, jumping: Boolean, phase: Float, flight: Float) {
    Canvas(modifier) {
        val layers = when {
            asleep -> CatArt.nap
            else -> CatArt.walk
        }
        val factor = size.height/76f
        scale(factor,factor,Offset.Zero) {
            val arc = sin(PI.toFloat()*flight)
            layers.forEach { layer ->
                withTransform({
                    when(layer.part) {
                        "cat-head" -> if (jumping) {
                            translate(3*arc,4*arc)
                            rotate(12*sin(2*PI.toFloat()*flight),Offset(72f,30f))
                        } else translate(0f,cos(phase*2)*1.9f)
                        "cat-tail" -> rotate(if (jumping) -48*arc else sin(phase+.4f)*15,Offset(29f,43f))
                        "paw0","paw1","paw2","paw3" -> {
                            val side = if (layer.part=="paw0" || layer.part=="paw3") 1 else -1
                            if (jumping) {
                                // Hind legs trail on takeoff. Forepaws reach down first on landing.
                                val hind = layer.part=="paw0" || layer.part=="paw2"
                                val reach = if (hind) sin(PI.toFloat()*flight.pow(.78f))
                                    else sin(PI.toFloat()*(flight*1.18f).coerceAtMost(1f))
                                val pivot = if (hind) 32f else 58f
                                rotate(((if (hind) 62f else -68f)+side*9)*reach,Offset(pivot,49f))
                            } else translate(side*sin(phase)*5,-6*max(0f,cos(phase)*side))
                        }
                    }
                }) {
                    drawPath(layer.path,layer.fill)
                    drawPath(layer.path,layer.ink,style=Stroke(2.5f,cap=StrokeCap.Round,join=StrokeJoin.Round))
                }
            }
            if (asleep) {
                drawOval(Color(0xfffffaf0),Offset(66f,59f),Size(18f,10f))
                drawOval(Color(0xff292136),Offset(66f,59f),Size(18f,10f),style=Stroke(2.5f))
            }
        }
    }
}
