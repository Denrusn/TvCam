package com.example.ui.player

import android.graphics.Bitmap
import android.net.Uri
import android.util.Log
import android.view.LayoutInflater
import android.view.TextureView
import android.view.ViewGroup
import androidx.annotation.OptIn
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.VideocamOff
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.VideoSize
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.analytics.AnalyticsListener
import androidx.media3.exoplayer.mediacodec.MediaCodecSelector
import androidx.media3.exoplayer.rtsp.RtspMediaSource
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import com.example.R
import com.example.data.local.CameraEntity
import com.example.model.ScaleMode
import com.example.model.StreamStatus
import com.example.model.deriveSubStreamUrl
import com.example.network.StreamFrameHub
import com.example.network.StreamFrameSource
import com.example.network.StreamRuntimeInfo
import com.example.ui.components.TvFocusableSurface
import com.example.ui.theme.AmberWarn
import com.example.ui.theme.CrimsonError
import com.example.ui.theme.EmeraldLive
import kotlinx.coroutines.delay

private class PlayerViewRef {
  var view: PlayerView? = null
}

@OptIn(UnstableApi::class)
@Composable
fun RtspStreamTile(
  camera: CameraEntity,
  slotNumber: Int,
  isAudioEnabled: Boolean,
  scaleMode: ScaleMode,
  autoReconnect: Boolean,
  reconnectDelaySec: Int,
  showOsd: Boolean,
  compactMode: Boolean,
  isFullscreen: Boolean,
  onClick: () -> Unit,
  onFocusChanged: (Boolean) -> Unit,
  modifier: Modifier = Modifier,
  streamUrl: String = camera.rtspUrl,
  preferSoftwareDecoding: Boolean = false,
  useSurfaceView: Boolean = false,
  connectDelayMs: Long = 0L,
  decodeMode: TileDecodeMode = TileDecodeMode.LIVE,
  connectTimeoutMs: Long = 10_000L,
  playerRegistry: TilePlayerRegistry<ExoPlayer>? = null,
  frozenFrame: Bitmap? = null,
  onFrameCaptured: ((Bitmap) -> Unit)? = null,
  onDecoderStarved: (() -> Unit)? = null,
) {
  val context = LocalContext.current
  val lifecycleOwner = LocalLifecycleOwner.current

  var status by remember(camera.id, streamUrl, camera.useTcp, preferSoftwareDecoding) {
    mutableStateOf(StreamStatus.CONNECTING)
  }
  var errorText by remember(camera.id, streamUrl, camera.useTcp, preferSoftwareDecoding) {
    mutableStateOf<String?>(null)
  }
  var activeDecoderName by remember(camera.id, streamUrl, camera.useTcp, preferSoftwareDecoding) {
    mutableStateOf<String?>(null)
  }
  var resolutionLabel by remember(camera.id, streamUrl, camera.useTcp, preferSoftwareDecoding) {
    mutableStateOf<String?>(null)
  }
  var videoWidth by remember(camera.id, streamUrl, camera.useTcp, preferSoftwareDecoding) {
    mutableIntStateOf(0)
  }
  var videoHeight by remember(camera.id, streamUrl, camera.useTcp, preferSoftwareDecoding) {
    mutableIntStateOf(0)
  }
  var retryNonce by remember(camera.id, streamUrl, camera.useTcp, preferSoftwareDecoding) {
    mutableIntStateOf(0)
  }
  var connectedOnce by remember(camera.id, streamUrl, camera.useTcp, preferSoftwareDecoding) {
    mutableStateOf(false)
  }
  var errorAttempts by remember(camera.id, streamUrl, camera.useTcp, preferSoftwareDecoding) {
    mutableIntStateOf(0)
  }
  var isTileFocused by remember { mutableStateOf(false) }
  val playerViewRef = remember(camera.id, streamUrl, camera.useTcp, preferSoftwareDecoding) { PlayerViewRef() }
  val canCaptureBitmap = !useSurfaceView
  val shouldStream = decodeMode == TileDecodeMode.LIVE
  val shouldPause = decodeMode == TileDecodeMode.WARM
  // Live mirror of decodeMode for closures (e.g. the lifecycle observer) that outlive a
  // mode change, so they always act on the current mode instead of a stale capture.
  val decodeModeRef = remember { mutableStateOf(decodeMode) }
  LaunchedEffect(decodeMode) { decodeModeRef.value = decodeMode }

  val handle =
    if (decodeMode == TileDecodeMode.FROZEN) {
      // Frozen tile: no decoder is held; the last captured frame is shown instead.
      null
    } else {
        remember(camera.id, streamUrl, camera.useTcp, preferSoftwareDecoding, playerRegistry) {
        val loadControl =
        DefaultLoadControl.Builder()
          .setBufferDurationsMs(
            /* minBufferMs = */ 500,
            /* maxBufferMs = */ 2200,
            /* bufferForPlaybackMs = */ 250,
            /* bufferForPlaybackAfterRebufferMs = */ 500,
          )
          .build()

      val builder =
        if (preferSoftwareDecoding) {
          val renderersFactory =
            DefaultRenderersFactory(context)
              .setMediaCodecSelector { mimeType, requiresSecureDecoder, requiresTunnelingDecoder ->
                val codecs = MediaCodecSelector.DEFAULT.getDecoderInfos(
                  mimeType, requiresSecureDecoder, requiresTunnelingDecoder,
                )
                if (mimeType == MimeTypes.VIDEO_H264) softwareFirst(codecs) { it.softwareOnly }
                else codecs
              }
              .setEnableDecoderFallback(true)
          ExoPlayer.Builder(context, renderersFactory)
        } else {
          ExoPlayer.Builder(context)
        }

      val factory: () -> ExoPlayer = {
        builder
          .setLoadControl(loadControl)
          .build()
          .apply {
            playWhenReady = shouldStream
            volume = if (isAudioEnabled) 1f else 0f
          }
      }
          if (playerRegistry != null) {
        // Registry keeps the player across grid re-layouts so switching 4↔9↔16
        // doesn't tear down and reconnect streams that stay in the live budget.
            playerRegistry.obtain(camera.id, "$streamUrl|${camera.useTcp}|$preferSoftwareDecoding") {
              factory()
            }
      } else {
            TilePlayerHandle(factory(), freshlyCreated = true)
      }
    }
  }
  val player = handle?.player

  LaunchedEffect(player, isAudioEnabled) {
    if (player == null) return@LaunchedEffect
    player.volume = if (isAudioEnabled) 1f else 0f
    // Muting alone still decodes the audio track; disable it entirely to save CPU.
    player.trackSelectionParameters =
      player.trackSelectionParameters
        .buildUpon()
        .setTrackTypeDisabled(androidx.media3.common.C.TRACK_TYPE_AUDIO, !isAudioEnabled)
        .build()
  }

  // Pause/resume when moving between LIVE/WARM without reconnecting
  LaunchedEffect(player, decodeMode) {
    if (player == null) return@LaunchedEffect
    player.playWhenReady = decodeMode == TileDecodeMode.LIVE
  }

  LaunchedEffect(player, streamUrl, camera.useTcp, retryNonce) {
    // Only connect when shouldStream is true; WARM/FROZEN skip connection entirely
    if (player == null || !shouldStream) return@LaunchedEffect
    status = StreamStatus.CONNECTING
    // Keep the error card up during retries so failing tiles don't flash
    // between error and "connecting" states; only a fresh connect clears it.
    if (errorAttempts == 0) {
      errorText = null
    }
    // Stagger the very first connection of each grid tile so large layouts
    // don't open all RTSP sessions at once; later retries skip the stagger.
    if (!connectedOnce) {
      delay(connectDelayMs)
      connectedOnce = true
    }
    val cleanUrl = streamUrl.trim()
    val uri = runCatching { Uri.parse(cleanUrl) }.getOrNull()
    if (uri == null || cleanUrl.isBlank()) {
      status = StreamStatus.ERROR
      errorText = "流地址格式无效"
      return@LaunchedEffect
    }
    val mediaItem = MediaItem.fromUri(uri)
    val lower = cleanUrl.lowercase()
    if (lower.startsWith("rtsp://") || lower.startsWith("rtsps://")) {
      val source =
        RtspMediaSource.Factory()
          .setForceUseRtpTcp(camera.useTcp)
          .setTimeoutMs(connectTimeoutMs)
          .createMediaSource(mediaItem)
      player.setMediaSource(source)
    } else {
      player.setMediaItem(mediaItem)
    }
    player.prepare()
    player.playWhenReady = true
    if (lower.startsWith("rtsp://") || lower.startsWith("rtsps://")) {
      status = StreamStatus.CONNECTING
    }
  }

  // Auto-reconnect loop when stream fails or disconnects (exponential backoff)
  LaunchedEffect(status, autoReconnect, reconnectDelaySec) {
    if (player != null && status == StreamStatus.ERROR && autoReconnect) {
      delay(reconnectBackoffMs(reconnectDelaySec, errorAttempts))
      retryNonce++
    }
  }

  // When a tile rotates back to LIVE while still in ERROR (its auto-reconnect retry was
  // skipped while the tile sat in WARM/FROZEN), re-arm the connection once so it self-heals
  // instead of staying stuck on the error card for the rest of the session. Keyed on
  // decodeMode only, so it fires at most once per rotation into LIVE and never loops.
  LaunchedEffect(decodeMode) {
    if (player != null && decodeMode == TileDecodeMode.LIVE && status == StreamStatus.ERROR) {
      retryNonce++
    }
  }

  // Snapshot the live frame periodically (and on first ready) so a tile that is
  // later frozen by the decode budget still shows its most recent picture.
  val captureSnapshot: () -> Unit = {
    if (onFrameCaptured != null) {
      val tv = playerViewRef.view?.videoSurfaceView as? TextureView
      if (tv != null && tv.isAvailable && tv.width > 0 && tv.height > 0) {
        runCatching {
          val w = 320
          val h = ((320f * tv.height) / tv.width).toInt().coerceIn(90, 720)
          tv.getBitmap(w, h)
        }.getOrNull()?.let { onFrameCaptured(it) }
      }
    }
  }
  // Only snapshot while LIVE; WARM shows paused frame, FROZEN uses stored snapshot.
  LaunchedEffect(player) {
    if (player != null && decodeMode == TileDecodeMode.LIVE) {
      while (true) {
        delay(10_000L) // Reduced from 3s to 10s to reduce main-thread jank
        captureSnapshot()
      }
    }
  }
  // Grab one last frame before this tile leaves LIVE (rotation/budget eviction)
  // so the frozen tile shows its most recent picture instead of going black.
  LaunchedEffect(decodeMode) {
    if (decodeMode != TileDecodeMode.LIVE) captureSnapshot()
  }

  DisposableEffect(player) {
    if (player == null) return@DisposableEffect onDispose {}
    val listener =
      object : Player.Listener {
        override fun onPlaybackStateChanged(playbackState: Int) {
          when (playbackState) {
            Player.STATE_BUFFERING -> {
              if (status != StreamStatus.LIVE) {
                status = StreamStatus.CONNECTING
              }
            }
            Player.STATE_READY -> {
              status = StreamStatus.LIVE
              errorText = null
              errorAttempts = 0
              captureSnapshot()
            }
            Player.STATE_ENDED -> {
              status = StreamStatus.ERROR
              errorText = "连接已断开"
            }
            Player.STATE_IDLE -> Unit
          }
        }

        override fun onVideoSizeChanged(videoSize: VideoSize) {
          if (videoSize.width > 0 && videoSize.height > 0) {
            videoWidth = videoSize.width
            videoHeight = videoSize.height
            resolutionLabel = "${videoSize.width}×${videoSize.height}"
          }
        }

        override fun onPlayerError(error: PlaybackException) {
          errorAttempts++
          status = StreamStatus.ERROR
          errorText = playbackErrorLabel(error.errorCode)
          Log.w(
            "TvCamGrid",
            "RTSP tile camera=${camera.id} name=${camera.name} slot=$slotNumber " +
              "code=${error.errorCode} decodeMode=$decodeMode msg=${error.message}",
          )
          // Notify parent if this is a decoder initialization failure (starvation)
          if (error.errorCode == PlaybackException.ERROR_CODE_DECODER_INIT_FAILED ||
              error.errorCode == PlaybackException.ERROR_CODE_DECODING_FORMAT_EXCEEDS_CAPABILITIES) {
            onDecoderStarved?.invoke()
          }
        }
      }
    val analyticsListener =
      object : AnalyticsListener {
        override fun onVideoDecoderInitialized(
          eventTime: AnalyticsListener.EventTime,
          decoderName: String,
          initializedTimestampMs: Long,
          initializationDurationMs: Long,
        ) {
          activeDecoderName = decoderName
        }

        override fun onVideoDecoderReleased(eventTime: AnalyticsListener.EventTime, decoderName: String) {
          if (activeDecoderName == decoderName) activeDecoderName = null
        }
      }
    player.addListener(listener)
    player.addAnalyticsListener(analyticsListener)

    val lifecycleObserver = LifecycleEventObserver { _, event ->
      when (event) {
        // Only LIVE tiles resume when the app returns to the foreground. WARM tiles must stay
        // paused, otherwise every app resume silently turns the warm pool into up to 16
        // simultaneous decoders (decoder starvation) and nothing ever re-pauses them.
        Lifecycle.Event.ON_START -> {
          player.playWhenReady = decodeModeRef.value == TileDecodeMode.LIVE
        }
        Lifecycle.Event.ON_STOP -> {
          player.playWhenReady = false
        }
        else -> Unit
      }
    }
    lifecycleOwner.lifecycle.addObserver(lifecycleObserver)

    val sourceId = "fg_${camera.id}_${System.identityHashCode(player)}"
    StreamFrameHub.registerSource(
      camera.id,
      object : StreamFrameSource {
      override val sourceId: String = sourceId
      override val isForeground: Boolean = true
      override val canCaptureBitmap: Boolean = canCaptureBitmap && decodeMode == TileDecodeMode.LIVE

        override fun captureBitmap(maxWidth: Int): Bitmap? {
          val pv = playerViewRef.view ?: return null
          val tv = pv.videoSurfaceView as? TextureView ?: return null
          if (!tv.isAttachedToWindow || !tv.isAvailable || tv.width <= 0 || tv.height <= 0) {
            return null
          }
          val srcW = if (videoWidth > 0) videoWidth else tv.width
          val srcH = if (videoHeight > 0) videoHeight else tv.height
          val targetW = maxWidth.coerceIn(160, 1280)
          val targetH = ((targetW.toFloat() * srcH) / srcW).toInt().coerceIn(90, 720)
          return runCatching { tv.getBitmap(targetW, targetH) }.getOrNull()
        }
      },
    )

    onDispose {
      StreamFrameHub.unregisterSource(camera.id, sourceId)
      playerViewRef.view = null
      lifecycleOwner.lifecycle.removeObserver(lifecycleObserver)
      player.removeListener(listener)
      player.removeAnalyticsListener(analyticsListener)
      // Registry-managed players outlive the tile (grid re-layout); only
      // standalone (fullscreen) players are released here.
      if (playerRegistry == null) {
        player.release()
      }
    }
  }

  LaunchedEffect(player, camera.id, status, errorText, resolutionLabel, videoWidth, videoHeight) {
    if (player == null) return@LaunchedEffect
    val sourceId = "fg_${camera.id}_${System.identityHashCode(player)}"
    StreamFrameHub.updateRuntimeInfo(
      cameraId = camera.id,
      sourceId = sourceId,
      info =
        StreamRuntimeInfo(
          status = status,
          errorText = errorText,
          resolutionLabel = resolutionLabel,
          videoWidth = videoWidth,
          videoHeight = videoHeight,
        ),
    )
  }

  TvFocusableSurface(
    onClick = onClick,
    shape = RoundedCornerShape(if (isFullscreen) 0.dp else 8.dp),
    containerColor = Color.Black,
    focusedBorderWidth = 3.dp,
    showBorder = !isFullscreen,
    onFocusStateChanged = { focused ->
      isTileFocused = focused
      onFocusChanged(focused)
    },
    modifier = modifier.testTag("camera_tile_${camera.id}"),
  ) { focused ->
    Box(modifier = Modifier.fillMaxSize().background(Color.Black)) {
      when {
        decodeMode == TileDecodeMode.FROZEN -> {
          // Frozen tile (decode budget): last captured frame + badge, no decoder held.
          val frozen: Bitmap? = frozenFrame
          if (frozen != null && !frozen.isRecycled) {
            Image(
              bitmap = frozen.asImageBitmap(),
              contentDescription = null,
              contentScale = ContentScale.Fit,
              modifier = Modifier.fillMaxSize(),
            )
            Text(
              text = "定格",
              fontSize = 10.sp,
              color = Color.White,
              modifier =
                Modifier.align(Alignment.BottomStart)
                  .padding(6.dp)
                  .background(Color.Black.copy(alpha = 0.62f), RoundedCornerShape(6.dp))
                  .padding(horizontal = 6.dp, vertical = 2.dp),
            )
          } else {
            // Never decoded yet (rotation hasn't reached this tile): explicit queued
            // placeholder instead of a misleading black screen.
            if (!compactMode) {
              Column(
                modifier = Modifier.align(Alignment.Center),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(4.dp),
              ) {
                Icon(
                  imageVector = Icons.Filled.VideocamOff,
                  contentDescription = null,
                  tint = Color(0xFF94A3B8),
                  modifier = Modifier.size(22.dp),
                )
                Text(
                  text = "排队中…",
                  fontSize = 11.sp,
                  color = Color(0xFFCBD5E1),
                )
              }
            } else {
              Text(
                text = "排队中",
                fontSize = 9.sp,
                color = Color(0xFFCBD5E1),
                modifier =
                  Modifier.align(Alignment.Center)
                    .background(Color.Black.copy(alpha = 0.62f), RoundedCornerShape(6.dp))
                    .padding(horizontal = 6.dp, vertical = 2.dp),
              )
            }
          }
        }
        decodeMode == TileDecodeMode.WARM -> {
          // WARM: player is paused, show the paused frame from PlayerView
          // Re-create the PlayerView when the render surface type flips so the
          // TextureView / SurfaceView A/B setting takes effect live on the TV.
          key(useSurfaceView) {
            AndroidView(
              factory = { ctx ->
                val view =
                  (LayoutInflater.from(ctx)
                    .inflate(
                      if (useSurfaceView) R.layout.rtsp_player_view_surface else R.layout.rtsp_player_view,
                      null,
                      false,
                    ) as PlayerView)
                view.player = player
                // Prevent AndroidView / PlayerView from stealing D-pad focus on Android TV
                view.isFocusable = false
                view.isFocusableInTouchMode = false
                view.descendantFocusability = ViewGroup.FOCUS_BLOCK_DESCENDANTS
                view.resizeMode =
                  if (scaleMode == ScaleMode.FILL) AspectRatioFrameLayout.RESIZE_MODE_ZOOM
                  else AspectRatioFrameLayout.RESIZE_MODE_FIT
                playerViewRef.view = view
                view
              },
              update = { view ->
                playerViewRef.view = view
                if (view.player !== player) view.player = player
                view.resizeMode =
                  if (scaleMode == ScaleMode.FILL) AspectRatioFrameLayout.RESIZE_MODE_ZOOM
                  else AspectRatioFrameLayout.RESIZE_MODE_FIT
              },
              modifier = Modifier.fillMaxSize(),
            )
          }
        }
        else -> {
          // LIVE: normal playback
        // Re-create the PlayerView when the render surface type flips so the
        // TextureView / SurfaceView A/B setting takes effect live on the TV.
        key(useSurfaceView) {
          AndroidView(
            factory = { ctx ->
              val view =
                (LayoutInflater.from(ctx)
                  .inflate(
                    if (useSurfaceView) R.layout.rtsp_player_view_surface else R.layout.rtsp_player_view,
                    null,
                    false,
                  ) as PlayerView)
              view.player = player
              // Prevent AndroidView / PlayerView from stealing D-pad focus on Android TV
              view.isFocusable = false
              view.isFocusableInTouchMode = false
              view.descendantFocusability = ViewGroup.FOCUS_BLOCK_DESCENDANTS
              view.resizeMode =
                if (scaleMode == ScaleMode.FILL) AspectRatioFrameLayout.RESIZE_MODE_ZOOM
                else AspectRatioFrameLayout.RESIZE_MODE_FIT
              playerViewRef.view = view
              view
            },
            update = { view ->
              playerViewRef.view = view
              if (view.player !== player) view.player = player
              view.resizeMode =
                if (scaleMode == ScaleMode.FILL) AspectRatioFrameLayout.RESIZE_MODE_ZOOM
                else AspectRatioFrameLayout.RESIZE_MODE_FIT
            },
            modifier = Modifier.fillMaxSize(),
          )
        }
      }
      }

      // Center connecting / error state overlay. The error card stays up during
      // retries (errorText preserved) so failing tiles never flash the spinner.
      when {
        player != null && errorText != null -> {
          Column(
            modifier =
              Modifier.align(Alignment.Center)
                .background(Color.Black.copy(alpha = 0.72f), RoundedCornerShape(10.dp))
                .padding(horizontal = if (compactMode) 8.dp else 14.dp, vertical = if (compactMode) 6.dp else 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(4.dp),
          ) {
            Icon(
              imageVector = Icons.Filled.WarningAmber,
              contentDescription = "连接异常",
              tint = CrimsonError,
              modifier = Modifier.size(if (compactMode) 18.dp else 24.dp),
            )
            Text(
              text = errorText ?: "连接中断",
              fontSize = if (compactMode) 10.sp else 12.sp,
              color = Color.White,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
            if (autoReconnect && !compactMode) {
              Text(
                text = "${reconnectBackoffMs(reconnectDelaySec, errorAttempts) / 1000}秒后自动重连",
                fontSize = 11.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
          }
        }
        player != null && status == StreamStatus.CONNECTING -> {
          Column(
            modifier = Modifier.align(Alignment.Center),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp),
          ) {
            CircularProgressIndicator(
              modifier = Modifier.size(if (compactMode) 20.dp else 28.dp),
              strokeWidth = 2.5.dp,
              color = MaterialTheme.colorScheme.primary,
            )
            if (!compactMode) {
              Text(
                text = "正在连接...",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
          }
        }
        else -> Unit
      }

      // Top OSD Bar: in fullscreen mode controlled strictly by showOsd (hidden by default);
      // in grid mode shown when OSD is enabled or tile is focused.
      val showTopBar = if (isFullscreen) showOsd else (showOsd || focused)
      AnimatedVisibility(
        visible = showTopBar,
        enter = fadeIn(),
        exit = fadeOut(),
        modifier = Modifier.align(Alignment.TopCenter).fillMaxWidth(),
      ) {
        Row(
          modifier =
            Modifier.fillMaxWidth()
              .padding(if (compactMode) 4.dp else 8.dp),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          // Left: Live dot + Slot number + Camera Name
          Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier =
              Modifier.clip(RoundedCornerShape(6.dp))
                .background(Color.Black.copy(alpha = 0.68f))
                .padding(horizontal = if (compactMode) 6.dp else 8.dp, vertical = 4.dp),
          ) {
            val dotColor =
              when (status) {
                StreamStatus.LIVE -> EmeraldLive
                StreamStatus.CONNECTING -> AmberWarn
                StreamStatus.ERROR -> CrimsonError
              }
            Box(modifier = Modifier.size(7.dp).clip(CircleShape).background(dotColor))
            Spacer(modifier = Modifier.width(5.dp))
            Text(
              text = "#$slotNumber ${camera.name}",
              fontSize = if (compactMode) 10.sp else 12.sp,
              fontWeight = FontWeight.SemiBold,
              color = Color.White,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
          }

          // Right: Protocol / Resolution / Audio indicator
          if (!compactMode) {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(4.dp),
              modifier =
                Modifier.clip(RoundedCornerShape(6.dp))
                  .background(Color.Black.copy(alpha = 0.68f))
                  .padding(horizontal = 7.dp, vertical = 4.dp),
            ) {
              Text(
                text = buildString {
                  append(if (camera.useTcp) "TCP" else "UDP")
                  val isSubPlayback = streamUrl != camera.rtspUrl
                  if (isSubPlayback) {
                    append(" · 子码流")
                  } else if (
                    isFullscreen &&
                      (camera.subRtspUrl.isNotBlank() || deriveSubStreamUrl(camera.rtspUrl) != null)
                  ) {
                    append(" · 主码流")
                  }
                  if (resolutionLabel != null) {
                    append(" · ")
                    append(resolutionLabel)
                  }
                },
                fontSize = 10.sp,
                color = Color(0xFFCBD5E1),
              )
              Icon(
                imageVector =
                  if (isAudioEnabled) Icons.AutoMirrored.Filled.VolumeUp
                  else Icons.AutoMirrored.Filled.VolumeOff,
                contentDescription = if (isAudioEnabled) "音频开启" else "静音",
                tint = if (isAudioEnabled) MaterialTheme.colorScheme.primary else Color(0xFF94A3B8),
                modifier = Modifier.size(13.dp),
              )
            }
          }
        }
      }

      // Keep decoder details out of other tiles, especially in the 16-camera layout.
      val showDecoderDetails = if (isFullscreen) showOsd else focused
      if (showDecoderDetails && activeDecoderName != null) {
        Text(
          text = "解码器：$activeDecoderName",
          fontSize = if (compactMode) 10.sp else 11.sp,
          color = Color.White,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
          modifier = Modifier.align(Alignment.BottomStart)
            .padding(start = 8.dp, end = 8.dp, bottom = if (!compactMode && !isFullscreen) 30.dp else 8.dp)
            .clip(RoundedCornerShape(6.dp))
            .background(Color.Black.copy(alpha = 0.8f))
            .padding(horizontal = 8.dp, vertical = 3.dp),
        )
      }

      // Focus prompt for TV D-pad users (only shown in multi-grid mode, hidden in fullscreen for clean viewing)
      if (isTileFocused && !compactMode && !isFullscreen) {
        Text(
          text = "按确认键全屏聚焦",
          fontSize = 11.sp,
          color = MaterialTheme.colorScheme.primary,
          modifier =
            Modifier.align(Alignment.BottomEnd)
              .padding(end = 8.dp, bottom = 8.dp)
              .clip(RoundedCornerShape(6.dp))
              .background(Color.Black.copy(alpha = 0.8f))
              .padding(horizontal = 8.dp, vertical = 3.dp),
        )
      }
    }
  }
}

@Composable
fun EmptyChannelTile(
  slotNumber: Int,
  compactMode: Boolean,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  TvFocusableSurface(
    onClick = onClick,
    shape = RoundedCornerShape(8.dp),
    containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.55f),
    modifier = modifier.testTag("empty_slot_$slotNumber"),
  ) { focused ->
    Column(
      modifier = Modifier.fillMaxSize().padding(8.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
      verticalArrangement = Arrangement.Center,
    ) {
      Icon(
        imageVector = Icons.Filled.VideocamOff,
        contentDescription = "空通道",
        tint =
          if (focused) MaterialTheme.colorScheme.primary
          else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f),
        modifier = Modifier.size(if (compactMode) 18.dp else 26.dp),
      )
      if (!compactMode) {
        Text(
          text = "通道 #$slotNumber · 点击添加",
          fontSize = 11.sp,
          color =
            if (focused) MaterialTheme.colorScheme.primary
            else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
          modifier = Modifier.padding(top = 4.dp),
        )
      }
    }
  }
}
