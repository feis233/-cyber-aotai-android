package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Hiking
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.game.data.GearCatalogData
import com.example.game.model.GameUiState
import com.example.game.model.GearCategory
import com.example.game.model.GearItem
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
fun GearShopScreen(
    state: GameUiState,
    onBack: () -> Unit,
    onAdjustQty: (String, Int) -> Unit,
    onApplyRecommended: () -> Unit,
    onClearAll: () -> Unit,
    onLaunchExpedition: () -> Unit,
    modifier: Modifier = Modifier,
) {
    BackHandler(onBack = onBack)

    var selectedCategory by remember { mutableStateOf<GearCategory?>(null) }
    val filteredItems = remember(selectedCategory) {
        if (selectedCategory == null) GearCatalogData.items
        else GearCatalogData.items.filter { it.category == selectedCategory }
    }

    val weightRatio = (state.currentWeightKg / state.maxPackWeightKg).coerceIn(0f, 1f)
    val weightColor = when {
        state.isOverweight -> HypothermiaCrimson
        weightRatio > 0.82f -> StormAmber
        else -> MossEmerald
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(AlpineObsidian.copy(alpha = 0.88f)),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 600.dp)
                .align(Alignment.Center)
                .statusBarsPadding(),
        ) {
            // Minimal Top Header
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.testTag("shop_back_button"),
                    ) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "返回", tint = SnowWhite)
                    }
                    Text("进山配装", style = MaterialTheme.typography.titleLarge, color = SnowWhite)
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = onApplyRecommended,
                        shape = RoundedCornerShape(12.dp),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                        modifier = Modifier
                            .heightIn(min = 44.dp)
                            .testTag("recommended_loadout_button"),
                    ) {
                        Icon(Icons.Default.AutoAwesome, contentDescription = null, tint = GlacierCyan, modifier = Modifier.size(15.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("一键配装", style = MaterialTheme.typography.labelMedium, color = GlacierCyan)
                    }
                    if (state.inventory.isNotEmpty()) {
                        OutlinedButton(
                            onClick = onClearAll,
                            shape = RoundedCornerShape(12.dp),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                            modifier = Modifier
                                .heightIn(min = 44.dp)
                                .testTag("clear_loadout_button"),
                        ) {
                            Text("清空", style = MaterialTheme.typography.labelMedium, color = MistGray)
                        }
                    }
                }
            }

            // Compact Budget + Weight Bar
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 18.dp, vertical = 4.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Bottom,
                ) {
                    Text(
                        text = "预算 ¥%,d".format(state.remainingBudget),
                        style = MaterialTheme.typography.titleMedium,
                        color = GlacierCyan,
                    )
                    Text(
                        text = "负重 ${"%.1f".format(state.currentWeightKg)} / ${"%.0f".format(state.maxPackWeightKg)} kg",
                        style = MaterialTheme.typography.titleMedium,
                        color = weightColor,
                    )
                }
                LinearProgressIndicator(
                    progress = { weightRatio },
                    color = weightColor,
                    trackColor = AlpineElevated,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(5.dp)
                        .clip(RoundedCornerShape(99.dp)),
                )
                if (state.isOverweight) {
                    Text(
                        text = "已超重！请减重或装备「65L轻量化进阶背包」",
                        style = MaterialTheme.typography.labelSmall,
                        color = HypothermiaCrimson,
                    )
                }
            }

            // Category Filter Pills
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                FilterChip(
                    selected = selectedCategory == null,
                    onClick = { selectedCategory = null },
                    label = { Text("全部") },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = RescueOrange.copy(alpha = 0.25f),
                        selectedLabelColor = RescueOrange,
                    ),
                )
                GearCategory.entries.forEach { cat ->
                    FilterChip(
                        selected = selectedCategory == cat,
                        onClick = { selectedCategory = cat },
                        label = { Text(cat.label) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = RescueOrange.copy(alpha = 0.25f),
                            selectedLabelColor = RescueOrange,
                        ),
                    )
                }
            }

            // Streamlined Scannable Gear List
            LazyColumn(
                modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                items(filteredItems, key = { it.id }) { item ->
                    val qty = state.inventory[item.id] ?: 0
                    val canAdd = state.remainingBudget >= item.price && qty < item.maxQuantity
                    CompactGearRow(
                        item = item,
                        quantity = qty,
                        canAdd = canAdd,
                        onAdd = { onAdjustQty(item.id, +1) },
                        onRemove = { onAdjustQty(item.id, -1) },
                    )
                }
            }

            // Clean Bottom Launch Button
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(AlpineObsidian.copy(alpha = 0.94f))
                    .navigationBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
            ) {
                Button(
                    onClick = onLaunchExpedition,
                    enabled = !state.isOverweight,
                    colors = ButtonDefaults.buttonColors(containerColor = RescueOrange, contentColor = SnowWhite),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 52.dp)
                        .testTag("launch_expedition_button"),
                ) {
                    Icon(Icons.Default.Hiking, contentDescription = null, modifier = Modifier.size(19.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    val count = state.inventory.values.sum()
                    Text(
                        text = if (count == 0) "裸装出发（极高危）" else "出发 · 塘口村 ($count 件)",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                    )
                }
            }
        }
    }
}

