package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Radar
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.onvif.OnvifDiscoveredDevice
import com.example.ui.OnvifUiState
import com.example.ui.components.TvActionButton
import com.example.ui.components.TvFocusableSurface
import com.example.ui.components.TvOutlinedTextField
import com.example.ui.components.TvSettingSwitchRow
import com.example.ui.theme.CrimsonError
import kotlinx.coroutines.delay

@Composable
fun OnvifDiscoveryOverlay(
  onvifState: OnvifUiState,
  onRescan: () -> Unit,
  onProbeAndSave: (
    xAddr: String,
    customName: String,
    username: String,
    password: String,
    useTcp: Boolean,
    onSuccess: () -> Unit,
  ) -> Unit,
  onClose: () -> Unit,
) {
  BackHandler { onClose() }

  var selectedXAddr by remember { mutableStateOf("") }
  var customName by remember { mutableStateOf("") }
  var username by remember { mutableStateOf("admin") }
  var password by remember { mutableStateOf("") }
  var useTcp by remember { mutableStateOf(true) }

  val rescanRequester = remember { FocusRequester() }
  val xAddrRequester = remember { FocusRequester() }
  val usernameRequester = remember { FocusRequester() }

  LaunchedEffect(Unit) {
    delay(40)
    runCatching { rescanRequester.requestFocus() }
  }

  LaunchedEffect(onvifState.discoveredDevices) {
    if (selectedXAddr.isBlank() && onvifState.discoveredDevices.isNotEmpty()) {
      val first = onvifState.discoveredDevices.first()
      selectedXAddr = first.primaryXAddr
      customName = first.name
    }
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
      modifier = Modifier.widthIn(max = 940.dp).fillMaxWidth().fillMaxHeight(0.92f),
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
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            Icon(
              imageVector = Icons.Filled.Radar,
              contentDescription = null,
              tint = MaterialTheme.colorScheme.primary,
              modifier = Modifier.size(26.dp),
            )
            Column {
              Text(
                text = "ONVIF 局域网自动发现与接入",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
              )
              Text(
                text = "支持海康威视、TP-Link、小米等 ONVIF 摄像头，自动获取主/子码流及云台控制",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
          }

          Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            TvActionButton(
              onClick = onRescan,
              enabled = !onvifState.isDiscovering,
              selected = true,
              modifier =
                Modifier.focusRequester(rescanRequester)
                  .testTag("onvif_rescan_button"),
            ) {
              if (onvifState.isDiscovering) {
                CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
              } else {
                Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
              }
              Spacer(Modifier.width(6.dp))
              Text(if (onvifState.isDiscovering) "正在扫描..." else "重新扫描")
            }

            TvActionButton(
              onClick = onClose,
              modifier = Modifier.testTag("close_onvif_overlay_button"),
            ) {
              Icon(Icons.Filled.Close, contentDescription = "关闭")
              Spacer(Modifier.width(4.dp))
              Text("关闭")
            }
          }
        }

        BoxWithConstraints(modifier = Modifier.weight(1f).fillMaxWidth()) {
          val wide = maxWidth >= 640.dp
          if (wide) {
            Row(
              modifier = Modifier.fillMaxSize(),
              horizontalArrangement = Arrangement.spacedBy(16.dp),
            ) {
              DiscoveredDevicesPanel(
                onvifState = onvifState,
                selectedXAddr = selectedXAddr,
                onSelectDevice = { dev ->
                  selectedXAddr = dev.primaryXAddr
                  customName = dev.name
                  runCatching { usernameRequester.requestFocus() }
                },
                modifier = Modifier.weight(1f).fillMaxHeight(),
              )
              OnvifAuthFormPanel(
                selectedXAddr = selectedXAddr,
                onXAddrChange = { selectedXAddr = it },
                customName = customName,
                onCustomNameChange = { customName = it },
                username = username,
                onUsernameChange = { username = it },
                password = password,
                onPasswordChange = { password = it },
                useTcp = useTcp,
                onUseTcpChange = { useTcp = it },
                isProbing = onvifState.isProbing,
                probeError = onvifState.probeError,
                xAddrRequester = xAddrRequester,
                usernameRequester = usernameRequester,
                onSubmit = {
                  onProbeAndSave(selectedXAddr, customName, username, password, useTcp, onClose)
                },
                modifier = Modifier.weight(1.1f).fillMaxHeight(),
              )
            }
          } else {
            Column(
              modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()),
              verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
              DiscoveredDevicesPanel(
                onvifState = onvifState,
                selectedXAddr = selectedXAddr,
                onSelectDevice = { dev ->
                  selectedXAddr = dev.primaryXAddr
                  customName = dev.name
                },
                modifier = Modifier.fillMaxWidth(),
              )
              OnvifAuthFormPanel(
                selectedXAddr = selectedXAddr,
                onXAddrChange = { selectedXAddr = it },
                customName = customName,
                onCustomNameChange = { customName = it },
                username = username,
                onUsernameChange = { username = it },
                password = password,
                onPasswordChange = { password = it },
                useTcp = useTcp,
                onUseTcpChange = { useTcp = it },
                isProbing = onvifState.isProbing,
                probeError = onvifState.probeError,
                xAddrRequester = xAddrRequester,
                usernameRequester = usernameRequester,
                onSubmit = {
                  onProbeAndSave(selectedXAddr, customName, username, password, useTcp, onClose)
                },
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
private fun DiscoveredDevicesPanel(
  onvifState: OnvifUiState,
  selectedXAddr: String,
  onSelectDevice: (OnvifDiscoveredDevice) -> Unit,
  modifier: Modifier = Modifier,
) {
  Surface(
    shape = RoundedCornerShape(14.dp),
    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
    modifier = modifier,
  ) {
    Column(
      modifier = Modifier.padding(12.dp),
      verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      Text(
        text = "发现的局域网设备 (${onvifState.discoveredDevices.size})",
        style = MaterialTheme.typography.titleMedium,
        color = MaterialTheme.colorScheme.primary,
      )

      if (onvifState.isDiscovering && onvifState.discoveredDevices.isEmpty()) {
        Box(
          modifier = Modifier.fillMaxWidth().padding(vertical = 28.dp),
          contentAlignment = Alignment.Center,
        ) {
          Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            CircularProgressIndicator(modifier = Modifier.size(28.dp))
            Text(
              text = "正在发送 WS-Discovery 组播探测...",
              style = MaterialTheme.typography.bodyMedium,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
        }
      } else if (onvifState.discoveredDevices.isEmpty()) {
        Text(
          text = "未扫描到 ONVIF 设备。\n请确认摄像头已开启 ONVIF 功能且与电视在同一局域网，也可在右侧手动输入设备地址，如：\nhttp://192.168.1.64/onvif/device_service",
          style = MaterialTheme.typography.bodyMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          modifier = Modifier.padding(vertical = 12.dp),
        )
      } else {
        LazyColumn(
          verticalArrangement = Arrangement.spacedBy(8.dp),
          contentPadding = PaddingValues(bottom = 6.dp),
        ) {
          items(onvifState.discoveredDevices, key = { it.primaryXAddr }) { dev ->
            val isSelected = dev.primaryXAddr == selectedXAddr
            TvFocusableSurface(
              onClick = { onSelectDevice(dev) },
              shape = RoundedCornerShape(10.dp),
              containerColor =
                if (isSelected) MaterialTheme.colorScheme.primaryContainer
                else MaterialTheme.colorScheme.surface,
              focusedContainerColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.16f),
              modifier = Modifier.fillMaxWidth(),
            ) {
              Row(
                modifier = Modifier.fillMaxWidth().padding(12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
              ) {
                Icon(
                  imageVector = Icons.Filled.Videocam,
                  contentDescription = null,
                  tint = MaterialTheme.colorScheme.primary,
                  modifier = Modifier.size(22.dp),
                )
                Column(modifier = Modifier.weight(1f)) {
                  Text(
                    text = dev.name,
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                  )
                  Text(
                    text =
                      buildString {
                        append(dev.ipAddress)
                        if (dev.manufacturer.isNotBlank()) append(" · ${dev.manufacturer}")
                        if (dev.model.isNotBlank()) append(" ${dev.model}")
                      },
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                  )
                  Text(
                    text = dev.primaryXAddr,
                    style = MaterialTheme.typography.labelSmall,
                    fontFamily = FontFamily.Monospace,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                  )
                }
              }
            }
          }
        }
      }
    }
  }
}

@Composable
private fun OnvifAuthFormPanel(
  selectedXAddr: String,
  onXAddrChange: (String) -> Unit,
  customName: String,
  onCustomNameChange: (String) -> Unit,
  username: String,
  onUsernameChange: (String) -> Unit,
  password: String,
  onPasswordChange: (String) -> Unit,
  useTcp: Boolean,
  onUseTcpChange: (Boolean) -> Unit,
  isProbing: Boolean,
  probeError: String?,
  xAddrRequester: FocusRequester,
  usernameRequester: FocusRequester,
  onSubmit: () -> Unit,
  modifier: Modifier = Modifier,
) {
  Column(
    modifier = modifier.verticalScroll(rememberScrollState()),
    verticalArrangement = Arrangement.spacedBy(10.dp),
  ) {
    Text(
      text = "设备认证与接入参数",
      style = MaterialTheme.typography.titleMedium,
      color = MaterialTheme.colorScheme.primary,
    )

    TvOutlinedTextField(
      value = selectedXAddr,
      onValueChange = onXAddrChange,
      label = "ONVIF 服务地址 (http://IP:端口/onvif/device_service)",
      focusRequester = xAddrRequester,
      imeAction = ImeAction.Next,
      modifier = Modifier.fillMaxWidth().testTag("onvif_xaddr_input"),
    )

    TvOutlinedTextField(
      value = customName,
      onValueChange = onCustomNameChange,
      label = "摄像头显示名称 (可留空自动识别)",
      imeAction = ImeAction.Next,
      modifier = Modifier.fillMaxWidth(),
    )

    TvOutlinedTextField(
      value = username,
      onValueChange = onUsernameChange,
      label = "ONVIF 用户名 (通常为 admin)",
      focusRequester = usernameRequester,
      imeAction = ImeAction.Next,
      modifier = Modifier.fillMaxWidth().testTag("onvif_username_input"),
    )

    TvOutlinedTextField(
      value = password,
      onValueChange = onPasswordChange,
      label = "ONVIF 密码",
      imeAction = ImeAction.Done,
      onImeDone = onSubmit,
      modifier = Modifier.fillMaxWidth().testTag("onvif_password_input"),
    )

    TvSettingSwitchRow(
      title = "优先使用 RTSP over TCP（推荐）",
      checked = useTcp,
      onCheckedChange = onUseTcpChange,
    )

    if (!probeError.isNullOrBlank()) {
      Text(
        text = probeError,
        color = CrimsonError,
        style = MaterialTheme.typography.bodyMedium,
      )
    }

    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.End,
    ) {
      TvActionButton(
        onClick = onSubmit,
        enabled = !isProbing && selectedXAddr.isNotBlank(),
        selected = true,
        modifier = Modifier.testTag("onvif_probe_submit_button"),
      ) {
        if (isProbing) {
          CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
          Spacer(Modifier.width(6.dp))
          Text("正在探测码流...")
        } else {
          Text("探测码流并添加到监控墙")
        }
      }
    }
  }
}
