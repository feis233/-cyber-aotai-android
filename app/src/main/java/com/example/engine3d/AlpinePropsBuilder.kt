package com.example.engine3d

import com.example.game.model.BiomeType
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.random.Random

data class PropMeshData(
    val vertexData: FloatArray, // stride 10 floats: pos(3), normal(3), color(r,g,b,emissive)
    val vertexCount: Int,
)

/**
 * Procedurally constructs authentic 3D Ao-Tai landmarks & environmental props:
 * - 鳌山导航架 (Red/White Steel Truss Tower)
 * - 花岗岩石海巨石群 (Granite Boulder Sea)
 * - 秦岭落叶松与高山红杉 (Multi-tier Conifers)
 * - 玛尼堆 / 山难纪念碑 (Stone Cairns & Prayer Ribbons)
 * - 高山四季防风帐篷 (Glowing Rescue-Orange Expedition Dome Tent)
 * - 大爷海冰斗湖泊 & 接待站石屋 (Glacial Lake & Stone Refuge Shelter)
 * - 第三人称徒步者模型 (Hiker with Backpack & Trekking Poles)
 */
object AlpinePropsBuilder {

    private class MeshAccumulator {
        private var data = FloatArray(16384)
        var floatCount = 0
            private set

        private fun ensure(extraFloats: Int) {
            if (floatCount + extraFloats > data.size) {
                data = data.copyOf(maxOf(data.size * 2, floatCount + extraFloats))
            }
        }

        fun addTriangle(
            x1: Float, y1: Float, z1: Float,
            x2: Float, y2: Float, z2: Float,
            x3: Float, y3: Float, z3: Float,
            r: Float, g: Float, b: Float, emissive: Float = 0f,
        ) {
            val ux = x2 - x1; val uy = y2 - y1; val uz = z2 - z1
            val vx = x3 - x1; val vy = y3 - y1; val vz = z3 - z1
            var nx = uy * vz - uz * vy
            var ny = uz * vx - ux * vz
            var nz = ux * vy - uy * vx
            val len = sqrt(nx * nx + ny * ny + nz * nz).coerceAtLeast(0.0001f)
            nx /= len; ny /= len; nz /= len

            ensure(30)
            putVert(x1, y1, z1, nx, ny, nz, r, g, b, emissive)
            putVert(x2, y2, z2, nx, ny, nz, r, g, b, emissive)
            putVert(x3, y3, z3, nx, ny, nz, r, g, b, emissive)
        }

        private fun putVert(
            x: Float, y: Float, z: Float,
            nx: Float, ny: Float, nz: Float,
            r: Float, g: Float, b: Float, e: Float,
        ) {
            data[floatCount++] = x; data[floatCount++] = y; data[floatCount++] = z
            data[floatCount++] = nx; data[floatCount++] = ny; data[floatCount++] = nz
            data[floatCount++] = r; data[floatCount++] = g; data[floatCount++] = b; data[floatCount++] = e
        }

        fun addBox(
            cx: Float, cy: Float, cz: Float,
            hx: Float, hy: Float, hz: Float,
            r: Float, g: Float, b: Float, emissive: Float = 0f,
        ) {
            val x0 = cx - hx; val x1 = cx + hx
            val y0 = cy - hy; val y1 = cy + hy
            val z0 = cz - hz; val z1 = cz + hz
            // Front (+Z)
            addQuad(x0, y0, z1, x1, y0, z1, x1, y1, z1, x0, y1, z1, r, g, b, emissive)
            // Back (-Z)
            addQuad(x1, y0, z0, x0, y0, z0, x0, y1, z0, x1, y1, z0, r, g, b, emissive)
            // Left (-X)
            addQuad(x0, y0, z0, x0, y0, z1, x0, y1, z1, x0, y1, z0, r, g, b, emissive)
            // Right (+X)
            addQuad(x1, y0, z1, x1, y0, z0, x1, y1, z0, x1, y1, z1, r, g, b, emissive)
            // Top (+Y)
            addQuad(x0, y1, z1, x1, y1, z1, x1, y1, z0, x0, y1, z0, r, g, b, emissive)
            // Bottom (-Y)
            addQuad(x0, y0, z0, x1, y0, z0, x1, y0, z1, x0, y0, z1, r, g, b, emissive)
        }