@Composable
private fun CompactGearRow(
    item: GearItem,
    quantity: Int,
    canAdd: Boolean,
    onAdd: () -> Unit,
    onRemove: () -> Unit,
) {
    val isEquipped = quantity > 0
    val keyTag = remember(item.id) { buildConciseEffectTag(item) }

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = if (isEquipped) AlpineElevated.copy(alpha = 0.90f) else AlpineCardSurface.copy(alpha = 0.72f),
        modifier = Modifier
            .fillMaxWidth()
            .border(
                1.dp,
                if (isEquipped) RescueOrange.copy(alpha = 0.65f) else AlpineBorder.copy(alpha = 0.6f),
                RoundedCornerShape(14.dp),
            ),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 13.dp, vertical = 11.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(3.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = item.name,
                        style = MaterialTheme.typography.titleMedium,
                        color = SnowWhite,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = "¥${item.price} · ${"%.2f".format(item.weightKg)}kg",
                        style = MaterialTheme.typography.labelSmall,
                        color = GlacierCyan,
                    )
                }
                Text(
                    text = keyTag,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MistGray,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                if (quantity > 0) {
                    IconButton(
                        onClick = onRemove,
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .background(AlpineObsidian.copy(alpha = 0.75f)),
                    ) {
                        Icon(Icons.Default.Remove, contentDescription = "减少", tint = SnowWhite, modifier = Modifier.size(18.dp))
                    }
                    Text(
                        text = "$quantity",
                        style = MaterialTheme.typography.titleMedium,
                        color = RescueOrange,
                        modifier = Modifier.padding(horizontal = 4.dp),
                    )
                }
                IconButton(
                    onClick = onAdd,
                    enabled = canAdd,
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(if (canAdd) RescueOrange else Color.Gray.copy(alpha = 0.25f))
                        .testTag("add_gear_${item.id}"),
                ) {
                    Icon(
                        Icons.Default.Add,
                        contentDescription = "添加",
                        tint = if (canAdd) SnowWhite else MistGray,
                        modifier = Modifier.size(18.dp),
                    )
                }
            }
        }
    }
}

private fun buildConciseEffectTag(item: GearItem): String = when (item.id) {
    "pack_65l" -> "负重上限→25kg · 省力8%"
    "alpine_tent" -> "抗10级风雪 · 扎营保暖核心"
    "down_bag" -> "-20℃防失温 · 过夜必备"
    "sleeping_pad" -> "隔绝冻土 · 加速睡眠回血"
    "gtx_shell" -> "防风防水+48% · 行进保暖"
    "down_jacket" -> "极轻高保暖 · 抵御寒风"
    "warm_gloves" -> "防冻伤割伤 · 减少失温"
    "rain_poncho" -> "防雨防湿+35%"
    "trekking_poles" -> "省力22% · 防石海滑坠"
    "handheld_gps" -> "大雾/石海防迷路神器"
    "headlamp" -> "夜行照明 · 防理智骤降"
    "alpine_stove" -> "扎营烧水烘干衣物"
    "water_filter" -> "净水防脱水肠胃炎"
    "ration_biscuit" -> "饱腹+34 · 救远山需5份"
    "dark_chocolate" -> "体能+20 · 饱腹+18 · 理智+6"
    "hot_meal" -> "饱腹+50 · 体温+1.2℃"
    "heat_patch" -> "失温救命 · 体温+2.3℃"
    "medkit" -> "治愈扭伤 · 体能+18"
    "oxygen_can" -> "解除高反 · 理智+16"
    "electrolyte_tea" -> "体温+0.9℃ · 体能+16"
    else -> item.description
}
