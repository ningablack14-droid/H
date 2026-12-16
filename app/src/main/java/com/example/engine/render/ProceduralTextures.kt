package com.example.engine.render

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.opengl.GLES30
import android.opengl.GLUtils
import com.example.data.model.GrassPattern
import com.example.data.model.GraphicsQuality
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

object ProceduralTextures {

    fun uploadBitmapTexture(bitmap: Bitmap, repeat: Boolean = false): Int {
        val texIds = IntArray(1)
        GLES30.glGenTextures(1, texIds, 0)
        val id = texIds[0]
        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, id)
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_MIN_FILTER, GLES30.GL_LINEAR_MIPMAP_LINEAR)
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_MAG_FILTER, GLES30.GL_LINEAR)
        val wrap = if (repeat) GLES30.GL_REPEAT else GLES30.GL_CLAMP_TO_EDGE
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_WRAP_S, wrap)
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_WRAP_T, wrap)
        GLUtils.texImage2D(GLES30.GL_TEXTURE_2D, 0, bitmap, 0)
        GLES30.glGenerateMipmap(GLES30.GL_TEXTURE_2D)
        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, 0)
        bitmap.recycle()
        return id
    }

    fun createWhitePixelTexture(): Int {
        val bmp = Bitmap.createBitmap(2, 2, Bitmap.Config.ARGB_8888)
        bmp.eraseColor(Color.WHITE)
        return uploadBitmapTexture(bmp)
    }

    fun createPitchTexture(pattern: GrassPattern, quality: GraphicsQuality): Int {
        val w = when (quality) {
            GraphicsQuality.LOW -> 512
            GraphicsQuality.MEDIUM -> 1024
            GraphicsQuality.HIGH -> 1536
            GraphicsQuality.ULTRA, GraphicsQuality.ULTRA_4K -> 2048
        }
        val h = (w * 68) / 105
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)

        // Base dark emerald turf
        canvas.drawColor(Color.rgb(22, 108, 44))

        val stripes = 18
        val stripeW = w.toFloat() / stripes
        for (i in 0 until stripes) {
            paint.color = if (i % 2 == 0) Color.rgb(28, 128, 52) else Color.rgb(22, 108, 44)
            canvas.drawRect(i * stripeW, 0f, (i + 1) * stripeW, h.toFloat(), paint)
        }

        if (pattern == GrassPattern.CHECKERED) {
            val rows = 12
            val rowH = h.toFloat() / rows
            for (r in 0 until rows) {
                for (c in 0 until stripes) {
                    paint.color = if ((r + c) % 2 == 0) Color.rgb(30, 134, 55) else Color.rgb(20, 102, 41)
                    canvas.drawRect(c * stripeW, r * rowH, (c + 1) * stripeW, (r + 1) * rowH, paint)
                }
            }
        } else if (pattern == GrassPattern.CIRCULAR) {
            for (ring in 14 downTo 1) {
                paint.color = if (ring % 2 == 0) Color.rgb(31, 135, 56) else Color.rgb(21, 104, 42)
                canvas.drawCircle(w * 0.5f, h * 0.5f, ring * (w * 0.045f), paint)
            }
        }

        // Individual grass-blade micro-grain
        val bladeCount = if (quality.renderScale >= 0.85f) 45000 else 18000
        val rand = Random(42)
        for (i in 0 until bladeCount) {
            val gx = rand.nextFloat() * w
            val gy = rand.nextFloat() * h
            paint.color = if (rand.nextBoolean()) Color.argb(36, 120, 220, 95) else Color.argb(32, 10, 60, 20)
            canvas.drawRect(gx, gy, gx + 1.6f, gy + 3.2f, paint)
        }

        // Crisp FIFA pitch markings (105m x 68m mapped to [margin .. w-margin])
        val mx = w * 0.055f
        val mz = h * 0.065f
        val pw = w - mx * 2f
        val ph = h - mz * 2f
        val linePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(235, 245, 250, 248)
            style = Paint.Style.STROKE
            strokeWidth = (w / 420f).coerceAtLeast(2.2f)
        }
        // Touchlines & Goal lines
        canvas.drawRect(mx, mz, mx + pw, mz + ph, linePaint)
        // Halfway line
        canvas.drawLine(w * 0.5f, mz, w * 0.5f, mz + ph, linePaint)
        // Center circle (9.15m radius)
        val meterX = pw / 105f
        val meterZ = ph / 68f
        canvas.drawCircle(w * 0.5f, h * 0.5f, 9.15f * meterX, linePaint)
        // Penalty boxes (16.5m x 40.32m)
        val boxW = 16.5f * meterX
        val boxH = 40.32f * meterZ
        val sixW = 5.5f * meterX
        val sixH = 18.32f * meterZ
        canvas.drawRect(mx, h * 0.5f - boxH * 0.5f, mx + boxW, h * 0.5f + boxH * 0.5f, linePaint)
        canvas.drawRect(mx + pw - boxW, h * 0.5f - boxH * 0.5f, mx + pw, h * 0.5f + boxH * 0.5f, linePaint)
        canvas.drawRect(mx, h * 0.5f - sixH * 0.5f, mx + sixW, h * 0.5f + sixH * 0.5f, linePaint)
        canvas.drawRect(mx + pw - sixW, h * 0.5f - sixH * 0.5f, mx + pw, h * 0.5f + sixH * 0.5f, linePaint)

        // Penalty arcs
        val arcR = 9.15f * meterX
        canvas.drawArc(
            RectF(mx + 11f * meterX - arcR, h * 0.5f - arcR, mx + 11f * meterX + arcR, h * 0.5f + arcR),
            -53f, 106f, false, linePaint
        )
        canvas.drawArc(
            RectF(mx + pw - 11f * meterX - arcR, h * 0.5f - arcR, mx + pw - 11f * meterX + arcR, h * 0.5f + arcR),
            127f, 106f, false, linePaint
        )

        // Penalty spots & center spot
        val spotPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE; style = Paint.Style.FILL }
        val spotR = (w / 260f).coerceAtLeast(2.5f)
        canvas.drawCircle(w * 0.5f, h * 0.5f, spotR * 1.2f, spotPaint)
        canvas.drawCircle(mx + 11f * meterX, h * 0.5f, spotR, spotPaint)
        canvas.drawCircle(mx + pw - 11f * meterX, h * 0.5f, spotR, spotPaint)

        return uploadBitmapTexture(bmp)
    }

    fun createFootballTexture(): Int {
        val size = 512
        val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        canvas.drawColor(Color.rgb(245, 248, 250))
        val p = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(18, 22, 28) }
        val seam = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(0, 200, 120)
            style = Paint.Style.STROKE
            strokeWidth = 4f
        }
        for (row in 0..4) {
            for (col in 0..7) {
                val cx = (col + if (row % 2 == 0) 0.5f else 0f) * (size / 7f)
                val cy = row * (size / 4f)
                canvas.drawCircle(cx, cy, 24f, p)
                canvas.drawCircle(cx, cy, 28f, seam)
            }
        }
        return uploadBitmapTexture(bmp, repeat = true)
    }

    fun createNetTexture(): Int {
        val size = 128
        val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        canvas.drawColor(Color.argb(35, 255, 255, 255))
        val p = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(215, 240, 248, 255)
            strokeWidth = 3f
        }
        for (i in 0..size step 16) {
            canvas.drawLine(i.toFloat(), 0f, i.toFloat(), size.toFloat(), p)
            canvas.drawLine(0f, i.toFloat(), size.toFloat(), i.toFloat(), p)
        }
        return uploadBitmapTexture(bmp, repeat = true)
    }

    fun createLedAdTexture(): Int {
        val w = 1024
        val h = 128
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        canvas.drawColor(Color.rgb(10, 18, 32))
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        val colors = intArrayOf(
            Color.rgb(0, 230, 118),
            Color.rgb(255, 193, 7),
            Color.rgb(0, 229, 255),
            Color.rgb(255, 61, 87)
        )
        val labels = arrayOf("ULTIMATE FOOTBALL 4K", "CHAMPIONS CUP", "WORLD STADIUM", "PLAY FAIR • PLAY BOLD")
        val segW = w / 4f
        for (i in 0 until 4) {
            p.color = colors[i]
            canvas.drawRect(i * segW + 8f, 12f, (i + 1) * segW - 8f, 22f, p)
            canvas.drawRect(i * segW + 8f, h - 22f, (i + 1) * segW - 8f, h - 12f, p)
            p.color = Color.WHITE
            p.textSize = 26f
            p.textAlign = Paint.Align.CENTER
            canvas.drawText(labels[i], i * segW + segW * 0.5f, h * 0.58f, p)
        }
        return uploadBitmapTexture(bmp, repeat = true)
    }
}
