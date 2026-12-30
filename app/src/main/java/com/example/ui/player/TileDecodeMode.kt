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

/**
 * Like [warmIdsFor] but bounded to the [warmCap] most-recently-live cameras. [warmCap] <= 0
 * drains the pool (every member becomes FROZEN and shows its snapshot); Int.MAX_VALUE keeps it
 * uncapped, identical to [warmIdsFor], for the healthy state. [everLiveIds] is ordered by when
 * each camera first went live, so the tail is the most recently live group.
 */
fun warmIdsCapped(
  everLiveIds: List<Long>,
  liveIds: Set<Long>,
  visibleIds: Set<Long>,
  warmCap: Int,
): Set<Long> {
  if (warmCap <= 0) return emptySet()
  val candidates = everLiveIds.filter { it in visibleIds && it !in liveIds }
  return if (warmCap >= candidates.size) {
    candidates.toSet()
  } else {
    candidates.takeLast(warmCap).toSet()
  }
}