        fun addQuad(
            x1: Float, y1: Float, z1: Float,
            x2: Float, y2: Float, z2: Float,
            x3: Float, y3: Float, z3: Float,
            x4: Float, y4: Float, z4: Float,
            r: Float, g: Float, b: Float, emissive: Float = 0f,
        ) {
            addTriangle(x1, y1, z1, x2, y2, z2, x3, y3, z3, r, g, b, emissive)
            addTriangle(x1, y1, z1, x3, y3, z3, x4, y4, z4, r, g, b, emissive)
        }

        fun addCone(
            cx: Float, baseY: Float, cz: Float,
            radius: Float, height: Float, segments: Int,
            r: Float, g: Float, b: Float, emissive: Float = 0f,
        ) {
            val topY = baseY + height
            for (i in 0 until segments) {
                val a0 = (i.toFloat() / segments) * (2f * PI.toFloat())
                val a1 = ((i + 1).toFloat() / segments) * (2f * PI.toFloat())
                val x0 = cx + cos(a0) * radius
                val z0 = cz + sin(a0) * radius
                val x1 = cx + cos(a1) * radius
                val z1 = cz + sin(a1) * radius
                addTriangle(x0, baseY, z0, x1, baseY, z1, cx, topY, cz, r, g, b, emissive)
            }
        }

        fun addStrut(
            x1: Float, y1: Float, z1: Float,
            x2: Float, y2: Float, z2: Float,
            thickness: Float,
            r: Float, g: Float, b: Float, emissive: Float = 0f,
        ) {
            val dx = x2 - x1; val dy = y2 - y1; val dz = z2 - z1
            val len = sqrt(dx * dx + dy * dy + dz * dz).coerceAtLeast(0.001f)
            // Build perpendicular offset
            var px = -dz; var py = 0f; var pz = dx
            val plen = sqrt(px * px + pz * pz)
            if (plen < 0.001f) { px = 1f; pz = 0f } else { px /= plen; pz /= plen }
            val qx = (dy * pz - dz * py) / len
            val qy = (dz * px - dx * pz) / len
            val qz = (dx * py - dy * px) / len

            val t = thickness
            // Two crossed blades forming crisp visible 3D steel beam
            addQuad(
                x1 - px * t, y1, z1 - pz * t,
                x1 + px * t, y1, z1 + pz * t,
                x2 + px * t, y2, z2 + pz * t,
                x2 - px * t, y2, z2 - pz * t,
                r, g, b, emissive,
            )
            addQuad(
                x1 - qx * t, y1 - qy * t, z1 - qz * t,
                x1 + qx * t, y1 + qy * t, z1 + qz * t,
                x2 + qx * t, y2 + qy * t, z2 + qz * t,
                x2 - qx * t, y2 - qy * t, z2 - qz * t,
                r, g, b, emissive,
            )
        }

