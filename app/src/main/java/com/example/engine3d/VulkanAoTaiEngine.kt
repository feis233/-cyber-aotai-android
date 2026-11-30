package com.example.engine3d

import android.opengl.Matrix
import android.util.Log
import android.view.Surface
import com.example.game.model.BiomeType
import com.example.game.model.CameraMode
import com.example.game.model.WeatherType
import com.google.android.filament.Camera
import com.google.android.filament.Colors
import com.google.android.filament.Engine
import com.google.android.filament.EntityManager
import com.google.android.filament.Filament
import com.google.android.filament.IndirectLight
import com.google.android.filament.LightManager
import com.google.android.filament.Material
import com.google.android.filament.MaterialInstance
import com.google.android.filament.RenderableManager
import com.google.android.filament.Renderer
import com.google.android.filament.Scene
import com.google.android.filament.Skybox
import com.google.android.filament.SwapChain
import com.google.android.filament.VertexBuffer
import com.google.android.filament.View
import com.google.android.filament.Viewport
import com.google.android.filament.filamat.MaterialBuilder
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin

/**
 * Native Vulkan 3D PBR Alpine Engine powered by Google Filament (`Engine.Backend.VULKAN`)
 * with runtime SPIR-V shader compilation (`filamat-android`) and automatic OpenGL ES fallback
 * only if a device/emulator lacks Vulkan drivers.
 *
 * Features Third-Person God View (tactical oblique camera), real-time directional sun shadows,
 * 3-band SH alpine sky irradiance, dynamic height/distance atmospheric fog, and interactive
 * orbit / pinch-to-zoom / double-tap reset controls.
 */
class VulkanAoTaiEngine {

    companion object {
        private const val TAG = "VulkanAoTaiEngine"
        @Volatile
        private var filamentInitialized = false

        @Synchronized
        private fun ensureFilamentInit() {
            if (!filamentInitialized) {
                Filament.init()
                filamentInitialized = true
            }
        }
    }

    val engine: Engine
    val activeBackendName: String
    private val renderer: Renderer
    private val scene: Scene
    private val view: View
    private val cameraEntity: Int
    private val camera: Camera
    private var swapChain: SwapChain? = null

    private var sunEntity: Int = 0
    private var skybox: Skybox? = null
    private var indirectLight: IndirectLight? = null

    // Runtime SPIR-V PBR Materials
    private val terrainMaterial: Material
    private val terrainMatInstance: MaterialInstance
    private val propMaterial: Material
    private val propMatInstance: MaterialInstance
    private val unlitMaterial: Material
    private val unlitMatInstance: MaterialInstance

    // Dynamic Scene Entities & GPU Meshes
    private var terrainEntity: Int = 0
    private var terrainMesh: PackedVulkanMesh? = null
    private var currentTerrainData: TerrainMeshData? = null

    private var propsEntity: Int = 0
    private var propsMesh: PackedVulkanMesh? = null

    private var hikerEntity: Int = 0
    private var hikerMesh: PackedVulkanMesh? = null
    private var builtHikerPoles: Boolean? = null

    private var beaconEntity: Int = 0
    private var beaconMesh: PackedVulkanMesh? = null

    private var snowEntity: Int = 0
    private var snowMesh: PackedVulkanMesh? = null
    private var rainEntity: Int = 0
    private var rainMesh: PackedVulkanMesh? = null

    // Track rebuild triggers
    private var builtNodeIndex = -1
    private var builtBiome: BiomeType? = null
    private var builtCamping = false
    private var builtHasTent = false
    private var builtWeather: WeatherType? = null
    private var builtIsNight = false

    // Smooth interactive God-View camera state
    private var targetYawOffset = 0.36f     // Slight tactical 3/4 isometric angle by default
    private var currentYawOffset = 0.36f
    private var targetPitchDeg = 44f        // Classic Third-Person God View overhead angle
    private var currentPitchDeg = 44f
    private var targetZoomDist = 21.5f      // Pinch zoom range: 10.5m .. 36m
    private var currentZoomDist = 21.5f

