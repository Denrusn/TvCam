package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.material.icons.filled.VerticalAlignTop
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.local.CameraEntity
import com.example.ui.components.TvActionButton
import com.example.ui.theme.CrimsonError
import com.example.ui.theme.EmeraldLive

@Composable
fun CameraManagerOverlay(
  cameras: List<CameraEntity>,
  onAddCamera: (String, String, Boolean, Boolean, (Result<Long>) -> Unit) -> Unit,
  onUpdateCamera: (Long, String, String, Boolean, Boolean, (Result<Unit>) -> Unit) -> Unit,
  onToggleEnabled: (CameraEntity) -> Unit,
  onMoveCamera: (Long, Int) -> Unit,
  onMoveToTop: (Long) -> Unit,
  onDeleteCamera: (Long) -> Unit,
  onOpenQrPairing: () -> Unit,
  onClose: () -> Unit,
) {
  BackHandler { onClose() }

  var showAddEditDialog by remember { mutableStateOf(false) }
  var editingCamera by remember { mutableStateOf<CameraEntity?>(null) }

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
      modifier = Modifier.widthIn(max = 920.dp).fillMaxWidth().fillMaxHeight(0.9f),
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
              text = "摄像头管理与排序 (${cameras.size})",
              style = MaterialTheme.typography.titleLarge,
              fontWeight = FontWeight.Bold,
            )
            Text(
              text = "排列顺序决定电视宫格展示位置，也可使用手机扫码快速配置",
              style = MaterialTheme.typography.bodyMedium,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }

          Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            TvActionButton(
              onClick = {
                editingCamera = null
                showAddEditDialog = true
              },
              selected = true,
              modifier = Modifier.testTag("manager_add_camera_button"),
            ) {
              Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
              Spacer(Modifier.width(4.dp))
              Text("添加摄像头")
            }

            TvActionButton(
              onClick = onOpenQrPairing,
              modifier = Modifier.testTag("manager_open_qr_button"),
            ) {
              Icon(Icons.Filled.QrCode2, contentDescription = null, modifier = Modifier.size(18.dp))
              Spacer(Modifier.width(4.dp))
              Text("扫码管理")
            }

            TvActionButton(
              onClick = onClose,
              modifier = Modifier.testTag("close_manager_button"),
            ) {
              Icon(Icons.Filled.Close, contentDescription = "关闭")
            }
          }
        }

        if (cameras.isEmpty()) {
          Box(
            modifier = Modifier.weight(1f).fillMaxWidth(),
            contentAlignment = Alignment.Center,
          ) {
            Column(
              horizontalAlignment = Alignment.CenterHorizontally,
              verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
              Text(
                text = "暂无摄像头配置",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
              Text(
                text = "点击右上角「添加摄像头」或「扫码管理」用手机快速添加",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
          }
        } else {
          LazyColumn(
            modifier = Modifier.weight(1f).fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            contentPadding = PaddingValues(bottom = 12.dp),
          ) {
            itemsIndexed(cameras, key = { _, cam -> cam.id }) { index, cam ->
              CameraManagerRow(
                camera = cam,
                index = index,
                isFirst = index == 0,
                isLast = index == cameras.lastIndex,
                onMoveUp = { onMoveCamera(cam.id, -1) },
                onMoveDown = { onMoveCamera(cam.id, 1) },
                onMoveTop = { onMoveToTop(cam.id) },
                onToggleEnabled = { onToggleEnabled(cam) },
                onEdit = {
                  editingCamera = cam
                  showAddEditDialog = true
                },
                onDelete = { onDeleteCamera(cam.id) },
              )
            }
          }
        }
      }
    }
  }

  if (showAddEditDialog) {
    AddEditCameraDialog(
      initialCamera = editingCamera,
      onDismiss = { showAddEditDialog = false },
      onSave = { name, url, enabled, useTcp, onError ->
        val existing = editingCamera
        if (existing == null) {
          onAddCamera(name, url, enabled, useTcp) { res ->
            if (res.isSuccess) showAddEditDialog = false
            else onError(res.exceptionOrNull()?.message ?: "添加失败")
          }
        } else {
          onUpdateCamera(existing.id, name, url, enabled, useTcp) { res ->
            if (res.isSuccess) showAddEditDialog = false
            else onError(res.exceptionOrNull()?.message ?: "保存失败")
          }
        }
      },
    )
  }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CameraManagerRow(
  camera: CameraEntity,
  index: Int,
  isFirst: Boolean,
  isLast: Boolean,
  onMoveUp: () -> Unit,
  onMoveDown: () -> Unit,
  onMoveTop: () -> Unit,
  onToggleEnabled: () -> Unit,
  onEdit: () -> Unit,
  onDelete: () -> Unit,
) {
  Surface(
    shape = RoundedCornerShape(14.dp),
    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = if (camera.enabled) 1f else 0.55f),
    modifier = Modifier.fillMaxWidth().testTag("camera_row_${camera.id}"),
  ) {
    Column(
      modifier = Modifier.padding(14.dp),
      verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Column(modifier = Modifier.weight(1f)) {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            Surface(
              shape = RoundedCornerShape(6.dp),
              color = MaterialTheme.colorScheme.primaryContainer,
            ) {
              Text(
                text = "#${index + 1}",
                color = MaterialTheme.colorScheme.primary,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
              )
            }
            Text(
              text = camera.name,
              style = MaterialTheme.typography.titleMedium,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
            Text(
              text = if (camera.useTcp) "TCP" else "UDP",
              style = MaterialTheme.typography.labelMedium,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
              text = if (camera.enabled) "已启用" else "已隐藏",
              style = MaterialTheme.typography.labelMedium,
              color = if (camera.enabled) EmeraldLive else MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
          Text(
            text = camera.rtspUrl,
            style = MaterialTheme.typography.bodyMedium,
            fontFamily = FontFamily.Monospace,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(top = 4.dp),
          )
        }
      }

      FlowRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        TvActionButton(onClick = onMoveUp, enabled = !isFirst) {
          Icon(Icons.Filled.ArrowUpward, contentDescription = "上移", modifier = Modifier.size(16.dp))
          Spacer(Modifier.width(4.dp))
          Text("上移")
        }
        TvActionButton(onClick = onMoveDown, enabled = !isLast) {
          Icon(Icons.Filled.ArrowDownward, contentDescription = "下移", modifier = Modifier.size(16.dp))
          Spacer(Modifier.width(4.dp))
          Text("下移")
        }
        TvActionButton(onClick = onMoveTop, enabled = !isFirst) {
          Icon(Icons.Filled.VerticalAlignTop, contentDescription = "置顶", modifier = Modifier.size(16.dp))
          Spacer(Modifier.width(4.dp))
          Text("置顶")
        }
        TvActionButton(onClick = onToggleEnabled) {
          Icon(
            if (camera.enabled) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
            contentDescription = null,
            modifier = Modifier.size(16.dp),
          )
          Spacer(Modifier.width(4.dp))
          Text(if (camera.enabled) "隐藏" else "启用")
        }
        TvActionButton(onClick = onEdit) {
          Icon(Icons.Filled.Edit, contentDescription = "编辑", modifier = Modifier.size(16.dp))
          Spacer(Modifier.width(4.dp))
          Text("编辑")
        }
        TvActionButton(onClick = onDelete) {
          Icon(
            Icons.Filled.Delete,
            contentDescription = "删除",
            tint = CrimsonError,
            modifier = Modifier.size(16.dp),
          )
          Spacer(Modifier.width(4.dp))
          Text("删除", color = CrimsonError)
        }
      }
    }
  }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AddEditCameraDialog(
  initialCamera: CameraEntity?,
  onDismiss: () -> Unit,
  onSave: (name: String, url: String, enabled: Boolean, useTcp: Boolean, onError: (String) -> Unit) -> Unit,
) {
  BackHandler { onDismiss() }

  var name by remember(initialCamera) { mutableStateOf(initialCamera?.name ?: "") }
  var rtspUrl by remember(initialCamera) { mutableStateOf(initialCamera?.rtspUrl ?: "") }
  var useTcp by remember(initialCamera) { mutableStateOf(initialCamera?.useTcp ?: true) }
  var enabled by remember(initialCamera) { mutableStateOf(initialCamera?.enabled ?: true) }
  var errorText by remember { mutableStateOf<String?>(null) }

  Box(
    modifier =
      Modifier.fillMaxSize()
        .background(Color.Black.copy(alpha = 0.78f))
        .padding(16.dp),
    contentAlignment = Alignment.Center,
  ) {
    Card(
      shape = RoundedCornerShape(18.dp),
      colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
      modifier = Modifier.widthIn(max = 580.dp).fillMaxWidth(),
    ) {
      Column(
        modifier = Modifier.padding(20.dp).verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(12.dp),
      ) {
        Text(
          text = if (initialCamera == null) "添加局域网摄像头" else "编辑摄像头",
          style = MaterialTheme.typography.titleLarge,
          fontWeight = FontWeight.Bold,
        )

        if (initialCamera == null) {
          Text(
            text = "常用 RTSP 格式模板（点击快速填入）：",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
          FlowRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
          ) {
            val presets =
              listOf(
                "海康威视" to "rtsp://admin:123456@192.168.1.64:554/h264/ch1/main/av_stream",
                "大华" to "rtsp://admin:admin123@192.168.1.108:554/cam/realmonitor?channel=1&subtype=1",
                "TP-Link" to "rtsp://admin:123456@192.168.1.100:554/stream2",
              )
            presets.forEach { (brand, template) ->
              TvActionButton(
                onClick = {
                  if (name.isBlank()) name = brand
                  rtspUrl = template
                },
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
              ) {
                Text(brand, style = MaterialTheme.typography.labelMedium)
              }
            }
          }
        }

        OutlinedTextField(
          value = name,
          onValueChange = {
            name = it
            errorText = null
          },
          label = { Text("摄像头名称（如：大门口）") },
          singleLine = true,
          modifier = Modifier.fillMaxWidth().testTag("camera_name_input"),
        )

        OutlinedTextField(
          value = rtspUrl,
          onValueChange = {
            rtspUrl = it
            errorText = null
          },
          label = { Text("RTSP 流地址（rtsp://...）") },
          singleLine = true,
          modifier = Modifier.fillMaxWidth().testTag("camera_rtsp_input"),
        )

        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Text("优先使用 RTSP over TCP（推荐，更稳定）", style = MaterialTheme.typography.bodyMedium)
          Switch(checked = useTcp, onCheckedChange = { useTcp = it })
        }

        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Text("在监控墙中启用显示", style = MaterialTheme.typography.bodyMedium)
          Switch(checked = enabled, onCheckedChange = { enabled = it })
        }

        if (errorText != null) {
          Text(
            text = errorText!!,
            color = CrimsonError,
            style = MaterialTheme.typography.bodyMedium,
          )
        }

        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.End,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          TvActionButton(
            onClick = onDismiss,
            modifier = Modifier.testTag("cancel_camera_dialog_button"),
          ) {
            Text("取消")
          }
          Spacer(Modifier.width(10.dp))
          TvActionButton(
            onClick = {
              onSave(name, rtspUrl, enabled, useTcp) { err -> errorText = err }
            },
            selected = true,
            modifier = Modifier.testTag("save_camera_dialog_button"),
          ) {
            Text("保存")
          }
        }
      }
    }
  }
}
