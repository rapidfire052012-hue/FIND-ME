package com.example

import com.example.data.model.GameZoneMath
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class GameZoneMathTest {

    @Test
    fun `shrink state starts at initial radius and shrinks every 3 minutes`() {
        val start = 1_000_000L

        val t0 = GameZoneMath.computeShrinkState(400, start, start)
        assertEquals(0, t0.stage)
        assertEquals(400, t0.currentRadiusMeters)
        assertEquals(300, t0.nextRadiusMeters)
        assertEquals(180L, t0.secondsUntilNextShrink)
        assertFalse(t0.isFinalStage)

        val t3m = GameZoneMath.computeShrinkState(400, start, start + 180_000L)
        assertEquals(1, t3m.stage)
        assertEquals(300, t3m.currentRadiusMeters)
        assertEquals(200, t3m.nextRadiusMeters)
        assertEquals(180L, t3m.secondsUntilNextShrink)

        val t6m = GameZoneMath.computeShrinkState(400, start, start + 360_000L)
        assertEquals(2, t6m.stage)
        assertEquals(200, t6m.currentRadiusMeters)
        assertEquals(120, t6m.nextRadiusMeters)

        val t12m = GameZoneMath.computeShrinkState(400, start, start + 720_000L)
        assertEquals(4, t12m.stage)
        assertEquals(60, t12m.currentRadiusMeters)
        assertTrue(t12m.isFinalStage)
    }

    @Test
    fun `allowed zone radii and ping intervals match game rules`() {
        assertEquals(listOf(200, 300, 400, 500), GameZoneMath.ALLOWED_RADII)
        assertEquals(3, GameZoneMath.MIN_PLAYERS_TO_START)
        assertEquals(8, GameZoneMath.MAX_HUNTERS_LIMIT)
        assertEquals(30L, GameZoneMath.RUNNER_PING_INTERVAL_SEC)
        assertEquals(80L, GameZoneMath.HUNTER_PING_INTERVAL_SEC)
        assertEquals(180L, GameZoneMath.ZONE_SHRINK_INTERVAL_SEC)
    }

    @Test
    fun `formatMmSs and compassDirection format accurately`() {
        assertEquals("01:20", GameZoneMath.formatMmSs(80))
        assertEquals("03:00", GameZoneMath.formatMmSs(180))
        assertEquals("00:30", GameZoneMath.formatMmSs(30))
        assertEquals("N", GameZoneMath.compassDirection(0f))
        assertEquals("NE", GameZoneMath.compassDirection(45f))
        assertEquals("E", GameZoneMath.compassDirection(90f))
        assertEquals("SW", GameZoneMath.compassDirection(225f))
    }
}
