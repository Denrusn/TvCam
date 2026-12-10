package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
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
import com.example.ui.components.TvActionButton
import com.example.ui.theme.CrimsonError
import com.example.ui.theme.EmeraldLive
import com.example.update.ReleaseInfo
import com.example.update.UpdateUiState
import java.util.Locale
import kotlinx.coroutines.delay

@Composable
fun UpdateDialog(
  state: UpdateUiState,
  onConfirmDownload: (ReleaseInfo) -> Unit,
  onCancelDownload: () -> Unit,
  onInstallApk: (forceAttempt: Boolean) -> Unit,
  onOpenPermissionSettings: () -> Unit,
  onRetryCheck: () -> Unit,
  onDismiss: (ignoreCurrent: Boolean) -> Unit,
) {
  BackHandler {
    when (state) {
      is UpdateUiState.Downloading -> onCancelDownload()
      is UpdateUiState.Available -> onDismiss(true)
      else -> onDismiss(false)
    }
  }

  val primaryFocusRequester = remember { FocusRequester() }
  LaunchedEffect(state::class) {
    delay(40)
    runCatching { primaryFocusRequester.requestFocus() }
  }

  Box(
    modifier =
      Modifier.fillMaxSize()
        .background(Color.Black.copy(alpha = 0.8f))
        .padding(16.dp),
    contentAlignment = Alignment.Center,
  ) {
    Card(
      shape = RoundedCornerShape(20.dp),
      colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
      modifier = Modifier.widthIn(max = 580.dp).fillMaxWidth(),
    ) {
      Column(
        modifier = Modifier.padding(22.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
      ) {
        when (state) {
          UpdateUiState.Idle -> Unit

          UpdateUiState.Checking -> {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
              CircularProgressIndicator(modifier = Modifier.size(26.dp), strokeWidth = 2.5.dp)
              Column {
                Text(
                  text = "正在检查版本更新",
                  style = MaterialTheme.typography.titleLarge,
                  fontWeight = FontWeight.Bold,
                )
                Text(
                  text = "当前版本 v${BuildConfig.VERSION_NAME} (Build ${BuildConfig.VERSION_CODE})",
                  style = MaterialTheme.typography.bodyMedium,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
              TvActionButton(
                onClick = { onDismiss(false) },
                modifier = Modifier.focusRequester(primaryFocusRequester),
              ) {
                Text("关闭")
              }
            }
          }

          is UpdateUiState.UpToDate -> {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
              Icon(
                imageVector = Icons.Filled.CheckCircle,
                contentDescription = null,
                tint = EmeraldLive,
                modifier = Modifier.size(28.dp),
              )
              Column {
                Text(
                  text = "当前已是最新版本",
                  style = MaterialTheme.typography.titleLarge,
                  fontWeight = FontWeight.Bold,
                )
                Text(
                  text = "版本 v${state.versionName} (Build ${state.versionCode})",
                  style = MaterialTheme.typography.bodyMedium,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
              TvActionButton(
                onClick = { onDismiss(false) },
                selected = true,
                modifier = Modifier.focusRequester(primaryFocusRequester),
              ) {
                Text("确定")
              }
            }
          }

          is UpdateUiState.Available -> {
            val rel = state.release
            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
              Icon(
                imageVector = Icons.Filled.SystemUpdate,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(28.dp),
              )
              Column {
                Text(
                  text = "发现新版本 v${rel.versionName}",
                  style = MaterialTheme.typography.titleLarge,
                  fontWeight = FontWeight.Bold,
                )
                val sizeLabel =
                  if (rel.assetSizeBytes > 0L) " · ${formatMb(rel.assetSizeBytes)}" else ""
                val buildLabel = rel.versionCode?.let { " (Build $it)" } ?: ""
                Text(
                  text =
                    "当前: v${BuildConfig.VERSION_NAME} → 最新: v${rel.versionName}$buildLabel$sizeLabel",
                  style = MaterialTheme.typography.bodyMedium,
                  color = MaterialTheme.colorScheme.primary,
                )
              }
            }

            Surface(
              shape = RoundedCornerShape(12.dp),
              color = MaterialTheme.colorScheme.surfaceVariant,
              modifier = Modifier.fillMaxWidth().heightIn(max = 220.dp),
            ) {
              Text(
                text = rel.releaseNotes,
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.padding(14.dp).verticalScroll(rememberScrollState()),
              )
            }

            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.End,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              TvActionButton(
                onClick = { onDismiss(true) },
                modifier = Modifier.testTag("update_later_button"),
              ) {
                Text("暂不更新")
              }
              Spacer(Modifier.width(10.dp))
              TvActionButton(
                onClick = { onConfirmDownload(rel) },
                selected = true,
                modifier =
                  Modifier.focusRequester(primaryFocusRequester)
                    .testTag("update_confirm_button"),
              ) {
                Icon(Icons.Filled.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("立即更新")
              }
            }
          }

          is UpdateUiState.Downloading -> {
            Text(
              text = "正在下载更新 v${state.release.versionName}",
              style = MaterialTheme.typography.titleLarge,
              fontWeight = FontWeight.Bold,
            )
            val fraction = state.progressFraction
            if (fraction != null) {
              LinearProgressIndicator(
                progress = { fraction },
                modifier = Modifier.fillMaxWidth().height(8.dp),
              )
            } else {
              LinearProgressIndicator(modifier = Modifier.fillMaxWidth().height(8.dp))
            }

            val progressText =
              buildString {
                if (fraction != null) {
                  append("${(fraction * 100).toInt()}% · ")
                }
                append(formatMb(state.downloadedBytes))
                if (state.totalBytes > 0L) {
                  append(" / ")
                  append(formatMb(state.totalBytes))
                }
              }
            Text(
              text = progressText,
              style = MaterialTheme.typography.bodyMedium,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
              TvActionButton(
                onClick = onCancelDownload,
                modifier = Modifier.focusRequester(primaryFocusRequester),
              ) {
                Text("取消下载")
              }
            }
          }

          is UpdateUiState.ReadyToInstall -> {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
              Icon(
                imageVector = Icons.Filled.CheckCircle,
                contentDescription = null,
                tint = EmeraldLive,
                modifier = Modifier.size(28.dp),
              )
              Text(
                text = "新版本 v${state.release.versionName} 已下载完成",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
              )
            }

            Text(
              text =
                if (state.needsPermission) {
                  "请在电视系统设置中开启「允许安装未知应用」权限，授权完成后返回点击「立即安装」。"
                } else {
                  "即将打开系统安装器覆盖升级，若未自动弹出请点击「立即安装」。"
                },
              style = MaterialTheme.typography.bodyMedium,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.End,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              TvActionButton(onClick = { onDismiss(false) }) {
                Text("稍后")
              }
              Spacer(Modifier.width(8.dp))
              if (state.needsPermission) {
                TvActionButton(onClick = { onInstallApk(true) }) {
                  Text("尝试直接安装")
                }
                Spacer(Modifier.width(8.dp))
                TvActionButton(
                  onClick = onOpenPermissionSettings,
                  selected = true,
                  modifier = Modifier.focusRequester(primaryFocusRequester),
                ) {
                  Text("去授权安装")
                }
              } else {
                TvActionButton(
                  onClick = { onInstallApk(true) },
                  selected = true,
                  modifier = Modifier.focusRequester(primaryFocusRequester),
                ) {
                  Text("立即安装")
                }
              }
            }
          }

          is UpdateUiState.Error -> {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
              Icon(
                imageVector = Icons.Filled.ErrorOutline,
                contentDescription = null,
                tint = CrimsonError,
                modifier = Modifier.size(28.dp),
              )
              Text(
                text = "更新失败",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
              )
            }

            Text(
              text = state.message,
              style = MaterialTheme.typography.bodyMedium,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.End,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              TvActionButton(onClick = { onDismiss(false) }) {
                Text("关闭")
              }
              Spacer(Modifier.width(10.dp))
              TvActionButton(
                onClick = {
                  val failed = state.failedRelease
                  if (failed != null) onConfirmDownload(failed) else onRetryCheck()
                },
                selected = true,
                modifier = Modifier.focusRequester(primaryFocusRequester),
              ) {
                Text("重试")
              }
            }
          }
        }
      }
    }
  }
}

private fun formatMb(bytes: Long): String {
  val mb = bytes / (1024.0 * 1024.0)
  return String.format(Locale.US, "%.1f MB", mb)
}
