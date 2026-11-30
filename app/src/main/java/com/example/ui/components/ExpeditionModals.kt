package com.example.ui.components

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ExitToApp
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.game.data.AoTaiRouteData
import com.example.game.data.GearCatalogData
import com.example.game.model.GameEvent
import com.example.game.model.GameUiState
import com.example.ui.theme.AlpineBorder
import com.example.ui.theme.AlpineCardSurface
import com.example.ui.theme.AlpineElevated
import com.example.ui.theme.AlpineObsidian
import com.example.ui.theme.GlacierCyan
import com.example.ui.theme.HypothermiaCrimson
import com.example.ui.theme.MistGray
import com.example.ui.theme.MossEmerald
import com.example.ui.theme.RescueOrange
import com.example.ui.theme.SnowWhite
import com.example.ui.theme.StormAmber

@Composable
fun EventDialogOverlay(
    event: GameEvent,
    onSelectChoice: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(AlpineObsidian.copy(alpha = 0.65f))
            .padding(20.dp),
        contentAlignment = Alignment.Center,
    ) {
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = AlpineObsidian.copy(alpha = 0.94f),
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 520.dp)
                .border(
                    1.5.dp,
                    if (event.isUrgent) RescueOrange else AlpineBorder,
                    RoundedCornerShape(20.dp),
                ),
        ) {
            Column(
                modifier = Modifier.padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    if (event.isUrgent) {
                        Icon(
                            imageVector = Icons.Default.WarningAmber,
                            contentDescription = "突发险情",
                            tint = RescueOrange,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                    Text(
                        text = event.tag,
                        style = MaterialTheme.typography.labelMedium,
                        color = if (event.isUrgent) RescueOrange else GlacierCyan,
                        modifier = Modifier
                            .background(
                                (if (event.isUrgent) RescueOrange else GlacierCyan).copy(alpha = 0.16f),
                                RoundedCornerShape(6.dp),
                            )
                            .padding(horizontal = 8.dp, vertical = 3.dp),
                    )
                }

                Text(
                    text = event.title,
                    style = MaterialTheme.typography.headlineMedium,
                    color = SnowWhite,
                )

                Text(
                    text = event.narrative,
                    style = MaterialTheme.typography.bodyLarge,
                    color = SnowWhite.copy(alpha = 0.88f),
                )

                Spacer(modifier = Modifier.height(4.dp))

                event.choices.forEach { choice ->
                    Surface(
                        onClick = { onSelectChoice(choice.id) },
                        enabled = choice.enabled,
                        shape = RoundedCornerShape(14.dp),
                        color = if (choice.enabled) AlpineElevated else AlpineCardSurface.copy(alpha = 0.45f),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 56.dp)
                            .border(
                                1.dp,
                                if (choice.enabled) RescueOrange.copy(alpha = 0.55f) else AlpineBorder,
                                RoundedCornerShape(14.dp),
                            )
                            .testTag("event_choice_${choice.id}"),
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalArrangement = Arrangement.spacedBy(3.dp),
                        ) {
                            Text(
                                text = choice.title,
                                style = MaterialTheme.typography.titleMedium,
                                color = if (choice.enabled) SnowWhite else MistGray,
                            )
                            Text(
                                text = choice.disabledReason ?: choice.hint,
                                style = MaterialTheme.typography.labelSmall,
                                color = if (choice.disabledReason != null) HypothermiaCrimson else MistGray,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun BackpackOverlaySheet(
    state: GameUiState,
    onUseItem: (String) -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    BackHandler(onBack = onDismiss)

    val consumables = state.inventory.entries
        .mapNotNull { (id, qty) -> GearCatalogData.byId(id)?.takeIf { it.isConsumable && qty > 0 }?.let { it to qty } }
    val durables = state.inventory.entries
        .mapNotNull { (id, qty) -> GearCatalogData.byId(id)?.takeIf { !it.isConsumable && qty > 0 } }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(AlpineObsidian.copy(alpha = 0.72f)),
        contentAlignment = Alignment.BottomCenter,
    ) {
        Surface(
            shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
            color = AlpineObsidian.copy(alpha = 0.96f),
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 600.dp)
                .border(1.dp, AlpineBorder, RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column {
                        Text("随身背包与应急补给", style = MaterialTheme.typography.titleLarge, color = SnowWhite)
                        Text(
                            text = "当前负重 ${"%.2f".format(state.currentWeightKg)} / ${"%.1f".format(state.maxPackWeightKg)} kg",
                            style = MaterialTheme.typography.labelMedium,
                            color = GlacierCyan,
                        )
                    }
                    IconButton(onClick = onDismiss, modifier = Modifier.testTag("close_pack_button")) {
                        Icon(Icons.Default.Close, contentDescription = "关闭背包", tint = SnowWhite)
                    }
                }

                if (consumables.isEmpty()) {
                    Text(
                        text = "背包里已经没有任何食物、暖贴或药品补给了！请谨慎规划扎营或寻找下撤点。",
                        style = MaterialTheme.typography.bodyMedium,
                        color = StormAmber,
                    )
                } else {
                    LazyColumn(
                        modifier = Modifier.heightIn(max = 310.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        items(consumables, key = { it.first.id }) { (item, qty) ->
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = AlpineElevated,
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text("${item.name} × $qty", style = MaterialTheme.typography.titleMedium, color = SnowWhite)
                                        Text(item.description, style = MaterialTheme.typography.labelSmall, color = MistGray)
                                    }
                                    Button(
                                        onClick = { onUseItem(item.id) },
                                        colors = ButtonDefaults.buttonColors(containerColor = RescueOrange),
                                        shape = RoundedCornerShape(10.dp),
                                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                                        modifier = Modifier
                                            .heightIn(min = 44.dp)
                                            .testTag("use_item_${item.id}"),
                                    ) {
                                        Text("使用", style = MaterialTheme.typography.labelLarge, color = SnowWhite)
                                    }
                                }
                            }
                        }
                    }
                }

                if (durables.isNotEmpty()) {
                    Text("已装备耐用件 (${durables.size})", style = MaterialTheme.typography.labelMedium, color = MistGray)
                    Text(
                        text = durables.joinToString(" · ") { it.name },
                        style = MaterialTheme.typography.bodyMedium,
                        color = GlacierCyan.copy(alpha = 0.88f),
                    )
                }
            }
        }
    }
}