    private var smoothCamX = 0f
    private var smoothCamY = 18f
    private var smoothCamZ = 22f
    private var smoothLookX = 0f
    private var smoothLookY = 2f
    private var smoothLookZ = 0f
    private var cameraInitialized = false

    private var currentState: Scene3DState = Scene3DState()
    private val startTimeNs = System.nanoTime()
    private val transformBuf = FloatArray(16)
    private var viewportWidth = 1
    private var viewportHeight = 1

    init {
        ensureFilamentInit()

        // Prefer true hardware Vulkan backend; gracefully fall back to OpenGL ES only if driver unavailable
        var createdEngine: Engine? = null
        var backendLabel = "VULKAN"
        try {
            createdEngine = Engine.Builder()
                .backend(Engine.Backend.VULKAN)
                .build()
        } catch (t: Throwable) {
            Log.w(TAG, "Vulkan driver unavailable on host, falling back to OpenGL ES backend", t)
            backendLabel = "OPENGL"
            createdEngine = Engine.Builder()
                .backend(Engine.Backend.OPENGL)
                .build()
        }
        engine = createdEngine!!
        activeBackendName = backendLabel

        renderer = engine.createRenderer()
        scene = engine.createScene()
        view = engine.createView()
        cameraEntity = EntityManager.get().create()
        camera = engine.createCamera(cameraEntity)

        view.scene = scene
        view.camera = camera
        view.isPostProcessingEnabled = true
        view.antiAliasing = View.AntiAliasing.FXAA

        // Compile 3 runtime SPIR-V / PBR materials via filamat-android
        MaterialBuilder.init()
        try {
            terrainMaterial = buildTerrainMaterial()
            propMaterial = buildPropMaterial()
            unlitMaterial = buildUnlitMaterial()
        } finally {
            MaterialBuilder.shutdown()
        }
        terrainMatInstance = terrainMaterial.createInstance()
        propMatInstance = propMaterial.createInstance()
        unlitMatInstance = unlitMaterial.createInstance()

        // Setup directional alpine sun with real-time shadow map
        sunEntity = EntityManager.get().create()
        val shadowOptions = LightManager.ShadowOptions().apply {
            mapSize = 1024
            shadowCascades = 2
            shadowFar = 95f
        }
        LightManager.Builder(LightManager.Type.DIRECTIONAL)
            .color(1.0f, 0.96f, 0.90f)
            .intensity(110_000f)
            .direction(-0.45f, -0.78f, -0.42f)
            .castShadows(true)
            .shadowOptions(shadowOptions)
            .build(engine, sunEntity)
        scene.addEntity(sunEntity)

        // Build static reusable meshes: Trail Waypoint Beacon + 3D Snow/Rain Weather Clouds
        buildStaticOverlays()
        rebuildWorldGeometry(currentState)
        applyAtmosphere(currentState)
    }

    fun updateState(state: Scene3DState) {
        currentState = state
    }

    fun onOrbitDrag(dxPx: Float, dyPx: Float) {
        targetYawOffset -= dxPx * 0.0065f
        targetPitchDeg = (targetPitchDeg + dyPx * 0.14f).coerceIn(22f, 68f)
    }

    fun onPinchZoom(scaleFactor: Float) {
        if (scaleFactor <= 0f) return
        targetZoomDist = (targetZoomDist / scaleFactor).coerceIn(10.5f, 36.0f)
    }

    fun resetCameraView() {
        targetYawOffset = 0.36f
        targetPitchDeg = if (currentState.cameraMode == CameraMode.OVER_SHOULDER) 26f else 44f
        targetZoomDist = if (currentState.cameraMode == CameraMode.OVER_SHOULDER) 11.5f else 21.5f
    }

    fun onSurfaceAvailable(surface: Surface) {
        swapChain?.let { engine.destroySwapChain(it) }
        swapChain = engine.createSwapChain(surface)
    }

