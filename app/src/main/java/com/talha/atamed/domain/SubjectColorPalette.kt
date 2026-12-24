package com.talha.atamed.domain

import kotlin.math.abs

/**
 * Paired dual-polarity botanical/pastel tone verified for >= 7.0:1 WCAG contrast on:
 * - darkInk: luminous warm pastel on #19191D static & #18181B dynamic neutral card + 17% tint
 * - lightInk: deep editorial tone on #FFFFFF card + 14% tint
 * And >= 9.0:1 icon contrast inside the 36dp squircle node (#141416 dark / #FFFFFF light).
 */
data class SubjectTone(
    val darkInk: Long,
    val lightInk: Long,
) {
    fun inkFor(isDark: Boolean): Long = if (isDark) darkInk else lightInk
}

/**
 * Pure Kotlin 12-color harmonized editorial palette and safe ARGB/hex parser.
 * Zero Android dependencies and strictly isolated from Material You wallpaper palettes.
 */
object SubjectColorPalette {
    private val SAGE_GREEN = SubjectTone(0xFFA2D5B3L, 0xFF1E4D36L)
    private val TERRACOTTA_CORAL = SubjectTone(0xFFF8B9A9L, 0xFF7F2B1AL)
    private val PERIWINKLE_BLUE = SubjectTone(0xFFBDCFFAL, 0xFF233B7AL)
    private val WARM_AMBER = SubjectTone(0xFFF6C978L, 0xFF6C3E08L)
    private val DUSTY_ROSE = SubjectTone(0xFFF6BCCBL, 0xFF7A203AL)
    private val SEAFOAM_TEAL = SubjectTone(0xFF87D9CEL, 0xFF0E4D49L)
    private val SOFT_LAVENDER = SubjectTone(0xFFD3C4F8L, 0xFF442D82L)
    private val OCHRE_GOLD = SubjectTone(0xFFEBD07AL, 0xFF5C4309L)
    private val SLATE_CYAN = SubjectTone(0xFF93D3E6L, 0xFF14495CL)
    private val WARM_PEACH = SubjectTone(0xFFF8C3A4L, 0xFF7A3211L)
    private val MUTED_PLUM = SubjectTone(0xFFE5BDE7L, 0xFF5F2266L)
    private val OLIVE_MOSS = SubjectTone(0xFFC6D48AL, 0xFF3B4A10L)

    // Non-swatch neutral tone for holidays & independent study
    private val NEUTRAL_TONE = SubjectTone(0xFFD1CBC2L, 0xFF45403AL)
    private val EXAM_TONE = WARM_AMBER

    val SWATCH_TONES: List<SubjectTone> = listOf(
        SAGE_GREEN,
        TERRACOTTA_CORAL,
        PERIWINKLE_BLUE,
        WARM_AMBER,
        DUSTY_ROSE,
        SEAFOAM_TEAL,
        SOFT_LAVENDER,
        OCHRE_GOLD,
        SLATE_CYAN,
        WARM_PEACH,
        MUTED_PLUM,
        OLIVE_MOSS,
    )

    // Exposed for swatch pickers & legacy callers (stores darkInk identifier key)
    val SWATCHES: List<Long> = SWATCH_TONES.map { it.darkInk }

