package com.rotatsulabs.specty.kit

/** Which corners of one item in a group are the group's outer, large corners. */
class GroupCorners(val topStart: Boolean, val topEnd: Boolean, val bottomEnd: Boolean, val bottomStart: Boolean)

object GroupMath {
    /**
     * In a column the first item takes the top corners and the last the bottom ones; in a row the first takes the
     * start corners and the last the end ones. A single item has all four.
     */
    fun corners(index: Int, count: Int, vertical: Boolean): GroupCorners {
        require(count > 0 && index in 0 until count) { "index $index of $count" }
        val first = index == 0
        val last = index == count - 1
        return if (vertical) {
            GroupCorners(topStart = first, topEnd = first, bottomEnd = last, bottomStart = last)
        } else {
            GroupCorners(topStart = first, topEnd = last, bottomEnd = last, bottomStart = first)
        }
    }
}
