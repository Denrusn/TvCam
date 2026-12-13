package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.PictureInPictureAlt
import androidx.compose.material.icons.filled.SettingsEthernet
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.BuildConfig
import com.example.data.preferences.MonitorSettings
import com.example.model.AudioMode
import com.example.model.FloatingCorner
import com.example.model.FloatingWindowSize
import com.example.model.GridLayoutMode
import com.example.model.ScaleMode
import com.example.ui.components.TvActionButton
import com.example.ui.components.TvSettingSwitchRow
import com.example.update.AppUpdateManager
import kotlinx.coroutines.delay

private enum class SettingsCategory(
  val title: String,
  val subtitle: String,
  val icon: ImageVector,
) {
  DISPLAY(
    title = "画面与布局",
    subtitle = "宫格数量、画面比例、角标与轮巡",
    icon = Icons.Filled.GridView,
  ),
  STREAM_AUDIO(
    title = "码流与音频",
    subtitle = "子码流策略、多路声音与断流重连",
    icon = Icons.Filled.Tune,
  ),
  FLOATING(
    title = "悬浮窗默认",
    subtitle = "单路小窗位置、尺寸、透明度与码流",
    icon = Icons.Filled.PictureInPictureAlt,
  ),
  SYSTEM_UPDATE(
    title = "服务与系统",
    subtitle = "屏幕常亮、Web 端口与版本更新",
    icon = Icons.Filled.SystemUpdate,
  ),
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsOverlay(
  settings: MonitorSettings,
  onSelectGrid: (GridLayoutMode) -> Unit,
  onSelectAudio: (AudioMode) -> Unit,
  onSelectScale: (ScaleMode) -> Unit,
  onTogglePreferSubStream: (Boolean) -> Unit,
  onTogglePreferSoftwareDecoding: (Boolean) -> Unit,
  onToggleGridSurfaceView: (Boolean) -> Unit,
  onSelectGridLiveBudget: (Int) -> Unit,
  onSelectGridRotateInterval: (Int) -> Unit,
  onToggleFullscreenAutoMainStream: (Boolean) -> Unit,
  onSelectConnectTimeout: (Int) -> Unit,
  onToggleAutoReconnect: (Boolean) -> Unit,
  onSelectReconnectDelay: (Int) -> Unit,
  onSelectCarouselInterval: (Int) -> Unit,
  onToggleKeepScreenOn: (Boolean) -> Unit,
  onToggleOsd: (Boolean) -> Unit,
  onToggleClock: (Boolean) -> Unit,
  onSelectServerPort: (Int) -> Unit,
  onSelectFloatingCorner: (FloatingCorner) -> Unit,
  onSelectFloatingSize: (FloatingWindowSize) -> Unit,
  onSelectFloatingOpacity: (Int) -> Unit,
  onToggleFloatingMuted: (Boolean) -> Unit,
  onToggleFloatingOsd: (Boolean) -> Unit,
  onToggleFloatingSubStream: (Boolean) -> Unit,
  onToggleAutoCheckUpdate: (Boolean) -> Unit,
  onSelectUpdateMirror: (String) -> Unit,
  onCheckUpdateNow: () -> Unit,
  onClose: () -> Unit,
) {
  BackHandler { onClose() }

  var selectedCategory by remember { mutableStateOf(SettingsCategory.DISPLAY) }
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
      modifier = Modifier.widthIn(max = 960.dp).fillMaxWidth().fillMaxHeight(0.9f),
    ) {
      Column(
        modifier = Modifier.fillMaxSize().padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
      ) {
        // Header
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Column {
            Text(
              text = "系统与监控设置",
              style = MaterialTheme.typography.titleLarge,
              fontWeight = FontWeight.Bold,
            )
            Text(
              text = "左侧按分类选择，所有修改立即保存并同步",
              style = MaterialTheme.typography.bodyMedium,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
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

        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.35f))

        BoxWithConstraints(modifier = Modifier.weight(1f).fillMaxWidth()) {
          val wide = maxWidth >= 660.dp
          if (wide) {
            Row(
              modifier = Modifier.fillMaxSize(),
              horizontalArrangement = Arrangement.spacedBy(18.dp),
            ) {
              // Left Category Sidebar
              Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                modifier = Modifier.width(230.dp).fillMaxHeight(),
              ) {
                Column(
                  modifier = Modifier.padding(10.dp).verticalScroll(rememberScrollState()),
                  verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                  SettingsCategory.entries.forEach { category ->
                    val isSelected = selectedCategory == category
                    TvActionButton(
                      onClick = { selectedCategory = category },
                      selected = isSelected,
                      contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                      modifier =
                        Modifier.fillMaxWidth()
                          .testTag("settings_tab_${category.name.lowercase()}"),
                    ) {
                      Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                      ) {
                        Icon(
                          imageVector = category.icon,
                          contentDescription = null,
                          modifier = Modifier.size(20.dp),
                        )
                        Column {
                          Text(
                            text = category.title,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                          )
                          Text(
                            text = category.subtitle,
                            style = MaterialTheme.typography.labelSmall,
                            color =
                              if (isSelected) MaterialTheme.colorScheme.primary.copy(alpha = 0.9f)
                              else MaterialTheme.colorScheme.onSurfaceVariant,
                          )
                        }
                      }
                    }
                  }
                }
              }

              // Right Detail Pane
              Column(
                modifier =
                  Modifier.weight(1f)
                    .fillMaxHeight()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(14.dp),
              ) {
                SettingsCategoryDetailPane(
                  category = selectedCategory,
                  settings = settings,
                  onSelectGrid = onSelectGrid,
                  onSelectAudio = onSelectAudio,
                  onSelectScale = onSelectScale,
                  onTogglePreferSubStream = onTogglePreferSubStream,
                  onTogglePreferSoftwareDecoding = onTogglePreferSoftwareDecoding,
                  onToggleGridSurfaceView = onToggleGridSurfaceView,
                  onSelectGridLiveBudget = onSelectGridLiveBudget,
                  onSelectGridRotateInterval = onSelectGridRotateInterval,
                  onToggleFullscreenAutoMainStream = onToggleFullscreenAutoMainStream,
                  onSelectConnectTimeout = onSelectConnectTimeout,
                  onToggleAutoReconnect = onToggleAutoReconnect,
                  onSelectReconnectDelay = onSelectReconnectDelay,
                  onSelectCarouselInterval = onSelectCarouselInterval,
                  onToggleKeepScreenOn = onToggleKeepScreenOn,
                  onToggleOsd = onToggleOsd,
                  onToggleClock = onToggleClock,
                  onSelectServerPort = onSelectServerPort,
                  onSelectFloatingCorner = onSelectFloatingCorner,
                  onSelectFloatingSize = onSelectFloatingSize,
                  onSelectFloatingOpacity = onSelectFloatingOpacity,
                  onToggleFloatingMuted = onToggleFloatingMuted,
                  onToggleFloatingOsd = onToggleFloatingOsd,
                  onToggleFloatingSubStream = onToggleFloatingSubStream,
                  onToggleAutoCheckUpdate = onToggleAutoCheckUpdate,
                  onSelectUpdateMirror = onSelectUpdateMirror,
                  onCheckUpdateNow = onCheckUpdateNow,
                )
              }
            }
          } else {
            // Compact portrait/phone layout: Top horizontal category pills + scrollable content
            Column(
              modifier = Modifier.fillMaxSize(),
              verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
              FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
              ) {
                SettingsCategory.entries.forEach { category ->
                  TvActionButton(
                    onClick = { selectedCategory = category },
                    selected = selectedCategory == category,
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                    modifier = Modifier.testTag("settings_tab_${category.name.lowercase()}"),
                  ) {
                    Icon(category.icon, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(category.title, style = MaterialTheme.typography.labelMedium)
                  }
                }
              }

              Column(
                modifier = Modifier.weight(1f).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(14.dp),
              ) {
                SettingsCategoryDetailPane(
                  category = selectedCategory,
                  settings = settings,
                  onSelectGrid = onSelectGrid,
                  onSelectAudio = onSelectAudio,
                  onSelectScale = onSelectScale,
                  onTogglePreferSubStream = onTogglePreferSubStream,
                  onTogglePreferSoftwareDecoding = onTogglePreferSoftwareDecoding,
                  onToggleGridSurfaceView = onToggleGridSurfaceView,
                  onSelectGridLiveBudget = onSelectGridLiveBudget,
                  onSelectGridRotateInterval = onSelectGridRotateInterval,
                  onToggleFullscreenAutoMainStream = onToggleFullscreenAutoMainStream,
                  onSelectConnectTimeout = onSelectConnectTimeout,
                  onToggleAutoReconnect = onToggleAutoReconnect,
                  onSelectReconnectDelay = onSelectReconnectDelay,
                  onSelectCarouselInterval = onSelectCarouselInterval,
                  onToggleKeepScreenOn = onToggleKeepScreenOn,
                  onToggleOsd = onToggleOsd,
                  onToggleClock = onToggleClock,
                  onSelectServerPort = onSelectServerPort,
                  onSelectFloatingCorner = onSelectFloatingCorner,
                  onSelectFloatingSize = onSelectFloatingSize,
                  onSelectFloatingOpacity = onSelectFloatingOpacity,
                  onToggleFloatingMuted = onToggleFloatingMuted,
                  onToggleFloatingOsd = onToggleFloatingOsd,
                  onToggleFloatingSubStream = onToggleFloatingSubStream,
                  onToggleAutoCheckUpdate = onToggleAutoCheckUpdate,
                  onSelectUpdateMirror = onSelectUpdateMirror,
                  onCheckUpdateNow = onCheckUpdateNow,
                )
              }
            }
          }
        }
      }
    }
  }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SettingsCategoryDetailPane(
  category: SettingsCategory,
  settings: MonitorSettings,
  onSelectGrid: (GridLayoutMode) -> Unit,
  onSelectAudio: (AudioMode) -> Unit,
  onSelectScale: (ScaleMode) -> Unit,
  onTogglePreferSubStream: (Boolean) -> Unit,
  onTogglePreferSoftwareDecoding: (Boolean) -> Unit,
  onToggleGridSurfaceView: (Boolean) -> Unit,
  onSelectGridLiveBudget: (Int) -> Unit,
  onSelectGridRotateInterval: (Int) -> Unit,
  onToggleFullscreenAutoMainStream: (Boolean) -> Unit,
  onSelectConnectTimeout: (Int) -> Unit,
  onToggleAutoReconnect: (Boolean) -> Unit,
  onSelectReconnectDelay: (Int) -> Unit,
  onSelectCarouselInterval: (Int) -> Unit,
  onToggleKeepScreenOn: (Boolean) -> Unit,
  onToggleOsd: (Boolean) -> Unit,
  onToggleClock: (Boolean) -> Unit,
  onSelectServerPort: (Int) -> Unit,
  onSelectFloatingCorner: (FloatingCorner) -> Unit,
  onSelectFloatingSize: (FloatingWindowSize) -> Unit,
  onSelectFloatingOpacity: (Int) -> Unit,
  onToggleFloatingMuted: (Boolean) -> Unit,
  onToggleFloatingOsd: (Boolean) -> Unit,
  onToggleFloatingSubStream: (Boolean) -> Unit,
  onToggleAutoCheckUpdate: (Boolean) -> Unit,
  onSelectUpdateMirror: (String) -> Unit,
  onCheckUpdateNow: () -> Unit,
) {
  when (category) {
    SettingsCategory.DISPLAY -> {
      SettingGroupCard(title = "宫格布局与画面比例") {
        SettingSubLabel("默认画面宫格布局")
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

        SettingSubLabel("视频画面填充方式")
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
      }

      SettingGroupCard(title = "轮巡与界面角标") {
        SettingSubLabel("多页自动轮巡切换间隔")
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

        TvSettingSwitchRow(
          title = "显示摄像头角标信息 (OSD)",
          subtitle = "显示通道编号、名称、协议与分辨率状态",
          checked = settings.showOsdOverlay,
          onCheckedChange = onToggleOsd,
        )

        TvSettingSwitchRow(
          title = "顶部工具栏显示实时时钟",
          subtitle = "在监控顶部栏展示当前日期与时间",
          checked = settings.showClockHud,
          onCheckedChange = onToggleClock,
        )
      }
    }

    SettingsCategory.STREAM_AUDIO -> {
      SettingGroupCard(title = "码流与声音策略") {
        TvSettingSwitchRow(
          title = "多宫格自动使用子码流",
          subtitle = "4/6/9/16 宫格优先播放低带宽子码流，全屏或1宫格自动切高清主码流",
          checked = settings.preferSubStreamInGrid,
          onCheckedChange = onTogglePreferSubStream,
        )
        TvSettingSwitchRow(
          title = "多宫格优先软件解码",
          subtitle = "试验选项：优先使用电视系统的 H.264 软解码器；不改码流，可能增加 CPU 负载",
          checked = settings.preferSoftwareDecodingInGrid,
          onCheckedChange = onTogglePreferSoftwareDecoding,
        )
        TvSettingSwitchRow(
          title = "多宫格 SurfaceView 渲染（试验）",
          subtitle = "降低多画面合成负担；部分电视可能不兼容，关闭时使用默认 TextureView 渲染",
          checked = settings.gridUseSurfaceView,
          onCheckedChange = onToggleGridSurfaceView,
        )

        SettingSubLabel("多宫格同时解码路数（解码预算）")
        Text(
          text = "超出路数的格子轮巡获得实时窗口并保留快照画面，焦点移到哪格就实时解码哪格；硬解建议 4，软解可选 6–8",
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        FlowRow(
          horizontalArrangement = Arrangement.spacedBy(8.dp),
          verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          listOf(4 to "4 路", 6 to "6 路", 8 to "8 路", 0 to "全部").forEach { (n, label) ->
            TvActionButton(
              onClick = { onSelectGridLiveBudget(n) },
              selected = settings.gridLiveBudget == n,
              modifier = Modifier.testTag("setting_live_budget_$n"),
            ) {
              Text(label)
            }
          }
        }

        SettingSubLabel("多宫格轮巡刷新间隔")
        Text(
          text = "每隔该时长换一批格子实时解码，让每个画面都会被刷新；关闭后仅焦点格实时、其余保持定格",
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        FlowRow(
          horizontalArrangement = Arrangement.spacedBy(8.dp),
          verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          listOf(5 to "5 秒", 10 to "10 秒", 15 to "15 秒", 0 to "关闭").forEach { (sec, label) ->
            TvActionButton(
              onClick = { onSelectGridRotateInterval(sec) },
              selected = settings.gridRotateIntervalSec == sec,
              modifier = Modifier.testTag("setting_rotate_${sec}"),
            ) {
              Text(label)
            }
          }
        }

        TvSettingSwitchRow(
          title = "全屏自动切换主码流",
          subtitle = "tinyCam 同款策略：导入子码流时全屏自动用高清主码流，多宫格保持子码流",
          checked = settings.fullscreenAutoMainStream,
          onCheckedChange = onToggleFullscreenAutoMainStream,
        )

        SettingSubLabel("多画面声音输出")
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
      }

      SettingGroupCard(title = "稳定性与断流恢复") {
        SettingSubLabel("网络连接超时")
        Text(
          text = "从发起连接到建立 RTSP 视频流的最长等待时间，超时未建立即提示连接异常",
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        FlowRow(
          horizontalArrangement = Arrangement.spacedBy(8.dp),
          verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          listOf(5 to "5 秒", 10 to "10 秒", 15 to "15 秒", 30 to "30 秒", 60 to "60 秒").forEach { (sec, label) ->
            TvActionButton(
              onClick = { onSelectConnectTimeout(sec) },
              selected = settings.connectTimeoutSec == sec,
              modifier = Modifier.testTag("setting_timeout_$sec"),
            ) {
              Text(label)
            }
          }
        }

        TvSettingSwitchRow(
          title = "断流自动重连",
          subtitle = "摄像头网络波动或重启后自动尝试恢复画面",
          checked = settings.autoReconnect,
          onCheckedChange = onToggleAutoReconnect,
        )

        if (settings.autoReconnect) {
          SettingSubLabel("重连等待间隔")
          FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            listOf(3, 5, 10, 15).forEach { sec ->
              TvActionButton(
                onClick = { onSelectReconnectDelay(sec) },
                selected = settings.reconnectDelaySec == sec,
              ) {
                Text("${sec} 秒")
              }
            }
          }
        }
      }
    }

    SettingsCategory.FLOATING -> {
      SettingGroupCard(title = "悬浮窗外观与位置（全屏单路界面也可快捷设置）") {
        SettingSubLabel("默认停靠位置")
        FlowRow(
          horizontalArrangement = Arrangement.spacedBy(8.dp),
          verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          FloatingCorner.entries.forEach { corner ->
            TvActionButton(
              onClick = { onSelectFloatingCorner(corner) },
              selected = settings.floatingCorner == corner,
            ) {
              Text(corner.label)
            }
          }
        }

        SettingSubLabel("悬浮窗口尺寸")
        FlowRow(
          horizontalArrangement = Arrangement.spacedBy(8.dp),
          verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          FloatingWindowSize.entries.forEach { size ->
            TvActionButton(
              onClick = { onSelectFloatingSize(size) },
              selected = settings.floatingWindowSize == size,
            ) {
              Text(size.label)
            }
          }
        }

        SettingSubLabel("窗口透明度")
        FlowRow(
          horizontalArrangement = Arrangement.spacedBy(8.dp),
          verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          listOf(100 to "100% 不透", 85 to "85%", 70 to "70%").forEach { (pct, label) ->
            TvActionButton(
              onClick = { onSelectFloatingOpacity(pct) },
              selected = settings.floatingOpacityPercent == pct,
            ) {
              Text(label)
            }
          }
        }
      }

      SettingGroupCard(title = "悬浮窗播放参数") {
        TvSettingSwitchRow(
          title = "悬浮窗默认静音",
          subtitle = "开启后悬浮播放不输出声音，可在全屏面板中随时开关",
          checked = settings.floatingMuted,
          onCheckedChange = onToggleFloatingMuted,
        )

        TvSettingSwitchRow(
          title = "悬浮窗显示摄像头名称角标",
          subtitle = "在悬浮窗左上角展示当前监控名称与在线状态点",
          checked = settings.floatingShowOsd,
          onCheckedChange = onToggleFloatingOsd,
        )

        TvSettingSwitchRow(
          title = "悬浮窗优先使用子码流",
          subtitle = "存在子码流时用低码率小窗播放，更省带宽与内存",
          checked = settings.floatingUseSubStream,
          onCheckedChange = onToggleFloatingSubStream,
        )
      }
    }

    SettingsCategory.SYSTEM_UPDATE -> {
      SettingGroupCard(title = "电视显示与局域网服务") {
        TvSettingSwitchRow(
          title = "保持电视屏幕常亮",
          subtitle = "监控运行期间阻止电视进入休眠屏保",
          checked = settings.keepScreenOn,
          onCheckedChange = onToggleKeepScreenOn,
        )

        SettingSubLabel("局域网 Web 配置服务端口")
        FlowRow(
          horizontalArrangement = Arrangement.spacedBy(8.dp),
          verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          listOf(18680, 18688, 28680, 38680).forEach { port ->
            TvActionButton(
              onClick = { onSelectServerPort(port) },
              selected = settings.serverPort == port,
            ) {
              Icon(Icons.Filled.SettingsEthernet, contentDescription = null, modifier = Modifier.size(16.dp))
              Spacer(Modifier.width(4.dp))
              Text("端口 $port")
            }
          }
        }
      }

      SettingGroupCard(title = "软件版本与自动更新") {
        TvSettingSwitchRow(
          title = "启动时自动检查更新",
          subtitle = "自动检测 GitHub Release 新版本并提示下载安装",
          checked = settings.autoCheckUpdate,
          onCheckedChange = onToggleAutoCheckUpdate,
        )

        SettingSubLabel("更新下载加速路线（默认自动切换可用镜像）")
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
          modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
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
private fun SettingGroupCard(
  title: String,
  content: @Composable () -> Unit,
) {
  Surface(
    shape = RoundedCornerShape(14.dp),
    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.42f),
    modifier = Modifier.fillMaxWidth(),
  ) {
    Column(
      modifier = Modifier.padding(16.dp),
      verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      Text(
        text = title,
        style = MaterialTheme.typography.titleMedium,
        color = MaterialTheme.colorScheme.primary,
        fontWeight = FontWeight.Bold,
      )
      content()
    }
  }
}

@Composable
private fun SettingSubLabel(text: String) {
  Text(
    text = text,
    style = MaterialTheme.typography.labelMedium,
    color = MaterialTheme.colorScheme.onSurfaceVariant,
  )
}