    private val KNOWN_DEPARTMENT_TONES: Map<String, SubjectTone> = mapOf(
        "anatomi" to PERIWINKLE_BLUE,
        "anatomy" to PERIWINKLE_BLUE,
        "fizyoloji" to TERRACOTTA_CORAL,
        "physiology" to TERRACOTTA_CORAL,
        "tıbbi biyokimya" to SAGE_GREEN,
        "medical biochemistry" to SAGE_GREEN,
        "biyofizik" to OLIVE_MOSS,
        "biophysics" to OLIVE_MOSS,
        "tıbbi genetik" to DUSTY_ROSE,
        "medical genetics" to DUSTY_ROSE,
        "histoloji ve embriyoloji" to SOFT_LAVENDER,
        "histology and embryology" to SOFT_LAVENDER,
        "tıbbi biyoloji" to MUTED_PLUM,
        "medical biology" to MUTED_PLUM,
        "tıbbi mikrobiyoloji" to SLATE_CYAN,
        "medical microbiology" to SLATE_CYAN,
        "tıbbi patoloji" to WARM_PEACH,
        "medical pathology" to WARM_PEACH,
        "tıbbi farmakoloji" to SEAFOAM_TEAL,
        "medical pharmacology" to SEAFOAM_TEAL,
        "halk sağlığı" to SAGE_GREEN,
        "public health" to SAGE_GREEN,
        "biyoistatistik" to SLATE_CYAN,
        "biostatistics" to SLATE_CYAN,
        "aile hekimliği" to SOFT_LAVENDER,
        "family medicine" to SOFT_LAVENDER,
        "tıp eğitimi" to PERIWINKLE_BLUE,
        "medical education" to PERIWINKLE_BLUE,
        "davranış bilimleri" to DUSTY_ROSE,
        "behavioral sciences" to DUSTY_ROSE,
        "tıp tarihi ve deontoloji" to OCHRE_GOLD,
        "medical history and deontology" to OCHRE_GOLD,
        "tıbbi etik" to OCHRE_GOLD,
        "medical ethics" to OCHRE_GOLD,
        "kardiyoloji" to TERRACOTTA_CORAL,
        "cardiology" to TERRACOTTA_CORAL,
        "nöroloji" to MUTED_PLUM,
        "neurology" to MUTED_PLUM,
        "acil tıp" to WARM_AMBER,
        "emergency medicine" to WARM_AMBER,
        "iç hastalıkları" to WARM_PEACH,
        "internal medicine" to WARM_PEACH,
        "üroloji" to SEAFOAM_TEAL,
        "urology" to SEAFOAM_TEAL,
        "ortopedi ve travmatoloji" to OLIVE_MOSS,
        "orthopedics and traumatology" to OLIVE_MOSS,
        "psikiyatri" to MUTED_PLUM,
        "psychiatry" to MUTED_PLUM,
        "yapay zeka" to SLATE_CYAN,
        "artificial intelligence" to SLATE_CYAN,
        "kurul sonu sınavı" to EXAM_TONE,
        "end comitee exam" to EXAM_TONE,
        "bağımsız çalışma saati" to NEUTRAL_TONE,
        "independent working hour" to NEUTRAL_TONE,
    )

    fun defaultToneForDepartment(department: String, slotType: SlotType = SlotType.OTHER): SubjectTone {
        if (slotType == SlotType.EXAM) return EXAM_TONE
        if (slotType == SlotType.HOLIDAY || slotType == SlotType.INDEPENDENT_STUDY) return NEUTRAL_TONE

        val key = SlotKeyFactory.keyLower(department)
        KNOWN_DEPARTMENT_TONES[key]?.let { return it }

        // Deterministic dual-polarity botanical HSL fallback ensuring >= 7.0:1 in both modes
        val hash = key.fold(17) { acc, c -> acc * 31 + c.code }
        val hue = (abs(hash) % 360).toFloat()
        return SubjectTone(
            darkInk = liftForDarkContrast(hslToArgb(hue, 0.58f, 0.78f)),
            lightInk = darkenForLightContrast(hslToArgb(hue, 0.56f, 0.25f)),
        )
    }

    fun resolveTone(
        overrideArgb: Long?,
        department: String,
        slotType: SlotType = SlotType.OTHER,
    ): SubjectTone {
        val candidate = overrideArgb
        if (candidate == null || (candidate and 0xFF000000L) == 0L) {
            return defaultToneForDepartment(department, slotType)
        }
        SWATCH_TONES.firstOrNull { it.darkInk == candidate || it.lightInk == candidate }?.let { return it }
        return SubjectTone(
            darkInk = liftForDarkContrast(candidate),
            lightInk = darkenForLightContrast(candidate),
        )
    }

    fun defaultArgbForDepartment(department: String, slotType: SlotType = SlotType.OTHER): Long =
        defaultToneForDepartment(department, slotType).darkInk

    fun resolveArgb(overrideArgb: Long?, department: String, slotType: SlotType = SlotType.OTHER): Long =
        resolveTone(overrideArgb, department, slotType).darkInk

    fun parseHexArgbSafe(rawHex: String?, fallbackArgb: Long): Long {
        if (rawHex.isNullOrBlank()) return fallbackArgb
        val cleaned = rawHex.trim().removePrefix("#")
        return when (cleaned.length) {
            6 -> cleaned.toLongOrNull(16)?.let { 0xFF000000L or it } ?: fallbackArgb
            8 -> cleaned.toLongOrNull(16)?.takeIf { (it and 0xFF000000L) != 0L } ?: fallbackArgb
            else -> fallbackArgb
        }
    }