    fun onSurfaceDetached() {
        swapChain?.let {
            engine.destroySwapChain(it)
            swapChain = null
        }
    }

    fun onResize(width: Int, height: Int) {
        if (width <= 0 || height <= 0) return
        viewportWidth = width
        viewportHeight = height
        view.viewport = Viewport(0, 0, width, height)
        val aspect = width.toDouble() / height.toDouble()
        camera.setProjection(46.0, aspect, 0.4, 240.0, Camera.Fov.VERTICAL)
    }

    fun renderFrame(frameTimeNanos: Long) {
        val sc = swapChain ?: return
        val state = currentState
        val elapsedSec = (frameTimeNanos - startTimeNs) / 1_000_000_000.0f
        val isNight = state.hourOfDay >= 19.5f || state.hourOfDay < 5.5f

        if (state.nodeIndex != builtNodeIndex ||
            state.biome != builtBiome ||
            state.isCamping != builtCamping ||
            state.hasTent != builtHasTent ||
            state.weather != builtWeather ||
            isNight != builtIsNight
        ) {
            rebuildWorldGeometry(state)
            applyAtmosphere(state)
        }

        if (builtHikerPoles != state.hasPoles) {
            rebuildHiker(state.hasPoles)
        }

        val terrain = currentTerrainData ?: return

        // Hiker walks smoothly along the 3D trail spline (+10m -> -12m)
        val trailZ = if (state.isTitleOrEndingShowcase) 0f else 10f - state.marchProgress * 22f
        val hikerX = terrain.trailCenterX(trailZ)
        val hikerY = terrain.sampleHeight(hikerX, trailZ)
        val aheadZ = trailZ - 3.2f
        val aheadX = terrain.trailCenterX(aheadZ)
        val baseYaw = atan2((aheadX - hikerX).toDouble(), -3.2).toFloat()

        // Articulated stride bob & slight lean when marching
        val walkBob = if (state.isMarching) kotlin.math.abs(sin(elapsedSec * 11.5f)) * 0.22f else sin(elapsedSec * 2.0f) * 0.03f
        val strideTilt = if (state.isMarching) sin(elapsedSec * 11.5f) * 4.5f else 0f

        // Update 3D Hiker transform
        val tm = engine.transformManager
        if (hikerEntity != 0) {
            Matrix.setIdentityM(transformBuf, 0)
            Matrix.translateM(transformBuf, 0, hikerX, hikerY + walkBob, trailZ)
            Matrix.rotateM(transformBuf, 0, -baseYaw * (180f / PI.toFloat()), 0f, 1f, 0f)
            Matrix.rotateM(transformBuf, 0, strideTilt, 0f, 0f, 1f)
            val inst = tm.getInstance(hikerEntity)
            if (inst != 0) tm.setTransform(inst, transformBuf)
        }

        // Update 3D Glowing Trail Waypoint Beacon ahead of hiker (hidden on title showcase)
        if (beaconEntity != 0) {
            val beaconZ = -12.5f
            val beaconX = terrain.trailCenterX(beaconZ)
            val beaconY = terrain.sampleHeight(beaconX, beaconZ)
            val pulse = 1.0f + sin(elapsedSec * 3.8f) * 0.12f
            Matrix.setIdentityM(transformBuf, 0)
            if (state.isTitleOrEndingShowcase) {
                Matrix.scaleM(transformBuf, 0, 0f, 0f, 0f)
            } else {
                Matrix.translateM(transformBuf, 0, beaconX, beaconY + sin(elapsedSec * 2.5f) * 0.15f, beaconZ)
                Matrix.rotateM(transformBuf, 0, elapsedSec * 45f, 0f, 1f, 0f)
                Matrix.scaleM(transformBuf, 0, pulse, pulse, pulse)
            }
            val inst = tm.getInstance(beaconEntity)
            if (inst != 0) tm.setTransform(inst, transformBuf)
        }

        // Animate 3D Snow / Rain particle volume around hiker
        updateWeatherParticles(state.weather, hikerX, hikerY, trailZ, elapsedSec)

        // Smoothly damp camera controls
        currentYawOffset += (targetYawOffset - currentYawOffset) * 0.12f
        val desiredPitch = when {
            state.isTitleOrEndingShowcase -> 30f
            state.cameraMode == CameraMode.OVER_SHOULDER -> targetPitchDeg.coerceIn(18f, 36f)
            else -> targetPitchDeg
        }
        val desiredZoom = when {
            state.isTitleOrEndingShowcase -> 24.5f
            state.cameraMode == CameraMode.OVER_SHOULDER -> targetZoomDist.coerceIn(9.5f, 16.0f)
            else -> targetZoomDist
        }
        currentPitchDeg += (desiredPitch - currentPitchDeg) * 0.10f
        currentZoomDist += (desiredZoom - currentZoomDist) * 0.12f

        val pitchRad = currentPitchDeg * (PI.toFloat() / 180f)
        val camYaw = if (state.isTitleOrEndingShowcase) {
            elapsedSec * 0.15f + currentYawOffset
        } else {
            baseYaw + currentYawOffset
        }

        val focusZ = if (state.isTitleOrEndingShowcase) -4.5f else trailZ - 2.6f
        val focusX = terrain.trailCenterX(focusZ)
        val focusY = terrain.sampleHeight(focusX, focusZ) + 1.4f

        val horizDist = currentZoomDist * cos(pitchRad)
        val vertDist = currentZoomDist * sin(pitchRad)
        val rawCamX = focusX + sin(camYaw) * horizDist
        val rawCamZ = focusZ + cos(camYaw) * horizDist
        val groundUnderCam = terrain.sampleHeight(rawCamX, rawCamZ)
        val rawCamY = maxOf(focusY + vertDist, groundUnderCam + 2.8f)

        if (!cameraInitialized) {
            smoothCamX = rawCamX; smoothCamY = rawCamY; smoothCamZ = rawCamZ
            smoothLookX = focusX; smoothLookY = focusY; smoothLookZ = focusZ
            cameraInitialized = true
        } else {
            val followLerp = 0.14f
            smoothCamX += (rawCamX - smoothCamX) * followLerp
            smoothCamY += (rawCamY - smoothCamY) * followLerp
            smoothCamZ += (rawCamZ - smoothCamZ) * followLerp
            smoothLookX += (focusX - smoothLookX) * followLerp
            smoothLookY += (focusY - smoothLookY) * followLerp
            smoothLookZ += (focusZ - smoothLookZ) * followLerp
        }

        camera.lookAt(
            smoothCamX.toDouble(), smoothCamY.toDouble(), smoothCamZ.toDouble(),
            smoothLookX.toDouble(), smoothLookY.toDouble(), smoothLookZ.toDouble(),
            0.0, 1.0, 0.0,
        )

        if (renderer.beginFrame(sc, frameTimeNanos)) {
            renderer.render(view)
            renderer.endFrame()
        }
    }

