package com.example.engine.render

import android.opengl.GLES30
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

class GlMesh(
    vertices: FloatArray, // interleaved: x, y, z, nx, ny, nz, u, v (8 floats per vertex)
    private val mode: Int = GLES30.GL_TRIANGLES
) {
    private val vertexCount = vertices.size / 8
    private val vboId: Int

    init {
        val ids = IntArray(1)
        GLES30.glGenBuffers(1, ids, 0)
        vboId = ids[0]
        val buf: FloatBuffer = ByteBuffer
            .allocateDirect(vertices.size * 4)
            .order(ByteOrder.nativeOrder())
            .asFloatBuffer()
            .put(vertices)
        buf.position(0)
        GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER, vboId)
        GLES30.glBufferData(GLES30.GL_ARRAY_BUFFER, vertices.size * 4, buf, GLES30.GL_STATIC_DRAW)
        GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER, 0)
    }

    fun draw(aPos: Int, aNormal: Int, aUv: Int) {
        GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER, vboId)
        val stride = 8 * 4
        GLES30.glEnableVertexAttribArray(aPos)
        GLES30.glVertexAttribPointer(aPos, 3, GLES30.GL_FLOAT, false, stride, 0)
        GLES30.glEnableVertexAttribArray(aNormal)
        GLES30.glVertexAttribPointer(aNormal, 3, GLES30.GL_FLOAT, false, stride, 3 * 4)
        GLES30.glEnableVertexAttribArray(aUv)
        GLES30.glVertexAttribPointer(aUv, 2, GLES30.GL_FLOAT, false, stride, 6 * 4)
        GLES30.glDrawArrays(mode, 0, vertexCount)
        GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER, 0)
    }

    fun release() {
        GLES30.glDeleteBuffers(1, intArrayOf(vboId), 0)
    }
}

object MeshBuilder {

    fun createGroundPlane(halfWidth: Float, halfDepth: Float): GlMesh {
        val v = floatArrayOf(
            -halfWidth, 0f, -halfDepth, 0f, 1f, 0f, 0f, 0f,
            -halfWidth, 0f,  halfDepth, 0f, 1f, 0f, 0f, 1f,
             halfWidth, 0f,  halfDepth, 0f, 1f, 0f, 1f, 1f,
            -halfWidth, 0f, -halfDepth, 0f, 1f, 0f, 0f, 0f,
             halfWidth, 0f,  halfDepth, 0f, 1f, 0f, 1f, 1f,
             halfWidth, 0f, -halfDepth, 0f, 1f, 0f, 1f, 0f
        )
        return GlMesh(v)
    }

    fun createUnitCube(): GlMesh {
        val list = ArrayList<Float>(36 * 8)
        fun tri(
            x1: Float, y1: Float, z1: Float, u1: Float, v1: Float,
            x2: Float, y2: Float, z2: Float, u2: Float, v2: Float,
            x3: Float, y3: Float, z3: Float, u3: Float, v3: Float,
            nx: Float, ny: Float, nz: Float
        ) {
            list.addAll(listOf(x1, y1, z1, nx, ny, nz, u1, v1))
            list.addAll(listOf(x2, y2, z2, nx, ny, nz, u2, v2))
            list.addAll(listOf(x3, y3, z3, nx, ny, nz, u3, v3))
        }
        fun quad(
            x1: Float, y1: Float, z1: Float,
            x2: Float, y2: Float, z2: Float,
            x3: Float, y3: Float, z3: Float,
            x4: Float, y4: Float, z4: Float,
            nx: Float, ny: Float, nz: Float
        ) {
            tri(x1, y1, z1, 0f, 0f, x2, y2, z2, 0f, 1f, x3, y3, z3, 1f, 1f, nx, ny, nz)
            tri(x1, y1, z1, 0f, 0f, x3, y3, z3, 1f, 1f, x4, y4, z4, 1f, 0f, nx, ny, nz)
        }
        val h = 0.5f
        // Front (+Z)
        quad(-h, h, h, -h, -h, h, h, -h, h, h, h, h, 0f, 0f, 1f)
        // Back (-Z)
        quad(h, h, -h, h, -h, -h, -h, -h, -h, -h, h, -h, 0f, 0f, -1f)
        // Left (-X)
        quad(-h, h, -h, -h, -h, -h, -h, -h, h, -h, h, h, -1f, 0f, 0f)
        // Right (+X)
        quad(h, h, h, h, -h, h, h, -h, -h, h, h, -h, 1f, 0f, 0f)
        // Top (+Y)
        quad(-h, h, -h, -h, h, h, h, h, h, h, h, -h, 0f, 1f, 0f)
        // Bottom (-Y)
        quad(-h, -h, h, -h, -h, -h, h, -h, -h, h, -h, h, 0f, -1f, 0f)
        return GlMesh(list.toFloatArray())
    }

