package com.example.floating

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Build
import android.os.IBinder
import android.provider.Settings
import android.text.TextUtils
import android.util.TypedValue
import android.view.Gravity
import android.view.LayoutInflater
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.view.WindowManager
import android.widget.FrameLayout
import android.widget.ImageButton
import android.widget.LinearLayout
import android.widget.TextView
import androidx.annotation.OptIn
import androidx.core.app.NotificationCompat
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.rtsp.RtspMediaSource
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import com.example.MainActivity
import com.example.R
import com.example.data.local.CameraEntity
import com.example.data.local.MonitorDatabase
import com.example.data.preferences.MonitorSettings
import com.example.data.preferences.MonitorSettingsRepository
import com.example.model.FloatingCorner
import com.example.model.ScaleMode
import kotlin.math.roundToInt
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch

@OptIn(UnstableApi::class)
class FloatingCameraService : Service() {

  private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
  private val targetCameraId = MutableStateFlow<Long?>(null)

  private lateinit var windowManager: WindowManager
  private lateinit var settingsRepository: MonitorSettingsRepository

  private var overlayRoot: FrameLayout? = null
  private var playerView: PlayerView? = null
  private var osdContainer: LinearLayout? = null
  private var statusDotView: View? = null
  private var nameTextView: TextView? = null
  private var statusTextView: TextView? = null
  private var layoutParams: WindowManager.LayoutParams? = null

  private var player: ExoPlayer? = null
  private var reconnectJob: Job? = null
  private var observerJob: Job? = null

  private var currentCamera: CameraEntity? = null
  private var currentStreamUrl: String = ""
  private var currentUseTcp: Boolean = true
  private var currentCorner: FloatingCorner? = null
  private var hasManualPosition: Boolean = false
  private var latestSettings: MonitorSettings = MonitorSettings()

  override fun onCreate() {
    super.onCreate()
    windowManager = getSystemService(Context.WINDOW_SERVICE) as WindowManager
    settingsRepository = MonitorSettingsRepository(this)
    createNotificationChannel()
  }

