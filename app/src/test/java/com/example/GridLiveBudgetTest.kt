package com.example

import com.example.ui.player.TilePlayerRegistry
import com.example.ui.player.liveBudgetIds
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

class GridLiveBudgetTest {

  @Test
  fun `focused camera is always live even when outside budget`() {
    val live = liveBudgetIds(
      visibleIds = listOf(1L, 2L, 3L, 4L, 5L, 6L),
      focusedId = 6L,
      recencyIds = listOf(1L, 2L, 3L, 4L, 5L),
      budget = 3,
    )
    assertTrue(6L in live)
    assertEquals(3, live.size)
  }

  @Test
  fun `budget caps live set and lru order fills remaining slots`() {
    val live = liveBudgetIds(
      visibleIds = listOf(1L, 2L, 3L, 4L, 5L, 6L),
      focusedId = null,
      recencyIds = listOf(5L, 4L, 3L, 2L, 1L),
      budget = 3,
    )
    assertEquals(setOf(5L, 4L, 3L), live)
  }

  @Test
  fun `visible cameras missing from recency fill leftover slots in display order`() {
    val live = liveBudgetIds(
      visibleIds = listOf(1L, 2L, 3L, 4L),
      focusedId = null,
      recencyIds = listOf(9L, 4L),
      budget = 3,
    )
    assertEquals(setOf(4L, 1L, 2L), live)
  }

  @Test
  fun `zero or negative budget means unlimited`() {
    val visible = listOf(1L, 2L, 3L, 4L, 5L, 6L, 7L)
    assertEquals(visible.toSet(), liveBudgetIds(visible, null, emptyList(), budget = 0))
    assertEquals(visible.toSet(), liveBudgetIds(visible, 3L, emptyList(), budget = -1))
  }

  @Test
  fun `focused id outside visible set is ignored`() {
    val live = liveBudgetIds(
      visibleIds = listOf(1L, 2L, 3L),
      focusedId = 99L,
      recencyIds = listOf(1L),
      budget = 2,
    )
    assertEquals(setOf(1L, 2L), live)
    assertTrue(99L !in live)
  }

  @Test
  fun `smaller visible set than budget keeps everything live`() {
    val live = liveBudgetIds(
      visibleIds = listOf(1L, 2L),
      focusedId = 2L,
      recencyIds = listOf(1L),
      budget = 6,
    )
    assertEquals(setOf(1L, 2L), live)
  }

  @Test
  fun `registry reuses same player for matching key`() {
    val released = mutableListOf<String>()
    val registry = TilePlayerRegistry<String> { released.add(it) }
    val p1 = registry.obtain(1L, "keyA") { "player-1" }
    val p2 = registry.obtain(1L, "keyA") { "player-2" }
    assertSame(p1, p2)
    assertEquals("player-1", p2)
    assertTrue(released.isEmpty())
  }

  @Test
  fun `registry replaces player when key changes and releases old one`() {
    val released = mutableListOf<String>()
    val registry = TilePlayerRegistry<String> { released.add(it) }
    registry.obtain(1L, "keyA") { "player-old" }
    val p2 = registry.obtain(1L, "keyB") { "player-new" }
    assertEquals("player-new", p2)
    assertEquals(listOf("player-old"), released)
  }

  @Test
  fun `retainOnly releases players outside kept set`() {
    val released = mutableListOf<String>()
    val registry = TilePlayerRegistry<String> { released.add(it) }
    registry.obtain(1L, "a") { "p1" }
    registry.obtain(2L, "b") { "p2" }
    registry.obtain(3L, "c") { "p3" }
    registry.retainOnly(setOf(2L))
    assertEquals(listOf("p1", "p3"), released.sorted())
    // retained player is still reusable without recreation
    assertSame("p2", registry.obtain(2L, "b") { "SHOULD-NOT-CREATE" })
  }

  @Test
  fun `releaseAll drains registry`() {
    val released = mutableListOf<String>()
    val registry = TilePlayerRegistry<String> { released.add(it) }
    registry.obtain(1L, "a") { "p1" }
    registry.obtain(2L, "b") { "p2" }
    registry.releaseAll()
    assertEquals(listOf("p1", "p2"), released.sorted())
    assertEquals("fresh", registry.obtain(1L, "a") { "fresh" })
  }
}
