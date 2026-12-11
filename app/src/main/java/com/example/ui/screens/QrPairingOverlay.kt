package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Lan
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.SettingsPower
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.network.LanServerUiState
import com.example.ui.components.TvActionButton
import com.example.ui.components.TvOutlinedTextField
import com.example.ui.theme.CrimsonError
import com.example.ui.theme.EmeraldLive
import kotlinx.coroutines.delay

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun QrPairingOverlay(
  lanServer: LanServerUiState,
  serverEnabled: Boolean,
  currentPin: String,
  onToggleServer: (Boolean) -> Unit,
  onSelectInterface: (Int) -> Unit,
  onRefreshNetwork: () -> Unit,
  onSavePin: (String) -> Unit,
  onClose: () -> Unit,
) {
  BackHandler { onClose() }

  var pinDraft by remember(currentPin) { mutableStateOf(currentPin) }
  val initialFocusRequester = remember { FocusRequester() }

  LaunchedEffect(Unit) {
    delay(40)
    runCatching { initialFocusRequester.requestFocus() }
  }

  Box(
    modifier =
      Modifier.fillMaxSize()
        .background(Color.Black.copy(alpha = 0.82f))
        .padding(16.dp),
    contentAlignment = Alignment.Center,
  ) {
    Card(
      shape = RoundedCornerShape(20.dp),
      colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
      modifier = Modifier.widthIn(max = 860.dp).fillMaxWidth(),
    ) {
      Column(
        modifier =
          Modifier.padding(22.dp)
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(16.dp),
      ) {
        // Header
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            Icon(
              imageVector = Icons.Filled.QrCode2,
              contentDescription = null,
              tint = MaterialTheme.colorScheme.primary,
              modifier = Modifier.size(28.dp),
            )
            Column {
              Text(
                text = "手机扫码配置局域网摄像头",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
              )
              Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
              ) {
                Box(
                  modifier =
                    Modifier.size(8.dp)
                      .clip(CircleShape)
                      .background(if (lanServer.isRunning) EmeraldLive else CrimsonError)
                )
                Text(
                  text =
                    if (lanServer.isRunning) "服务运行中 · 端口 ${lanServer.activePort}"
                    else "服务已停止",
                  style = MaterialTheme.typography.bodyMedium,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
            }
          }

          TvActionButton(
            onClick = onClose,
            modifier =
              Modifier.focusRequester(initialFocusRequester)
                .testTag("close_qr_overlay_button"),
          ) {
            Icon(Icons.Filled.Close, contentDescription = "关闭扫码弹窗")
            Spacer(Modifier.width(4.dp))
            Text("关闭")
          }
        }

        BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
          val wide = maxWidth >= 600.dp
          if (wide) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.spacedBy(24.dp),
              verticalAlignment = Alignment.Top,
            ) {
              QrCodeCardSection(
                lanServer = lanServer,
                modifier = Modifier.width(260.dp),
              )
              QrPairingDetailsSection(
                lanServer = lanServer,
                serverEnabled = serverEnabled,
                pinDraft = pinDraft,
                onPinDraftChange = { pinDraft = it },
                onToggleServer = onToggleServer,
                onSelectInterface = onSelectInterface,
                onRefreshNetwork = onRefreshNetwork,
                onSavePin = onSavePin,
                modifier = Modifier.weight(1f),
              )
            }
          } else {
            Column(
              modifier = Modifier.fillMaxWidth(),
              verticalArrangement = Arrangement.spacedBy(16.dp),
              horizontalAlignment = Alignment.CenterHorizontally,
            ) {
              QrCodeCardSection(
                lanServer = lanServer,
                modifier = Modifier.widthIn(max = 260.dp).fillMaxWidth(),
              )
              QrPairingDetailsSection(
                lanServer = lanServer,
                serverEnabled = serverEnabled,
                pinDraft = pinDraft,
                onPinDraftChange = { pinDraft = it },
                onToggleServer = onToggleServer,
                onSelectInterface = onSelectInterface,
                onRefreshNetwork = onRefreshNetwork,
                onSavePin = onSavePin,
                modifier = Modifier.fillMaxWidth(),
              )
            }
          }
        }
      }
    }
  }
}

