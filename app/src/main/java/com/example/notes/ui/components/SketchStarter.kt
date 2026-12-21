package com.example.notes.ui.components

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import androidx.core.graphics.PathParser

internal enum class SketchStarter(val title: String) {
    CAT("Little guy"), FOREST("Forest");

    fun render(sleeping: Boolean = false, scale: Int = 6): Bitmap {
        val bitmap = Bitmap.createBitmap(180*scale, (if (this == CAT) 120 else 160)*scale, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        canvas.scale(scale.toFloat(),scale.toFloat())
        val art = Artwork(canvas)
        if (this == CAT) art.cat(sleeping) else art.forest()
        return bitmap
    }
}

private class Artwork(val canvas: Canvas) {
    val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        strokeJoin = Paint.Join.ROUND
        strokeCap = Paint.Cap.ROUND
    }
    fun shape(d: String, fill: String? = null, stroke: String? = null, width: Float = 2f) {
        val path = PathParser.createPathFromPathData(d)!!
        if (fill != null) {
            paint.style = Paint.Style.FILL
            paint.color = Color.parseColor("#" + fill)
            canvas.drawPath(path, paint)
        }
        if (stroke != null) {
            paint.style = Paint.Style.STROKE
            paint.color = Color.parseColor("#" + stroke)
            paint.strokeWidth = width
            canvas.drawPath(path, paint)
        }
    }

    fun cat(sleeping: Boolean) {
        val ink = "201833"
        val fur = "FFFAEF"
        shape("M80 67 Q74 78 72 94 C63 87 53 87 52 73 C51 64 39 65 41 76 C44 94 62 95 63 101 Q48 110 60 111 L77 108 Q90 110 108 108 Q129 113 128 100 Q128 82 118 67 Z",fur,ink,2.6f)
        shape("M72 89 L69 98 M87 89 Q86 102 81 104 M113 89 Q114 101 118 103 M90 105 L90 108 M96 105 L96 108 M102 105 L102 108",stroke=ink)
        shape("M69 47 L70 17 Q70 11 75 14 L91 27 Q104 23 117 27 L132 14 Q137 10 137 17 L141 49 C145 84 61 84 69 47 Z",fur,ink,2.7f)
        shape("M76 28 L76 20 L83 27 M125 27 L131 20 L131 29",stroke="FE8E81",width=2.6f)
        if (sleeping) shape("M81 44 Q86 50 91 44 M114 44 Q119 50 124 44",stroke=ink,width=3f)
        else shape("M86 42 L86 47 M119 42 L119 47",stroke=ink,width=4.6f)
        shape("M99 50 Q103 48 107 50 Q103 56 99 50",ink,ink)
        shape("M95 54 Q98 59 103 53 Q107 59 111 54 M61 46 L77 49 M60 56 L76 55 M129 49 L147 46 M129 55 L147 57",stroke=ink,width=2.2f)
        shape("M79 54 l-2 4 M83 54 l-2 4 M87 54 l-2 4 M119 54 l-2 4 M123 54 l-2 4 M127 54 l-2 4",stroke="FF897F",width=2.5f)
        shape("M40 34 l9 5 M50 27 l5 6 M151 30 q0 -9 11 -9 M155 35 h12 M154 40 l7 4",stroke=ink)
    }

    fun pine(x: Float, y: Float, size: Float, fill: String) {
        canvas.save()
        canvas.translate(x,y)
        canvas.scale(size,size)
        shape("M-2 2 L-2 -41 H2 V2Z","704137","202033")
        shape("M0 -110 Q-7 -92 -16 -84 Q-12 -82 -7 -85 Q-12 -71 -22 -62 Q-19 -59 -10 -63 Q-16 -48 -26 -41 Q-21 -38 -13 -42 Q-22 -24 -31 -18 Q-24 -14 -15 -18 L-19 -12 Q-8 -13 0 -22 Q8 -13 19 -12 L15 -18 Q24 -14 31 -18 Q20 -25 13 -42 Q21 -38 26 -41 Q16 -48 10 -63 Q19 -59 22 -62 Q12 -71 7 -85 Q12 -82 16 -84 Q7 -92 0 -110 Z",fill,"202638",2f)
        shape("M0 -99 Q-4 -84 -10 -79 Q-8 -77 -4 -80 Q-8 -65 -17 -57 L-6 -63 Q-10 -50 -17 -46 L-5 -49 Q-9 -33 -20 -24 Q-6 -27 0 -39Z","779F82")
        shape("M-2 -79 L-5 -72 M1 -68 L6 -59 M1 -44 L5 -39 M-1 -38 L-6 -31",stroke="253242")
        canvas.restore()
    }

    fun forest() {
        canvas.drawColor(Color.parseColor("#C9F1DE"))
        shape("M9 24 Q9 20 17 20 Q24 12 32 21 Q39 20 40 24Z M106 20 Q106 14 117 14 Q127 -5 138 14 Q153 12 153 20Z M65 33 Q70 23 77 25 Q85 14 93 26 Q101 25 103 33Z","FFFFFA")
        shape("M0 80 L74 47 Q78 45 95 55 L127 35 Q133 32 143 40 L180 62 V132 H0Z","B4E2D9","85BEB3",2.4f)
        shape("M64 82 L130 36 L116 62 L131 51 L149 68 L142 51 L180 79 V119 H48Z","8BC7BB")
        shape("M0 79 Q31 64 80 99 Q135 74 180 64 V160 H0Z","94C894","33574C")
        pine(10f,108f,.58f,"68A477")
        pine(75f,121f,.57f,"539675")
        pine(104f,116f,.43f,"468C76")
        pine(131f,111f,.62f,"3B806F")
        pine(163f,109f,.80f,"376B65")
        shape("M0 93 Q32 97 69 116 Q99 124 123 111 Q162 94 180 99 V160 H0Z","B1D584","263445")
        pine(43f,121f,1.02f,"396D63")
        shape("M70 116 Q145 117 113 125 Q78 134 110 137 Q149 145 118 160 H27 Q70 143 85 141 Q58 134 99 125 Q113 122 70 116Z","A7E4DE","222238",1.7f)
        shape("M98 128 Q72 135 105 139 Q129 143 95 154 M97 147 L83 152 M110 131 L105 133",stroke="E4FBED")
        shape("M0 125 Q7 111 14 122 Q12 111 25 119 Q32 109 36 127 Q46 126 47 138 Q63 132 57 147 L0 160Z M180 92 Q165 97 167 116 Q151 108 149 130 Q138 124 139 139 Q128 138 135 148 L117 160 H180Z","6BAB72","242D3D")
        shape("M0 136 Q8 122 20 141 Q39 125 40 149 Q48 143 53 154 L65 160 H0Z M180 122 Q170 117 168 134 Q153 129 155 144 Q144 142 142 160 H180Z","368463","212E3B")
        shape("M53 148 Q61 134 75 148Z M76 146 Q83 138 88 146Z","ADA8B3","25253A")
    }
}
