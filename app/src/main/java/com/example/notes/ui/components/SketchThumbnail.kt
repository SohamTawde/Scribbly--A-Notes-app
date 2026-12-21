package com.example.notes.ui.components

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import androidx.compose.runtime.*
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import com.example.notes.data.local.VaultMedia
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

internal data class SketchThumbnail(val image: ImageBitmap, val scene: Boolean)

@Composable
internal fun sketchThumbnail(path: String): SketchThumbnail? {
    val source = VaultMedia.image(path)
    return key(path) {
        produceState<SketchThumbnail?>(null, source) {
            if (source != null) value = withContext(Dispatchers.Default) { makePreview(source) }
        }.value
    }
}

// Only work on a downsampled copy. The full canvas and its paper stay intact.
private fun makePreview(source: Any): SketchThumbnail? {
    val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    fun decode() = when (source) {
        is File -> BitmapFactory.decodeFile(source.path, opts)
        is ByteArray -> BitmapFactory.decodeByteArray(source, 0, source.size, opts)
        else -> null
    }
    decode()
    while (maxOf(opts.outWidth,opts.outHeight) / opts.inSampleSize.coerceAtLeast(1) > 1024) {
        opts.inSampleSize = opts.inSampleSize.coerceAtLeast(1) * 2
    }
    opts.inJustDecodeBounds = false
    val input = decode() ?: return null
    val w = input.width
    val h = input.height
    val pixels = IntArray(w*h)
    input.getPixels(pixels,0,w,0,0,w,h)
    val paper = listOf(pixels.first(),pixels[w-1],pixels.last(),pixels[w*(h-1)])
        .groupingBy { it }.eachCount().maxBy { it.value }
    if (paper.value < 3) return SketchThumbnail(input.asImageBitmap(),true)
    var left = w
    var top = h
    var right = -1
    var bottom = -1
    var count = 0
    pixels.forEachIndexed { i, pixel ->
        if (pixel != paper.key) {
            val x = i % w
            val y = i / w
            left = minOf(left,x)
            right = maxOf(right,x)
            top = minOf(top,y)
            bottom = maxOf(bottom,y)
            count++
        }
    }
    if (count == 0) return SketchThumbnail(input.asImageBitmap(),false)
    val width = right-left+1
    val height = bottom-top+1
    val scene = count > width*height*.53f
    if (!scene) {
        for (i in pixels.indices) if (pixels[i] == paper.key) pixels[i] = Color.TRANSPARENT
    }
    val image = Bitmap.createBitmap(pixels,top*w+left,w,width,height,Bitmap.Config.ARGB_8888)
    return SketchThumbnail(image.asImageBitmap(),scene)
}