        fun addGraniteBoulder(
            cx: Float, cy: Float, cz: Float,
            rx: Float, ry: Float, rz: Float,
            rng: Random,
            snowCap: Boolean,
        ) {
            // Faceted angular octahedral-prism granite boulder
            val shade = 0.34f + rng.nextFloat() * 0.16f
            val r = shade; val g = shade * 1.02f; val b = shade * 1.07f
            val sr = if (snowCap) 0.86f else r * 1.15f
            val sg = if (snowCap) 0.90f else g * 1.15f
            val sb = if (snowCap) 0.96f else b * 1.15f

            val sides = 6
            val ringX = FloatArray(sides)
            val ringZ = FloatArray(sides)
            val ringY = FloatArray(sides)
            val rot = rng.nextFloat() * 6.28f
            for (i in 0 until sides) {
                val a = rot + (i.toFloat() / sides) * 6.28318f
                val jitter = 0.78f + rng.nextFloat() * 0.42f
                ringX[i] = cx + cos(a) * rx * jitter
                ringZ[i] = cz + sin(a) * rz * jitter
                ringY[i] = cy + ry * (0.25f + rng.nextFloat() * 0.35f)
            }
            val topX = cx + (rng.nextFloat() - 0.5f) * rx * 0.35f
            val topZ = cz + (rng.nextFloat() - 0.5f) * rz * 0.35f
            val topY = cy + ry * 1.05f
            val botY = cy - ry * 0.45f

            for (i in 0 until sides) {
                val ni = (i + 1) % sides
                // Upper facets (dusted with snow at high altitude)
                addTriangle(
                    ringX[i], ringY[i], ringZ[i],
                    ringX[ni], ringY[ni], ringZ[ni],
                    topX, topY, topZ,
                    sr, sg, sb,
                )
                // Lower vertical walls
                addTriangle(
                    ringX[ni], ringY[ni], ringZ[ni],
                    ringX[i], ringY[i], ringZ[i],
                    cx + (ringX[i] - cx) * 1.08f, botY, cz + (ringZ[i] - cz) * 1.08f,
                    r, g, b,
                )
            }
        }

        fun addConiferTree(cx: Float, baseY: Float, cz: Float, scale: Float, isAutumnLarch: Boolean, snowCap: Boolean) {
            // Trunk
            addBox(cx, baseY + 0.85f * scale, cz, 0.16f * scale, 0.95f * scale, 0.16f * scale, 0.30f, 0.21f, 0.14f)
            // 3 foliage tiers
            val fr = if (isAutumnLarch) 0.62f else 0.13f
            val fg = if (isAutumnLarch) 0.46f else 0.28f
            val fb = if (isAutumnLarch) 0.16f else 0.17f
            val cr = if (snowCap) fr * 0.55f + 0.42f else fr
            val cg = if (snowCap) fg * 0.55f + 0.44f else fg
            val cb = if (snowCap) fb * 0.55f + 0.46f else fb
            addCone(cx, baseY + 1.15f * scale, cz, 1.35f * scale, 1.95f * scale, 6, fr, fg, fb)
            addCone(cx, baseY + 2.35f * scale, cz, 1.05f * scale, 1.75f * scale, 6, cr, cg, cb)
            addCone(cx, baseY + 3.45f * scale, cz, 0.68f * scale, 1.45f * scale, 6, cr, cg, cb)
        }

        fun addStoneCairn(cx: Float, baseY: Float, cz: Float, scale: Float, withRedRibbon: Boolean) {
            addCone(cx, baseY - 0.1f, cz, 0.65f * scale, 0.72f * scale, 5, 0.46f, 0.47f, 0.50f)
            addCone(cx, baseY + 0.45f * scale, cz, 0.44f * scale, 0.58f * scale, 5, 0.54f, 0.54f, 0.56f)
            addCone(cx, baseY + 0.88f * scale, cz, 0.25f * scale, 0.42f * scale, 5, 0.60f, 0.61f, 0.63f)
            if (withRedRibbon) {
                // Iconic red trail-marker cloth fluttering on top
                addBox(cx + 0.22f * scale, baseY + 1.15f * scale, cz, 0.28f * scale, 0.08f * scale, 0.04f * scale, 0.96f, 0.24f, 0.16f, 0.25f)
            }
        }