    fun createSphere(stacks: Int = 14, slices: Int = 20): GlMesh {
        val list = ArrayList<Float>(stacks * slices * 6 * 8)
        for (i in 0 until stacks) {
            val phi1 = (i.toFloat() / stacks) * PI.toFloat()
            val phi2 = ((i + 1).toFloat() / stacks) * PI.toFloat()
            for (j in 0 until slices) {
                val th1 = (j.toFloat() / slices) * 2f * PI.toFloat()
                val th2 = ((j + 1).toFloat() / slices) * 2f * PI.toFloat()

                fun emit(phi: Float, th: Float, u: Float, v: Float) {
                    val x = sin(phi) * cos(th)
                    val y = cos(phi)
                    val z = sin(phi) * sin(th)
                    list.addAll(listOf(x, y, z, x, y, z, u, v))
                }
                val u1 = j.toFloat() / slices
                val u2 = (j + 1).toFloat() / slices
                val v1 = i.toFloat() / stacks
                val v2 = (i + 1).toFloat() / stacks
                emit(phi1, th1, u1, v1)
                emit(phi2, th1, u1, v2)
                emit(phi2, th2, u2, v2)
                emit(phi1, th1, u1, v1)
                emit(phi2, th2, u2, v2)
                emit(phi1, th2, u2, v1)
            }
        }
        return GlMesh(list.toFloatArray())
    }

    fun createRing(innerR: Float = 0.72f, outerR: Float = 1.0f, segments: Int = 28): GlMesh {
        val list = ArrayList<Float>(segments * 6 * 8)
        for (i in 0 until segments) {
            val a1 = (i.toFloat() / segments) * 2f * PI.toFloat()
            val a2 = ((i + 1).toFloat() / segments) * 2f * PI.toFloat()
            val c1 = cos(a1); val s1 = sin(a1)
            val c2 = cos(a2); val s2 = sin(a2)
            list.addAll(listOf(c1 * innerR, 0f, s1 * innerR, 0f, 1f, 0f, 0f, 0f))
            list.addAll(listOf(c1 * outerR, 0f, s1 * outerR, 0f, 1f, 0f, 0f, 1f))
            list.addAll(listOf(c2 * outerR, 0f, s2 * outerR, 0f, 1f, 0f, 1f, 1f))
            list.addAll(listOf(c1 * innerR, 0f, s1 * innerR, 0f, 1f, 0f, 0f, 0f))
            list.addAll(listOf(c2 * outerR, 0f, s2 * outerR, 0f, 1f, 0f, 1f, 1f))
            list.addAll(listOf(c2 * innerR, 0f, s2 * innerR, 0f, 1f, 0f, 1f, 0f))
        }
        return GlMesh(list.toFloatArray())
    }

    fun createDisc(segments: Int = 20): GlMesh {
        val list = ArrayList<Float>(segments * 3 * 8)
        for (i in 0 until segments) {
            val a1 = (i.toFloat() / segments) * 2f * PI.toFloat()
            val a2 = ((i + 1).toFloat() / segments) * 2f * PI.toFloat()
            list.addAll(listOf(0f, 0f, 0f, 0f, 1f, 0f, 0.5f, 0.5f))
            list.addAll(listOf(cos(a1), 0f, sin(a1), 0f, 1f, 0f, 1f, 0.5f))
            list.addAll(listOf(cos(a2), 0f, sin(a2), 0f, 1f, 0f, 0.5f, 1f))
        }
        return GlMesh(list.toFloatArray())
    }
}
