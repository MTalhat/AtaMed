package com.talha.atamed

import com.talha.atamed.ui.LocaleHelper
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class LocaleAutoResolutionTest {
    @Test
    fun autoResolvesByClassSuffixRegardlessOfSystemLocale() {
        assertEquals("tr", LocaleHelper.resolveEffectiveTag("", "1TR"))
        assertEquals("tr", LocaleHelper.resolveEffectiveTag("", "2TR"))
        assertEquals("tr", LocaleHelper.resolveEffectiveTag("", "3TR"))
        assertEquals("en", LocaleHelper.resolveEffectiveTag("", "1EN"))
        assertEquals("en", LocaleHelper.resolveEffectiveTag("", "2EN"))
        assertEquals("en", LocaleHelper.resolveEffectiveTag("", "3EN"))
        assertNull(LocaleHelper.resolveEffectiveTag("", ""))
    }

    @Test
    fun manualOverrideAlwaysWinsOverClassSuffix() {
        assertEquals("en", LocaleHelper.resolveEffectiveTag("en", "1TR"))
        assertEquals("tr", LocaleHelper.resolveEffectiveTag("tr", "2EN"))
    }
}
