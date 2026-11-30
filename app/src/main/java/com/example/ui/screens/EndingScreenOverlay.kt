package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.game.model.EndingSummary
import com.example.game.model.EndingType
import com.example.game.model.YuanshanQuestState
import com.example.ui.theme.AlpineBorder
import com.example.ui.theme.AlpineCardSurface
import com.example.ui.theme.AlpineObsidian
import com.example.ui.theme.GlacierCyan
import com.example.ui.theme.HypothermiaCrimson
import com.example.ui.theme.MistGray
import com.example.ui.theme.MossEmerald
import com.example.ui.theme.RescueOrange
import com.example.ui.theme.SnowWhite
import com.example.ui.theme.StormAmber

@Composable
fun EndingScreenOverlay(
    summary: EndingSummary,
    onRetryShop: () -> Unit,
    onBackToTitle: () -> Unit,
    modifier: Modifier = Modifier,
) {
    BackHandler(onBack = onBackToTitle)

    val isVictory = summary.type == EndingType.VICTORY_HERO_RESCUE || summary.type == EndingType.VICTORY_CLASSIC
    val isRetreat = summary.type == EndingType.SAFE_RETREAT
    val accent = when {
        isVictory -> MossEmerald
        isRetreat -> GlacierCyan
        else -> HypothermiaCrimson
    }
    val heroIcon = when {
        isVictory -> Icons.Default.EmojiEvents
        isRetreat -> Icons.Default.Shield
        else -> Icons.Default.WarningAmber
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        AlpineObsidian.copy(alpha = 0.52f),
                        AlpineObsidian.copy(alpha = 0.85f),
                        AlpineObsidian.copy(alpha = 0.96f),
                    ),
                ),
            ),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 580.dp)
                .align(Alignment.Center)
                .statusBarsPadding()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Spacer(modifier = Modifier.height(12.dp))

            // Survival Rating Tag
            Surface(
                shape = RoundedCornerShape(999.dp),
                color = accent.copy(alpha = 0.18f),
                modifier = Modifier.border(1.dp, accent.copy(alpha = 0.65f), RoundedCornerShape(999.dp)),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Icon(imageVector = heroIcon, contentDescription = null, tint = accent, modifier = Modifier.size(18.dp))
                    Text(
                        text = summary.survivalRating,
                        style = MaterialTheme.typography.labelLarge,
                        color = accent,
                    )
                }
            }

            Text(
                text = summary.title,
                style = MaterialTheme.typography.displaySmall,
                color = SnowWhite,
            )

            Text(
                text = summary.subtitle,
                style = MaterialTheme.typography.titleMedium,
                color = accent,
            )

            // Epilogue Narrative Card
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = AlpineCardSurface,
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, AlpineBorder, RoundedCornerShape(16.dp)),
            ) {
                Text(
                    text = summary.epilogue,
                    style = MaterialTheme.typography.bodyLarge,
                    color = SnowWhite.copy(alpha = 0.92f),
                    modifier = Modifier.padding(16.dp),
                )
            }

            // Expedition Telemetry Summary Grid
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                StatCard("存活天数", "${summary.daysElapsed} 天", GlacierCyan, Modifier.weight(1f))
                StatCard("最高海拔", "${summary.maxAltitudeM} m", RescueOrange, Modifier.weight(1f))
                StatCard("累计里程", "${"%.1f".format(summary.totalDistanceKm)} km", MossEmerald, Modifier.weight(1f))
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                StatCard("赛博功德", "${summary.cyberKarma}", StormAmber, Modifier.weight(1f))
                val yuanshanLabel = when (summary.yuanshanState) {
                    YuanshanQuestState.RESCUED -> "成功获救"
                    YuanshanQuestState.GAVE_FULL_FOOD -> "留粮待援"
                    YuanshanQuestState.GAVE_PARTIAL -> "下落不明"
                    YuanshanQuestState.IGNORED -> "失联遇难"
                    YuanshanQuestState.NOT_MET -> "未曾相遇"
                }
                StatCard("失联者·远山", yuanshanLabel, if (summary.yuanshanState == YuanshanQuestState.RESCUED) MossEmerald else MistGray, Modifier.weight(1f))
            }

            Spacer(modifier = Modifier.height(6.dp))

            Button(
                onClick = onRetryShop,
                colors = ButtonDefaults.buttonColors(containerColor = RescueOrange, contentColor = SnowWhite),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 54.dp)
                    .testTag("retry_expedition_button"),
            ) {
                Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(19.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text("重新配装 · 再次挑战鳌太线", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            }

            OutlinedButton(
                onClick = onBackToTitle,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 50.dp)
                    .testTag("back_to_title_button"),
            ) {
                Icon(Icons.Default.Home, contentDescription = null, tint = SnowWhite, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text("返回 3D 封面视图", color = SnowWhite)
            }
        }
    }
}

@Composable
private fun StatCard(
    label: String,
    value: String,
    accent: Color,
    modifier: Modifier = Modifier,
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = AlpineCardSurface,
        modifier = modifier.border(1.dp, AlpineBorder, RoundedCornerShape(14.dp)),
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(text = label, style = MaterialTheme.typography.labelSmall, color = MistGray)
            Text(text = value, style = MaterialTheme.typography.titleLarge, color = accent, fontWeight = FontWeight.Bold)
        }
    }
}
