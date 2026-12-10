package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.BuildConfig
import com.example.data.preferences.MonitorSettings
import com.example.model.AudioMode
import com.example.model.GridLayoutMode
import com.example.model.ScaleMode
import com.example.ui.components.TvActionButton
import com.example.ui.components.TvSettingSwitchRow
import com.example.update.AppUpdateManager
import kotlinx.coroutines.delay

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsOverlay(
  settings: MonitorSettings,
  onSelectGrid: (GridLayoutMode) -> Unit,
  onSelectAudio: (AudioMode) -> Unit,
  onSelectScale: (ScaleMode) -> Unit,
  onTogglePreferSubStream: (Boolean) -> Unit,
  onToggleAutoReconnect: (Boolean) -> Unit,
  onSelectReconnectDelay: (Int) -> Unit,
  onSelectCarouselInterval: (Int) -> Unit,
  onToggleKeepScreenOn: (Boolean) -> Unit,
  onToggleOsd: (Boolean) -> Unit,
  onToggleClock: (Boolean) -> Unit,
  onSelectServerPort: (Int) -> Unit,
  onToggleAutoCheckUpdate: (Boolean) -> Unit,
  onSelectUpdateMirror: (String) -> Unit,
  onCheckUpdateNow: () -> Unit,
  onClose: () -> Unit,
) {
  BackHandler { onClose() }

  val initialFocusRequester = remember { FocusRequester() }
  LaunchedEffect(Unit) {
    delay(40)
    runCatching { initialFocusRequester.requestFocus() }
  }

  Box(
    modifier =
      Modifier.fillMaxSize()
        .background(Color.Black.copy(alpha = 0.84f))
        .padding(16.dp),
    contentAlignment = Alignment.Center,
  ) {
    Card(
      shape = RoundedCornerShape(20.dp),
      colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
      modifier = Modifier.widthIn(max = 860.dp).fillMaxWidth().fillMaxHeight(0.9f),
    ) {
      Column(
        modifier =
          Modifier.fillMaxSize()
            .padding(22.dp)
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(16.dp),
      ) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Text(
            text = "监控与系统设置",
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
          )
          TvActionButton(
            onClick = onClose,
            modifier =
              Modifier.focusRequester(initialFocusRequester)
                .testTag("close_settings_button"),
          ) {
            Icon(Icons.Filled.Close, contentDescription = "关闭设置")
            Spacer(Modifier.width(4.dp))
            Text("关闭")
          }
        }

        // Grid Layout
        SettingSectionTitle("画面宫格布局")
        FlowRow(
          horizontalArrangement = Arrangement.spacedBy(8.dp),
          verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          GridLayoutMode.entries.forEach { mode ->
            TvActionButton(
              onClick = { onSelectGrid(mode) },
              selected = settings.gridMode == mode,
              modifier = Modifier.testTag("setting_grid_${mode.code}"),
            ) {
              Text(mode.label)
            }
          }
        }

        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.4f))

        // Audio Mode
        SettingSectionTitle("多画面音频策略")
        FlowRow(
          horizontalArrangement = Arrangement.spacedBy(8.dp),
          verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          AudioMode.entries.forEach { mode ->
            TvActionButton(
              onClick = { onSelectAudio(mode) },
              selected = settings.audioMode == mode,
            ) {
              Text(mode.label)
            }
          }
        }

        // Scale Mode
        SettingSectionTitle("画面比例填充")
        FlowRow(
          horizontalArrangement = Arrangement.spacedBy(8.dp),
          verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          ScaleMode.entries.forEach { mode ->
            TvActionButton(
              onClick = { onSelectScale(mode) },
              selected = settings.scaleMode == mode,
            ) {
              Text(mode.label)
            }
          }
        }

        SettingSwitchRow(
          title = "多宫格自动使用子码流",
          subtitle = "4/6/9/16 宫格优先播放低带宽子码流，全屏或1宫格自动切高清主码流",
          checked = settings.preferSubStreamInGrid,
          onCheckedChange = onTogglePreferSubStream,
        )

        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.4f))

        // Carousel
        SettingSectionTitle("多页自动轮巡间隔")
        FlowRow(
          horizontalArrangement = Arrangement.spacedBy(8.dp),
          verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          listOf(0 to "关闭轮巡", 15 to "15 秒", 30 to "30 秒", 60 to "60 秒").forEach { (sec, label) ->
            TvActionButton(
              onClick = { onSelectCarouselInterval(sec) },
              selected = settings.carouselIntervalSec == sec,
            ) {
              Text(label)
            }
          }
        }

        // Auto reconnect
        SettingSwitchRow(
          title = "断流自动重连",
          subtitle = "摄像头网络波动或重启后自动尝试恢复画面",
          checked = settings.autoReconnect,
          onCheckedChange = onToggleAutoReconnect,
        )

        if (settings.autoReconnect) {
          FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            listOf(3, 5, 10, 15).forEach { sec ->
              TvActionButton(
                onClick = { onSelectReconnectDelay(sec) },
                selected = settings.reconnectDelaySec == sec,
              ) {
                Text("重连间隔 ${sec} 秒")
              }
            }
          }
        }

        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.4f))

        SettingSwitchRow(
          title = "保持电视屏幕常亮",
          subtitle = "监控运行期间阻止电视进入休眠屏保",
          checked = settings.keepScreenOn,
          onCheckedChange = onToggleKeepScreenOn,
        )

        SettingSwitchRow(
          title = "显示摄像头角标信息 (OSD)",
          subtitle = "显示通道编号、名称、协议与分辨率状态",
          checked = settings.showOsdOverlay,
          onCheckedChange = onToggleOsd,
        )

        SettingSwitchRow(
          title = "顶部状态栏显示实时时钟",
          subtitle = "在监控工具栏展示当前日期与时间",
          checked = settings.showClockHud,
          onCheckedChange = onToggleClock,
        )

        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.4f))

        SettingSectionTitle("局域网 Web 配置服务端口")
        FlowRow(
          horizontalArrangement = Arrangement.spacedBy(8.dp),
          verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          listOf(18680, 18688, 28680, 38680).forEach { port ->
            TvActionButton(
              onClick = { onSelectServerPort(port) },
              selected = settings.serverPort == port,
            ) {
              Text("端口 $port")
            }
          }
        }

        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.4f))

        SettingSectionTitle("软件版本与更新")
        SettingSwitchRow(
          title = "启动时自动检查更新",
          subtitle = "自动检测 GitHub Release 新版本并提示下载安装",
          checked = settings.autoCheckUpdate,
          onCheckedChange = onToggleAutoCheckUpdate,
        )
        Text(
          text = "更新下载加速路线（默认自动切换国内可用代理）",
          style = MaterialTheme.typography.bodyMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        FlowRow(
          horizontalArrangement = Arrangement.spacedBy(8.dp),
          verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          val mirrorChoices =
            listOf(
              "" to "自动优选 (推荐)",
              "https://gh-proxy.org/" to "gh-proxy.org",
              "https://ghfast.top/" to "ghfast.top",
              "https://gh-proxy.com/" to "gh-proxy.com",
              AppUpdateManager.MIRROR_MODE_DIRECT to "直连 GitHub",
            )
          mirrorChoices.forEach { (value, label) ->
            TvActionButton(
              onClick = { onSelectUpdateMirror(value) },
              selected = settings.updateMirrorPrefix.equals(value, ignoreCase = true),
            ) {
              Text(label)
            }
          }
        }
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Text(
            text = "当前版本：v${BuildConfig.VERSION_NAME} (Build ${BuildConfig.VERSION_CODE})",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
          TvActionButton(
            onClick = onCheckUpdateNow,
            selected = true,
            modifier = Modifier.testTag("settings_check_update_button"),
          ) {
            Text("立即检查更新")
          }
        }
      }
    }
  }
}

@Composable
private fun SettingSectionTitle(text: String) {
  Text(
    text = text,
    style = MaterialTheme.typography.titleMedium,
    color = MaterialTheme.colorScheme.primary,
  )
}

@Composable
private fun SettingSwitchRow(
  title: String,
  subtitle: String,
  checked: Boolean,
  onCheckedChange: (Boolean) -> Unit,
) {
  TvSettingSwitchRow(
    title = title,
    subtitle = subtitle,
    checked = checked,
    onCheckedChange = onCheckedChange,
  )
}
