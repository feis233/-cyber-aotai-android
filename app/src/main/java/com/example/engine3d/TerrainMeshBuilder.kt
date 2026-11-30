package com.example.engine3d

import com.example.game.model.BiomeType
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

data class TerrainMeshData(
    val vertexData: FloatArray, // stride 10 floats: pos(3), normal(3), mat(4)
    val indexData: IntArray,
    val gridSize: Int,
    val worldExtent: Float,
    val biome: BiomeType,
    val seed: Int,
) {
    fun sampleHeight(x: Float, z: Float): Float =
        TerrainMeshBuilder.evaluateHeight(x, z, biome, seed)

    fun trailCenterX(z: Float): Float =
        TerrainMeshBuilder.trailCenterX(z, biome, seed)
}

object TerrainMeshBuilder {

    const val GRID_SIZE = 72
    const val WORLD_EXTENT = 112f // -56..+56 world meters around active landmark

    fun trailCenterX(z: Float, biome: BiomeType, seed: Int): Float {
        val phase = seed * 0.73f
        return when (biome) {
            BiomeType.KNIFE_RIDGE -> sin(z * 0.055f + phase) * 2.2f
            BiomeType.GLACIAL_LAKE -> 6.5f + sin(z * 0.06f) * 3.0f // Skirt around Dayehai lake edge
            BiomeType.SUMMIT_PEAK -> sin(z * 0.05f) * 2.5f
            else -> sin(z * 0.065f + phase) * 5.2f + cos(z * 0.032f) * 2.4f
        }
    }