  override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
    when (intent?.action) {
      ACTION_STOP -> {
        stopSelf()
        return START_NOT_STICKY
      }
      ACTION_START, null -> {
        val camId = intent?.getLongExtra(EXTRA_CAMERA_ID, -1L)?.takeIf { it > 0L }
        if (camId != null) {
          targetCameraId.value = camId
        }
        if (!Settings.canDrawOverlays(this)) {
          FloatingWindowStatus.update(isRunning = false)
          stopSelf()
          return START_NOT_STICKY
        }
        promoteToForeground(currentCamera?.name ?: "摄像头小窗")
        ensureOverlayAndObserve()
      }
    }
    return START_STICKY
  }

  private fun ensureOverlayAndObserve() {
    if (overlayRoot == null) {
      buildOverlayView()
    }
    if (observerJob == null) {
      val cameraDao = MonitorDatabase.getInstance(this).cameraDao()
      observerJob =
        serviceScope.launch {
          combine(
              cameraDao.observeAllCameras(),
              settingsRepository.settingsFlow,
              targetCameraId,
            ) { cameras, settings, requestedId ->
              Triple(cameras, settings, requestedId)
            }
            .collectLatest { (cameras, settings, requestedId) ->
              latestSettings = settings
              val cam =
                requestedId?.let { id -> cameras.firstOrNull { it.id == id } }
                  ?: cameras.firstOrNull { it.enabled }
              if (cam == null) {
                stopSelf()
                return@collectLatest
              }
              applyCameraAndSettings(cam, settings)
            }
        }
    }
  }

  private fun buildOverlayView() {
    val root =
      FrameLayout(this).apply {
        background =
          GradientDrawable().apply {
            setColor(Color.BLACK)
            cornerRadius = dpToPx(12).toFloat()
            setStroke(dpToPx(2), Color.parseColor("#38BDF8"))
          }
        clipToOutline = true
        elevation = dpToPx(10).toFloat()
      }

    val pv =
      (LayoutInflater.from(this).inflate(R.layout.rtsp_player_view, root, false) as PlayerView).apply {
        isFocusable = false
        isFocusableInTouchMode = false
        descendantFocusability = ViewGroup.FOCUS_BLOCK_DESCENDANTS
      }
    root.addView(
      pv,
      FrameLayout.LayoutParams(
        ViewGroup.LayoutParams.MATCH_PARENT,
        ViewGroup.LayoutParams.MATCH_PARENT,
      ),
    )

    // Top-left OSD badge
    val osdRow =
      LinearLayout(this).apply {
        orientation = LinearLayout.HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
        setPadding(dpToPx(8), dpToPx(4), dpToPx(8), dpToPx(4))
        background =
          GradientDrawable().apply {
            setColor(Color.argb(178, 10, 13, 18))
            cornerRadius = dpToPx(6).toFloat()
          }
      }

    val dot =
      View(this).apply {
        background =
          GradientDrawable().apply {
            shape = GradientDrawable.OVAL
            setColor(Color.parseColor("#F59E0B"))
          }
      }
    osdRow.addView(dot, LinearLayout.LayoutParams(dpToPx(7), dpToPx(7)))

    val nameTv =
      TextView(this).apply {
        setTextColor(Color.WHITE)
        setTextSize(TypedValue.COMPLEX_UNIT_SP, 11f)
        maxLines = 1
        ellipsize = TextUtils.TruncateAt.END
        setPadding(dpToPx(5), 0, 0, 0)
      }
    osdRow.addView(nameTv)

    val osdParams =
      FrameLayout.LayoutParams(
          ViewGroup.LayoutParams.WRAP_CONTENT,
          ViewGroup.LayoutParams.WRAP_CONTENT,
          Gravity.TOP or Gravity.START,
        )
        .apply {
          setMargins(dpToPx(6), dpToPx(6), dpToPx(56), 0)
        }
    root.addView(osdRow, osdParams)

    // Center status text (for connecting/error)
    val centerStatus =
      TextView(this).apply {
        setTextColor(Color.WHITE)
        setTextSize(TypedValue.COMPLEX_UNIT_SP, 11f)
        setPadding(dpToPx(10), dpToPx(5), dpToPx(10), dpToPx(5))
        background =
          GradientDrawable().apply {
            setColor(Color.argb(185, 0, 0, 0))
            cornerRadius = dpToPx(8).toFloat()
          }
        text = "连接中..."
        visibility = View.VISIBLE
      }
    root.addView(
      centerStatus,
      FrameLayout.LayoutParams(
        ViewGroup.LayoutParams.WRAP_CONTENT,
        ViewGroup.LayoutParams.WRAP_CONTENT,
        Gravity.CENTER,
      ),
    )

    // Top-right mini action bar (expand back to app + close)
    val actionRow =
      LinearLayout(this).apply {
        orientation = LinearLayout.HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
      }

    val expandBtn =
      ImageButton(this).apply {
        setImageResource(android.R.drawable.ic_menu_crop)
        setColorFilter(Color.WHITE)
        background =
          GradientDrawable().apply {
            setColor(Color.argb(178, 10, 13, 18))
            cornerRadius = dpToPx(6).toFloat()
          }
        contentDescription = "返回全屏监控"
        setPadding(dpToPx(4), dpToPx(4), dpToPx(4), dpToPx(4))
        setOnClickListener { openCameraInApp() }
      }
    actionRow.addView(expandBtn, LinearLayout.LayoutParams(dpToPx(24), dpToPx(24)))

    val spacer = View(this)
    actionRow.addView(spacer, LinearLayout.LayoutParams(dpToPx(4), dpToPx(1)))

    val closeBtn =
      ImageButton(this).apply {
        setImageResource(android.R.drawable.ic_menu_close_clear_cancel)
        setColorFilter(Color.WHITE)
        background =
          GradientDrawable().apply {
            setColor(Color.argb(178, 185, 28, 28))
            cornerRadius = dpToPx(6).toFloat()
          }
        contentDescription = "关闭悬浮窗"
        setPadding(dpToPx(4), dpToPx(4), dpToPx(4), dpToPx(4))
        setOnClickListener { stopSelf() }
      }
    actionRow.addView(closeBtn, LinearLayout.LayoutParams(dpToPx(24), dpToPx(24)))

    val actionParams =
      FrameLayout.LayoutParams(
          ViewGroup.LayoutParams.WRAP_CONTENT,
          ViewGroup.LayoutParams.WRAP_CONTENT,
          Gravity.TOP or Gravity.END,
        )
        .apply {
          setMargins(0, dpToPx(6), dpToPx(6), 0)
        }
    root.addView(actionRow, actionParams)

    // Drag & tap support on the floating container
    var downRawX = 0f
    var downRawY = 0f
    var startX = 0
    var startY = 0
    var dragged = false
    root.setOnTouchListener { _, event ->
      val lp = layoutParams ?: return@setOnTouchListener false
      when (event.actionMasked) {
        MotionEvent.ACTION_DOWN -> {
          downRawX = event.rawX
          downRawY = event.rawY
          startX = lp.x
          startY = lp.y
          dragged = false
          true
        }
        MotionEvent.ACTION_MOVE -> {
          val dx = (event.rawX - downRawX).roundToInt()
          val dy = (event.rawY - downRawY).roundToInt()
          if (kotlin.math.abs(dx) > 8 || kotlin.math.abs(dy) > 8) {
            dragged = true
            hasManualPosition = true
            val dm = resources.displayMetrics
            lp.x = (startX + dx).coerceIn(0, (dm.widthPixels - lp.width).coerceAtLeast(0))
            lp.y = (startY + dy).coerceIn(0, (dm.heightPixels - lp.height).coerceAtLeast(0))
            runCatching { windowManager.updateViewLayout(root, lp) }
          }
          true
        }
        MotionEvent.ACTION_UP -> {
          if (!dragged) {
            openCameraInApp()
          }
          true
        }
        else -> false
      }
    }

    val overlayType =
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
        WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
      } else {
        @Suppress("DEPRECATION") WindowManager.LayoutParams.TYPE_PHONE
      }

    val initialSize = latestSettings.floatingWindowSize
    val wPx = dpToPx(initialSize.widthDp)
    val hPx = dpToPx(initialSize.heightDp)
    val (posX, posY) = computeCornerPosition(latestSettings.floatingCorner, wPx, hPx)

    val params =
      WindowManager.LayoutParams(
          wPx,
          hPx,
          overlayType,
          WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
            WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
          PixelFormat.TRANSLUCENT,
        )
        .apply {
          gravity = Gravity.TOP or Gravity.START
          x = posX
          y = posY
          alpha = latestSettings.floatingOpacityPercent / 100f
        }

    overlayRoot = root
    playerView = pv
    osdContainer = osdRow
    statusDotView = dot
    nameTextView = nameTv
    statusTextView = centerStatus
    layoutParams = params

    runCatching { windowManager.addView(root, params) }
      .onFailure {
        FloatingWindowStatus.update(isRunning = false)
        stopSelf()
      }
  }

  private fun applyCameraAndSettings(camera: CameraEntity, settings: MonitorSettings) {
    currentCamera = camera
    FloatingWindowStatus.update(isRunning = true, cameraId = camera.id, cameraName = camera.name)
    promoteToForeground(camera.name)

    nameTextView?.text = camera.name
    osdContainer?.visibility = if (settings.floatingShowOsd) View.VISIBLE else View.GONE

    playerView?.resizeMode =
      if (settings.scaleMode == ScaleMode.FILL) AspectRatioFrameLayout.RESIZE_MODE_ZOOM
      else AspectRatioFrameLayout.RESIZE_MODE_FIT

    // Update WindowManager size, opacity, and corner position if changed
    val root = overlayRoot
    val lp = layoutParams
    if (root != null && lp != null) {
      val newW = dpToPx(settings.floatingWindowSize.widthDp)
      val newH = dpToPx(settings.floatingWindowSize.heightDp)
      val cornerChanged = currentCorner != null && currentCorner != settings.floatingCorner
      if (cornerChanged) {
        hasManualPosition = false
      }
      currentCorner = settings.floatingCorner

      lp.width = newW
      lp.height = newH
      lp.alpha = settings.floatingOpacityPercent / 100f
      if (!hasManualPosition || cornerChanged) {
        val (nx, ny) = computeCornerPosition(settings.floatingCorner, newW, newH)
        lp.x = nx
        lp.y = ny
      }
      runCatching { windowManager.updateViewLayout(root, lp) }
    }

    // Update stream & audio
    val streamUrl =
      if (settings.floatingUseSubStream && camera.subRtspUrl.isNotBlank()) {
        camera.subRtspUrl
      } else {
        camera.rtspUrl
      }

    val existingPlayer = player
    if (existingPlayer == null) {
      initPlayer(streamUrl, camera.useTcp, settings.floatingMuted)
    } else {
      existingPlayer.volume = if (settings.floatingMuted) 0f else 1f
      if (currentStreamUrl != streamUrl || currentUseTcp != camera.useTcp) {
        prepareStream(existingPlayer, streamUrl, camera.useTcp)
      }
    }
  }

  private fun initPlayer(streamUrl: String, useTcp: Boolean, muted: Boolean) {
    val loadControl =
      DefaultLoadControl.Builder()
        .setBufferDurationsMs(500, 2200, 250, 500)
        .build()

    val exo =
      ExoPlayer.Builder(this)
        .setLoadControl(loadControl)
        .build()
        .apply {
          playWhenReady = true
          volume = if (muted) 0f else 1f
        }

    exo.addListener(
      object : Player.Listener {
        override fun onPlaybackStateChanged(playbackState: Int) {
          when (playbackState) {
            Player.STATE_BUFFERING -> {
              setStatusIndicator("#F59E0B", "连接中...")
            }
            Player.STATE_READY -> {
              reconnectJob?.cancel()
              setStatusIndicator("#10B981", null)
            }
            Player.STATE_ENDED -> {
              setStatusIndicator("#EF4444", "连接已断开")
              scheduleReconnect()
            }
            Player.STATE_IDLE -> Unit
          }
        }

        override fun onPlayerError(error: PlaybackException) {
          setStatusIndicator("#EF4444", "连接异常")
          scheduleReconnect()
        }
      }
    )

    player = exo
    playerView?.player = exo
    prepareStream(exo, streamUrl, useTcp)
  }

  private fun prepareStream(exo: ExoPlayer, streamUrl: String, useTcp: Boolean) {
    reconnectJob?.cancel()
    currentStreamUrl = streamUrl
    currentUseTcp = useTcp
    setStatusIndicator("#F59E0B", "连接中...")

    val cleanUrl = streamUrl.trim()
    val uri = runCatching { Uri.parse(cleanUrl) }.getOrNull()
    if (uri == null || cleanUrl.isBlank()) {
      setStatusIndicator("#EF4444", "流地址无效")
      return
    }
    val mediaItem = MediaItem.fromUri(uri)
    val lower = cleanUrl.lowercase()
    if (lower.startsWith("rtsp://") || lower.startsWith("rtsps://")) {
      val source =
        RtspMediaSource.Factory()
          .setForceUseRtpTcp(useTcp)
          .setTimeoutMs(8000L)
          .createMediaSource(mediaItem)
      exo.setMediaSource(source)
    } else {
      exo.setMediaItem(mediaItem)
    }
    exo.prepare()
    exo.playWhenReady = true
  }

  private fun scheduleReconnect() {
    if (!latestSettings.autoReconnect) return
    reconnectJob?.cancel()
    reconnectJob =
      serviceScope.launch {
        delay(latestSettings.reconnectDelaySec * 1000L)
        val exo = player ?: return@launch
        if (currentStreamUrl.isNotBlank()) {
          prepareStream(exo, currentStreamUrl, currentUseTcp)
        }
      }
  }

  private fun setStatusIndicator(dotHex: String, message: String?) {
    (statusDotView?.background as? GradientDrawable)?.setColor(Color.parseColor(dotHex))
    statusTextView?.apply {
      if (message == null) {
        visibility = View.GONE
      } else {
        text = message
        visibility = View.VISIBLE
      }
    }
  }

  private fun computeCornerPosition(
    corner: FloatingCorner,
    widthPx: Int,
    heightPx: Int,
  ): Pair<Int, Int> {
    val dm = resources.displayMetrics
    val margin = dpToPx(18)
    val maxX = (dm.widthPixels - widthPx - margin).coerceAtLeast(margin)
    val maxY = (dm.heightPixels - heightPx - margin).coerceAtLeast(margin)
    return when (corner) {
      FloatingCorner.TOP_LEFT -> margin to margin
      FloatingCorner.TOP_RIGHT -> maxX to margin
      FloatingCorner.BOTTOM_LEFT -> margin to maxY
      FloatingCorner.BOTTOM_RIGHT -> maxX to maxY
    }
  }

  private fun openCameraInApp() {
    val intent =
      Intent(this, MainActivity::class.java).apply {
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
        currentCamera?.id?.let { putExtra(FloatingWindowHelper.EXTRA_FOCUS_CAMERA_ID, it) }
      }
    startActivity(intent)
  }

  private fun promoteToForeground(cameraName: String) {
    val notification = buildNotification(cameraName)
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
      startForeground(
        NOTIFICATION_ID,
        notification,
        ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK,
      )
    } else {
      startForeground(NOTIFICATION_ID, notification)
    }
  }

  private fun buildNotification(cameraName: String): Notification {
    val openIntent =
      Intent(this, MainActivity::class.java).apply {
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
        currentCamera?.id?.let { putExtra(FloatingWindowHelper.EXTRA_FOCUS_CAMERA_ID, it) }
      }
    val openPending =
      PendingIntent.getActivity(
        this,
        101,
        openIntent,
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
      )

    val stopIntent =
      Intent(this, FloatingCameraService::class.java).apply { action = ACTION_STOP }
    val stopPending =
      PendingIntent.getService(
        this,
        102,
        stopIntent,
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
      )

    return NotificationCompat.Builder(this, CHANNEL_ID)
      .setSmallIcon(R.mipmap.ic_launcher)
      .setContentTitle("正在悬浮窗监控：$cameraName")
      .setContentText("点击返回全屏监控，或从通知栏关闭悬浮窗")
      .setOngoing(true)
      .setOnlyAlertOnce(true)
      .setContentIntent(openPending)
      .addAction(android.R.drawable.ic_menu_close_clear_cancel, "关闭悬浮窗", stopPending)
      .build()
  }

  private fun createNotificationChannel() {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
      val mgr = getSystemService(NotificationManager::class.java) ?: return
      val channel =
        NotificationChannel(
            CHANNEL_ID,
            "单路监控悬浮窗",
            NotificationManager.IMPORTANCE_LOW,
          )
          .apply { description = "用于保持桌面或其他应用上层的单路摄像头悬浮窗播放" }
      mgr.createNotificationChannel(channel)
    }
  }

  private fun dpToPx(dp: Int): Int {
    return (dp * resources.displayMetrics.density).roundToInt()
  }

  override fun onDestroy() {
    observerJob?.cancel()
    reconnectJob?.cancel()
    serviceScope.cancel()
    playerView?.player = null
    player?.release()
    player = null
    overlayRoot?.let { root -> runCatching { windowManager.removeView(root) } }
    overlayRoot = null
    FloatingWindowStatus.update(isRunning = false)
    super.onDestroy()
  }

  override fun onBind(intent: Intent?): IBinder? = null

  companion object {
    const val ACTION_START = "com.example.floating.ACTION_START"
    const val ACTION_STOP = "com.example.floating.ACTION_STOP"
    const val EXTRA_CAMERA_ID = "extra_camera_id"
    private const val CHANNEL_ID = "floating_camera_channel"
    private const val NOTIFICATION_ID = 2048
  }
}