    private fun relativeLuminance(argb: Long): Double {
        fun ch(v: Long): Double {
            val s = v / 255.0
            return if (s <= 0.03928) s / 12.92 else Math.pow((s + 0.055) / 1.055, 2.4)
        }
        val r = (argb shr 16) and 0xFF
        val g = (argb shr 8) and 0xFF
        val b = argb and 0xFF
        return 0.2126 * ch(r) + 0.7152 * ch(g) + 0.0722 * ch(b)
    }

    fun contrastRatio(fgArgb: Long, bgArgb: Long): Double {
        val l1 = relativeLuminance(fgArgb)
        val l2 = relativeLuminance(bgArgb)
        return (maxOf(l1, l2) + 0.05) / (minOf(l1, l2) + 0.05)
    }

    fun blendArgb(baseArgb: Long, tintArgb: Long, alpha: Double): Long {
        val br = (baseArgb shr 16) and 0xFF
        val bg = (baseArgb shr 8) and 0xFF
        val bb = baseArgb and 0xFF
        val tr = (tintArgb shr 16) and 0xFF
        val tg = (tintArgb shr 8) and 0xFF
        val tb = tintArgb and 0xFF
        val r = (br * (1 - alpha) + tr * alpha).toLong().coerceIn(0, 255)
        val g = (bg * (1 - alpha) + tg * alpha).toLong().coerceIn(0, 255)
        val b = (bb * (1 - alpha) + tb * alpha).toLong().coerceIn(0, 255)
        return (0xFFL shl 24) or (r shl 16) or (g shl 8) or b
    }

    private fun liftForDarkContrast(argb: Long, target: Double = 7.2): Long {
        var r = ((argb shr 16) and 0xFF).toInt()
        var g = ((argb shr 8) and 0xFF).toInt()
        var b = (argb and 0xFF).toInt()
        repeat(90) {
            val cur = (0xFFL shl 24) or (r.toLong() shl 16) or (g.toLong() shl 8) or b.toLong()
            val bg = blendArgb(0xFF19191DL, cur, 0.17)
            if (contrastRatio(cur, bg) >= target) return cur
            r = (r + 3).coerceAtMost(255)
            g = (g + 3).coerceAtMost(255)
            b = (b + 3).coerceAtMost(255)
        }
        return (0xFFL shl 24) or (r.toLong() shl 16) or (g.toLong() shl 8) or b.toLong()
    }

    private fun darkenForLightContrast(argb: Long, target: Double = 7.2): Long {
        var r = ((argb shr 16) and 0xFF).toInt()
        var g = ((argb shr 8) and 0xFF).toInt()
        var b = (argb and 0xFF).toInt()
        repeat(90) {
            val cur = (0xFFL shl 24) or (r.toLong() shl 16) or (g.toLong() shl 8) or b.toLong()
            val bg = blendArgb(0xFFFFFFFFL, cur, 0.14)
            if (contrastRatio(cur, bg) >= target) return cur
            r = (r - 3).coerceAtLeast(0)
            g = (g - 3).coerceAtLeast(0)
            b = (b - 3).coerceAtLeast(0)
        }
        return (0xFFL shl 24) or (r.toLong() shl 16) or (g.toLong() shl 8) or b.toLong()
    }

    private fun hslToArgb(h: Float, s: Float, l: Float): Long {
        val c = (1f - abs(2f * l - 1f)) * s
        val x = c * (1f - abs((h / 60f) % 2f - 1f))
        val m = l - c / 2f
        val (r1, g1, b1) = when {
            h < 60f -> Triple(c, x, 0f)
            h < 120f -> Triple(x, c, 0f)
            h < 180f -> Triple(0f, c, x)
            h < 240f -> Triple(0f, x, c)
            h < 300f -> Triple(x, 0f, c)
            else -> Triple(c, 0f, x)
        }
        val r = ((r1 + m) * 255f).toInt().coerceIn(0, 255)
        val g = ((g1 + m) * 255f).toInt().coerceIn(0, 255)
        val b = ((b1 + m) * 255f).toInt().coerceIn(0, 255)
        return (0xFFL shl 24) or (r.toLong() shl 16) or (g.toLong() shl 8) or b.toLong()
    }
}
