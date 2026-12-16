package com.example.data.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.model.AudioMode
import com.example.model.FloatingCorner
import com.example.model.FloatingWindowSize
import com.example.model.GridLayoutMode
import com.example.model.ScaleMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.monitorDataStore: DataStore<Preferences> by
  preferencesDataStore(name = "monitor_settings")

data class MonitorSettings(
  val gridMode: GridLayoutMode = GridLayoutMode.FOUR,
  val audioMode: AudioMode = AudioMode.MUTE_ALL,
  val scaleMode: ScaleMode = ScaleMode.FIT,
  val autoReconnect: Boolean = true,
  val reconnectDelaySec: Int = 5,
  val carouselIntervalSec: Int = 0,
  val keepScreenOn: Boolean = true,
  val showOsdOverlay: Boolean = true,
  val showClockHud: Boolean = true,
  val serverEnabled: Boolean = true,
  val serverPort: Int = 18680,
  val accessPin: String = "",
  val autoCheckUpdate: Boolean = true,
  val updateMirrorPrefix: String = "",
  val updateAuthToken: String = "",
  val preferSubStreamInGrid: Boolean = true,
  // TV hardware decoders expose ~2-4 concurrent instances; 15-camera grids rely on the
  // H.264 software decoder (tinyCam does the same), with automatic HW fallback elsewhere.
  val preferSoftwareDecodingInGrid: Boolean = true,
  val gridUseSurfaceView: Boolean = false,
  val gridLiveBudget: Int = 4,
  val gridRotateIntervalSec: Int = 15,
  val fullscreenAutoMainStream: Boolean = true,
  val connectTimeoutSec: Int = 10,
  val floatingCorner: FloatingCorner = FloatingCorner.TOP_RIGHT,
  val floatingWindowSize: FloatingWindowSize = FloatingWindowSize.MEDIUM,
  val floatingOpacityPercent: Int = 100,
  val floatingMuted: Boolean = true,
  val floatingShowOsd: Boolean = true,
  val floatingUseSubStream: Boolean = false,
)

class MonitorSettingsRepository(private val context: Context) {

  private object Keys {
    val GRID_MODE = stringPreferencesKey("grid_mode")
    val AUDIO_MODE = stringPreferencesKey("audio_mode")
    val SCALE_MODE = stringPreferencesKey("scale_mode")
    val AUTO_RECONNECT = booleanPreferencesKey("auto_reconnect")
    val RECONNECT_DELAY_SEC = intPreferencesKey("reconnect_delay_sec")
    val CAROUSEL_INTERVAL_SEC = intPreferencesKey("carousel_interval_sec")
    val KEEP_SCREEN_ON = booleanPreferencesKey("keep_screen_on")
    val SHOW_OSD_OVERLAY = booleanPreferencesKey("show_osd_overlay")
    val SHOW_CLOCK_HUD = booleanPreferencesKey("show_clock_hud")
    val SERVER_ENABLED = booleanPreferencesKey("server_enabled")
    val SERVER_PORT = intPreferencesKey("server_port")
    val ACCESS_PIN = stringPreferencesKey("access_pin")
    val AUTO_CHECK_UPDATE = booleanPreferencesKey("auto_check_update")
    val UPDATE_MIRROR_PREFIX = stringPreferencesKey("update_mirror_prefix")
    val UPDATE_AUTH_TOKEN = stringPreferencesKey("update_auth_token")
    val PREFER_SUB_STREAM_IN_GRID = booleanPreferencesKey("prefer_sub_stream_in_grid")
    val PREFER_SOFTWARE_DECODING_IN_GRID = booleanPreferencesKey("prefer_software_decoding_in_grid")
    val GRID_USE_SURFACE_VIEW = booleanPreferencesKey("grid_use_surface_view")
    val GRID_LIVE_BUDGET = intPreferencesKey("grid_live_budget")
    val GRID_ROTATE_INTERVAL_SEC = intPreferencesKey("grid_rotate_interval_sec")
    val FULLSCREEN_AUTO_MAIN_STREAM = booleanPreferencesKey("fullscreen_auto_main_stream")
    val CONNECT_TIMEOUT_SEC = intPreferencesKey("connect_timeout_sec")
    val FLOATING_CORNER = stringPreferencesKey("floating_corner")
    val FLOATING_WINDOW_SIZE = stringPreferencesKey("floating_window_size")
    val FLOATING_OPACITY_PERCENT = intPreferencesKey("floating_opacity_percent")
    val FLOATING_MUTED = booleanPreferencesKey("floating_muted")
    val FLOATING_SHOW_OSD = booleanPreferencesKey("floating_show_osd")
    val FLOATING_USE_SUB_STREAM = booleanPreferencesKey("floating_use_sub_stream")
  }

