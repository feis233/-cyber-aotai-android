package com.example.engine3d

import com.example.game.model.BiomeType
import com.example.game.model.CameraMode
import com.example.game.model.WeatherType

data class Scene3DState(
    val nodeIndex: Int = 5, // Default title screen: 鳌山导航架 dramatic ridge!
    val biome: BiomeType = BiomeType.NAVIGATION_TOWER,
    val altitudeM: Int = 3476,
    val hourOfDay: Float = 8.2f,
    val weather: WeatherType = WeatherType.CLOUD_SEA,
    val wetness: Float = 0f,
    val bodyTempC: Float = 37.0f,
    val isMarching: Boolean = false,
    val marchProgress: Float = 0f,
    val isCamping: Boolean = false,
    val hasTent: Boolean = true,
    val hasPoles: Boolean = true,
    val cameraMode: CameraMode = CameraMode.GOD_VIEW,
    val isTitleOrEndingShowcase: Boolean = true,
)