        fun addNavigationTower(cx: Float, baseY: Float, cz: Float) {
            // Iconic 鳌山导航架 (Aoshan 3476m Red-and-White Steel Survey Truss)
            val baseR = 2.1f
            val topY = baseY + 7.2f
            val midY = baseY + 3.6f
            val legs = arrayOf(
                floatArrayOf(cx - baseR, cz - baseR * 0.7f),
                floatArrayOf(cx + baseR, cz - baseR * 0.7f),
                floatArrayOf(cx, cz + baseR * 1.15f),
            )
            // 3 main slanted red/white legs
            for (i in 0 until 3) {
                val lx = legs[i][0]; val lz = legs[i][1]
                val mx = (lx + cx) * 0.5f; val mz = (lz + cz) * 0.5f
                addStrut(lx, baseY - 0.5f, lz, mx, midY, mz, 0.13f, 0.92f, 0.25f, 0.14f, 0.15f)
                addStrut(mx, midY, mz, cx, topY, cz, 0.11f, 0.94f, 0.96f, 0.98f, 0.10f)
                // Cross braces
                val next = legs[(i + 1) % 3]
                val nmx = (next[0] + cx) * 0.5f; val nmz = (next[1] + cz) * 0.5f
                addStrut(lx, baseY + 1.2f, lz, nmx, midY, nmz, 0.08f, 0.90f, 0.92f, 0.95f)
                addStrut(mx, midY, mz, nmx, midY, nmz, 0.09f, 0.92f, 0.28f, 0.15f)
            }
            // Top beacon prism glowing rescue orange
            addCone(cx, topY - 0.1f, cz, 0.42f, 0.85f, 4, 1.0f, 0.42f, 0.16f, 0.85f)
        }

        fun addAlpineTent(cx: Float, baseY: Float, cz: Float, nightGlow: Boolean) {
            // Geodesic rescue-orange alpine 4-season tent
            val domeR = 1.45f
            val domeH = 1.25f
            addCone(cx, baseY - 0.05f, cz, domeR, domeH, 8, 0.96f, 0.42f, 0.12f, if (nightGlow) 0.28f else 0.05f)
            // Warm glowing vestibule entrance facing trail
            addBox(
                cx, baseY + 0.36f, cz + domeR * 0.65f,
                0.34f, 0.34f, 0.22f,
                1.0f, 0.78f, 0.38f,
                if (nightGlow) 1.0f else 0.20f,
            )
        }

        fun addStoneShelter(cx: Float, baseY: Float, cz: Float, isDayehaiHut: Boolean) {
            // Ancient stone ruin wall (白起庙/药王庙/雷公庙) or 大爷海 stone refuge hut
            val w = if (isDayehaiHut) 2.8f else 2.2f
            val h = if (isDayehaiHut) 1.55f else 1.05f
            val d = if (isDayehaiHut) 2.0f else 1.6f
            addBox(cx, baseY + h * 0.75f, cz, w, h, d, 0.42f, 0.43f, 0.46f)
            if (isDayehaiHut) {
                // Dark corrugated roof
                addBox(cx, baseY + h * 1.85f, cz, w + 0.35f, 0.22f, d + 0.35f, 0.20f, 0.28f, 0.38f)
                // Warm glowing refuge window (hot noodles inside!)
                addBox(cx, baseY + h * 0.95f, cz + d + 0.05f, 0.65f, 0.42f, 0.06f, 1.0f, 0.76f, 0.30f, 1.0f)
            }
        }

        fun addGlacialLakeSurface(cx: Float, waterY: Float, cz: Float, radius: Float) {
            // Multi-ring shimmering turquoise glacial cirque lake (大爷海)
            val segs = 24
            for (i in 0 until segs) {
                val a0 = (i.toFloat() / segs) * 6.28318f
                val a1 = ((i + 1).toFloat() / segs) * 6.28318f
                val x0 = cx + cos(a0) * radius; val z0 = cz + sin(a0) * radius
                val x1 = cx + cos(a1) * radius; val z1 = cz + sin(a1) * radius
                addTriangle(
                    cx, waterY, cz,
                    x1, waterY, z1,
                    x0, waterY, z0,
                    0.12f, 0.56f, 0.74f, 0.22f,
                )
            }
        }

        fun finish(): PropMeshData = PropMeshData(data.copyOf(floatCount), floatCount / 10)
    }

