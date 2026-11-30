package com.example.ui.screens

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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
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
import com.example.ui.theme.AlpineBorder
import com.example.ui.theme.AlpineObsidian
import com.example.ui.theme.GlacierCyan
import com.example.ui.theme.MistGray
import com.example.ui.theme.RescueOrange
import com.example.ui.theme.SnowWhite

@Composable
fun TitleScreenOverlay(
    graphicsBackend: String,
    onStartPreparation: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        AlpineObsidian.copy(alpha = 0.42f),
                        Color.Transparent,
                        Color.Transparent,
                        AlpineObsidian.copy(alpha = 0.88f),
                    ),
                ),
            ),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 560.dp)
                .align(Alignment.Center)
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 24.dp, vertical = 18.dp),
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            // Minimal single top telemetry badge
            Surface(
                shape = RoundedCornerShape(999.dp),
                color = AlpineObsidian.copy(alpha = 0.62f),
                modifier = Modifier.border(1.dp, AlpineBorder, RoundedCornerShape(999.dp)),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "$graphicsBackend PBR",
                        style = MaterialTheme.typography.labelSmall,
                        color = RescueOrange,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        text = "· 秦岭鳌太线 · 3767m",
                        style = MaterialTheme.typography.labelSmall,
                        color = GlacierCyan,
                    )
                }
            }

            // Focused, airy bottom hero
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    text = "赛博鳌太 3D",
                    style = MaterialTheme.typography.displaySmall,
                    color = SnowWhite,
                    fontWeight = FontWeight.Bold,
                )

                Text(
                    text = "上帝视角硬核生存 · 20 真实秦岭节点 · 失温与负重博弈",
                    style = MaterialTheme.typography.bodyLarge,
                    color = SnowWhite.copy(alpha = 0.78f),
                )

                Spacer(modifier = Modifier.height(6.dp))

                Button(
                    onClick = onStartPreparation,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = RescueOrange,
                        contentColor = SnowWhite,
                    ),
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 56.dp)
                        .testTag("start_preparation_button"),
                ) {
                    Text(
                        text = "筹备进山",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                        contentDescription = null,
                        modifier = Modifier.size(20.dp),
                    )
                }

                Text(
                    text = "现实鳌太线为国家明令禁止非法穿越区域 · 本游戏仅供虚拟体验与安全警示",
                    style = MaterialTheme.typography.labelSmall,
                    color = MistGray.copy(alpha = 0.75f),
                )
            }
        }
    }
}