    fun evaluateHeight(x: Float, z: Float, biome: BiomeType, seed: Int): Float {
        val sx = x + seed * 31.7f
        val sz = z + seed * 19.3f
        val tx = trailCenterX(z, biome, seed)
        val distFromTrail = abs(x - tx)

        val baseNoise = fbm(sx * 0.042f, sz * 0.042f)
        val ridgeNoise = ridgedFbm(sx * 0.036f, sz * 0.036f)
        val fineRock = fbm(sx * 0.14f, sz * 0.14f)

        return when (biome) {
            BiomeType.VALLEY_FOREST, BiomeType.LARCH_FOREST -> {
                // Deep Qinling U-valley rising sharply on both flanks
                val valleyWall = (distFromTrail * distFromTrail) * 0.015f
                val slope = -z * 0.08f
                slope + valleyWall.coerceAtMost(24f) + baseNoise * 5.2f + fineRock * 0.9f
            }

            BiomeType.STEEP_SLOPE -> {
                // 火烧坡: relentless steep upward grade with volcanic gullies
                val relentlessClimb = -z * 0.32f
                val flanks = abs(distFromTrail) * 0.18f
                relentlessClimb + flanks + ridgeNoise * 4.5f + fineRock * 1.4f
            }

            BiomeType.KNIFE_RIDGE -> {
                // 麦秸岭 (刀背梁): razor-sharp spine with dizzying drops left & right!
                val crest = 14.0f * exp(-(distFromTrail * distFromTrail) / 145f)
                val sideAbyss = -distFromTrail * 0.44f
                val spineWave = sin(z * 0.08f) * 2.2f - z * 0.06f
                crest + sideAbyss + spineWave + ridgeNoise * 4.8f + fineRock * 1.1f
            }

            BiomeType.NAVIGATION_TOWER -> {
                // 鳌山导航架: dramatic elevated summit crown overlooking Qinling ridges
                val crown = 13.5f * exp(-(x * x + z * z) / 520f)
                val ridgeAxis = 6.0f * exp(-(distFromTrail * distFromTrail) / 300f)
                val distantPeaks = ridgeNoise * 9.5f * smoothstep(14f, 44f, sqrt(x * x + z * z))
                crown + ridgeAxis + distantPeaks + fineRock * 0.8f - 4.0f
            }

            BiomeType.BOULDER_SEA -> {
                // 飞机梁 / 九重石海: broad undulating granite talus waves
                val broadRidge = 8.5f * exp(-(distFromTrail * distFromTrail) / 480f)
                val talusLumps = ridgeNoise * 7.8f + fineRock * 2.4f
                broadRidge + talusLumps - z * 0.07f - 3.5f
            }

            BiomeType.PYRAMID_PEAKS -> {
                // 金字塔: towering jagged pyramidal horn peaks along the traverse
                val peak1 = 19.0f * exp(-((x - 10f) * (x - 10f) + (z + 18f) * (z + 18f)) / 240f)
                val peak2 = 22.0f * exp(-((x + 14f) * (x + 14f) + (z + 32f) * (z + 32f)) / 260f)
                val ridgeSpine = 7.0f * exp(-(distFromTrail * distFromTrail) / 360f)
                ridgeSpine + peak1 + peak2 + ridgeNoise * 6.5f + fineRock * 1.6f - 4.0f
            }

            BiomeType.BONSAI_MEADOW, BiomeType.ALPINE_MEADOW -> {
                // 盆景园 / 药王庙 / 西塬营地: rolling golden alpine tundra with rim peaks
                val rim = smoothstep(14f, 48f, distFromTrail) * 14.0f
                val rolling = baseNoise * 4.8f + sin(x * 0.08f) * cos(z * 0.07f) * 1.6f
                rim + rolling + fineRock * 0.6f - z * 0.04f
            }

            BiomeType.ALPINE_PASS -> {
                // 白起庙 / 南天门垭口: saddle pass flanked by steep towering rock walls
                val leftWall = 20.0f * smoothstep(8f, 36f, -x + tx)
                val rightWall = 18.0f * smoothstep(8f, 36f, x - tx)
                val saddle = -(z * z) * 0.0045f + 2.5f
                leftWall + rightWall + saddle + ridgeNoise * 5.2f + fineRock * 1.2f
            }

            BiomeType.CAMP_VALLEY -> {
                // 水窝子营地: sheltered glacial hollow surrounded by protective ridges
                val r = sqrt(x * x + z * z)
                val bowl = smoothstep(9f, 42f, r) * 18.0f
                bowl + baseNoise * 3.8f + fineRock * 0.55f
            }

            BiomeType.CAIRN_FIELD, BiomeType.HIGH_PLATEAU -> {
                // 万仙阵 / 东跑马梁: windswept high-altitude tableland with steep outer cliffs
                val plateau = 10.0f * exp(-(distFromTrail * distFromTrail) / 950f)
                val dropOff = -smoothstep(24f, 52f, distFromTrail) * 12.0f
                plateau + dropOff + baseNoise * 3.2f + ridgeNoise * 3.0f + fineRock * 0.9f
            }

            BiomeType.GLACIAL_LAKE -> {
                // 大爷海: cirque depression cradling the turquoise lake at (-5, -8)
                val lx = x + 5.0f
                val lz = z + 8.0f
                val lakeDist = sqrt(lx * lx + lz * lz)
                val basin = if (lakeDist < 15.5f) {
                    -3.2f * cos((lakeDist / 15.5f) * (PI.toFloat() * 0.5f))
                } else {
                    smoothstep(15.5f, 44f, lakeDist) * 21.0f
                }
                basin + ridgeNoise * 4.5f * smoothstep(10f, 26f, lakeDist) + fineRock * 0.7f
            }

            BiomeType.SUMMIT_PEAK -> {
                // 拔仙台 (3767m): crowning granite summit plateau rising above the cloud sea
                val r = sqrt(x * x + (z + 6f) * (z + 6f))
                val summitCrown = 16.5f * exp(-(r * r) / 540f)
                val dramaticCliffs = -smoothstep(16f, 48f, r) * 14.0f
                summitCrown + dramaticCliffs + ridgeNoise * 4.2f + fineRock * 1.1f
            }
        }
    }

