package com.example

import com.example.ui.player.TilePlayerRegistry
import com.example.ui.player.liveBudgetIds
import com.example.ui.player.rotatingLiveIds
import com.example.ui.player.warmIdsFor
import com.example.ui.player.warmCapFor
import com.example.ui.player.warmIdsCapped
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
  fun `registry reuses same player for matching key and reports creation once`() {
    val released = mutableListOf<String>()
    val registry = TilePlayerRegistry<String> { released.add(it) }
    val h1 = registry.obtain(1L, "keyA") { "player-1" }
    val h2 = registry.obtain(1L, "keyA") { "player-2" }
    assertTrue("first obtain must report freshlyCreated", h1.freshlyCreated)
    assertTrue("reused player must not report freshlyCreated", !h2.freshlyCreated)
    assertSame(h1.player, h2.player)
    assertEquals("player-1", h2.player)
    assertTrue(released.isEmpty())
  }

  @Test
  fun `registry replaces player when key changes and releases old one`() {
    val released = mutableListOf<String>()
    val registry = TilePlayerRegistry<String> { released.add(it) }
    registry.obtain(1L, "keyA") { "player-old" }
    val h2 = registry.obtain(1L, "keyB") { "player-new" }
    assertEquals("player-new", h2.player)
    assertTrue(h2.freshlyCreated)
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
    assertSame("p2", registry.obtain(2L, "b") { "SHOULD-NOT-CREATE" }.player)
  }

  @Test
  fun `releaseAll drains registry`() {
    val released = mutableListOf<String>()
    val registry = TilePlayerRegistry<String> { released.add(it) }
    registry.obtain(1L, "a") { "p1" }
    registry.obtain(2L, "b") { "p2" }
    registry.releaseAll()
    assertEquals(listOf("p1", "p2"), released.sorted())
    assertEquals("fresh", registry.obtain(1L, "a") { "fresh" }.player)
  }

  @Test
  fun `warmIdsFor keeps ever-live visible cameras that are not live`() {
    val everLive = listOf(1L, 2L, 3L, 4L)
    val live = setOf(2L)
    val visible = setOf(1L, 2L, 3L)
    assertEquals(setOf(1L, 3L), warmIdsFor(everLive, live, visible))
  }

  @Test
  fun `warmIdsFor drops cameras that left the page or were never live`() {
    val everLive = listOf(1L, 2L, 5L)
    val live = setOf(1L)
    val visible = setOf(1L, 2L, 3L, 4L)
    // 2 was live before, still visible, not currently live -> warm; 5 left the page
    assertEquals(setOf(2L), warmIdsFor(everLive, live, visible))
  }

  @Test
  fun `warmIdsFor stays empty when everything is live`() {
    val everLive = listOf(1L, 2L)
    assertEquals(emptySet<Long>(), warmIdsFor(everLive, setOf(1L, 2L), setOf(1L, 2L)))
  }

  private val sixteen = (1L..16L).toList()

  @Test
  fun `rotation covers every visible camera across cycles`() {
    val union = mutableSetOf<Long>()
    for (cycle in 0 until 3) {
      union.addAll(rotatingLiveIds(sixteen, null, emptyList(), budget = 6, cycleIndex = cycle))
    }
    assertEquals(sixteen.toSet(), union)
  }

  @Test
  fun `focused camera stays live in every rotation cycle`() {
    for (cycle in 0 until 3) {
      val live = rotatingLiveIds(sixteen, 7L, emptyList(), budget = 6, cycleIndex = cycle)
      assertTrue(7L in live)
      assertEquals(6, live.size)
    }
  }

  @Test
  fun `rotation batches follow display order and wrap around`() {
    val cycle0 = rotatingLiveIds(sixteen, null, emptyList(), budget = 6, cycleIndex = 0)
    val cycle1 = rotatingLiveIds(sixteen, null, emptyList(), budget = 6, cycleIndex = 1)
    val cycle2 = rotatingLiveIds(sixteen, null, emptyList(), budget = 6, cycleIndex = 2)
    assertEquals(setOf(1L, 2L, 3L, 4L, 5L, 6L), cycle0)
    assertEquals(setOf(7L, 8L, 9L, 10L, 11L, 12L), cycle1)
    assertEquals(setOf(13L, 14L, 15L, 16L, 1L, 2L), cycle2)
  }

  @Test
  fun `rotation with focused uses remaining slots for batches`() {
    val cycle0 = rotatingLiveIds(sixteen, 2L, emptyList(), budget = 6, cycleIndex = 0)
    assertEquals(setOf(2L, 1L, 3L, 4L, 5L, 6L), cycle0)
    val cycle1 = rotatingLiveIds(sixteen, 2L, emptyList(), budget = 6, cycleIndex = 1)
    assertEquals(setOf(2L, 7L, 8L, 9L, 10L, 11L), cycle1)
  }

  @Test
  fun `rotation with zero budget shows everything regardless of cycle`() {
    assertEquals(sixteen.toSet(), rotatingLiveIds(sixteen, 3L, emptyList(), budget = 0, cycleIndex = 5))
  }

  @Test
  fun `rotation with small visible set keeps all live`() {
    val visible = listOf(1L, 2L, 3L)
    assertEquals(visible.toSet(), rotatingLiveIds(visible, null, emptyList(), budget = 6, cycleIndex = 1))
  }

  @Test
  fun `rotation ignores focused id outside visible set`() {
    val live = rotatingLiveIds(sixteen, 99L, emptyList(), budget = 6, cycleIndex = 0)
    assertTrue(99L !in live)
    assertEquals(setOf(1L, 2L, 3L, 4L, 5L, 6L), live)
  }

  @Test
  fun `warmIdsCapped drains the pool when cap is zero`() {
    assertEquals(
      emptySet<Long>(),
      warmIdsCapped(listOf(1L, 2L, 3L), setOf(1L), setOf(1L, 2L, 3L), warmCap = 0),
    )
  }

  @Test
  fun `warmIdsCapped stays uncapped when cap exceeds candidates`() {
    assertEquals(
      setOf(2L, 3L),
      warmIdsCapped(listOf(1L, 2L, 3L), setOf(1L), setOf(1L, 2L, 3L), Int.MAX_VALUE),
    )
  }

  @Test
  fun `warmIdsCapped keeps the most recently live cameras when capped`() {
    // everLive order 1,2,3 with 1 currently live -> candidates [2,3]; cap 2 keeps both.
    assertEquals(
      setOf(2L, 3L),
      warmIdsCapped(listOf(1L, 2L, 3L), setOf(1L), setOf(1L, 2L, 3L), warmCap = 2),
    )
    // cap 1 keeps only the most recently live (3).
    assertEquals(
      setOf(3L),
      warmIdsCapped(listOf(1L, 2L, 3L), setOf(1L), setOf(1L, 2L, 3L), warmCap = 1),
    )
  }

  @Test
  fun `warmIdsCapped excludes live and off-page cameras`() {
    // 1,3 live; 2 off-page (not visible); 4 visible but never live.
    assertEquals(
      setOf(4L),
      warmIdsCapped(listOf(1L, 2L, 3L, 4L), setOf(1L, 3L), setOf(1L, 3L, 4L), warmCap = 10),
    )
  }

  @Test
  fun `warmCapFor drains under memory pressure or repeated starvation`() {
    assertEquals(0, warmCapFor(decoderStarveEvents = 0, memoryPressure = true))
    assertEquals(0, warmCapFor(decoderStarveEvents = 2, memoryPressure = false))
    assertEquals(0, warmCapFor(decoderStarveEvents = 5, memoryPressure = false))
    assertEquals(2, warmCapFor(decoderStarveEvents = 1, memoryPressure = false))
    assertEquals(Int.MAX_VALUE, warmCapFor(decoderStarveEvents = 0, memoryPressure = false))
  }
}