    fun buildWorldProps(
        terrain: TerrainMeshData,
        altitudeM: Int,
        isCamping: Boolean,
        hasTent: Boolean,
        isNight: Boolean,
    ): PropMeshData {
        val acc = MeshAccumulator()
        val rng = Random(terrain.seed * 997 + terrain.biome.ordinal * 37)
        val snowCap = altitudeM >= 3150

        // 1. Trailside guiding stone cairns (玛尼堆) every ~9 meters along the Ao-Tai trail!
        for (zStep in -36..36 step 9) {
            val z = zStep.toFloat()
            val tx = terrain.trailCenterX(z)
            val sideOffset = if ((zStep / 9) % 2 == 0) 2.2f else -2.2f
            val cx = tx + sideOffset
            val cy = terrain.sampleHeight(cx, z)
            acc.addStoneCairn(cx, cy, z, 0.85f + rng.nextFloat() * 0.35f, withRedRibbon = true)
        }

        // 2. Signature Landmark Models per Biome
        when (terrain.biome) {
            BiomeType.NAVIGATION_TOWER -> {
                val lx = terrain.trailCenterX(-8f) + 1.2f
                val lz = -8f
                acc.addNavigationTower(lx, terrain.sampleHeight(lx, lz), lz)
            }

            BiomeType.GLACIAL_LAKE -> {
                // Iconic 大爷海 lake & stone refuge hut!
                acc.addGlacialLakeSurface(-5f, -0.55f, -8f, 15.2f)
                val hx = terrain.trailCenterX(-4f) + 4.8f
                val hz = -4f
                acc.addStoneShelter(hx, terrain.sampleHeight(hx, hz) - 0.2f, hz, isDayehaiHut = true)
            }

            BiomeType.ALPINE_PASS, BiomeType.ALPINE_MEADOW -> {
                // 古庙残垣 (白起庙 / 药王庙 / 南天门)
                val hx = terrain.trailCenterX(-10f) - 4.2f
                val hz = -10f
                acc.addStoneShelter(hx, terrain.sampleHeight(hx, hz) - 0.25f, hz, isDayehaiHut = false)
            }

            BiomeType.CAIRN_FIELD -> {
                // 万仙阵: dense dramatic field of prayer stone cairns + 雷公庙 ruin
                val hx = terrain.trailCenterX(-12f) + 5.0f
                acc.addStoneShelter(hx, terrain.sampleHeight(hx, -12f) - 0.2f, -12f, isDayehaiHut = false)
                for (i in 0 until 26) {
                    val x = (rng.nextFloat() - 0.5f) * 34f
                    val z = (rng.nextFloat() - 0.5f) * 44f
                    if (abs(x - terrain.trailCenterX(z)) < 2.2f) continue
                    acc.addStoneCairn(x, terrain.sampleHeight(x, z), z, 0.7f + rng.nextFloat() * 0.9f, withRedRibbon = i % 3 == 0)
                }
            }

            BiomeType.SUMMIT_PEAK -> {
                // 拔仙台 3767m crowning summit stone altar & prominent flag cairn
                val sx = 0f; val sz = -6f
                val sy = terrain.sampleHeight(sx, sz)
                acc.addBox(sx, sy + 0.35f, sz, 2.2f, 0.45f, 2.2f, 0.48f, 0.49f, 0.52f)
                acc.addStoneCairn(sx, sy + 0.78f, sz, 1.55f, withRedRibbon = true)
                acc.addStrut(sx, sy + 0.8f, sz, sx, sy + 4.6f, sz, 0.08f, 0.92f, 0.94f, 0.98f)
                acc.addBox(sx + 0.55f, sy + 4.2f, sz, 0.55f, 0.32f, 0.04f, 1.0f, 0.38f, 0.14f, 0.65f)
            }

            else -> Unit
        }

        // 3. Expedition Dome Tent when camping or at major camps
        if ((isCamping && hasTent) || terrain.biome == BiomeType.CAMP_VALLEY || terrain.biome == BiomeType.LARCH_FOREST) {
            val tz = -3.5f
            val tx = terrain.trailCenterX(tz) + 3.4f
            acc.addAlpineTent(tx, terrain.sampleHeight(tx, tz), tz, nightGlow = isNight || isCamping)
        }

        // 4. Biome-Specific Vegetation (秦岭红杉 / 冷杉林)
        val treeCount = when (terrain.biome) {
            BiomeType.VALLEY_FOREST, BiomeType.LARCH_FOREST -> 58
            BiomeType.BONSAI_MEADOW -> 30
            BiomeType.CAMP_VALLEY -> 16
            else -> 0
        }
        for (i in 0 until treeCount) {
            val x = (rng.nextFloat() - 0.5f) * 78f
            val z = (rng.nextFloat() - 0.5f) * 78f
            val tx = terrain.trailCenterX(z)
            if (abs(x - tx) < 3.4f) continue
            val y = terrain.sampleHeight(x, z)
            val isLarch = terrain.biome == BiomeType.LARCH_FOREST || terrain.biome == BiomeType.BONSAI_MEADOW || (i % 3 == 0)
            val scale = if (terrain.biome == BiomeType.BONSAI_MEADOW) 0.55f + rng.nextFloat() * 0.55f else 0.9f + rng.nextFloat() * 1.15f
            acc.addConiferTree(x, y - 0.25f, z, scale, isAutumnLarch = isLarch, snowCap = snowCap)
        }

        // 5. Authentic Ao-Tai Granite Boulder Sea (花岗岩石海)
        val boulderCount = when (terrain.biome) {
            BiomeType.BOULDER_SEA, BiomeType.PYRAMID_PEAKS -> 85
            BiomeType.KNIFE_RIDGE, BiomeType.SUMMIT_PEAK, BiomeType.ALPINE_PASS, BiomeType.NAVIGATION_TOWER -> 48
            BiomeType.STEEP_SLOPE, BiomeType.CAIRN_FIELD, BiomeType.HIGH_PLATEAU -> 42
            else -> 24
        }
        for (i in 0 until boulderCount) {
            val x = (rng.nextFloat() - 0.5f) * 76f
            val z = (rng.nextFloat() - 0.5f) * 76f
            val tx = terrain.trailCenterX(z)
            if (abs(x - tx) < 2.2f) continue
            if (terrain.biome == BiomeType.GLACIAL_LAKE) {
                val dLake = sqrt((x + 5f) * (x + 5f) + (z + 8f) * (z + 8f))
                if (dLake < 15.8f) continue
            }
            val y = terrain.sampleHeight(x, z)
            val baseSize = if (terrain.biome == BiomeType.BOULDER_SEA || terrain.biome == BiomeType.PYRAMID_PEAKS) {
                0.85f + rng.nextFloat() * 2.15f
            } else {
                0.55f + rng.nextFloat() * 1.35f
            }
            acc.addGraniteBoulder(
                cx = x,
                cy = y - 0.1f,
                cz = z,
                rx = baseSize * (0.85f + rng.nextFloat() * 0.45f),
                ry = baseSize * (0.55f + rng.nextFloat() * 0.55f),
                rz = baseSize * (0.85f + rng.nextFloat() * 0.45f),
                rng = rng,
                snowCap = snowCap,
            )
        }

        return acc.finish()
    }