    fun build(biome: BiomeType, seed: Int, altitudeM: Int): TerrainMeshData {
        val n = GRID_SIZE
        val half = WORLD_EXTENT * 0.5f
        val step = WORLD_EXTENT / (n - 1)

        val heights = FloatArray(n * n)
        for (gz in 0 until n) {
            val z = -half + gz * step
            for (gx in 0 until n) {
                val x = -half + gx * step
                heights[gz * n + gx] = evaluateHeight(x, z, biome, seed)
            }
        }

        // 10 floats per vertex: pos(3), normal(3), mat(rock, meadow, snow, trail)
        val vertices = FloatArray(n * n * 10)
        var ptr = 0
        val altitudeSnowBase = ((altitudeM - 2950f) / 900f).coerceIn(0f, 0.78f)

        for (gz in 0 until n) {
            val z = -half + gz * step
            val tx = trailCenterX(z, biome, seed)
            for (gx in 0 until n) {
                val x = -half + gx * step
                val h = heights[gz * n + gx]

                // Central finite-difference smooth normal
                val hL = heights[gz * n + max(0, gx - 1)]
                val hR = heights[gz * n + min(n - 1, gx + 1)]
                val hD = heights[max(0, gz - 1) * n + gx]
                val hU = heights[min(n - 1, gz + 1) * n + gx]
                var nx = hL - hR
                var ny = 2.0f * step
                var nz = hD - hU
                val len = sqrt(nx * nx + ny * ny + nz * nz).coerceAtLeast(0.0001f)
                nx /= len; ny /= len; nz /= len

                // Material splat weights driven by slope, elevation & biome
                val slopeFlat = ny.coerceIn(0f, 1f)
                val meadowFactor = when (biome) {
                    BiomeType.VALLEY_FOREST, BiomeType.LARCH_FOREST,
                    BiomeType.BONSAI_MEADOW, BiomeType.ALPINE_MEADOW, BiomeType.CAMP_VALLEY ->
                        smoothstep(0.62f, 0.90f, slopeFlat) * 0.88f
                    BiomeType.HIGH_PLATEAU -> smoothstep(0.75f, 0.94f, slopeFlat) * 0.45f
                    BiomeType.STEEP_SLOPE -> smoothstep(0.76f, 0.94f, slopeFlat) * 0.25f
                    else -> smoothstep(0.84f, 0.97f, slopeFlat) * 0.14f
                }

                val snowHeightCue = smoothstep(2.0f, 13.0f, h)
                val snowFactor = (altitudeSnowBase * 0.65f + snowHeightCue * 0.45f) *
                    smoothstep(0.54f, 0.86f, slopeFlat) *
                    (if (biome == BiomeType.VALLEY_FOREST) 0.08f else 1.0f)

                val distTrail = abs(x - tx)
                val trailWeight = if (biome == BiomeType.GLACIAL_LAKE || biome == BiomeType.BOULDER_SEA) {
                    smoothstep(2.0f, 0.4f, distTrail) * 0.45f
                } else {
                    smoothstep(2.4f, 0.55f, distTrail) * 0.85f
                }

                vertices[ptr++] = x
                vertices[ptr++] = h
                vertices[ptr++] = z
                vertices[ptr++] = nx
                vertices[ptr++] = ny
                vertices[ptr++] = nz
                vertices[ptr++] = 1.0f - meadowFactor
                vertices[ptr++] = meadowFactor
                vertices[ptr++] = snowFactor.coerceIn(0f, 0.92f)
                vertices[ptr++] = trailWeight
            }
        }

        val indices = IntArray((n - 1) * (n - 1) * 6)
        var ip = 0
        for (gz in 0 until n - 1) {
            for (gx in 0 until n - 1) {
                val tl = gz * n + gx
                val tr = tl + 1
                val bl = (gz + 1) * n + gx
                val br = bl + 1
                indices[ip++] = tl
                indices[ip++] = bl
                indices[ip++] = tr
                indices[ip++] = tr
                indices[ip++] = bl
                indices[ip++] = br
            }
        }

        return TerrainMeshData(
            vertexData = vertices,
            indexData = indices,
            gridSize = n,
            worldExtent = WORLD_EXTENT,
            biome = biome,
            seed = seed,
        )
    }

    private fun hash(ix: Int, iz: Int): Float {
        var n = ix * 374761393 + iz * 668265263
        n = (n xor (n shr 13)) * 1274126177
        return ((n xor (n shr 16)) and 0x7fffffff).toFloat() / 2147483647f
    }

    private fun valueNoise(x: Float, z: Float): Float {
        val ix = floor(x).toInt()
        val iz = floor(z).toInt()
        val fx = x - ix
        val fz = z - iz
        val ux = fx * fx * (3f - 2f * fx)
        val uz = fz * fz * (3f - 2f * fz)
        val a = hash(ix, iz)
        val b = hash(ix + 1, iz)
        val c = hash(ix, iz + 1)
        val d = hash(ix + 1, iz + 1)
        return (a + (b - a) * ux) + ((c + (d - c) * ux) - (a + (b - a) * ux)) * uz
    }

    private fun fbm(x: Float, z: Float): Float {
        var sum = 0f
        var amp = 0.52f
        var freq = 1f
        for (i in 0 until 4) {
            sum += amp * (valueNoise(x * freq, z * freq) * 2f - 1f)
            freq *= 2.04f
            amp *= 0.48f
        }
        return sum
    }

    private fun ridgedFbm(x: Float, z: Float): Float {
        var sum = 0f
        var amp = 0.55f
        var freq = 1f
        for (i in 0 until 4) {
            val n = 1f - abs(valueNoise(x * freq, z * freq) * 2f - 1f)
            sum += amp * (n * n)
            freq *= 2.12f
            amp *= 0.47f
        }
        return sum
    }

    private fun smoothstep(edge0: Float, edge1: Float, x: Float): Float {
        val t = ((x - edge0) / (edge1 - edge0)).coerceIn(0f, 1f)
        return t * t * (3f - 2f * t)
    }
}
