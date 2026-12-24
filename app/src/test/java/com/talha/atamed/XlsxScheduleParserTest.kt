package com.talha.atamed

import com.talha.atamed.data.model.ScheduleBundle
import com.talha.atamed.data.parser.XlsxScheduleParser
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.kxml2.io.KXmlParser
import java.io.File
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

class XlsxScheduleParserTest {
    private val json = Json { ignoreUnknownKeys = true }

    @Test
    fun realWorkbookMatchesBundledDefaultScheduleJsonExactly() {
        val fixture = File("../tools/fixtures/2026-2027-atauni-tip.xlsx")
        val bundledFile = File("src/main/assets/default_schedule.json")
        assertTrue("Fixture xlsx missing at ${fixture.absolutePath}", fixture.exists())
        assertTrue("Bundled JSON missing at ${bundledFile.absolutePath}", bundledFile.exists())

        val expected = json.decodeFromString<ScheduleBundle>(bundledFile.readText(Charsets.UTF_8))
        val actual = XlsxScheduleParser(pullParserFactory = { KXmlParser() }).parse(fixture)

        assertEquals(expected.schemaVersion, actual.schemaVersion)
        assertEquals("2026-2027", actual.academicYear)
        assertEquals(expected.academicYear, actual.academicYear)
        assertEquals(expected.sourceSha256, actual.sourceSha256)
        assertEquals(expected.classes, actual.classes)
        assertEquals(expected.committees, actual.committees)
        assertEquals(expected.slots.size, actual.slots.size)
        assertEquals(expected.slots, actual.slots)
        assertEquals(expected.exams.size, actual.exams.size)
        assertEquals(expected.exams, actual.exams)
        assertEquals(expected.conflicts.size, actual.conflicts.size)
        assertEquals(expected.conflicts, actual.conflicts)
        assertTrue(actual.generatedAt.isNotBlank())
    }

    @Test
    fun headerResolutionHandlesReorderedColumnsInlineStringsAndDynamicAcademicYear() {
        val tempXlsx = File.createTempFile("atamed_reordered_", ".xlsx")
        try {
            writeMinimalReorderedXlsx(tempXlsx)
            val bundle = XlsxScheduleParser(pullParserFactory = { KXmlParser() }).parse(tempXlsx)

            // Academic year derived strictly from parsed slot dates (2028-2029), never hardcoded!
            assertEquals("2028-2029", bundle.academicYear)
            assertEquals(1, bundle.slots.size)
            val s = bundle.slots.single()
            assertEquals("1TR", s.classCode)
            assertEquals("2028-10-05", s.date)
            assertEquals("2029-02-01", bundle.exams.single().date)
            assertEquals("Fizyoloji", s.department)
            assertEquals("Hücre", s.topic)
            assertEquals("Amfi 1", s.room)
            assertEquals(490, s.startMinutes)
            assertEquals(540, s.endMinutes)
            assertEquals("THEORETIC", s.slotType)
            assertEquals("Hücre 1", bundle.committees.single().title)
        } finally {
            tempXlsx.delete()
        }
    }

