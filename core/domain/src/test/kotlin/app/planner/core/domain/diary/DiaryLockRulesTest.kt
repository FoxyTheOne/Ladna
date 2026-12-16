package app.planner.core.domain.diary

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Когда открытый дневник закрывается снова. */
class DiaryLockRulesTest {

    private val start = 5_000_000L

    @Test
    fun `short trip away keeps the diary open`() {
        assertFalse(DiaryLockRules.relockOnReturn(leftAt = start, now = start + 30_000))
        assertFalse(DiaryLockRules.relockOnReturn(leftAt = start, now = start + 59_999))
    }

    @Test
    fun `a minute or more away locks the diary again`() {
        assertTrue(DiaryLockRules.relockOnReturn(leftAt = start, now = start + 60_000))
        assertTrue(DiaryLockRules.relockOnReturn(leftAt = start, now = start + 3_600_000))
    }

    @Test
    fun `nothing to relock if the app was never left`() {
        assertFalse(DiaryLockRules.relockOnReturn(leftAt = null, now = start))
    }
}
