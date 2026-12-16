package com.example.ui.player

/**
 * Decodes at most [budget] grid tiles live at once (focus-first LRU). The focused camera is
 * always live; the rest of the budget is filled from the most-recently-focused ids, then by
 * display order. A budget <= 0 keeps every visible tile live. This lets large grids show a
 * snapshot (frozen frame) for overflow tiles instead of failing against decoder instance limits.
 */
fun liveBudgetIds(
  visibleIds: List<Long>,
  focusedId: Long?,
  recencyIds: List<Long>,
  budget: Int,
): Set<Long> {
  if (budget <= 0) return visibleIds.toSet()
  val visible = visibleIds.toSet()
  val live = LinkedHashSet<Long>()
  if (focusedId != null && focusedId in visible) live.add(focusedId)
  for (id in recencyIds) {
    if (live.size >= budget) break
    if (id in visible) live.add(id)
  }
  for (id in visibleIds) {
    if (live.size >= budget) break
    live.add(id)
  }
  return live
}

/**
 * Focus-first LRU budget plus rotation (tinyCam-style): every visible camera gets a live
 * decoding window across consecutive [cycleIndex] values, so no tile stays frozen forever.
 * The focused camera is pinned in every cycle; the remaining budget slots walk through the
 * visible list in display order, [budget] - 1 (or budget when unfocused) at a time.
 * budget <= 0 keeps everything live. intervalSec <= 0 means rotation is disabled and the
 * caller should fall back to [liveBudgetIds].
 */
fun rotatingLiveIds(
  visibleIds: List<Long>,
  focusedId: Long?,
  recencyIds: List<Long>,
  budget: Int,
  cycleIndex: Int,
): Set<Long> {
  if (budget <= 0) return visibleIds.toSet()
  val visible = visibleIds.toSet()
  val live = LinkedHashSet<Long>()
  if (focusedId != null && focusedId in visible) live.add(focusedId)
  if (live.size >= budget) return live

  // Rotate over the non-focused cameras so the focused tile is pinned in every
  // cycle and each rotation batch is disjoint from the previous one.
  val rotatable = if (focusedId != null) visibleIds.filterNot { it == focusedId } else visibleIds
  val perCycle = budget - live.size
  if (rotatable.isEmpty() || perCycle <= 0) return live
  val startIndex = (cycleIndex.coerceAtLeast(0) * perCycle).mod(rotatable.size)
  for (offset in 0 until perCycle) {
    live.add(rotatable[(startIndex + offset) % rotatable.size])
    if (live.size >= budget) break
  }
  // Fill any leftover slots from recency / display order so short pages stay fully live.
  for (id in recencyIds) {
    if (live.size >= budget) break
    if (id in visible) live.add(id)
  }
  for (id in visibleIds) {
    if (live.size >= budget) break
    live.add(id)
  }
  return live
}

/**
 * Owns grid tile players keyed by camera id so a player survives Compose re-layouts
 * (grid mode / page switches) and is only rebuilt when its stream identity changes.
 * Release happens through [retainOnly] (budget eviction), [releaseAll] (board teardown)
 * or a key change inside [obtain].
 */
/** Result of [TilePlayerRegistry.obtain]: the player plus whether it was just created. */
class TilePlayerHandle<T : Any>(
  val player: T,
  val freshlyCreated: Boolean,
)

class TilePlayerRegistry<T : Any>(
  private val releasePlayer: (T) -> Unit,
) {
  private class Entry<T : Any>(val player: T, val key: String)

  private val entries = HashMap<Long, Entry<T>>()

  fun obtain(cameraId: Long, key: String, factory: () -> T): TilePlayerHandle<T> {
    val existing = entries[cameraId]
    if (existing != null && existing.key == key) {
      return TilePlayerHandle(existing.player, freshlyCreated = false)
    }
    if (existing != null) {
      releasePlayer(existing.player)
      entries.remove(cameraId)
    }
    val created = factory()
    entries[cameraId] = Entry(created, key)
    return TilePlayerHandle(created, freshlyCreated = true)
  }

  fun retainOnly(keepIds: Set<Long>) {
    val dropped = entries.keys.filter { it !in keepIds }
    dropped.forEach { id ->
      entries.remove(id)?.let { releasePlayer(it.player) }
    }
  }

  fun releaseAll() {
    entries.values.forEach { releasePlayer(it.player) }
    entries.clear()
  }
}
