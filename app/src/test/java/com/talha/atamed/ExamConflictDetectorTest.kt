package com.talha.atamed

import com.talha.atamed.data.parser.ExamConflictDetector
import com.talha.atamed.domain.ExamKind
import org.junit.Assert.assertEquals
import org.junit.Test

class ExamConflictDetectorTest {
    @Test
    fun yokIdentitySeparatesHistoryFromTurkishLanguageAndIiFromI() {
        assertEquals(
            "HISTORY" to "I_MID",
            ExamConflictDetector.classifyYokIdentity("Atatürk's Principles and History of Turkish Revolution I (Midterm exam-I)"),
        )
        assertEquals(
            "HISTORY" to "II_MID",
            ExamConflictDetector.classifyYokIdentity("History of Atatürk's Revolution (Midterm exam-II)"),
        )
        assertEquals(
            "TURKISH_LANG" to "I_MID",
            ExamConflictDetector.classifyYokIdentity("Turkish Language (Midterm exam-I)"),
        )
        assertEquals(
            "FOREIGN_LANG" to "II_MID",
            ExamConflictDetector.classifyYokIdentity("Yabancı Dil - II (II. Vize Sınavı)"),
        )
        assertEquals(
            "FOREIGN_LANG" to "EXEMPTION",
            ExamConflictDetector.classifyYokIdentity("Yabancı Dil Muafiyet Sınavı"),
        )
        assertEquals(ExamKind.PRACTICAL, ExamConflictDetector.classifyExamKind("Kurul Sonu Sınavı-Pratik"))
        assertEquals(ExamKind.THEORETIC, ExamConflictDetector.classifyExamKind("End Comitee Exam-Theoric"))
        assertEquals("butunleme_sinavi_teorik", ExamConflictDetector.makeSlug("Bütünleme Sınavı-Teorik"))
    }
}
