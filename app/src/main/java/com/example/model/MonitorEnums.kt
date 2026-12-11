package com.example.model

enum class GridLayoutMode(
  val code: String,
  val label: String,
  val shortLabel: String,
  val maxSlots: Int,
  val columns: Int,
  val rows: Int,
) {
  ONE(
    code = "1",
    label = "1宫格 (全屏)",
    shortLabel = "1宫格",
    maxSlots = 1,
    columns = 1,
    rows = 1,
  ),
  TWO(
    code = "2",
    label = "2分屏",
    shortLabel = "2分屏",
    maxSlots = 2,
    columns = 2,
    rows = 1,
  ),
  FOUR(
    code = "4",
    label = "4宫格 (2×2)",
    shortLabel = "4宫格",
    maxSlots = 4,
    columns = 2,
    rows = 2,
  ),
  ONE_PLUS_FIVE(
    code = "1+5",
    label = "1+5 主副屏",
    shortLabel = "1+5屏",
    maxSlots = 6,
    columns = 3,
    rows = 3,
  ),
  SIX(
    code = "6",
    label = "6宫格 (3×2)",
    shortLabel = "6宫格",
    maxSlots = 6,
    columns = 3,
    rows = 2,
  ),
  NINE(
    code = "9",
    label = "9宫格 (3×3)",
    shortLabel = "9宫格",
    maxSlots = 9,
    columns = 3,
    rows = 3,
  ),
  SIXTEEN(
    code = "16",
    label = "16宫格 (4×4)",
    shortLabel = "16宫格",
    maxSlots = 16,
    columns = 4,
    rows = 4,
  );

  companion object {
    fun fromCode(code: String?): GridLayoutMode =
      entries.firstOrNull { it.code.equals(code?.trim(), ignoreCase = true) } ?: FOUR
  }
}

enum class AudioMode(val code: String, val label: String) {
  MUTE_ALL("mute", "全部静音"),
  FOCUSED_ONLY("focused", "仅聚焦窗口有声"),
  ALL_UNMUTED("all", "全部开启声音");

  companion object {
    fun fromCode(code: String?): AudioMode =
      entries.firstOrNull { it.code.equals(code?.trim(), ignoreCase = true) } ?: MUTE_ALL
  }
}

enum class ScaleMode(val code: String, val label: String) {
  FIT("fit", "完整适应 (保持比例)"),
  FILL("fill", "铺满画面 (自动裁剪)");

  companion object {
    fun fromCode(code: String?): ScaleMode =
      entries.firstOrNull { it.code.equals(code?.trim(), ignoreCase = true) } ?: FIT
  }
}

enum class StreamStatus(val code: Int) {
  CONNECTING(0),
  LIVE(1),
  ERROR(2),
}

enum class FloatingCorner(val code: String, val label: String) {
  TOP_LEFT("top_left", "左上角"),
  TOP_RIGHT("top_right", "右上角"),
  BOTTOM_LEFT("bottom_left", "左下角"),
  BOTTOM_RIGHT("bottom_right", "右下角");

  companion object {
    fun fromCode(code: String?): FloatingCorner =
      entries.firstOrNull { it.code.equals(code?.trim(), ignoreCase = true) } ?: TOP_RIGHT
  }
}

enum class FloatingWindowSize(
  val code: String,
  val label: String,
  val widthDp: Int,
  val heightDp: Int,
) {
  SMALL("small", "小窗 (240×135)", 240, 135),
  MEDIUM("medium", "中窗 (320×180)", 320, 180),
  LARGE("large", "大窗 (420×236)", 420, 236);

  companion object {
    fun fromCode(code: String?): FloatingWindowSize =
      entries.firstOrNull { it.code.equals(code?.trim(), ignoreCase = true) } ?: MEDIUM
  }
}

