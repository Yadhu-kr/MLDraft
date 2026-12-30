package com.draftforge.mlcounter

import com.draftforge.mlcounter.overlay.HeroIconMatcher
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class HeroIconMatcherTest {

    private fun makePortrait(topColor: Int, bottomColor: Int, accentColor: Int, dimDelta: Int = 0): IntArray {
        val size = 32
        val pixels = IntArray(size * size)
        for (y in 0 until size) {
            for (x in 0 until size) {
                val base = when {
                    x in 11..20 && y in 11..20 -> accentColor
                    y < size / 2 -> topColor
                    else -> bottomColor
                }
                val r = (((base ushr 16) and 0xFF) + dimDelta).coerceIn(0, 255)
                val g = (((base ushr 8) and 0xFF) + dimDelta).coerceIn(0, 255)
                val b = ((base and 0xFF) + dimDelta).coerceIn(0, 255)
                pixels[y * size + x] = (0xFF shl 24) or (r shl 16) or (g shl 8) or b
            }
        }
        return pixels
    }

    @Test
    fun matchesIdenticalAndDimmedSyntheticPortraits() {
        val heroA = makePortrait(0xFF2050E0.toInt(), 0xFFE0B040.toInt(), 0xFFF0F0F0.toInt())
        val heroB = makePortrait(0xFFD02030.toInt(), 0xFF202030.toInt(), 0xFF30E080.toInt())
        val heroC = makePortrait(0xFF159040.toInt(), 0xFF6020A0.toInt(), 0xFFFFD020.toInt())

        val candidates = mapOf(
            1 to HeroIconMatcher.extractSignature(heroA, 32, 32),
            2 to HeroIconMatcher.extractSignature(heroB, 32, 32),
            3 to HeroIconMatcher.extractSignature(heroC, 32, 32)
        )

        val exactQuery = HeroIconMatcher.extractSignature(heroB, 32, 32)
        val exactMatch = HeroIconMatcher.match(exactQuery, candidates)
        assertNotNull(exactMatch)
        assertEquals(2, exactMatch!!.heroId)

        val dimmedA = makePortrait(0xFF2050E0.toInt(), 0xFFE0B040.toInt(), 0xFFF0F0F0.toInt(), dimDelta = -18)
        val dimmedMatch = HeroIconMatcher.match(HeroIconMatcher.extractSignature(dimmedA, 32, 32), candidates)
        assertNotNull(dimmedMatch)
        assertEquals(1, dimmedMatch!!.heroId)
    }

    @Test
    fun rejectsBlankUniformEmptySlot() {
        val blank = IntArray(32 * 32) { 0xFF182030.toInt() }
        val heroA = makePortrait(0xFF2050E0.toInt(), 0xFFE0B040.toInt(), 0xFFF0F0F0.toInt())

        val result = HeroIconMatcher.match(
            query = HeroIconMatcher.extractSignature(blank, 32, 32),
            candidates = mapOf(1 to HeroIconMatcher.extractSignature(heroA, 32, 32))
        )
        assertNull(result)
    }
}
