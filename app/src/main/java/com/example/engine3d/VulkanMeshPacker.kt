package com.example.engine3d

import com.google.android.filament.Box
import com.google.android.filament.Engine
import com.google.android.filament.IndexBuffer
import com.google.android.filament.VertexBuffer
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sqrt

data class PackedVulkanMesh(
    val vertexBuffer: VertexBuffer,
    val indexBuffer: IndexBuffer,
    val indexCount: Int,
    val boundingBox: Box,
) {
    fun destroy(engine: Engine) {
        engine.destroyVertexBuffer(vertexBuffer)
        engine.destroyIndexBuffer(indexBuffer)
    }
}

/**
 * Converts procedural Qinling terrain & 3D landmark geometry into Filament Vulkan
 * interleaved VertexBuffers (POSITION FLOAT3 + TANGENTS FLOAT4 quaternion + COLOR FLOAT4 linear RGBA).
 */
object VulkanMeshPacker {

    // Interleaved layout: pos(3) + tangentQuat(4) + colorRGBA(4) = 11 floats = 44 bytes
    private const val FLOATS_PER_VERTEX = 11
    private const val STRIDE_BYTES = FLOATS_PER_VERTEX * 4

    fun packTerrain(
        engine: Engine,
        terrain: TerrainMeshData,
        snowBoost: Float,
        wetnessNorm: Float,
    ): PackedVulkanMesh {
        val vCount = terrain.vertexData.size / 10
        val packed = ByteBuffer.allocateDirect(vCount * STRIDE_BYTES).order(ByteOrder.nativeOrder())
        val fb = packed.asFloatBuffer()

        var minX = Float.MAX_VALUE; var minY = Float.MAX_VALUE; var minZ = Float.MAX_VALUE
        var maxX = -Float.MAX_VALUE; var maxY = -Float.MAX_VALUE; var maxZ = -Float.MAX_VALUE

        val quat = FloatArray(4)
        for (i in 0 until vCount) {
            val base = i * 10
            val x = terrain.vertexData[base]
            val y = terrain.vertexData[base + 1]
            val z = terrain.vertexData[base + 2]
            val nx = terrain.vertexData[base + 3]
            val ny = terrain.vertexData[base + 4]
            val nz = terrain.vertexData[base + 5]
            val meadowW = terrain.vertexData[base + 7]
            val snowBase = terrain.vertexData[base + 8]
            val trailW = terrain.vertexData[base + 9]

            minX = min(minX, x); minY = min(minY, y); minZ = min(minZ, z)
            maxX = max(maxX, x); maxY = max(maxY, y); maxZ = max(maxZ, z)

            // Procedural micro-grain hash for natural stone & alpine grass texture richness
            val g1 = hash2(x * 0.42f, z * 0.42f)
            val g2 = hash2(x * 1.9f, z * 1.9f)
            val grain = 0.86f + 0.18f * g1 + 0.08f * g2

            // Qinling Ao-Tai authentic geological colors (sRGB -> linear for Filament PBR)
            val rockR = (0.31f + 0.14f * g1) * grain
            val rockG = (0.33f + 0.13f * g1) * grain
            val rockB = (0.37f + 0.12f * g1) * grain

            val meadowR = (0.36f + 0.22f * g1) * grain
            val meadowG = (0.39f + 0.10f * g1) * grain
            val meadowB = (0.20f + 0.05f * g1) * grain

            val trailR = 0.40f * grain
            val trailG = 0.32f * grain
            val trailB = 0.25f * grain

            val snowW = (snowBase + snowBoost * smoothstep(0.45f, 0.88f, ny) * (0.65f + 0.35f * g1))
                .coerceIn(0f, 1f)

            var r = lerp(rockR, meadowR, meadowW)
            var g = lerp(rockG, meadowG, meadowW)
            var b = lerp(rockB, meadowB, meadowW)

            r = lerp(r, trailR, trailW * 0.78f)
            g = lerp(g, trailG, trailW * 0.78f)
            b = lerp(b, trailB, trailW * 0.78f)

            r = lerp(r, 0.90f, snowW)
            g = lerp(g, 0.93f, snowW)
            b = lerp(b, 0.98f, snowW)

            // Darken wet rock/soil slightly in rain/fog
            val wetDarken = 1f - wetnessNorm * 0.24f * (1f - snowW)
            r *= wetDarken; g *= wetDarken; b *= wetDarken

            normalToQuaternion(nx, ny, nz, quat)

            fb.put(x); fb.put(y); fb.put(z)
            fb.put(quat[0]); fb.put(quat[1]); fb.put(quat[2]); fb.put(quat[3])
            fb.put(srgbToLinear(r)); fb.put(srgbToLinear(g)); fb.put(srgbToLinear(b)); fb.put(1.0f)
        }
        packed.rewind()

        val vb = VertexBuffer.Builder()
            .vertexCount(vCount)
            .bufferCount(1)
            .attribute(VertexBuffer.VertexAttribute.POSITION, 0, VertexBuffer.AttributeType.FLOAT3, 0, STRIDE_BYTES)
            .attribute(VertexBuffer.VertexAttribute.TANGENTS, 0, VertexBuffer.AttributeType.FLOAT4, 12, STRIDE_BYTES)
            .attribute(VertexBuffer.VertexAttribute.COLOR, 0, VertexBuffer.AttributeType.FLOAT4, 28, STRIDE_BYTES)
            .build(engine)
        vb.setBufferAt(engine, 0, packed)

        val idxBuf = ByteBuffer.allocateDirect(terrain.indexData.size * 4).order(ByteOrder.nativeOrder())
        idxBuf.asIntBuffer().put(terrain.indexData)
        idxBuf.rewind()

        val ib = IndexBuffer.Builder()
            .indexCount(terrain.indexData.size)
            .bufferType(IndexBuffer.Builder.IndexType.UINT)
            .build(engine)
        ib.setBuffer(engine, idxBuf)

        val box = Box(
            (minX + maxX) * 0.5f, (minY + maxY) * 0.5f, (minZ + maxZ) * 0.5f,
            max((maxX - minX) * 0.5f, 1f), max((maxY - minY) * 0.5f, 1f), max((maxZ - minZ) * 0.5f, 1f),
        )
        return PackedVulkanMesh(vb, ib, terrain.indexData.size, box)
    }