@Composable
fun RouteElevationSheet(
    state: GameUiState,
    onRetreat: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    BackHandler(onBack = onDismiss)
    val currentNode = AoTaiRouteData.getNode(state.currentNodeIndex)

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(AlpineObsidian.copy(alpha = 0.72f)),
        contentAlignment = Alignment.BottomCenter,
    ) {
        Surface(
            shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
            color = AlpineObsidian.copy(alpha = 0.96f),
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 640.dp)
                .border(1.dp, AlpineBorder, RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column {
                        Text("秦岭鳌太线 · 实时海拔剖面图", style = MaterialTheme.typography.titleLarge, color = SnowWhite)
                        Text(
                            text = "已徒步 ${"%.1f".format(state.totalDistanceKm)} / ${"%.1f".format(AoTaiRouteData.totalRouteDistanceKm)} km · 最高 ${state.maxAltitudeReachedM}m",
                            style = MaterialTheme.typography.labelMedium,
                            color = GlacierCyan,
                        )
                    }
                    IconButton(onClick = onDismiss, modifier = Modifier.testTag("close_route_button")) {
                        Icon(Icons.Default.Close, contentDescription = "关闭路线图", tint = SnowWhite)
                    }
                }

                // Custom Canvas 20-Node Elevation Profile Curve
                ElevationProfileCanvas(
                    currentNodeIndex = state.currentNodeIndex,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(145.dp)
                        .background(AlpineCardSurface, RoundedCornerShape(14.dp))
                        .border(1.dp, AlpineBorder, RoundedCornerShape(14.dp))
                        .padding(12.dp),
                )

                // Node List Preview around current position
                LazyColumn(
                    modifier = Modifier.heightIn(max = 200.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    items(AoTaiRouteData.nodes, key = { it.index }) { node ->
                        val isCurrent = node.index == state.currentNodeIndex
                        val isPassed = node.index < state.currentNodeIndex
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(
                                    if (isCurrent) RescueOrange.copy(alpha = 0.2f) else Color.Transparent,
                                    RoundedCornerShape(8.dp),
                                )
                                .padding(horizontal = 10.dp, vertical = 6.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Text(
                                    text = "%02d".format(node.index + 1),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (isCurrent) RescueOrange else if (isPassed) MossEmerald else MistGray,
                                )
                                Text(
                                    text = node.name,
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.Normal,
                                    color = if (isCurrent) SnowWhite else if (isPassed) MistGray else SnowWhite.copy(alpha = 0.8f),
                                )
                                if (node.canCamp) {
                                    Text("营地", style = MaterialTheme.typography.labelSmall, color = MossEmerald)
                                }
                            }
                            Text(
                                text = "${node.altitudeM}m",
                                style = MaterialTheme.typography.labelMedium,
                                color = if (node.altitudeM >= 3500) RescueOrange else GlacierCyan,
                            )
                        }
                    }
                }

                // Safe Retreat Action at Escape Nodes
                if (currentNode.canRetreat && state.currentNodeIndex > 0) {
                    OutlinedButton(
                        onClick = onRetreat,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("safe_retreat_button"),
                    ) {
                        Icon(Icons.Default.ExitToApp, contentDescription = null, tint = StormAmber, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("于【${currentNode.name}】理性下撤出山（安全结束）", color = StormAmber)
                    }
                }
            }
        }
    }
}