    private fun updateWeatherParticles(weather: WeatherType, cx: Float, cy: Float, cz: Float, time: Float) {
        val tm = engine.transformManager
        val showSnow = weather == WeatherType.BLIZZARD || weather == WeatherType.GALE_WIND
        val showRain = weather == WeatherType.COLD_RAIN

        if (snowEntity != 0) {
            Matrix.setIdentityM(transformBuf, 0)
            if (showSnow) {
                val driftX = ((time * (if (weather == WeatherType.BLIZZARD) 7.5f else 5.0f)) % 12f) - 6f
                val fallY = -((time * (if (weather == WeatherType.BLIZZARD) 4.8f else 2.2f)) % 9f)
                Matrix.translateM(transformBuf, 0, cx + driftX, cy + 4f + fallY, cz)
            } else {
                Matrix.scaleM(transformBuf, 0, 0f, 0f, 0f)
            }
            val inst = tm.getInstance(snowEntity)
            if (inst != 0) tm.setTransform(inst, transformBuf)
        }

        if (rainEntity != 0) {
            Matrix.setIdentityM(transformBuf, 0)
            if (showRain) {
                val driftX = ((time * 3.5f) % 8f) - 4f
                val fallY = -((time * 13.5f) % 10f)
                Matrix.translateM(transformBuf, 0, cx + driftX, cy + 5f + fallY, cz)
            } else {
                Matrix.scaleM(transformBuf, 0, 0f, 0f, 0f)
            }
            val inst = tm.getInstance(rainEntity)
            if (inst != 0) tm.setTransform(inst, transformBuf)
        }
    }