    fun packProps(engine: Engine, props: PropMeshData): PackedVulkanMesh {
        val vCount = max(props.vertexCount, 3)
        val packed = ByteBuffer.allocateDirect(vCount * STRIDE_BYTES).order(ByteOrder.nativeOrder())
        val fb = packed.asFloatBuffer()

        var minX = Float.MAX_VALUE; var minY = Float.MAX_VALUE; var minZ = Float.MAX_VALUE
        var maxX = -Float.MAX_VALUE; var maxY = -Float.MAX_VALUE; var maxZ = -Float.MAX_VALUE

        val quat = FloatArray(4)
        if (props.vertexCount > 0) {
            for (i in 0 until props.vertexCount) {
                val base = i * 10
                val x = props.vertexData[base]
                val y = props.vertexData[base + 1]
                val z = props.vertexData[base + 2]
                val nx = props.vertexData[base + 3]
                val ny = props.vertexData[base + 4]
                val nz = props.vertexData[base + 5]
                val r = props.vertexData[base + 6]
                val g = props.vertexData[base + 7]
                val b = props.vertexData[base + 8]
                val emissive = props.vertexData[base + 9]

                minX = min(minX, x); minY = min(minY, y); minZ = min(minZ, z)
                maxX = max(maxX, x); maxY = max(maxY, y); maxZ = max(maxZ, z)

                normalToQuaternion(nx, ny, nz, quat)
                fb.put(x); fb.put(y); fb.put(z)
                fb.put(quat[0]); fb.put(quat[1]); fb.put(quat[2]); fb.put(quat[3])
                // Store linear RGB and pass emissive intensity in alpha channel
                fb.put(srgbToLinear(r)); fb.put(srgbToLinear(g)); fb.put(srgbToLinear(b)); fb.put(emissive)
            }
        } else {
            // Degenerate placeholder triangle if empty
            minX = -1f; minY = -1f; minZ = -1f; maxX = 1f; maxY = 1f; maxZ = 1f
            repeat(3) {
                fb.put(0f); fb.put(0f); fb.put(0f)
                fb.put(0f); fb.put(0f); fb.put(0f); fb.put(1f)
                fb.put(0f); fb.put(0f); fb.put(0f); fb.put(0f)
            }
        }
        packed.rewind()

        val vb = VertexBuffer.Builder()
            .vertexCount(vCount)
            .bufferCount(1)
            .attribute(VertexBuffer.VertexAttribute.POSITION, 0, VertexBuffer.AttributeType.FLOAT3, 0, STRIDE_BYTES)
            .attribute(VertexBuffer.VertexAttribute.TANGENTS, 0, VertexBuffer.AttributeType.FLOAT4, 12, STRIDE_BYTES)
            .attribute(VertexBuffer.VertexAttribute.COLOR, 0, VertexBuffer.AttributeType.FLOAT4, 28, STRIDE_BYTES)
            .build(engine)
        vb.setBufferAt(engine, 0, packed)

        val indices = IntArray(vCount) { it }
        val idxBuf = ByteBuffer.allocateDirect(vCount * 4).order(ByteOrder.nativeOrder())
        idxBuf.asIntBuffer().put(indices)
        idxBuf.rewind()

        val ib = IndexBuffer.Builder()
            .indexCount(vCount)
            .bufferType(IndexBuffer.Builder.IndexType.UINT)
            .build(engine)
        ib.setBuffer(engine, idxBuf)

        val box = Box(
            (minX + maxX) * 0.5f, (minY + maxY) * 0.5f, (minZ + maxZ) * 0.5f,
            max((maxX - minX) * 0.5f, 1f), max((maxY - minY) * 0.5f, 1f), max((maxZ - minZ) * 0.5f, 1f),
        )
        return PackedVulkanMesh(vb, ib, vCount, box)
    }