  val settingsFlow: Flow<MonitorSettings> =
    context.monitorDataStore.data.map { prefs ->
      MonitorSettings(
        gridMode = GridLayoutMode.fromCode(prefs[Keys.GRID_MODE]),
        audioMode = AudioMode.fromCode(prefs[Keys.AUDIO_MODE]),
        scaleMode = ScaleMode.fromCode(prefs[Keys.SCALE_MODE]),
        autoReconnect = prefs[Keys.AUTO_RECONNECT] ?: true,
        reconnectDelaySec = (prefs[Keys.RECONNECT_DELAY_SEC] ?: 5).coerceIn(3, 60),
        carouselIntervalSec = (prefs[Keys.CAROUSEL_INTERVAL_SEC] ?: 0).coerceIn(0, 300),
        keepScreenOn = prefs[Keys.KEEP_SCREEN_ON] ?: true,
        showOsdOverlay = prefs[Keys.SHOW_OSD_OVERLAY] ?: true,
        showClockHud = prefs[Keys.SHOW_CLOCK_HUD] ?: true,
        serverEnabled = prefs[Keys.SERVER_ENABLED] ?: true,
        serverPort = (prefs[Keys.SERVER_PORT] ?: 18680).coerceIn(1024, 65535),
        accessPin = prefs[Keys.ACCESS_PIN] ?: "",
        autoCheckUpdate = prefs[Keys.AUTO_CHECK_UPDATE] ?: true,
        updateMirrorPrefix = prefs[Keys.UPDATE_MIRROR_PREFIX] ?: "",
        updateAuthToken = prefs[Keys.UPDATE_AUTH_TOKEN] ?: "",
        preferSubStreamInGrid = prefs[Keys.PREFER_SUB_STREAM_IN_GRID] ?: true,
        preferSoftwareDecodingInGrid = prefs[Keys.PREFER_SOFTWARE_DECODING_IN_GRID] ?: true,
        gridUseSurfaceView = prefs[Keys.GRID_USE_SURFACE_VIEW] ?: false,
        gridLiveBudget = (prefs[Keys.GRID_LIVE_BUDGET] ?: 4).coerceIn(0, 32),
        gridRotateIntervalSec = (prefs[Keys.GRID_ROTATE_INTERVAL_SEC] ?: 15).coerceIn(0, 120),
        fullscreenAutoMainStream = prefs[Keys.FULLSCREEN_AUTO_MAIN_STREAM] ?: true,
        connectTimeoutSec = (prefs[Keys.CONNECT_TIMEOUT_SEC] ?: 10).coerceIn(1, 60),
        floatingCorner = FloatingCorner.fromCode(prefs[Keys.FLOATING_CORNER]),
        floatingWindowSize = FloatingWindowSize.fromCode(prefs[Keys.FLOATING_WINDOW_SIZE]),
        floatingOpacityPercent = (prefs[Keys.FLOATING_OPACITY_PERCENT] ?: 100).coerceIn(50, 100),
        floatingMuted = prefs[Keys.FLOATING_MUTED] ?: true,
        floatingShowOsd = prefs[Keys.FLOATING_SHOW_OSD] ?: true,
        floatingUseSubStream = prefs[Keys.FLOATING_USE_SUB_STREAM] ?: false,
      )
    }

  suspend fun setGridMode(mode: GridLayoutMode) {
    context.monitorDataStore.edit { it[Keys.GRID_MODE] = mode.code }
  }

  suspend fun setAudioMode(mode: AudioMode) {
    context.monitorDataStore.edit { it[Keys.AUDIO_MODE] = mode.code }
  }

  suspend fun setScaleMode(mode: ScaleMode) {
    context.monitorDataStore.edit { it[Keys.SCALE_MODE] = mode.code }
  }

  suspend fun setAutoReconnect(enabled: Boolean) {
    context.monitorDataStore.edit { it[Keys.AUTO_RECONNECT] = enabled }
  }

  suspend fun setReconnectDelaySec(seconds: Int) {
    context.monitorDataStore.edit { it[Keys.RECONNECT_DELAY_SEC] = seconds.coerceIn(3, 60) }
  }