@Composable
private fun ElevationProfileCanvas(
    currentNodeIndex: Int,
    modifier: Modifier = Modifier,
) {
    val nodes = AoTaiRouteData.nodes
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val minAlt = 1650f
        val maxAlt = 3900f

        fun pointFor(i: Int): Offset {
            val x = (i.toFloat() / (nodes.size - 1)) * w
            val normY = ((nodes[i].altitudeM - minAlt) / (maxAlt - minAlt)).coerceIn(0f, 1f)
            val y = h - normY * (h * 0.82f) - h * 0.08f
            return Offset(x, y)
        }

        // Fill under elevation profile
        val fillPath = Path().apply {
            val p0 = pointFor(0)
            moveTo(p0.x, h)
            lineTo(p0.x, p0.y)
            for (i in 1 until nodes.size) {
                val p = pointFor(i)
                lineTo(p.x, p.y)
            }
            lineTo(w, h)
            close()
        }
        drawPath(
            path = fillPath,
            brush = Brush.verticalGradient(
                colors = listOf(GlacierCyan.copy(alpha = 0.34f), Color.Transparent),
            ),
        )

        // Full route curve
        val linePath = Path().apply {
            val p0 = pointFor(0)
            moveTo(p0.x, p0.y)
            for (i in 1 until nodes.size) {
                val p = pointFor(i)
                lineTo(p.x, p.y)
            }
        }
        drawPath(linePath, color = MistGray.copy(alpha = 0.5f), style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round))

        // Traversed progress curve
        if (currentNodeIndex > 0) {
            val donePath = Path().apply {
                val p0 = pointFor(0)
                moveTo(p0.x, p0.y)
                for (i in 1..currentNodeIndex) {
                    val p = pointFor(i)
                    lineTo(p.x, p.y)
                }
            }
            drawPath(donePath, color = RescueOrange, style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round))
        }

        // Campsite markers & Current Hiker Beacon
        for (i in nodes.indices) {
            val p = pointFor(i)
            when {
                i == currentNodeIndex -> {
                    drawCircle(color = RescueOrange.copy(alpha = 0.35f), radius = 10.dp.toPx(), center = p)
                    drawCircle(color = RescueOrange, radius = 5.dp.toPx(), center = p)
                    drawCircle(color = SnowWhite, radius = 2.2.dp.toPx(), center = p)
                }
                nodes[i].canCamp -> {
                    drawCircle(color = MossEmerald, radius = 3.dp.toPx(), center = p)
                }
                i == 18 -> {
                    // 拔仙台 3767m summit star dot
                    drawCircle(color = StormAmber, radius = 4.dp.toPx(), center = p)
                }
            }
        }
    }
}