    /**
     * Converts a surface normal vector into a right-handed tangent-space unit quaternion (x, y, z, w)
     * as expected by Filament's VertexAttribute.TANGENTS.
     */
    private fun normalToQuaternion(nxIn: Float, nyIn: Float, nzIn: Float, out: FloatArray) {
        val nLen = sqrt(nxIn * nxIn + nyIn * nyIn + nzIn * nzIn).coerceAtLeast(1e-5f)
        val nx = nxIn / nLen; val ny = nyIn / nLen; val nz = nzIn / nLen

        // Choose stable helper axis not parallel to N
        val hx = if (abs(ny) < 0.99f) 0f else 1f
        val hy = if (abs(ny) < 0.99f) 1f else 0f
        val hz = 0f

        // Tangent T = normalize(cross(H, N))
        var tx = hy * nz - hz * ny
        var ty = hz * nx - hx * nz
        var tz = hx * ny - hy * nx
        val tLen = sqrt(tx * tx + ty * ty + tz * tz).coerceAtLeast(1e-5f)
        tx /= tLen; ty /= tLen; tz /= tLen

        // Bitangent B = cross(N, T)
        val bx = ny * tz - nz * ty
        val by = nz * tx - nx * tz
        val bz = nx * ty - ny * tx

        // Rotation matrix columns = [T, B, N] -> quaternion
        val m00 = tx; val m01 = bx; val m02 = nx
        val m10 = ty; val m11 = by; val m12 = ny
        val m20 = tz; val m21 = bz; val m22 = nz

        val trace = m00 + m11 + m22
        var qx: Float; var qy: Float; var qz: Float; var qw: Float
        if (trace > 0f) {
            val s = sqrt(trace + 1.0f) * 2f
            qw = 0.25f * s
            qx = (m21 - m12) / s
            qy = (m02 - m20) / s
            qz = (m10 - m01) / s
        } else if (m00 > m11 && m00 > m22) {
            val s = sqrt(1.0f + m00 - m11 - m22) * 2f
            qw = (m21 - m12) / s
            qx = 0.25f * s
            qy = (m01 + m10) / s
            qz = (m02 + m20) / s
        } else if (m11 > m22) {
            val s = sqrt(1.0f + m11 - m00 - m22) * 2f
            qw = (m02 - m20) / s
            qx = (m01 + m10) / s
            qy = 0.25f * s
            qz = (m12 + m21) / s
        } else {
            val s = sqrt(1.0f + m22 - m00 - m11) * 2f
            qw = (m10 - m01) / s
            qx = (m02 + m20) / s
            qy = (m12 + m21) / s
            qz = 0.25f * s
        }
        val qLen = sqrt(qx * qx + qy * qy + qz * qz + qw * qw).coerceAtLeast(1e-5f)
        out[0] = qx / qLen; out[1] = qy / qLen; out[2] = qz / qLen; out[3] = qw / qLen
    }

    private fun srgbToLinear(c: Float): Float = c.coerceIn(0f, 1f).pow(2.2f)

    private fun lerp(a: Float, b: Float, t: Float): Float = a + (b - a) * t

    private fun smoothstep(e0: Float, e1: Float, x: Float): Float {
        val t = ((x - e0) / (e1 - e0)).coerceIn(0f, 1f)
        return t * t * (3f - 2f * t)
    }

    private fun hash2(x: Float, z: Float): Float {
        val h = kotlin.math.sin(x * 127.1f + z * 311.7f) * 43758.5453f
        return h - kotlin.math.floor(h)
    }
}
