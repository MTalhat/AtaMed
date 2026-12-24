package com.talha.atamed

import com.talha.atamed.domain.GroupMatcher
import com.talha.atamed.domain.SlotKeyFactory
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Locale

class SlotKeyAndGroupTest {
    @Test
    fun turkishLocaleNormalizationAvoidsCombiningDotAndDotlessMismatch() {
        val prev = Locale.getDefault()
        try {
            Locale.setDefault(Locale.forLanguageTag("tr-TR"))
            assertEquals("ilaç", SlotKeyFactory.keyLower("İlaç"))
            assertEquals("istanbul", SlotKeyFactory.keyLower("  İstanbul   "))
            assertEquals("tıbbi biyokimya", SlotKeyFactory.keyLower("Tıbbi   Biyokimya"))
            assertEquals(
                "1TR|2026-12-24|610|660|fizyoloji|ALL",
                SlotKeyFactory.buildSlotKey("1TR", "2026-12-24", 610, 660, "  Fizyoloji ", "ALL"),
            )
        } finally {
            Locale.setDefault(prev)
        }
    }

    @Test
    fun parseTimeRangeSupportsDotAndColonFormats() {
        assertEquals(490 to 540, SlotKeyFactory.parseTimeRange("08.10-09.00"))
        assertEquals(610 to 660, SlotKeyFactory.parseTimeRange("10:10 - 11:00"))
        assertEquals("08:10", SlotKeyFactory.formatMinutes(490))
    }

    @Test
    fun deriveClassGroupsDetectsSubgroupsDynamically() {
        val groups = GroupMatcher.deriveClassGroups(
            mapOf(
                "1TR" to setOf("A", "B", "C", "D", "A-B-C-D"),
                "3TR" to setOf("A", "A1", "A2", "B", "B1", "B2", "C", "C1", "C2", "D", "D1", "D2"),
                "1EN" to setOf("E"),
                "2EN" to setOf("E", "E1", "E2", "E1-E2"),
            )
        ).associateBy { it.classCode }

        assertEquals(listOf("A", "B", "C", "D"), groups["1TR"]!!.leafGroups)
        assertFalse(groups["1TR"]!!.requiresSubGroup)
        assertEquals("ALL", GroupMatcher.collapseGroup("A-B-C-D", groups["1TR"]))

        assertEquals(
            listOf("A1", "A2", "B1", "B2", "C1", "C2", "D1", "D2"),
            groups["3TR"]!!.leafGroups,
        )
        assertTrue(groups["3TR"]!!.requiresSubGroup)
        assertEquals("D", GroupMatcher.collapseGroup("D", groups["3TR"]))
        assertEquals("D1", GroupMatcher.collapseGroup("D1", groups["3TR"]))

        assertEquals("ALL", GroupMatcher.collapseGroup("E", groups["1EN"]))
        assertEquals(listOf("E1", "E2"), groups["2EN"]!!.leafGroups)
        assertTrue(groups["2EN"]!!.requiresSubGroup)
        assertEquals("ALL", GroupMatcher.collapseGroup("E1-E2", groups["2EN"]))
    }

    @Test
    fun matchesGroupHandlesLeafInheritanceAndExcludesSiblings() {
        assertTrue(GroupMatcher.matchesGroup("D1", "", "ALL"))
        assertTrue(GroupMatcher.matchesGroup("D1", "A-B-C-D", "ALL"))
        assertTrue(GroupMatcher.matchesGroup("D1", "D", "D"))
        assertTrue(GroupMatcher.matchesGroup("D1", "C-D", "C-D"))
        assertTrue(GroupMatcher.matchesGroup("D1", "D1", "D1"))
        assertFalse(GroupMatcher.matchesGroup("D1", "D2", "D2"))
        assertFalse(GroupMatcher.matchesGroup("D1", "C", "C"))
        assertFalse(GroupMatcher.matchesGroup("D1", "A-B", "A-B"))

        assertTrue(GroupMatcher.matchesGroup("E1", "E", "ALL"))
        assertTrue(GroupMatcher.matchesGroup("E1", "E1", "E1"))
        assertFalse(GroupMatcher.matchesGroup("E1", "E2", "E2"))
    }
}
