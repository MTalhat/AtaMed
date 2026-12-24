# AtaMed UI Design Skill & Token Specification

This document locks the **Structured – Daily Planner** warm editorial + Material 3 design system, strict Material You isolation rules, and lightweight Android ergonomics for **AtaMed** (`com.talha.atamed`).

---

## 1. Static Warm Editorial Palette (`ui/theme/Color.kt`)

| Role | Light (`#FAF8F5`) | Dark (`#111113`) |
| --- | --- | --- |
| `background` | `#FAF8F5` | `#111113` |
| `surfaceContainerLowest` | `#FFFFFF` | `#0B0B0D` |
| `surfaceContainerLow` | `#FFFFFF` (`#ECE7DF` hairline) | `#19191D` |
| `surfaceContainer` | `#F3EFE8` | `#202025` |
| `surfaceContainerHigh` | `#EAE4DA` | `#28282F` |
| `surfaceContainerHighest` | `#E0D9CD` | `#32323A` |
| `outlineVariant` | `#E5DFD5` | `#2C2C34` |
| `primary` / `onPrimary` | `#BD4B33` / `#FFFFFF` | `#F08870` / `#26100A` |
| `primaryContainer` / `onPrimaryContainer` | `#FBE4DE` / `#3D160E` | `#4A251D` / `#FCDDD5` |
| `onSurface` / `onSurfaceVariant` / `textMuted` | `#1F1C19` / `#3B342E` / `#595149` | `#F4F1EC` / `#E0DAD1` / `#AFA69B` |

---

## 2. Strict Material You Mode Isolation (`Theme.kt`)

When `useDynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S`:
1. App chrome (`background`, `TopAppBar`, `NavigationBar`, `WeekStripBar`, `SettingsScreen`, `BlockEditSheet`, segmented controls, buttons) reads `dynamicDarkColorScheme` / `dynamicLightColorScheme`.
2. `SubjectColorPalette`, custom swatches, and `36dp` squircle node icons never read `colorScheme.primary/secondary/tertiary`.
3. Lecture card tonal washes (`0.14f` Light / `0.17f` Dark; active `0.19f` / `0.23f`) composite onto a **hue-neutral anchor** (`#18181B` Dark / `#FFFFFF` Light) instead of wallpaper-tinted `surfaceContainerLow`, preventing muddy cards over warm/amber wallpapers.
4. Lecture cards draw a crisp **`1dp` `departmentColor.copy(alpha = 0.30f)`** hairline border under dynamic mode for clean separation.
5. Lecture card text reads hue-neutral `LessonTextPrimary` / `LessonTextSecondary` / `LessonTextMuted` tokens.
6. Only 7 core tokens animate at theme root (`tween(180ms)`). `AlarmRingActivity` remains locked to static dark mode.

---

## 3. 12-Color Botanical Palette & Subject Icons

- 12 harmonized tones (`Sage Green`, `Terracotta Coral`, `Periwinkle Blue`, `Warm Amber`, `Dusty Rose`, `Seafoam Teal`, `Soft Lavender`, `Ochre Gold`, `Slate Cyan`, `Warm Peach`, `Muted Plum`, `Olive Moss`) + non-swatch `Warm Slate` for holidays / independent study.
- Verified `>= 7.0:1` text/ink contrast across static and neutral-dynamic substrates and `>= 4.5:1` icon contrast inside `36dp` squircle nodes in `SubjectColorPaletteTest`.
- 10 tiny XML vector subject icons (`ic_subj_*.xml`, plus reused `ic_tab_exams.xml`) resolved via pure `SubjectIconMatcher`.

---

## 4. Structured Timeline, Cards & Navigation

- **Timeline Rail (`LessonCard.kt`):** Clean `44dp` rail containing only the `36dp × 36dp` (`11dp` radius) colored squircle icon node on a continuous `2dp` vertical track (no duplicate timestamps in the rail). Gaps render a dashed `2dp` track + compact `"60 dk ara"` pill.
- **Cards (`18dp` radius, `14dp` padding, `10dp` gap):** 3-tier hierarchy — (1) `08:10 – 09:00 · 1 sa` + subtle type pill on left, trailing `Devamsızlık` badge + `48dp` bell on right; (2) `15.5sp` SemiBold hero title; (3) instructor + compact rounded room chip.
- **`TopStatusHeader.kt`:** Editorial split date (`24 Aralık` Bold + `Perşembe` Normal) + compact pill badge for `4. Kurul · Pratik 21g` on `Günlük`; 2-pill contextual summary bar on `Sınavlar` (`"Sıradaki: Pratik · 21g"`).
- **`WeekStripBar.kt`:** `14dp` rounded vertical pills, `spring(dampingRatio = 0.82f, stiffness = 450f)` scale transition, `4dp` scheduled/exam/today dot indicator.
- **`WeeklyScreen.kt`:** Strictly tap-only expand/collapse (zero scroll-spy or auto-scroll), `LaunchedEffect(state.selectedDate) { collapsedDate = null }`, `18dp` cards with `24dp` squircle micro-icons.
- **Guardrails:** 100% offline (zero `INTERNET` permission), zero new third-party dependencies, R8 APK ~2.0–2.3 MB, Room v1 & `.xlsx` parser & `setAlarmClock()` untouched, 21-day `DayStateCache` + `BlockEditSheet` nested-scroll guard + atomic save preserved.
