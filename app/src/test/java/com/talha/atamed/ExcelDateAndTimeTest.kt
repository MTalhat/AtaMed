package com.talha.atamed

import com.talha.atamed.data.parser.ExcelDateUtils
import com.talha.atamed.data.parser.SharedStrings
import org.junit.Assert.assertEquals
import org.junit.Test
import org.kxml2.io.KXmlParser
import org.xmlpull.v1.XmlPullParser
import java.io.ByteArrayInputStream

class ExcelDateAndTimeTest {
    @Test
    fun excelSerialRoundsFloatToAvoidPreviousDayTruncation() {
        // 46380 in 1900 system == 2026-12-24; .9999999 must round to 2026-12-25,
        // and 46379.9999999 must round to 2026-12-24 (NOT truncate to 2026-12-23!).
        assertEquals("2026-12-24", ExcelDateUtils.excelSerialToIsoDate(46380.0))
        assertEquals("2026-12-24", ExcelDateUtils.excelSerialToIsoDate(46379.9999999))
        assertEquals("2026-12-24", ExcelDateUtils.excelSerialToIsoDate(46380.0000001))
        assertEquals("2026-12-24", ExcelDateUtils.parseExcelDate("46379.9999999"))
        assertEquals("2026-12-24", ExcelDateUtils.parseExcelDate("2026-12-24T00:00:00"))
    }

    @Test
    fun date1904EpochConversionWorks() {
        assertEquals("1904-01-01", ExcelDateUtils.excelSerialToIsoDate(0.0, isDate1904 = true))
        assertEquals("1904-01-11", ExcelDateUtils.excelSerialToIsoDate(10.0, isDate1904 = true))
    }

    @Test
    fun columnRefToIndexHandlesSingleAndMultiLetterRefs() {
        assertEquals(0, ExcelDateUtils.columnRefToIndex("A1"))
        assertEquals(4, ExcelDateUtils.columnRefToIndex("E12"))
        assertEquals(12, ExcelDateUtils.columnRefToIndex("M13920"))
        assertEquals(26, ExcelDateUtils.columnRefToIndex("AA1"))
    }

    @Test
    fun sharedStringsSkipsPhoneticRunsAndConcatenatesRichRuns() {
        val xml = """
            <?xml version="1.0" encoding="UTF-8"?>
            <sst xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main" count="2" uniqueCount="2">
              <si><t>Fizyoloji</t></si>
              <si>
                <r><t>Tıbbi </t></r>
                <r><t>Genetik</t></r>
                <rPh sb="0" eb="5"><t>SHOULD_SKIP</t></rPh>
              </si>
            </sst>
        """.trimIndent()
        val parsed = SharedStrings.parse(
            ByteArrayInputStream(xml.toByteArray(Charsets.UTF_8)),
            parserFactory = { KXmlParser() },
        )
        assertEquals(listOf("Fizyoloji", "Tıbbi Genetik"), parsed)
    }

    @Test
    fun inlineStringReadsNestedRunsAndSkipsPhoneticText() {
        val xml = """<is><r><t>Hello </t></r><r><t>World</t></r><rPh><t>SKIP_ME</t></rPh></is>"""
        val parser = KXmlParser()
        parser.setFeature(XmlPullParser.FEATURE_PROCESS_NAMESPACES, false)
        parser.setInput(ByteArrayInputStream(xml.toByteArray(Charsets.UTF_8)), "UTF-8")
        parser.nextTag()
        assertEquals("Hello World", SharedStrings.readInlineString(parser))
    }
}