    /**
     * Builds a crisp 3D Alpine Hiker model clearly readable from Third-Person God View
     * (rescue-orange GTX hardshell, 65L expedition pack, silver mat, trekking poles, cyan visor).
     */
    fun buildHikerModel(hasPoles: Boolean): PropMeshData {
        val acc = MeshAccumulator()
        val s = 1.38f // Hero readability scale in Third-Person God View
        // Boots & Alpine Pants
        acc.addBox(-0.15f * s, 0.42f * s, 0f, 0.11f * s, 0.42f * s, 0.12f * s, 0.12f, 0.15f, 0.20f)
        acc.addBox(0.15f * s, 0.42f * s, 0f, 0.11f * s, 0.42f * s, 0.12f * s, 0.12f, 0.15f, 0.20f)
        // High-Visibility Rescue-Orange GTX Hardshell Torso
        acc.addBox(0f, 1.12f * s, 0f, 0.27f * s, 0.36f * s, 0.18f * s, 0.98f, 0.36f, 0.10f, 0.18f)
        // Arms
        acc.addBox(-0.34f * s, 1.06f * s, 0.04f * s, 0.09f * s, 0.29f * s, 0.09f * s, 0.94f, 0.33f, 0.10f)
        acc.addBox(0.34f * s, 1.06f * s, 0.04f * s, 0.09f * s, 0.29f * s, 0.09f * s, 0.94f, 0.33f, 0.10f)
        // Hooded Head + Glacier Cyan Ski Goggles
        acc.addBox(0f, 1.64f * s, 0f, 0.16f * s, 0.16f * s, 0.16f * s, 0.94f, 0.35f, 0.12f)
        acc.addBox(0f, 1.66f * s, -0.15f * s, 0.13f * s, 0.06f * s, 0.03f * s, 0.22f, 0.80f, 1.0f, 0.65f)
        // 65L Expedition Backpack (+Z faces behind hiker walking toward -Z)
        acc.addBox(0f, 1.18f * s, 0.26f * s, 0.25f * s, 0.42f * s, 0.18f * s, 0.14f, 0.26f, 0.44f)
        // Rolled silver sleeping pad strapped atop backpack
        acc.addBox(0f, 1.64f * s, 0.28f * s, 0.27f * s, 0.09f * s, 0.09f * s, 0.84f, 0.88f, 0.94f)
        // Carbon Trekking Poles
        if (hasPoles) {
            acc.addStrut(-0.38f * s, 0.86f * s, -0.02f * s, -0.46f * s, 0.0f, -0.32f * s, 0.032f * s, 0.88f, 0.92f, 0.96f)
            acc.addStrut(0.38f * s, 0.86f * s, -0.02f * s, 0.46f * s, 0.0f, -0.32f * s, 0.032f * s, 0.88f, 0.92f, 0.96f)
        }
        return acc.finish()
    }