    private fun rebuildWorldGeometry(state: Scene3DState) {
        val isNight = state.hourOfDay >= 19.5f || state.hourOfDay < 5.5f
        val snowBoost = when (state.weather) {
            WeatherType.BLIZZARD -> 0.85f
            WeatherType.GALE_WIND -> 0.38f
            WeatherType.COLD_RAIN -> 0.22f
            else -> ((state.altitudeM - 3000f) / 1100f).coerceIn(0f, 0.55f)
        }
        val wetNorm = (state.wetness / 100f).coerceIn(0f, 1f)

        val terrainData = TerrainMeshBuilder.build(state.biome, seed = state.nodeIndex + 11, altitudeM = state.altitudeM)
        currentTerrainData = terrainData

        // Replace Terrain Entity
        destroyRenderableEntity(terrainEntity, terrainMesh)
        val packedTerrain = VulkanMeshPacker.packTerrain(engine, terrainData, snowBoost, wetNorm)
        terrainMesh = packedTerrain
        terrainEntity = EntityManager.get().create()
        terrainMatInstance.setParameter("roughnessVal", (0.86f - wetNorm * 0.42f).coerceIn(0.28f, 0.92f))
        RenderableManager.Builder(1)
            .boundingBox(packedTerrain.boundingBox)
            .geometry(0, RenderableManager.PrimitiveType.TRIANGLES, packedTerrain.vertexBuffer, packedTerrain.indexBuffer, 0, packedTerrain.indexCount)
            .material(0, terrainMatInstance)
            .castShadows(true)
            .receiveShadows(true)
            .build(engine, terrainEntity)
        scene.addEntity(terrainEntity)

        // Replace Landmarks & Props Entity
        destroyRenderableEntity(propsEntity, propsMesh)
        val propsData = AlpinePropsBuilder.buildWorldProps(
            terrain = terrainData,
            altitudeM = state.altitudeM,
            isCamping = state.isCamping,
            hasTent = state.hasTent,
            isNight = isNight,
        )
        val packedProps = VulkanMeshPacker.packProps(engine, propsData)
        propsMesh = packedProps
        propsEntity = EntityManager.get().create()
        propMatInstance.setParameter("emissiveBoost", if (isNight) 2.2f else 0.75f)
        RenderableManager.Builder(1)
            .boundingBox(packedProps.boundingBox)
            .geometry(0, RenderableManager.PrimitiveType.TRIANGLES, packedProps.vertexBuffer, packedProps.indexBuffer, 0, packedProps.indexCount)
            .material(0, propMatInstance)
            .castShadows(true)
            .receiveShadows(true)
            .build(engine, propsEntity)
        scene.addEntity(propsEntity)

        builtNodeIndex = state.nodeIndex
        builtBiome = state.biome
        builtCamping = state.isCamping
        builtHasTent = state.hasTent
        builtWeather = state.weather
        builtIsNight = isNight
    }

    private fun rebuildHiker(hasPoles: Boolean) {
        destroyRenderableEntity(hikerEntity, hikerMesh)
        val packed = VulkanMeshPacker.packProps(engine, AlpinePropsBuilder.buildHikerModel(hasPoles))
        hikerMesh = packed
        hikerEntity = EntityManager.get().create()
        RenderableManager.Builder(1)
            .boundingBox(packed.boundingBox)
            .geometry(0, RenderableManager.PrimitiveType.TRIANGLES, packed.vertexBuffer, packed.indexBuffer, 0, packed.indexCount)
            .material(0, propMatInstance)
            .castShadows(true)
            .receiveShadows(true)
            .build(engine, hikerEntity)
        scene.addEntity(hikerEntity)
        builtHikerPoles = hasPoles
    }

