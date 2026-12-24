package com.talha.atamed

import com.talha.atamed.domain.SlotType
import com.talha.atamed.domain.SubjectColorPalette
import com.talha.atamed.domain.SubjectIconMatcher
import com.talha.atamed.domain.SubjectIconType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SubjectColorPaletteTest {
    @Test
    fun parsesValidHexAndFallsBackSafelyOnMalformedInput() {
        val fallback = 0xFFBDCFFAL
        assertEquals(0xFFFF00AAL, SubjectColorPalette.parseHexArgbSafe("#FF00AA", fallback))
        assertEquals(0xFF112233L, SubjectColorPalette.parseHexArgbSafe("FF112233", fallback))
        assertEquals(fallback, SubjectColorPalette.parseHexArgbSafe("not-a-color", fallback))
        assertEquals(fallback, SubjectColorPalette.parseHexArgbSafe("#00112233", fallback))
        assertEquals(fallback, SubjectColorPalette.parseHexArgbSafe("", fallback))
        assertEquals(fallback, SubjectColorPalette.parseHexArgbSafe(null, fallback))
    }

    @Test
    fun mapsKnownTrEnDepartmentsAndProducesStableOpaqueFallback() {
        assertEquals(
            SubjectColorPalette.defaultToneForDepartment("Fizyoloji"),
            SubjectColorPalette.defaultToneForDepartment("Physiology"),
        )
        assertEquals(0xFFF6C978L, SubjectColorPalette.defaultArgbForDepartment("Anything", SlotType.EXAM))
        val customA = SubjectColorPalette.defaultToneForDepartment("Özel Seçmeli Ders 1")
        val customB = SubjectColorPalette.defaultToneForDepartment("Özel Seçmeli Ders 1")
        val customOther = SubjectColorPalette.defaultToneForDepartment("Bambaşka Bölüm")
        assertEquals(customA, customB)
        assertTrue((customA.darkInk and 0xFF000000L) == 0xFF000000L)
        assertTrue((customA.lightInk and 0xFF000000L) == 0xFF000000L)
        assertNotEquals(customA, customOther)
    }

    @Test
    fun resolveArgbRejectsTransparentOverride() {
        assertEquals(
            0xFFA2D5B3L,
            SubjectColorPalette.resolveArgb(0x00A2D5B3L, "Tıbbi Biyokimya"),
        )
        val resolved = SubjectColorPalette.resolveTone(0xFF123456L, "Tıbbi Biyokimya")
        assertTrue((resolved.darkInk and 0xFF000000L) == 0xFF000000L)
        assertTrue((resolved.lightInk and 0xFF000000L) == 0xFF000000L)
    }

    @Test
    fun everySwatchAndDepartmentPassesContrastOnStaticAndDynamicNeutralSubstrates() {
        val knownDepts = listOf(
            "Tıbbi Genetik", "Fizyoloji", "Tıbbi Biyokimya", "Biyofizik",
            "Anatomi", "Histoloji ve Embriyoloji", "Tıbbi Biyoloji",
            "Tıbbi Mikrobiyoloji", "Tıbbi Patoloji", "Tıbbi Farmakoloji",
            "Halk Sağlığı", "Biyoistatistik", "Aile Hekimliği",
            "Tıp Eğitimi", "Davranış Bilimleri", "Tıp Tarihi ve Deontoloji",
            "Tıbbi Etik", "Kardiyoloji", "Nöroloji", "Acil Tıp",
            "Kurul Sonu Sınavı", "Bağımsız Çalışma Saati",
        )
        val tonesToCheck = SubjectColorPalette.SWATCH_TONES +
            knownDepts.map { SubjectColorPalette.defaultToneForDepartment(it) }

        for (tone in tonesToCheck.distinct()) {
            val darkStaticBg = SubjectColorPalette.blendArgb(0xFF19191DL, tone.darkInk, 0.17)
            val darkDynamicBg = SubjectColorPalette.blendArgb(0xFF18181BL, tone.darkInk, 0.17)
            val lightBg = SubjectColorPalette.blendArgb(0xFFFFFFFFL, tone.lightInk, 0.14)

            assertTrue(SubjectColorPalette.contrastRatio(tone.darkInk, darkStaticBg) >= 7.0)
            assertTrue(SubjectColorPalette.contrastRatio(tone.darkInk, darkDynamicBg) >= 7.0)
            assertTrue(SubjectColorPalette.contrastRatio(0xFFE0DAD1L, darkStaticBg) >= 7.0)
            assertTrue(SubjectColorPalette.contrastRatio(0xFFE0DAD1L, darkDynamicBg) >= 7.0)
            assertTrue(SubjectColorPalette.contrastRatio(0xFF141416L, tone.darkInk) >= 4.5)

            assertTrue(SubjectColorPalette.contrastRatio(tone.lightInk, lightBg) >= 7.0)
            assertTrue(SubjectColorPalette.contrastRatio(0xFF3B342EL, lightBg) >= 7.0)
            assertTrue(SubjectColorPalette.contrastRatio(0xFFFFFFFFL, tone.lightInk) >= 4.5)
        }

        // Verify richer terracotta light primary achieves WCAG AA >= 4.5 with #FFFFFF onPrimary
        assertTrue(SubjectColorPalette.contrastRatio(0xFFFFFFFFL, 0xFFBD4B33L) >= 4.5)
    }

    @Test
    fun mapsMedicalDepartmentsToExpectedSubjectIcons() {
        assertEquals(SubjectIconType.DNA, SubjectIconMatcher.resolve("Tıbbi Genetik"))
        assertEquals(SubjectIconType.FLASK, SubjectIconMatcher.resolve("Tıbbi Biyokimya"))
        assertEquals(SubjectIconType.HEART, SubjectIconMatcher.resolve("Fizyoloji"))
        assertEquals(SubjectIconType.BONE, SubjectIconMatcher.resolve("Anatomi"))
        assertEquals(SubjectIconType.WAVE, SubjectIconMatcher.resolve("Biyofizik"))
        assertEquals(SubjectIconType.MICROSCOPE, SubjectIconMatcher.resolve("Histoloji ve Embriyoloji"))
        assertEquals(SubjectIconType.STETHOSCOPE, SubjectIconMatcher.resolve("Halk Sağlığı"))
        assertEquals(SubjectIconType.CHART, SubjectIconMatcher.resolve("Biyoistatistik"))
        assertEquals(SubjectIconType.EXAM, SubjectIconMatcher.resolve("Any", SlotType.EXAM))
        assertEquals(SubjectIconType.SUN, SubjectIconMatcher.resolve("Bayram", SlotType.HOLIDAY))
        assertEquals(SubjectIconType.BOOK, SubjectIconMatcher.resolve("Bağımsız Çalışma Saati", SlotType.INDEPENDENT_STUDY))
    }
}
