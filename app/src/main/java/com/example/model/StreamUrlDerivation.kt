package com.example.model

/**
 * Derives the companion sub / main stream URL from a primary RTSP URL by vendor conventions.
 * Covers TP-Link/generic `stream1`/`stream2`, Dahua `subtype=0`/`subtype=1` and
 * Hikvision path-ending `/101`/`/102` channel numbers. Returns null when no rule matches.
 */
fun deriveSubStreamUrl(url: String): String? = swapStreamToken(url, toSub = true)

fun deriveMainStreamUrl(url: String): String? = swapStreamToken(url, toSub = false)

private fun swapStreamToken(url: String, toSub: Boolean): String? {
  val subtypeFrom = if (toSub) "subtype=0" else "subtype=1"
  val subtypeTo = if (toSub) "subtype=1" else "subtype=0"
  if (url.contains(subtypeFrom, ignoreCase = true)) {
    return url.replaceFirst(subtypeFrom, subtypeTo)
  }

  val streamFrom = if (toSub) "stream1" else "stream2"
  val streamTo = if (toSub) "stream2" else "stream1"
  val streamRegex =
    Regex("""(?<=/)${streamFrom}(?=[/?#]|$)""", RegexOption.IGNORE_CASE)
  if (streamRegex.containsMatchIn(url)) {
    return streamRegex.replaceFirst(url, streamTo)
  }

  val channelFrom = if (toSub) "101" else "102"
  val channelTo = if (toSub) "102" else "101"
  val channelRegex =
    Regex("""(?<=/)${channelFrom}(?=[/?#]|$)""")
  if (channelRegex.containsMatchIn(url)) {
    return channelRegex.replaceFirst(url, channelTo)
  }
  return null
}