    private fun buildStaticOverlays() {
        val packedBeacon = VulkanMeshPacker.packProps(engine, AlpinePropsBuilder.buildTrailBeacon())
        beaconMesh = packedBeacon
        beaconEntity = EntityManager.get().create()
        RenderableManager.Builder(1)
            .boundingBox(packedBeacon.boundingBox)
            .geometry(0, RenderableManager.PrimitiveType.TRIANGLES, packedBeacon.vertexBuffer, packedBeacon.indexBuffer, 0, packedBeacon.indexCount)
            .material(0, unlitMatInstance)
            .castShadows(false)
            .receiveShadows(false)
            .build(engine, beaconEntity)
        scene.addEntity(beaconEntity)

        val packedSnow = VulkanMeshPacker.packProps(engine, AlpinePropsBuilder.buildWeatherParticles(isRain = false))
        snowMesh = packedSnow
        snowEntity = EntityManager.get().create()
        RenderableManager.Builder(1)
            .boundingBox(packedSnow.boundingBox)
            .geometry(0, RenderableManager.PrimitiveType.TRIANGLES, packedSnow.vertexBuffer, packedSnow.indexBuffer, 0, packedSnow.indexCount)
            .material(0, unlitMatInstance)
            .castShadows(false)
            .receiveShadows(false)
            .build(engine, snowEntity)
        scene.addEntity(snowEntity)

        val packedRain = VulkanMeshPacker.packProps(engine, AlpinePropsBuilder.buildWeatherParticles(isRain = true))
        rainMesh = packedRain
        rainEntity = EntityManager.get().create()
        RenderableManager.Builder(1)
            .boundingBox(packedRain.boundingBox)
            .geometry(0, RenderableManager.PrimitiveType.TRIANGLES, packedRain.vertexBuffer, packedRain.indexBuffer, 0, packedRain.indexCount)
            .material(0, unlitMatInstance)
            .castShadows(false)
            .receiveShadows(false)
            .build(engine, rainEntity)
        scene.addEntity(rainEntity)
    }