@Composable
fun QrCodeCardSection(
  lanServer: LanServerUiState,
  modifier: Modifier = Modifier,
) {
  Surface(
    shape = RoundedCornerShape(16.dp),
    color = Color.White,
    modifier = modifier,
  ) {
    Column(
      modifier = Modifier.padding(16.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
      verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      val bmp = lanServer.qrBitmap
      if (lanServer.isRunning && bmp != null) {
        Image(
          bitmap = bmp.asImageBitmap(),
          contentDescription = "局域网配置服务二维码",
          modifier = Modifier.size(210.dp).testTag("qr_code_image"),
        )
      } else {
        Box(
          modifier =
            Modifier.size(210.dp)
              .background(Color(0xFFF1F5F9), RoundedCornerShape(12.dp)),
          contentAlignment = Alignment.Center,
        ) {
          Text(
            text =
              when {
                !lanServer.isRunning -> "服务未启动"
                lanServer.interfaces.isEmpty() -> "未检测到局域网 IP\n请连接 Wi-Fi 或网线"
                else -> "正在生成二维码..."
              },
            color = Color(0xFF334155),
            textAlign = TextAlign.Center,
            style = MaterialTheme.typography.bodyMedium,
          )
        }
      }

      Text(
        text = lanServer.activeUrl ?: "等待局域网连接...",
        color = Color(0xFF0F172A),
        fontFamily = FontFamily.Monospace,
        fontWeight = FontWeight.Bold,
        style = MaterialTheme.typography.bodyMedium,
        textAlign = TextAlign.Center,
      )
    }
  }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun QrPairingDetailsSection(
  lanServer: LanServerUiState,
  serverEnabled: Boolean,
  pinDraft: String,
  onPinDraftChange: (String) -> Unit,
  onToggleServer: (Boolean) -> Unit,
  onSelectInterface: (Int) -> Unit,
  onRefreshNetwork: () -> Unit,
  onSavePin: (String) -> Unit,
  modifier: Modifier = Modifier,
) {
  Column(
    modifier = modifier,
    verticalArrangement = Arrangement.spacedBy(12.dp),
  ) {
    Surface(
      shape = RoundedCornerShape(12.dp),
      color = MaterialTheme.colorScheme.surfaceVariant,
      modifier = Modifier.fillMaxWidth(),
    ) {
      Column(
        modifier = Modifier.padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
      ) {
        Text(
          text = "手机扫码配置步骤",
          style = MaterialTheme.typography.titleMedium,
          color = MaterialTheme.colorScheme.primary,
        )
        Text("1. 确保手机与电视处于同一局域网（同一 Wi-Fi 或路由器）。", style = MaterialTheme.typography.bodyMedium)
        Text("2. 用手机浏览器 / 微信扫一扫扫描左侧二维码，或在浏览器输入上方地址。", style = MaterialTheme.typography.bodyMedium)
        Text("3. 在网页中添加摄像头名称与 RTSP 地址、调整排序、切换宫格，电视端实时同步生效。", style = MaterialTheme.typography.bodyMedium)
      }
    }

    // Network & Service Group
    Surface(
      shape = RoundedCornerShape(12.dp),
      color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
      modifier = Modifier.fillMaxWidth(),
    ) {
      Column(
        modifier = Modifier.padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        Text(
          text = "局域网服务与网络地址",
          style = MaterialTheme.typography.titleMedium,
          color = MaterialTheme.colorScheme.primary,
        )

        if (lanServer.interfaces.isNotEmpty()) {
          FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            lanServer.interfaces.forEachIndexed { idx, info ->
              TvActionButton(
                onClick = { onSelectInterface(idx) },
                selected = idx == lanServer.selectedInterfaceIndex,
              ) {
                Icon(Icons.Filled.Lan, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text("${info.displayLabel}: ${info.ipAddress}")
              }
            }
          }
        }

        Row(
          horizontalArrangement = Arrangement.spacedBy(10.dp),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          TvActionButton(
            onClick = { onToggleServer(!serverEnabled) },
            selected = serverEnabled,
            modifier = Modifier.testTag("toggle_lan_server_button"),
          ) {
            Icon(Icons.Filled.SettingsPower, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(6.dp))
            Text(if (serverEnabled) "暂停服务" else "启动服务")
          }

          TvActionButton(
            onClick = onRefreshNetwork,
            modifier = Modifier.testTag("refresh_lan_ip_button"),
          ) {
            Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(6.dp))
            Text("刷新 IP")
          }
        }
      }
    }

    // Security PIN Group
    Surface(
      shape = RoundedCornerShape(12.dp),
      color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
      modifier = Modifier.fillMaxWidth(),
    ) {
      Column(
        modifier = Modifier.padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        Text(
          text = "网页访问安全密码",
          style = MaterialTheme.typography.titleMedium,
          color = MaterialTheme.colorScheme.primary,
        )
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          TvOutlinedTextField(
            value = pinDraft,
            onValueChange = { if (it.length <= 12) onPinDraftChange(it) },
            label = "访问密码 (可选，留空不设密码)",
            imeAction = ImeAction.Done,
            onImeDone = { onSavePin(pinDraft) },
            modifier = Modifier.weight(1f),
          )
          TvActionButton(
            onClick = { onSavePin(pinDraft) },
            modifier = Modifier.testTag("save_pin_button"),
          ) {
            Text("保存密码")
          }
        }
      }
    }
  }
}