    /**
     * Builds a subtle glowing orange ground beacon + floating chevron diamond marking
     * the trail direction ahead in Third-Person God View.
     */
    fun buildTrailBeacon(): PropMeshData {
        val acc = MeshAccumulator()
        val segs = 18
        val rInner = 0.85f
        val rOuter = 1.12f
        for (i in 0 until segs) {
            val a0 = (i.toFloat() / segs) * 6.28318f
            val a1 = ((i + 1).toFloat() / segs) * 6.28318f
            val x0i = cos(a0) * rInner; val z0i = sin(a0) * rInner
            val x1i = cos(a1) * rInner; val z1i = sin(a1) * rInner
            val x0o = cos(a0) * rOuter; val z0o = sin(a0) * rOuter
            val x1o = cos(a1) * rOuter; val z1o = sin(a1) * rOuter
            acc.addQuad(
                x0i, 0.14f, z0i,
                x0o, 0.14f, z0o,
                x1o, 0.14f, z1o,
                x1i, 0.14f, z1i,
                1.0f, 0.44f, 0.16f, 0.95f,
            )
        }
        // Floating vertical diamond marker above the ring
        acc.addCone(0f, 1.35f, 0f, 0.34f, 0.65f, 4, 1.0f, 0.48f, 0.18f, 1.0f)
        acc.addCone(0f, 1.35f, 0f, 0.34f, -0.55f, 4, 0.22f, 0.78f, 1.0f, 0.9f)
        return acc.finish()
    }

    /**
     * Builds lightweight 3D volumetric weather flakes/streaks around the origin
     * for Filament Vulkan blizzard/rain/wind rendering.
     */
    fun buildWeatherParticles(isRain: Boolean): PropMeshData {
        val acc = MeshAccumulator()
        val rng = Random(if (isRain) 2026 else 3767)
        val count = 240
        for (i in 0 until count) {
            val px = (rng.nextFloat() - 0.5f) * 32f
            val py = rng.nextFloat() * 18f
            val pz = (rng.nextFloat() - 0.5f) * 32f
            if (isRain) {
                acc.addStrut(px, py, pz, px - 0.12f, py - 0.85f, pz - 0.06f, 0.025f, 0.72f, 0.85f, 0.98f, 0.7f)
            } else {
                val sz = 0.06f + rng.nextFloat() * 0.07f
                acc.addTriangle(
                    px - sz, py, pz,
                    px + sz, py, pz,
                    px, py + sz * 1.4f, pz + sz * 0.4f,
                    0.94f, 0.97f, 1.0f, 0.85f,
                )
            }
        }
        return acc.finish()
    }
}