    private fun applyAtmosphere(state: Scene3DState) {
        val hour = state.hourOfDay
        val isNight = hour >= 19.3f || hour < 5.7f
        val isGolden = (hour in 5.7f..8.4f) || (hour in 16.8f..19.3f)

        val dayPhase = ((hour - 6.0f) / 13.0f) * PI.toFloat()
        val sunDirX = if (isNight) 0.35f else -cos(dayPhase) * 0.72f
        val sunDirY = if (isNight) -0.60f else -sin(dayPhase).coerceAtLeast(0.24f)
        val sunDirZ = 0.45f

        val sunColor = when {
            isNight -> floatArrayOf(0.45f, 0.62f, 0.95f)
            isGolden -> floatArrayOf(1.0f, 0.72f, 0.44f)
            else -> floatArrayOf(1.0f, 0.97f, 0.92f)
        }
        val weatherDim = when (state.weather) {
            WeatherType.BLIZZARD -> 0.38f
            WeatherType.COLD_RAIN -> 0.48f
            WeatherType.DENSE_FOG -> 0.45f
            WeatherType.GALE_WIND -> 0.72f
            else -> 1.0f
        }
        val sunIntensity = (if (isNight) 26_000f else if (isGolden) 98_000f else 118_000f) * weatherDim

        val lm = engine.lightManager
        val lightInst = lm.getInstance(sunEntity)
        if (lightInst != 0) {
            lm.setDirection(lightInst, sunDirX, sunDirY, sunDirZ)
            lm.setColor(lightInst, sunColor[0], sunColor[1], sunColor[2])
            lm.setIntensity(lightInst, sunIntensity)
        }

        // Skybox & Atmospheric Fog Palette
        val skyRgb = when {
            isNight -> floatArrayOf(0.03f, 0.055f, 0.11f)
            state.weather == WeatherType.BLIZZARD -> floatArrayOf(0.56f, 0.64f, 0.74f)
            state.weather == WeatherType.DENSE_FOG -> floatArrayOf(0.60f, 0.66f, 0.72f)
            state.weather == WeatherType.COLD_RAIN -> floatArrayOf(0.32f, 0.40f, 0.50f)
            isGolden -> floatArrayOf(0.68f, 0.42f, 0.28f)
            else -> floatArrayOf(0.24f, 0.48f, 0.76f)
        }

        skybox?.let { engine.destroySkybox(it) }
        skybox = Skybox.Builder()
            .color(skyRgb[0], skyRgb[1], skyRgb[2], 1.0f)
            .build(engine)
        scene.skybox = skybox

        // 3-Band Spherical Harmonics Indirect Light for natural alpine ambient bounce
        val ambScale = if (isNight) 0.24f else 0.78f
        val sh = FloatArray(27).apply {
            // Band 0 (DC ambient)
            this[0] = (0.42f + skyRgb[0] * 0.45f) * ambScale
            this[1] = (0.46f + skyRgb[1] * 0.45f) * ambScale
            this[2] = (0.52f + skyRgb[2] * 0.48f) * ambScale
            // Band 1 Y (sky top vs ground bottom contrast)
            this[3] = 0.14f * ambScale; this[4] = 0.18f * ambScale; this[5] = 0.26f * ambScale
        }
        indirectLight?.let { engine.destroyIndirectLight(it) }
        indirectLight = IndirectLight.Builder()
            .irradiance(3, sh)
            .intensity(if (isNight) 14_000f else 34_000f)
            .build(engine)
        scene.indirectLight = indirectLight

        // Filament PBR Distance + Altitude Fog (Cloud Sea, Dense Fog, Blizzard Whiteout)
        val fogLinear = Colors.toLinear(Colors.RgbType.SRGB, skyRgb.copyOf())
        val fogDensity = when (state.weather) {
            WeatherType.BLIZZARD -> 0.048f
            WeatherType.DENSE_FOG -> 0.042f
            WeatherType.COLD_RAIN -> 0.028f
            WeatherType.GALE_WIND -> 0.018f
            WeatherType.CLOUD_SEA -> 0.014f
            WeatherType.CLEAR -> 0.008f
        }
        view.fogOptions = View.FogOptions().apply {
            enabled = true
            color = fogLinear
            distance = if (state.weather == WeatherType.BLIZZARD || state.weather == WeatherType.DENSE_FOG) 8.0f else 22.0f
            density = fogDensity
            maximumOpacity = if (state.weather == WeatherType.BLIZZARD) 0.94f else 0.85f
            height = if (state.weather == WeatherType.CLOUD_SEA) -2.0f else 6.0f
            heightFalloff = if (state.weather == WeatherType.CLOUD_SEA) 0.42f else 0.08f
            inScatteringStart = 12.0f
            inScatteringSize = if (isNight) 0.0f else 1.6f
        }
    }

    private fun buildTerrainMaterial(): Material {
        val pkg = MaterialBuilder()
            .name("AoTaiVulkanTerrainPBR")
            .platform(MaterialBuilder.Platform.MOBILE)
            .targetApi(MaterialBuilder.TargetApi.ALL)
            .shading(MaterialBuilder.Shading.LIT)
            .require(MaterialBuilder.VertexAttribute.COLOR)
            .doubleSided(true)
            .uniformParameter(MaterialBuilder.UniformType.FLOAT, "roughnessVal")
            .material(
                """
                void material(inout MaterialInputs material) {
                    prepareMaterial(material);
                    vec4 vc = getColor();
                    material.baseColor = vec4(vc.rgb, 1.0);
                    material.roughness = materialParams.roughnessVal;
                    material.metallic = 0.02;
                }
                """.trimIndent(),
            )
            .build()
        check(pkg.isValid) { "Failed to compile AoTaiVulkanTerrainPBR material" }
        val buf = pkg.buffer
        return Material.Builder().payload(buf, buf.remaining()).build(engine)
    }

