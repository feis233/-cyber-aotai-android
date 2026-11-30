package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Backpack
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.DirectionsWalk
import androidx.compose.material.icons.filled.Festival
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.filled.Psychology
import androidx.compose.material.icons.filled.Restaurant
import androidx.compose.material.icons.filled.Thermostat
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.game.data.AoTaiRouteData
import com.example.game.model.GameUiState
import com.example.game.model.StatusEffect
import com.example.ui.theme.AlpineBorder
import com.example.ui.theme.AlpineObsidian
import com.example.ui.theme.GlacierCyan
import com.example.ui.theme.HypothermiaCrimson
import com.example.ui.theme.MistGray
import com.example.ui.theme.MossEmerald
import com.example.ui.theme.RescueOrange
import com.example.ui.theme.SanityViolet
import com.example.ui.theme.SnowWhite
import com.example.ui.theme.StormAmber

/**
 * Minimal, low-density floating HUD leaving 75%+ of the screen open for the
 * Vulkan Third-Person God View 3D Qinling landscape.
 * Uses progressive disclosure: hazard alerts surface only when thresholds trigger.
 */
@Composable
fun HikingHudOverlay(
    state: GameUiState,
    onAdvance: () -> Unit,
    onCamp: () -> Unit,
    onOpenPack: () -> Unit,
    onOpenRoute: () -> Unit,
    onCycleCamera: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val node = AoTaiRouteData.getNode(state.currentNodeIndex)
    val nextNode = if (state.currentNodeIndex < AoTaiRouteData.nodes.lastIndex) {
        AoTaiRouteData.getNode(state.currentNodeIndex + 1)
    } else null

    val frostAlpha = ((34.8f - state.bodyTempC) / 4.2f).coerceIn(0f, 0.50f)
    val needsUrgentItem = state.bodyTempC < 34.5f ||
        state.hunger < 30f ||
        StatusEffect.ANKLE_SPRAIN in state.statusEffects ||
        StatusEffect.ALTITUDE_SICKNESS in state.statusEffects

    var showFullLog by remember { mutableStateOf(false) }

    Box(modifier = modifier.fillMaxSize()) {
        // Hypothermia visual frost edge only when cold-stressed
        if (frostAlpha > 0.01f) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.radialGradient(
                            colors = listOf(
                                Color.Transparent,
                                GlacierCyan.copy(alpha = frostAlpha * 0.42f),
                                GlacierCyan.copy(alpha = frostAlpha),
                            ),
                        ),
                    ),
            )
        }

        // TOP MINIMAL TELEMETRY (Single compact floating card + conditional danger pill)
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 560.dp)
                .align(Alignment.TopCenter)
                .statusBarsPadding()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = AlpineObsidian.copy(alpha = 0.68f),
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, AlpineBorder.copy(alpha = 0.7f), RoundedCornerShape(16.dp)),
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(7.dp),
                ) {
                    // Row 1: Landmark + Altitude + Day/Weather | 2 compact utility buttons
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Text(
                                    text = node.name,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = SnowWhite,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = "${node.altitudeM}m",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = RescueOrange,
                                )
                            }
                            Text(
                                text = "D${state.day} ${state.formattedTime} · ${state.weather.label} ${"%.0f".format(state.ambientTempC)}℃",
                                style = MaterialTheme.typography.labelSmall,
                                color = MistGray,
                            )
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            IconButton(
                                onClick = onCycleCamera,
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(CircleShape)
                                    .background(AlpineObsidian.copy(alpha = 0.65f))
                                    .testTag("cycle_camera_button"),
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Videocam,
                                    contentDescription = state.cameraMode.label,
                                    tint = GlacierCyan,
                                    modifier = Modifier.size(19.dp),
                                )
                            }
                            IconButton(
                                onClick = onOpenRoute,
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(CircleShape)
                                    .background(AlpineObsidian.copy(alpha = 0.65f))
                                    .testTag("open_route_button"),
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Map,
                                    contentDescription = "海拔路线图",
                                    tint = RescueOrange,
                                    modifier = Modifier.size(19.dp),
                                )
                            }
                        }
                    }

                    // Row 2: Ultra-slim 4 Core Vitals (Icon + Number + Thin Bar)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        val tempColor = when {
                            state.bodyTempC <= 32.5f -> HypothermiaCrimson
                            state.bodyTempC <= 34.8f -> StormAmber
                            else -> GlacierCyan
                        }
                        MinimalVitalBar(
                            icon = Icons.Default.Thermostat,
                            value = "${"%.1f".format(state.bodyTempC)}°",
                            progress = ((state.bodyTempC - 30.0f) / 7.2f).coerceIn(0f, 1f),
                            color = tempColor,
                            modifier = Modifier.weight(1f),
                        )
                        MinimalVitalBar(
                            icon = Icons.Default.Bolt,
                            value = "${state.stamina.toInt()}",
                            progress = (state.stamina / 100f).coerceIn(0f, 1f),
                            color = if (state.stamina < 25f) HypothermiaCrimson else MossEmerald,
                            modifier = Modifier.weight(1f),
                        )
                        MinimalVitalBar(
                            icon = Icons.Default.Restaurant,
                            value = "${state.hunger.toInt()}",
                            progress = (state.hunger / 100f).coerceIn(0f, 1f),
                            color = if (state.hunger < 25f) HypothermiaCrimson else StormAmber,
                            modifier = Modifier.weight(1f),
                        )
                        MinimalVitalBar(
                            icon = Icons.Default.Psychology,
                            value = "${state.sanity.toInt()}",
                            progress = (state.sanity / 100f).coerceIn(0f, 1f),
                            color = if (state.sanity < 25f) HypothermiaCrimson else SanityViolet,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }

            // Progressive Disclosure Alert Strip: ONLY visible when wet or afflicted!
            val alerts = buildList {
                if (state.wetness >= 35f) add("潮湿 ${state.wetness.toInt()}%")
                state.statusEffects.forEach { add(it.label) }
            }
            AnimatedVisibility(visible = alerts.isNotEmpty(), enter = fadeIn(), exit = fadeOut()) {
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = HypothermiaCrimson.copy(alpha = 0.24f),
                    modifier = Modifier.border(1.dp, HypothermiaCrimson.copy(alpha = 0.65f), RoundedCornerShape(999.dp)),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Default.WarningAmber,
                            contentDescription = "风险提示",
                            tint = StormAmber,
                            modifier = Modifier.size(14.dp),
                        )
                        Text(
                            text = alerts.joinToString(" · "),
                            style = MaterialTheme.typography.labelSmall,
                            color = SnowWhite,
                        )
                    }
                }
            }
        }

        // BOTTOM FOCUSED FLOATING DOCK (1-line subtle log + 3 clean tactile buttons)
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 560.dp)
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            if (state.isMarching) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = AlpineObsidian.copy(alpha = 0.72f),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Text(
                            text = "行进中 → ${nextNode?.name ?: "终点"}",
                            style = MaterialTheme.typography.labelMedium,
                            color = RescueOrange,
                        )
                        LinearProgressIndicator(
                            progress = { state.marchProgress },
                            color = RescueOrange,
                            trackColor = AlpineObsidian,
                            modifier = Modifier
                                .weight(1f)
                                .height(4.dp)
                                .clip(RoundedCornerShape(99.dp)),
                        )
                    }
                }
            } else {
                // Tappable compact 1-line narrative toast (tap to expand if needed)
                val latestLog = state.logs.firstOrNull()
                if (latestLog != null) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = AlpineObsidian.copy(alpha = 0.64f),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { showFullLog = !showFullLog }
                            .border(
                                1.dp,
                                if (latestLog.isWarning) StormAmber.copy(alpha = 0.55f) else AlpineBorder.copy(alpha = 0.45f),
                                RoundedCornerShape(12.dp),
                            ),
                    ) {
                        Text(
                            text = latestLog.message,
                            style = MaterialTheme.typography.bodyMedium,
                            color = if (latestLog.isWarning) StormAmber else SnowWhite.copy(alpha = 0.90f),
                            maxLines = if (showFullLog) 6 else 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        )
                    }
                }
            }

            // 3 Primary Actions: Advance | Camp | Pack
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Button(
                    onClick = onAdvance,
                    enabled = !state.isMarching && state.activeEvent == null && nextNode != null,
                    colors = ButtonDefaults.buttonColors(containerColor = RescueOrange, contentColor = SnowWhite),
                    shape = RoundedCornerShape(14.dp),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                    modifier = Modifier
                        .weight(1.6f)
                        .heightIn(min = 52.dp)
                        .testTag("advance_button"),
                ) {
                    Icon(Icons.Default.DirectionsWalk, contentDescription = null, modifier = Modifier.size(19.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = if (nextNode != null) "前进 · ${nextNode.name}" else "已抵终点",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }

                Surface(
                    onClick = onCamp,
                    enabled = !state.isMarching && state.activeEvent == null,
                    shape = RoundedCornerShape(14.dp),
                    color = AlpineObsidian.copy(alpha = 0.78f),
                    modifier = Modifier
                        .weight(0.75f)
                        .heightIn(min = 52.dp)
                        .border(
                            1.dp,
                            if (node.canCamp) MossEmerald.copy(alpha = 0.65f) else StormAmber.copy(alpha = 0.55f),
                            RoundedCornerShape(14.dp),
                        )
                        .testTag("camp_button"),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Default.Festival,
                            contentDescription = "扎营",
                            tint = if (node.canCamp) MossEmerald else StormAmber,
                            modifier = Modifier.size(17.dp),
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = if (node.canCamp) "扎营" else "迫降",
                            style = MaterialTheme.typography.labelLarge,
                            color = SnowWhite,
                        )
                    }
                }

                Surface(
                    onClick = onOpenPack,
                    enabled = !state.isMarching,
                    shape = RoundedCornerShape(14.dp),
                    color = if (needsUrgentItem) HypothermiaCrimson.copy(alpha = 0.30f) else AlpineObsidian.copy(alpha = 0.78f),
                    modifier = Modifier
                        .weight(0.75f)
                        .heightIn(min = 52.dp)
                        .border(
                            1.dp,
                            if (needsUrgentItem) HypothermiaCrimson else AlpineBorder,
                            RoundedCornerShape(14.dp),
                        )
                        .testTag("open_pack_button"),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Default.Backpack,
                            contentDescription = "背包补给",
                            tint = if (needsUrgentItem) StormAmber else GlacierCyan,
                            modifier = Modifier.size(17.dp),
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = "背包",
                            style = MaterialTheme.typography.labelLarge,
                            color = SnowWhite,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun MinimalVitalBar(
    icon: ImageVector,
    value: String,
    progress: Float,
    color: Color,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(3.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Icon(imageVector = icon, contentDescription = null, tint = color, modifier = Modifier.size(13.dp))
            Text(text = value, style = MaterialTheme.typography.labelMedium, color = color, fontWeight = FontWeight.Bold)
        }
        LinearProgressIndicator(
            progress = { progress },
            color = color,
            trackColor = AlpineObsidian.copy(alpha = 0.7f),
            modifier = Modifier
                .fillMaxWidth()
                .height(3.5.dp)
                .clip(RoundedCornerShape(99.dp)),
        )
    }
}