  suspend fun setCarouselIntervalSec(seconds: Int) {
    context.monitorDataStore.edit { it[Keys.CAROUSEL_INTERVAL_SEC] = seconds.coerceIn(0, 300) }
  }

  suspend fun setKeepScreenOn(enabled: Boolean) {
    context.monitorDataStore.edit { it[Keys.KEEP_SCREEN_ON] = enabled }
  }

  suspend fun setShowOsdOverlay(show: Boolean) {
    context.monitorDataStore.edit { it[Keys.SHOW_OSD_OVERLAY] = show }
  }

  suspend fun setShowClockHud(show: Boolean) {
    context.monitorDataStore.edit { it[Keys.SHOW_CLOCK_HUD] = show }
  }

  suspend fun setServerEnabled(enabled: Boolean) {
    context.monitorDataStore.edit { it[Keys.SERVER_ENABLED] = enabled }
  }

  suspend fun setServerPort(port: Int) {
    context.monitorDataStore.edit { it[Keys.SERVER_PORT] = port.coerceIn(1024, 65535) }
  }

  suspend fun setAccessPin(pin: String) {
    val sanitized = pin.trim().take(12)
    context.monitorDataStore.edit { it[Keys.ACCESS_PIN] = sanitized }
  }

  suspend fun setAutoCheckUpdate(enabled: Boolean) {
    context.monitorDataStore.edit { it[Keys.AUTO_CHECK_UPDATE] = enabled }
  }

  suspend fun setUpdateMirrorPrefix(prefix: String) {
    context.monitorDataStore.edit { it[Keys.UPDATE_MIRROR_PREFIX] = prefix.trim() }
  }

  suspend fun setUpdateAuthToken(token: String) {
    context.monitorDataStore.edit { it[Keys.UPDATE_AUTH_TOKEN] = token.trim() }
  }

  suspend fun setPreferSubStreamInGrid(preferSub: Boolean) {
    context.monitorDataStore.edit { it[Keys.PREFER_SUB_STREAM_IN_GRID] = preferSub }
  }

  suspend fun setPreferSoftwareDecodingInGrid(enabled: Boolean) {
    context.monitorDataStore.edit { it[Keys.PREFER_SOFTWARE_DECODING_IN_GRID] = enabled }
  }

  suspend fun setGridUseSurfaceView(enabled: Boolean) {
    context.monitorDataStore.edit { it[Keys.GRID_USE_SURFACE_VIEW] = enabled }
  }

  suspend fun setGridLiveBudget(budget: Int) {
    context.monitorDataStore.edit { it[Keys.GRID_LIVE_BUDGET] = budget.coerceIn(0, 32) }
  }

  suspend fun setGridRotateIntervalSec(sec: Int) {
    context.monitorDataStore.edit { it[Keys.GRID_ROTATE_INTERVAL_SEC] = sec.coerceIn(0, 120) }
  }

  suspend fun setFullscreenAutoMainStream(enabled: Boolean) {
    context.monitorDataStore.edit { it[Keys.FULLSCREEN_AUTO_MAIN_STREAM] = enabled }
  }

  suspend fun setConnectTimeoutSec(sec: Int) {
    context.monitorDataStore.edit { it[Keys.CONNECT_TIMEOUT_SEC] = sec.coerceIn(1, 60) }
  }

  suspend fun setFloatingCorner(corner: FloatingCorner) {
    context.monitorDataStore.edit { it[Keys.FLOATING_CORNER] = corner.code }
  }

  suspend fun setFloatingWindowSize(size: FloatingWindowSize) {
    context.monitorDataStore.edit { it[Keys.FLOATING_WINDOW_SIZE] = size.code }
  }

  suspend fun setFloatingOpacityPercent(percent: Int) {
    context.monitorDataStore.edit { it[Keys.FLOATING_OPACITY_PERCENT] = percent.coerceIn(50, 100) }
  }

  suspend fun setFloatingMuted(muted: Boolean) {
    context.monitorDataStore.edit { it[Keys.FLOATING_MUTED] = muted }
  }

  suspend fun setFloatingShowOsd(show: Boolean) {
    context.monitorDataStore.edit { it[Keys.FLOATING_SHOW_OSD] = show }
  }

  suspend fun setFloatingUseSubStream(useSub: Boolean) {
    context.monitorDataStore.edit { it[Keys.FLOATING_USE_SUB_STREAM] = useSub }
  }
}
