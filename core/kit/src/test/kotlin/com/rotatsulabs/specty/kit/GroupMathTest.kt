package com.rotatsulabs.specty.kit

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class GroupMathTest {
    @Test
    fun aColumnRoundsItsTopAndBottomOnly() {
        val first = GroupMath.corners(0, 3, vertical = true)
        assertTrue(first.topStart && first.topEnd)
        assertFalse(first.bottomStart || first.bottomEnd)
        val middle = GroupMath.corners(1, 3, vertical = true)
        assertFalse(middle.topStart || middle.topEnd || middle.bottomStart || middle.bottomEnd)
        val last = GroupMath.corners(2, 3, vertical = true)
        assertTrue(last.bottomStart && last.bottomEnd)
        assertFalse(last.topStart || last.topEnd)
    }

    @Test
    fun aRowRoundsItsStartAndEndOnly() {
        val first = GroupMath.corners(0, 3, vertical = false)
        assertTrue(first.topStart && first.bottomStart)
        assertFalse(first.topEnd || first.bottomEnd)
        val last = GroupMath.corners(2, 3, vertical = false)
        assertTrue(last.topEnd && last.bottomEnd)
        assertFalse(last.topStart || last.bottomStart)
    }

    @Test
    fun aSingleItemKeepsAllFourCorners() {
        for (vertical in listOf(true, false)) {
            val c = GroupMath.corners(0, 1, vertical)
            assertTrue(c.topStart && c.topEnd && c.bottomEnd && c.bottomStart)
        }
    }

    @Test(expected = IllegalArgumentException::class)
    fun anIndexOutsideTheGroupIsRejected() {
        GroupMath.corners(3, 3, vertical = true)
    }

    @Test
    fun twoItemsShareTheEdgeBetweenThem() {
        val a = GroupMath.corners(0, 2, vertical = true)
        val b = GroupMath.corners(1, 2, vertical = true)
        assertEquals(listOf(true, true, false, false), listOf(a.topStart, a.topEnd, a.bottomEnd, a.bottomStart))
        assertEquals(listOf(false, false, true, true), listOf(b.topStart, b.topEnd, b.bottomEnd, b.bottomStart))
    }
}
