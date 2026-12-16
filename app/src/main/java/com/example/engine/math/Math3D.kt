package com.example.engine.math

import android.opengl.Matrix
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

object Math3D {
    fun clamp(v: Float, min: Float, max: Float): Float = if (v < min) min else if (v > max) max else v

    fun lerp(a: Float, b: Float, t: Float): Float = a + (b - a) * t

    fun lerpAngle(a: Float, b: Float, t: Float): Float {
        var diff = (b - a) % (2f * PI.toFloat())
        if (diff > PI) diff -= 2f * PI.toFloat()
        if (diff < -PI) diff += 2f * PI.toFloat()
        return a + diff * t
    }

    fun dist2D(x1: Float, z1: Float, x2: Float, z2: Float): Float {
        val dx = x2 - x1
        val dz = z2 - z1
        return sqrt(dx * dx + dz * dz)
    }

    fun dist3D(x1: Float, y1: Float, z1: Float, x2: Float, y2: Float, z2: Float): Float {
        val dx = x2 - x1
        val dy = y2 - y1
        val dz = z2 - z1
        return sqrt(dx * dx + dy * dy + dz * dz)
    }

    fun angleTo(x1: Float, z1: Float, x2: Float, z2: Float): Float {
        return atan2((x2 - x1).toDouble(), (z2 - z1).toDouble()).toFloat()
    }

    fun setModelTransform(
        outMatrix: FloatArray,
        tx: Float,
        ty: Float,
        tz: Float,
        rotYRad: Float = 0f,
        rotXRad: Float = 0f,
        rotZRad: Float = 0f,
        sx: Float = 1f,
        sy: Float = 1f,
        sz: Float = 1f
    ) {
        Matrix.setIdentityM(outMatrix, 0)
        Matrix.translateM(outMatrix, 0, tx, ty, tz)
        if (rotYRad != 0f) Matrix.rotateM(outMatrix, 0, rotYRad * 180f / PI.toFloat(), 0f, 1f, 0f)
        if (rotXRad != 0f) Matrix.rotateM(outMatrix, 0, rotXRad * 180f / PI.toFloat(), 1f, 0f, 0f)
        if (rotZRad != 0f) Matrix.rotateM(outMatrix, 0, rotZRad * 180f / PI.toFloat(), 0f, 0f, 1f)
        if (sx != 1f || sy != 1f || sz != 1f) Matrix.scaleM(outMatrix, 0, sx, sy, sz)
    }
}