    private fun buildPropMaterial(): Material {
        val pkg = MaterialBuilder()
            .name("AoTaiVulkanPropsPBR")
            .platform(MaterialBuilder.Platform.MOBILE)
            .targetApi(MaterialBuilder.TargetApi.ALL)
            .shading(MaterialBuilder.Shading.LIT)
            .require(MaterialBuilder.VertexAttribute.COLOR)
            .doubleSided(true)
            .uniformParameter(MaterialBuilder.UniformType.FLOAT, "emissiveBoost")
            .material(
                """
                void material(inout MaterialInputs material) {
                    prepareMaterial(material);
                    vec4 vc = getColor();
                    material.baseColor = vec4(vc.rgb, 1.0);
                    material.roughness = 0.52;
                    material.metallic = 0.08;
                    material.emissive = vec4(vc.rgb * vc.a * materialParams.emissiveBoost, 0.0);
                }
                """.trimIndent(),
            )
            .build()
        check(pkg.isValid) { "Failed to compile AoTaiVulkanPropsPBR material" }
        val buf = pkg.buffer
        return Material.Builder().payload(buf, buf.remaining()).build(engine)
    }

    private fun buildUnlitMaterial(): Material {
        val pkg = MaterialBuilder()
            .name("AoTaiVulkanUnlitFX")
            .platform(MaterialBuilder.Platform.MOBILE)
            .targetApi(MaterialBuilder.TargetApi.ALL)
            .shading(MaterialBuilder.Shading.UNLIT)
            .require(MaterialBuilder.VertexAttribute.COLOR)
            .doubleSided(true)
            .material(
                """
                void material(inout MaterialInputs material) {
                    prepareMaterial(material);
                    vec4 vc = getColor();
                    material.baseColor = vec4(vc.rgb, 1.0);
                }
                """.trimIndent(),
            )
            .build()
        check(pkg.isValid) { "Failed to compile AoTaiVulkanUnlitFX material" }
        val buf = pkg.buffer
        return Material.Builder().payload(buf, buf.remaining()).build(engine)
    }

    private fun destroyRenderableEntity(entity: Int, mesh: PackedVulkanMesh?) {
        if (entity != 0) {
            scene.removeEntity(entity)
            engine.destroyEntity(entity)
            EntityManager.get().destroy(entity)
        }
        mesh?.destroy(engine)
    }

    fun destroy() {
        onSurfaceDetached()
        destroyRenderableEntity(terrainEntity, terrainMesh)
        destroyRenderableEntity(propsEntity, propsMesh)
        destroyRenderableEntity(hikerEntity, hikerMesh)
        destroyRenderableEntity(beaconEntity, beaconMesh)
        destroyRenderableEntity(snowEntity, snowMesh)
        destroyRenderableEntity(rainEntity, rainMesh)

        if (sunEntity != 0) {
            scene.removeEntity(sunEntity)
            engine.destroyEntity(sunEntity)
            EntityManager.get().destroy(sunEntity)
        }
        skybox?.let { engine.destroySkybox(it) }
        indirectLight?.let { engine.destroyIndirectLight(it) }

        engine.destroyMaterialInstance(terrainMatInstance)
        engine.destroyMaterial(terrainMaterial)
        engine.destroyMaterialInstance(propMatInstance)
        engine.destroyMaterial(propMaterial)
        engine.destroyMaterialInstance(unlitMatInstance)
        engine.destroyMaterial(unlitMaterial)

        engine.destroyCameraComponent(cameraEntity)
        EntityManager.get().destroy(cameraEntity)
        engine.destroyView(view)
        engine.destroyScene(scene)
        engine.destroyRenderer(renderer)
        engine.destroy()
    }
}
