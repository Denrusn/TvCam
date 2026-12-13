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
 * Owns grid tile players keyed by camera id so a player survives Compose re-layouts
 * (grid mode / page switches) and is only rebuilt when its stream identity changes.
 * Release happens through [retainOnly] (budget eviction), [releaseAll] (board teardown)
 * or a key change inside [obtain].
 */
class TilePlayerRegistry<T : Any>(
  private val releasePlayer: (T) -> Unit,
) {
  private class Entry<T : Any>(val player: T, val key: String)

  private val entries = HashMap<Long, Entry<T>>()

  fun obtain(cameraId: Long, key: String, factory: () -> T): T {
    val existing = entries[cameraId]
    if (existing != null && existing.key == key) return existing.player
    if (existing != null) {
      releasePlayer(existing.player)
      entries.remove(cameraId)
    }
    val created = factory()
    entries[cameraId] = Entry(created, key)
    return created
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
