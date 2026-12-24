package com.talha.atamed.domain

/**
 * Pure Kotlin subject icon category mapped to lightweight XML vector drawables in UI.
 */
enum class SubjectIconType {
    DNA,
    FLASK,
    HEART,
    BONE,
    WAVE,
    MICROSCOPE,
    STETHOSCOPE,
    CHART,
    EXAM,
    SUN,
    BOOK,
}

object SubjectIconMatcher {
    fun resolve(department: String, slotType: SlotType = SlotType.OTHER): SubjectIconType {
        if (slotType == SlotType.EXAM) return SubjectIconType.EXAM
        if (slotType == SlotType.HOLIDAY) return SubjectIconType.SUN
        if (slotType == SlotType.INDEPENDENT_STUDY) return SubjectIconType.BOOK

        val key = SlotKeyFactory.keyLower(department)
        return when {
            "sınav" in key || "exam" in key || "vize" in key || "final" in key || "bütünleme" in key ->
                SubjectIconType.EXAM
            "bayram" in key || "tatil" in key || "holiday" in key || "feast" in key || "republic" in key || "new year" in key ->
                SubjectIconType.SUN
            "genetik" in key || "genetics" in key || "tıbbi biyoloji" in key || "medical biology" in key ->
                SubjectIconType.DNA
            "biyokimya" in key || "biochemistry" in key || "farmakoloji" in key || "pharmacology" in key ||
                "nükleer" in key || "nuclear" in key || "radyasyon" in key || "radiation" in key ->
                SubjectIconType.FLASK
            "fizyoloji" in key || "physiology" in key || "kardiyoloji" in key || "cardiology" in key ||
                "göğüs" in key || "chest" in key || "iç hastalık" in key || "internal medicine" in key ->
                SubjectIconType.HEART
            "anatomi" in key || "anatomy" in key || "ortopedi" in key || "orthopedics" in key ||
                "fiziksel tıp" in key || "physical medicine" in key ->
                SubjectIconType.BONE
            "biyofizik" in key || "biophysics" in key || "nöroloji" in key || "neurology" in key ||
                "radyoloji" in key || "radiology" in key || "psikiyatri" in key || "psychiatry" in key ||
                "davranış" in key || "behavioral" in key ->
                SubjectIconType.WAVE
            "histoloji" in key || "histology" in key || "embriyoloji" in key || "mikrobiyoloji" in key ||
                "microbiology" in key || "patoloji" in key || "pathology" in key || "enfeksiyon" in key || "infectious" in key ->
                SubjectIconType.MICROSCOPE
            "biyoistatistik" in key || "biostatistics" in key || "yapay zeka" in key || "artificial intelligence" in key ||
                "bilişim" in key || "informatics" in key ->
                SubjectIconType.CHART
            "halk sağlığı" in key || "public health" in key || "aile hekim" in key || "family medicine" in key ||
                "acil" in key || "emergency" in key || "cerrahi" in key || "surgery" in key ||
                "çocuk" in key || "pediatrics" in key || "kadın" in key || "gynecology" in key ||
                "üroloji" in key || "urology" in key || "göz" in key || "eye" in key ||
                "kulak" in key || "ear nose" in key || "iletişim" in key || "communication" in key ->
                SubjectIconType.STETHOSCOPE
            else -> SubjectIconType.BOOK
        }
    }
}