    private fun writeMinimalReorderedXlsx(target: File) {
        ZipOutputStream(target.outputStream()).use { zos ->
            fun put(path: String, content: String) {
                zos.putNextEntry(ZipEntry(path))
                zos.write(content.toByteArray(Charsets.UTF_8))
                zos.closeEntry()
            }
            put(
                "xl/workbook.xml",
                """
                <workbook xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships">
                  <workbookPr date1904="0"/>
                  <sheets>
                    <sheet name="Program_2028" sheetId="1" r:id="rId1"/>
                    <sheet name="Exams_Custom" sheetId="2" r:id="rId2"/>
                    <sheet name="Comm_Custom" sheetId="3" r:id="rId3"/>
                  </sheets>
                </workbook>
                """.trimIndent(),
            )
            put(
                "xl/_rels/workbook.xml.rels",
                """
                <Relationships>
                  <Relationship Id="rId1" Target="worksheets/sheet1.xml"/>
                  <Relationship Id="rId2" Target="/xl/worksheets/sheet2.xml"/>
                  <Relationship Id="rId3" Target="worksheets/sheet3.xml"/>
                </Relationships>
                """.trimIndent(),
            )
            // Reordered columns: A=Bölüm, B=Saat, C=Sınıf, D=Tarih, E=Kurul, F=Konu, G=Yer, H=Tür
            // Uses inlineStr with <rPh> phonetic text that must be stripped.
            put(
                "xl/worksheets/sheet1.xml",
                """
                <worksheet>
                  <sheetData>
                    <row r="1">
                      <c r="A1" t="inlineStr"><is><t>Bölüm</t></is></c>
                      <c r="B1" t="inlineStr"><is><t>Saat</t></is></c>
                      <c r="C1" t="inlineStr"><is><t>Sınıf</t></is></c>
                      <c r="D1" t="inlineStr"><is><t>Tarih</t></is></c>
                      <c r="E1" t="inlineStr"><is><t>Kurul</t></is></c>
                      <c r="F1" t="inlineStr"><is><t>Konu</t></is></c>
                      <c r="G1" t="inlineStr"><is><t>Yer</t></is></c>
                      <c r="H1" t="inlineStr"><is><t>Tür</t></is></c>
                    </row>
                    <row r="2">
                      <c r="A2" t="inlineStr"><is><t>Fizyoloji</t><rPh><t>SKIP</t></rPh></is></c>
                      <c r="B2" t="inlineStr"><is><t>08.10-09.00</t></is></c>
                      <c r="C2" t="inlineStr"><is><t>1TR</t></is></c>
                      <c r="D2"><v>47031</v></c>
                      <c r="E2"><v>1</v></c>
                      <c r="F2" t="inlineStr"><is><t>Hücre</t></is></c>
                      <c r="G2" t="inlineStr"><is><t>Amfi 1</t></is></c>
                      <c r="H2" t="inlineStr"><is><t>T</t></is></c>
                    </row>
                    <row r="3">
                      <c r="C3" t="inlineStr"><is><t>1TR</t></is></c>
                      <c r="D3" t="inlineStr"><is><t>2029-02-01</t></is></c>
                    </row>
                  </sheetData>
                </worksheet>
                """.trimIndent(),
            )
            // 47031 = 2028-10-05; 47150 = 2029-02-01
            put(
                "xl/worksheets/sheet2.xml",
                """
                <worksheet>
                  <sheetData>
                    <row r="1">
                      <c r="A1" t="inlineStr"><is><t>Sınıf-Class</t></is></c>
                      <c r="B1" t="inlineStr"><is><t>Kurul</t></is></c>
                      <c r="C1" t="inlineStr"><is><t>Sınav</t></is></c>
                      <c r="D1" t="inlineStr"><is><t>Tarih-Date</t></is></c>
                      <c r="E1" t="inlineStr"><is><t>Saat-Hour</t></is></c>
                      <c r="F1" t="inlineStr"><is><t>Yer-Place</t></is></c>
                    </row>
                    <row r="2">
                      <c r="A2" t="inlineStr"><is><t>1TR</t></is></c>
                      <c r="B2"><v>1</v></c>
                      <c r="C2" t="inlineStr"><is><t>Kurul Sonu Sınavı-Teorik</t></is></c>
                      <c r="D2" t="inlineStr"><is><t>2029-02-01</t></is></c>
                      <c r="E2" t="inlineStr"><is><t>09.30-12.00</t></is></c>
                      <c r="F2" t="inlineStr"><is><t>Amfi 1</t></is></c>
                    </row>
                  </sheetData>
                </worksheet>
                """.trimIndent(),
            )
            put(
                "xl/worksheets/sheet3.xml",
                """
                <worksheet>
                  <sheetData>
                    <row r="1">
                      <c r="A1" t="inlineStr"><is><t>Sınıf</t></is></c>
                      <c r="B1" t="inlineStr"><is><t>Kurul</t></is></c>
                      <c r="C1" t="inlineStr"><is><t>Kurul Adı</t></is></c>
                      <c r="D1" t="inlineStr"><is><t>Pratik (Saat)</t></is></c>
                      <c r="E1" t="inlineStr"><is><t>Teorik (Saat)</t></is></c>
                      <c r="F1" t="inlineStr"><is><t>Toplam</t></is></c>
                      <c r="G1" t="inlineStr"><is><t>AKTS</t></is></c>
                      <c r="H1" t="inlineStr"><is><t>% 20</t></is></c>
                    </row>
                    <row r="2">
                      <c r="A2" t="inlineStr"><is><t>TIP101</t></is></c>
                      <c r="B2"><v>1</v></c>
                      <c r="C2" t="inlineStr"><is><t>Hücre 1</t></is></c>
                      <c r="D2"><v>10</v></c>
                      <c r="E2"><v>50</v></c>
                      <c r="F2"><v>60</v></c>
                      <c r="G2"><v>5</v></c>
                      <c r="H2"><v>10</v></c>
                    </row>
                  </sheetData>
                </worksheet>
                """.trimIndent(),
            )
        }
    }
}
