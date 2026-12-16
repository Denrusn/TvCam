package com.example.ui.player

/**
 * Per-tile decoder lifecycle inside the grid:
 * - [LIVE]: decoding now, snapshot cadence active.
 * - [WARM]: player kept in the warm pool and paused (playWhenReady=false). The paused
 *   PlayerView keeps showing its last decoded frame and the codec/session stay warm, so a
 *   later rotation back to LIVE resumes instantly with zero RTSP reconnect.
 * - [FROZEN]: player released (decode budget / memory pressure), tile shows the most
 *   recent snapshot with the "定格" badge.
 */
enum class TileDecodeMode {
  LIVE,
  WARM,
  FROZEN,
}

/**
 * Warm-pool membership: every camera that has ever been live on the current page and is
 * still visible but not currently live. Warm players are paused, not released, so rotation
 * swaps between LIVE and WARM without tearing down ExoPlayer/codec instances.
 */
fun warmIdsFor(
  everLiveIds: Collection<Long>,
  liveIds: Set<Long>,
  visibleIds: Set<Long>,
): Set<Long> = everLiveIds.filterTo(HashSet()) { it in visibleIds && it !in liveIds }
