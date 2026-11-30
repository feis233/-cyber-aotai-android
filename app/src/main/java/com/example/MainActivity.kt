package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.engine3d.Scene3DState
import com.example.engine3d.VulkanAoTaiViewport
import com.example.game.data.AoTaiRouteData
import com.example.game.model.BiomeType
import com.example.game.model.CameraMode
import com.example.game.model.EndingType
import com.example.game.model.GameScreenPhase
import com.example.game.model.WeatherType
import com.example.game.viewmodel.CyberHikingViewModel
import com.example.ui.components.BackpackOverlaySheet
import com.example.ui.components.EventDialogOverlay
import com.example.ui.components.RouteElevationSheet
import com.example.ui.screens.EndingScreenOverlay
import com.example.ui.screens.GearShopScreen
import com.example.ui.screens.HikingHudOverlay
import com.example.ui.screens.TitleScreenOverlay
import com.example.ui.theme.CyberAoTaiTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
        )
        setContent {
            CyberAoTaiTheme {
                CyberAoTai3DApp()
            }
        }
    }
}

@Composable
fun CyberAoTai3DApp(
    viewModel: CyberHikingViewModel = viewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    var activeBackend by remember { mutableStateOf("VULKAN") }

    val scene3DState = remember(
        state.phase,
        state.currentNodeIndex,
        state.hourOfDay,
        state.weather,
        state.wetness,
        state.bodyTempC,
        state.isMarching,
        state.marchProgress,
        state.isCamping,
        state.cameraMode,
        state.inventory,
        state.ending,
    ) {
        when (state.phase) {
            GameScreenPhase.TITLE, GameScreenPhase.SHOP -> Scene3DState(
                nodeIndex = 5,
                biome = BiomeType.NAVIGATION_TOWER,
                altitudeM = 3476,
                hourOfDay = 7.4f,
                weather = WeatherType.CLOUD_SEA,
                wetness = 0f,
                bodyTempC = 37.0f,
                isCamping = false,
                hasTent = true,
                hasPoles = true,
                cameraMode = CameraMode.GOD_VIEW,
                isTitleOrEndingShowcase = true,
            )

            GameScreenPhase.HIKING -> {
                val node = AoTaiRouteData.getNode(state.currentNodeIndex)
                Scene3DState(
                    nodeIndex = node.index,
                    biome = node.biome,
                    altitudeM = node.altitudeM,
                    hourOfDay = state.hourOfDay,
                    weather = state.weather,
                    wetness = state.wetness,
                    bodyTempC = state.bodyTempC,
                    isMarching = state.isMarching,
                    marchProgress = state.marchProgress,
                    isCamping = state.isCamping,
                    hasTent = (state.inventory["alpine_tent"] ?: 0) > 0,
                    hasPoles = (state.inventory["trekking_poles"] ?: 0) > 0,
                    cameraMode = state.cameraMode,
                    isTitleOrEndingShowcase = false,
                )
            }

            GameScreenPhase.ENDING -> {
                val endType = state.ending?.type
                val isVictory = endType == EndingType.VICTORY_HERO_RESCUE || endType == EndingType.VICTORY_CLASSIC
                val node = if (isVictory) AoTaiRouteData.getNode(18) else AoTaiRouteData.getNode(state.currentNodeIndex)
                Scene3DState(
                    nodeIndex = node.index,
                    biome = node.biome,
                    altitudeM = node.altitudeM,
                    hourOfDay = if (isVictory) 7.2f else 21.5f,
                    weather = if (isVictory) WeatherType.CLOUD_SEA else WeatherType.BLIZZARD,
                    wetness = state.wetness,
                    bodyTempC = if (isVictory) 37.0f else state.bodyTempC,
                    isCamping = false,
                    hasTent = (state.inventory["alpine_tent"] ?: 0) > 0,
                    hasPoles = (state.inventory["trekking_poles"] ?: 0) > 0,
                    cameraMode = CameraMode.GOD_VIEW,
                    isTitleOrEndingShowcase = true,
                )
            }
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        // Persistent Full-Bleed Native Vulkan PBR 3D World (Google Filament)
        VulkanAoTaiViewport(
            sceneState = scene3DState,
            onBackendResolved = { activeBackend = it },
            modifier = Modifier.fillMaxSize(),
        )

        when (state.phase) {
            GameScreenPhase.TITLE -> {
                TitleScreenOverlay(
                    graphicsBackend = activeBackend,
                    onStartPreparation = viewModel::openShop,
                )
            }

            GameScreenPhase.SHOP -> {
                GearShopScreen(
                    state = state,
                    onBack = viewModel::returnToTitle,
                    onAdjustQty = viewModel::adjustGearQuantity,
                    onApplyRecommended = viewModel::applyRecommendedLoadout,
                    onClearAll = viewModel::clearLoadout,
                    onLaunchExpedition = viewModel::startExpedition,
                )
            }

            GameScreenPhase.HIKING -> {
                HikingHudOverlay(
                    state = state,
                    onAdvance = viewModel::advanceToNextNode,
                    onCamp = viewModel::campAndRest,
                    onOpenPack = { viewModel.togglePackSheet(true) },
                    onOpenRoute = { viewModel.toggleRouteSheet(true) },
                    onCycleCamera = viewModel::cycleCameraMode,
                )

                val activeEvent = state.activeEvent
                if (activeEvent != null) {
                    EventDialogOverlay(
                        event = activeEvent,
                        onSelectChoice = viewModel::resolveEventChoice,
                    )
                }

                if (state.showPackSheet) {
                    BackpackOverlaySheet(
                        state = state,
                        onUseItem = viewModel::useConsumable,
                        onDismiss = { viewModel.togglePackSheet(false) },
                    )
                }

                if (state.showRouteSheet) {
                    RouteElevationSheet(
                        state = state,
                        onRetreat = {
                            viewModel.toggleRouteSheet(false)
                            viewModel.chooseSafeRetreat()
                        },
                        onDismiss = { viewModel.toggleRouteSheet(false) },
                    )
                }
            }

            GameScreenPhase.ENDING -> {
                state.ending?.let { summary ->
                    EndingScreenOverlay(
                        summary = summary,
                        onRetryShop = viewModel::openShop,
                        onBackToTitle = viewModel::returnToTitle,
                    )
                }
            }
        }
    }
}
