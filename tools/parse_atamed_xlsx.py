#!/usr/bin/env python3
"""Audit the Atatürk University Medical Faculty curriculum .xlsx workbook
and emit the bundled offline JSON schedule + audit summary.

All official rows are preserved verbatim. Discrepancies between sheets are
recorded explicitly in ``conflicts`` so the Android app can surface inline
warning badges without silently rewriting faculty data.
"""

from __future__ import annotations

import argparse
import hashlib
import json
import pathlib
import re
from collections import Counter, defaultdict
from datetime import date, datetime, timedelta, timezone
from typing import Any

import openpyxl

SCHEMA_VERSION = 1
CLASS_ORDER = ["1TR", "2TR", "3TR", "1EN", "2EN", "3EN"]
CLASS_CODE_MAP = {
    "TIP101": "1TR",
    "TIP201": "2TR",
    "TIP301": "3TR",
    "MED101": "1EN",
    "MED201": "2EN",
    "MED301": "3EN",
}
HOLIDAY_DEPT_KEYS = {
    "yarıyıl tatili",
    "semester holiday",
    "tıp bayramı",
    "feast of medicine",
}
CANONICAL_HOLIDAY_NAMES = {
    "cumhuriyet bayramı": "REPUBLIC_DAY",
    "day of republic": "REPUBLIC_DAY",
    "yılbaşı tatili": "NEW_YEARS_DAY",
    "new year's day": "NEW_YEARS_DAY",
    "ramazan bayramı (arefe)": "RAMADAN_EVE",
    "feast of ramadan (arefe)": "RAMADAN_EVE",
    "ramazan bayramı": "RAMADAN",
    "feast of ramadan": "RAMADAN",
    "ulusal egemenlik ve çocuk bayramı": "APR23_SOVEREIGNTY",
    "national sovereignty and children's day": "APR23_SOVEREIGNTY",
    "emek ve dayanışma günü": "LABOR_DAY",
    "labor and solidarity day": "LABOR_DAY",
    "kurban bayramı (arefe)": "SACRIFICE_EVE",
    "feast of sacrifice (arefe)": "SACRIFICE_EVE",
    "kurban bayramı": "SACRIFICE",
    "feast of sacrifice": "SACRIFICE",
}
SAAT_RE = re.compile(r"^(\d{2})[.:](\d{2})\s*-\s*(\d{2})[.:](\d{2})$")
SUBGROUP_CHILD_RE = re.compile(r"^([A-Za-z]+)\d+$")
ISTANBUL_TZ = timezone(timedelta(hours=3))


def norm(value: Any) -> str:
    if value is None:
        return ""
    if isinstance(value, float) and value.is_integer():
        return str(int(value))
    return " ".join(str(value).split()).strip()


def key_lower(value: Any) -> str:
    """Deterministic lowercase matching Kotlin's replace('\\u0130', 'i').lowercase(Locale.ROOT)."""
    return norm(value).replace("\u0130", "i").lower()


def fmt_date(value: Any) -> str:
    if isinstance(value, (datetime, date)):
        return value.strftime("%Y-%m-%d")
    s = norm(value)
    if re.match(r"^\d{4}-\d{2}-\d{2}", s):
        return s[:10]
    raise ValueError(f"Unrecognized date value: {value!r}")


def parse_saat(value: Any) -> tuple[int, int]:
    s = norm(value)
    m = SAAT_RE.match(s)
    if not m:
        raise ValueError(f"Unrecognized Saat format: {value!r}")
    sh, sm, eh, em = (int(g) for g in m.groups())
    start_min = sh * 60 + sm
    end_min = eh * 60 + em
    if start_min >= end_min:
        raise ValueError(f"Invalid time span (start >= end): {value!r}")
    return start_min, end_min


def fmt_minutes(mins: int) -> str:
    return f"{mins // 60:02d}:{mins % 60:02d}"


def parse_int_or_none(value: Any) -> int | None:
    s = norm(value)
    if not s:
        return None
    try:
        f = float(s)
        if f.is_integer():
            return int(f)
    except ValueError:
        return None
    return None


def parse_float_or_none(value: Any) -> float | None:
    s = norm(value)
    if not s:
        return None
    try:
        return float(s)
    except ValueError:
        return None


def classify_slot_type(committee_code: str, raw_type: str, department: str) -> str:
    t = raw_type.upper()
    dept_k = key_lower(department)
    if committee_code.upper() == "T" or t == "RT" or t == "" or dept_k in HOLIDAY_DEPT_KEYS:
        return "HOLIDAY"
    if t in ("T", "T1"):
        return "THEORETIC"
    if t == "P":
        return "PRACTICAL"
    if t == "SAHA":
        return "FIELD"
    if t == "BC":
        return "INDEPENDENT_STUDY"
    if t in ("S", "OZS"):
        return "EXAM"
    if t == "PRJ":
        return "PROJECT"
    if t == "KNG":
        return "CONGRESS"
    return "OTHER"


def detect_sheets(wb: openpyxl.Workbook) -> tuple[str, str, str]:
    schedule_sheet = None
    exams_sheet = None
    committee_sheet = None

    for name in wb.sheetnames:
        ws = wb[name]
        preview = []
        for idx, row in enumerate(ws.iter_rows(values_only=True), start=1):
            if idx > 4:
                break
            preview.append(" ".join(key_lower(c) for c in row if c is not None))
        joined = " | ".join(preview)
        if (
            schedule_sheet is None
            and ("tarih" in joined or "date" in joined)
            and ("bölüm" in joined or "dep." in joined)
            and ("saat" in joined or "hour" in joined)
        ):
            schedule_sheet = name
        elif (
            exams_sheet is None
            and ("sınıf-class" in joined or ("sınav" in joined and "tarih-date" in joined))
        ):
            exams_sheet = name
        elif (
            committee_sheet is None
            and "kurul adı" in joined
            and "akts" in joined
        ):
            committee_sheet = name

    if not schedule_sheet or not exams_sheet or not committee_sheet:
        raise ValueError(
            f"Could not detect required sheets: schedule={schedule_sheet}, "
            f"exams={exams_sheet}, committees={committee_sheet} in {wb.sheetnames}"
        )
    return schedule_sheet, exams_sheet, committee_sheet


def find_header_row(ws, required_tokens: list[str], max_rows: int = 5) -> int:
    for idx, row in enumerate(ws.iter_rows(values_only=True), start=1):
        if idx > max_rows:
            break
        line = " ".join(key_lower(c) for c in row if c is not None)
        if all(tok in line for tok in required_tokens):
            return idx
    raise ValueError(f"Header row with {required_tokens} not found in sheet {ws.title}")


def derive_class_groups(raw_groups_by_class: dict[str, set[str]]) -> tuple[list[dict[str, Any]], dict[str, dict[str, Any]]]:
    classes_out = []
    meta_by_class: dict[str, dict[str, Any]] = {}

    for cls in CLASS_ORDER:
        if cls not in raw_groups_by_class:
            continue
        atomic_tokens: set[str] = set()
        for raw_g in raw_groups_by_class[cls]:
            for tok in raw_g.split("-"):
                tok = tok.strip()
                if tok:
                    atomic_tokens.add(tok)

        children_by_parent: dict[str, set[str]] = defaultdict(set)
        for tok in atomic_tokens:
            m = SUBGROUP_CHILD_RE.match(tok)
            if m:
                children_by_parent[m.group(1)].add(tok)

        parent_tokens = {p for p, kids in children_by_parent.items() if kids}
        leaf_groups = sorted(tok for tok in atomic_tokens if tok not in parent_tokens)
        all_groups = sorted(atomic_tokens)
        requires_subgroup = len(parent_tokens) > 0

        entry = {
            "classCode": cls,
            "language": "EN" if cls.endswith("EN") else "TR",
            "allGroups": all_groups,
            "leafGroups": leaf_groups,
            "requiresSubGroup": requires_subgroup,
        }
        classes_out.append(entry)
        meta_by_class[cls] = {
            "leafSet": set(leaf_groups),
            "childrenByParent": children_by_parent,
        }

    return classes_out, meta_by_class


def collapse_group(cls: str, raw_group: str, meta_by_class: dict[str, dict[str, Any]]) -> str:
    if not raw_group:
        return "ALL"
    info = meta_by_class.get(cls)
    if not info:
        return raw_group
    tokens = [t.strip() for t in raw_group.split("-") if t.strip()]
    if not tokens:
        return "ALL"
    expanded: set[str] = set()
    for t in tokens:
        if t in info["childrenByParent"]:
            expanded.update(info["childrenByParent"][t])
        else:
            expanded.add(t)
    if info["leafSet"] and expanded == info["leafSet"]:
        return "ALL"
    return "-".join(sorted(set(tokens)))


def parse_committees(ws) -> list[dict[str, Any]]:
    header_idx = find_header_row(ws, ["kurul adı", "akts"])
    committees: list[dict[str, Any]] = []
    current_class: str | None = None

    for idx, row in enumerate(ws.iter_rows(values_only=True), start=1):
        if idx <= header_idx:
            continue
        padded = list(row) + [None] * 8
        col_a = norm(padded[0])
        for code, mapped_cls in CLASS_CODE_MAP.items():
            if code in col_a.upper():
                current_class = mapped_cls
                break
        if not current_class:
            continue

        # Check Kurul column on the SAME row too (MED201 and MED301 start Kurul=1 inline)
        k_num = parse_int_or_none(padded[1])
        if k_num is None or not (1 <= k_num <= 7):
            continue

        title = norm(padded[2])
        prac_h = parse_float_or_none(padded[3]) or 0.0
        theo_h = parse_float_or_none(padded[4]) or 0.0
        total_h = parse_float_or_none(padded[5]) or (prac_h + theo_h)
        ects = parse_float_or_none(padded[6]) or 0.0
        reported_pct = parse_float_or_none(padded[7])
        computed_pct = round(theo_h * 0.2, 2)
        has_anomaly = (
            reported_pct is not None and abs(reported_pct - computed_pct) > 0.01
        )

        committees.append(
            {
                "classCode": current_class,
                "committeeCode": str(k_num),
                "title": title,
                "practicalHours": prac_h,
                "theoreticalHours": theo_h,
                "totalHours": total_h,
                "ects": ects,
                "excelReported20Pct": reported_pct,
                "computedTheoretical20Pct": computed_pct,
                "hasPctAnomaly": has_anomaly,
            }
        )

    return committees


def classify_exam_kind(title: str) -> str:
    tk = key_lower(title)
    if "prati" in tk:
        return "PRACTICAL"
    if "teori" in tk or "theor" in tk:
        return "THEORETIC"
    return "YOK_OR_OTHER"


def classify_yok_identity(title: str) -> tuple[str | None, str | None]:
    """Return mutually exclusive (subject_tag, ordinal_tag) for YÖK exams."""
    tk = key_lower(title)
    subj: str | None = None
    # Check HISTORY before TURKISH because English title says "History of Turkish Revolution"
    if "atatürk" in tk or "history" in tk or "ink." in tk or "inkılap" in tk:
        subj = "HISTORY"
    elif "yabancı dil" in tk or "foreign language" in tk or "english" in tk:
        subj = "FOREIGN_LANG"
    elif "türk dili" in tk or "turkish language" in tk or tk == "turkish":
        subj = "TURKISH_LANG"

    ordinal: str | None = None
    # Check II before I because "i. vize" is a substring of "ii. vize" (and "exam-i" of "exam-ii")
    if "ii. vize" in tk or "midterm exam-ii" in tk or "midterm ii" in tk:
        ordinal = "II_MID"
    elif "i. vize" in tk or "midterm exam-i" in tk or "midterm i" in tk:
        ordinal = "I_MID"
    elif "yıl sonu" in tk or "final" in tk:
        ordinal = "FINAL"
    elif "muafiyet" in tk or "exemption" in tk:
        ordinal = "EXEMPTION"

    return subj, ordinal


def make_slug(text: str) -> str:
    trans = str.maketrans({
        "ı": "i", "ğ": "g", "ü": "u", "ş": "s", "ö": "o", "ç": "c",
    })
    return re.sub(r"[^a-z0-9]+", "_", key_lower(text).translate(trans)).strip("_")[:24]


def parse_schedule_and_exams(
    ws_prog,
    ws_exam,
    committees: list[dict[str, Any]],
) -> tuple[list[dict[str, Any]], list[dict[str, Any]], list[dict[str, Any]], list[dict[str, Any]]]:
    prog_header = find_header_row(ws_prog, ["tarih", "saat", "bölüm"])
    raw_rows: list[dict[str, Any]] = []
    raw_groups_by_class: dict[str, set[str]] = defaultdict(set)

    min_date_str: str | None = None
    max_date_str: str | None = None

    for idx, row in enumerate(ws_prog.iter_rows(values_only=True), start=1):
        if idx <= prog_header:
            continue
        padded = list(row) + [None] * 13
        cls = norm(padded[1])
        if not cls:
            continue
        d_str = fmt_date(padded[4])
        if min_date_str is None or d_str < min_date_str:
            min_date_str = d_str
        if max_date_str is None or d_str > max_date_str:
            max_date_str = d_str

        dep = norm(padded[7])
        if not dep:
            continue

        comm = norm(padded[2])
        week_num = parse_int_or_none(padded[3])
        day_label = norm(padded[5])
        start_min, end_min = parse_saat(padded[6])
        topic = norm(padded[8])
        lecturer = norm(padded[9])
        room = norm(padded[10])
        raw_group = norm(padded[11])
        raw_type = norm(padded[12])

        if raw_group:
            raw_groups_by_class[cls].add(raw_group)
        else:
            raw_groups_by_class.setdefault(cls, set())

        raw_rows.append(
            {
                "classCode": cls,
                "committeeCode": comm,
                "weekNumber": week_num,
                "date": d_str,
                "dayLabel": day_label,
                "startMinutes": start_min,
                "endMinutes": end_min,
                "department": dep,
                "topic": topic,
                "lecturer": lecturer,
                "room": room,
                "rawGroup": raw_group,
                "rawType": raw_type,
            }
        )

    classes_out, meta_by_class = derive_class_groups(raw_groups_by_class)
    slots_out: list[dict[str, Any]] = []
    seen_keys: set[str] = set()
    exam_slots_by_cls_date: dict[tuple[str, str], list[dict[str, Any]]] = defaultdict(list)
    exam_slots_by_cls: dict[str, list[dict[str, Any]]] = defaultdict(list)
    holidays_by_tag_date: dict[str, dict[str, set[str]]] = defaultdict(lambda: defaultdict(set))

    for rr in raw_rows:
        cls = rr["classCode"]
        collapsed_group = collapse_group(cls, rr["rawGroup"], meta_by_class)
        dept_key = key_lower(rr["department"])
        slot_type = classify_slot_type(rr["committeeCode"], rr["rawType"], rr["department"])
        slot_key = (
            f"{cls}|{rr['date']}|{rr['startMinutes']}|{rr['endMinutes']}"
            f"|{dept_key}|{collapsed_group}"
        )
        if slot_key in seen_keys:
            raise ValueError(f"Duplicate slotKey detected: {slot_key}")
        seen_keys.add(slot_key)

        slot = {
            "slotKey": slot_key,
            **rr,
            "collapsedGroup": collapsed_group,
            "slotType": slot_type,
        }
        slots_out.append(slot)

        if rr["rawType"].upper() in ("S", "OZS"):
            exam_slots_by_cls_date[(cls, rr["date"])].append(slot)
            exam_slots_by_cls[cls].append(slot)

        if rr["rawType"].upper() == "RT":
            tag = CANONICAL_HOLIDAY_NAMES.get(dept_key)
            if tag:
                holidays_by_tag_date[tag][rr["date"]].add(cls)

    # Parse Sınav Takvimi
    exam_header = find_header_row(ws_exam, ["sınıf-class", "sınav", "tarih-date"])
    exams_out: list[dict[str, Any]] = []
    conflicts: list[dict[str, Any]] = []
    conflict_seq: dict[str, int] = Counter()

    def add_conflict(
        cls: str,
        d_str: str,
        severity: str,
        category: str,
        slug: str,
        summary_tr: str,
        summary_en: str,
        exam_val: str,
        timetable_val: str,
    ) -> str:
        base_id = f"CONFLICT_{cls}_{d_str}_{category}_{slug}"
        conflict_seq[base_id] += 1
        cid = base_id if conflict_seq[base_id] == 1 else f"{base_id}_{conflict_seq[base_id]}"
        conflicts.append(
            {
                "id": cid,
                "classCode": cls,
                "date": d_str,
                "severity": severity,
                "category": category,
                "summaryTr": summary_tr,
                "summaryEn": summary_en,
                "examScheduleValue": exam_val,
                "timetableValue": timetable_val,
            }
        )
        return cid

    min_d = date.fromisoformat(min_date_str) - timedelta(days=7) if min_date_str else date(2000, 1, 1)
    max_d = date.fromisoformat(max_date_str) + timedelta(days=7) if max_date_str else date(2100, 1, 1)

    for idx, row in enumerate(ws_exam.iter_rows(values_only=True), start=1):
        if idx <= exam_header:
            continue
        padded = list(row) + [None] * 6
        cls = norm(padded[0])
        title = norm(padded[2])
        if not cls and not title:
            continue

        comm = norm(padded[1])
        d_str = fmt_date(padded[3])
        start_min, end_min = parse_saat(padded[4])
        room = norm(padded[5])
        kind = classify_exam_kind(title)
        slug = make_slug(title)
        exam_key = f"{cls}|{comm or 'GEN'}|{kind}|{d_str}|{slug}"
        exam_val = f"{fmt_minutes(start_min)}-{fmt_minutes(end_min)}" + (f" @ {room}" if room else "")
        c_ids: list[str] = []

        ex_date = date.fromisoformat(d_str)
        if ex_date < min_d or ex_date > max_d:
            cid = add_conflict(
                cls=cls,
                d_str=d_str,
                severity="HIGH",
                category="WRONG_YEAR",
                slug=slug,
                summary_tr=f"Sınav Takvimi tarihi ({d_str}) akademik yıl aralığı dışında.",
                summary_en=f"Exam Schedule date ({d_str}) is outside the academic year range.",
                exam_val=f"{d_str} {exam_val}",
                timetable_val="Not found in academic year",
            )
            c_ids.append(cid)
        else:
            matches = exam_slots_by_cls_date.get((cls, d_str), [])
            filtered = matches
            ex_subj, ex_ord = classify_yok_identity(title)
            if matches:
                if kind == "PRACTICAL":
                    sub = [m for m in matches if "prati" in key_lower(m["department"] + " " + m["topic"])]
                    if sub:
                        filtered = sub
                elif kind == "THEORETIC":
                    sub = [
                        m
                        for m in matches
                        if any(
                            tok in key_lower(m["department"] + " " + m["topic"])
                            for tok in ("teori", "theor", "yıl sonu", "final", "bütünleme", "make up")
                        )
                    ]
                    if sub:
                        filtered = sub
                elif ex_subj is not None:
                    # Strictly match mutually exclusive YÖK subject AND ordinal when known
                    filtered = [
                        m
                        for m in matches
                        if classify_yok_identity(m["department"] + " " + m["topic"])
                        == (ex_subj, ex_ord)
                    ]
                else:
                    filtered = []

            if not filtered:
                # Search other dates ONLY for known YÖK exams with a specific ordinal (not exemptions)
                alt_matches = []
                if ex_subj is not None and ex_ord in ("I_MID", "II_MID", "FINAL"):
                    alt_matches = [
                        m
                        for m in exam_slots_by_cls.get(cls, [])
                        if classify_yok_identity(m["department"] + " " + m["topic"])
                        == (ex_subj, ex_ord)
                    ]
                if alt_matches:
                    alt_date = sorted({m["date"] for m in alt_matches})[0]
                    alt_slots = [m for m in alt_matches if m["date"] == alt_date]
                    alt_s = min(m["startMinutes"] for m in alt_slots)
                    alt_e = max(m["endMinutes"] for m in alt_slots)
                    alt_places = ", ".join(sorted({m["room"] for m in alt_slots if m["room"]}))
                    dp_val = f"{alt_date} {fmt_minutes(alt_s)}-{fmt_minutes(alt_e)}" + (f" @ {alt_places}" if alt_places else "")
                    c_ids.append(
                        add_conflict(
                            cls=cls,
                            d_str=d_str,
                            severity="HIGH",
                            category="DATE_MISMATCH",
                            slug=slug,
                            summary_tr=f"Sınav Takvimi: {d_str} · Ders Programı: {alt_date}",
                            summary_en=f"Exam Schedule: {d_str} · Timetable: {alt_date}",
                            exam_val=f"{d_str} {exam_val}",
                            timetable_val=dp_val,
                        )
                    )
                else:
                    c_ids.append(
                        add_conflict(
                            cls=cls,
                            d_str=d_str,
                            severity="MEDIUM",
                            category="MISSING_IN_TIMETABLE",
                            slug=slug,
                            summary_tr="Sınav Takvimi'nde var, Ders Programı'nda karşılığı yok.",
                            summary_en="Listed in Exam Schedule, missing from Timetable.",
                            exam_val=exam_val,
                            timetable_val="—",
                        )
                    )
            else:
                dp_s = min(m["startMinutes"] for m in filtered)
                dp_e = max(m["endMinutes"] for m in filtered)
                dp_places = sorted({m["room"] for m in filtered if m["room"]})
                dp_place_str = ", ".join(dp_places)
                dp_val = f"{fmt_minutes(dp_s)}-{fmt_minutes(dp_e)}" + (f" @ {dp_place_str}" if dp_place_str else "")

                if dp_s != start_min or dp_e != end_min:
                    delta = max(abs(start_min - dp_s), abs(end_min - dp_e))
                    severity = "HIGH" if delta >= 60 else "MINOR"
                    c_ids.append(
                        add_conflict(
                            cls=cls,
                            d_str=d_str,
                            severity=severity,
                            category="TIME_MISMATCH",
                            slug=slug,
                            summary_tr=f"Sınav Takvimi: {fmt_minutes(start_min)}–{fmt_minutes(end_min)} · Ders Programı: {fmt_minutes(dp_s)}–{fmt_minutes(dp_e)}",
                            summary_en=f"Exam Schedule: {fmt_minutes(start_min)}–{fmt_minutes(end_min)} · Timetable: {fmt_minutes(dp_s)}–{fmt_minutes(dp_e)}",
                            exam_val=exam_val,
                            timetable_val=dp_val,
                        )
                    )

                if room and room not in dp_places:
                    c_ids.append(
                        add_conflict(
                            cls=cls,
                            d_str=d_str,
                            severity="MINOR",
                            category="ROOM_MISMATCH",
                            slug=slug,
                            summary_tr=f"Salon farkı — Sınav Takvimi: {room} · Ders Programı: {dp_place_str or '—'}",
                            summary_en=f"Room mismatch — Exam Schedule: {room} · Timetable: {dp_place_str or '—'}",
                            exam_val=exam_val,
                            timetable_val=dp_val,
                        )
                    )

        exams_out.append(
            {
                "examKey": exam_key,
                "classCode": cls,
                "committeeCode": comm,
                "title": title,
                "date": d_str,
                "startMinutes": start_min,
                "endMinutes": end_min,
                "room": room,
                "kind": kind,
                "conflictIds": c_ids,
            }
        )

    # Holiday day-shift check across classes (catches 3EN Apr 23/24)
    all_classes = {c["classCode"] for c in classes_out}
    for tag, by_date in holidays_by_tag_date.items():
        majority_dates = [d for d, cs in by_date.items() if len(cs) >= 4]
        for maj_d in majority_dates:
            maj_classes = by_date[maj_d]
            missing_classes = sorted(all_classes - maj_classes)
            maj_dt = date.fromisoformat(maj_d)
            for mc in missing_classes:
                add_conflict(
                    cls=mc,
                    d_str=maj_d,
                    severity="HIGH",
                    category="HOLIDAY_DAY_SHIFT",
                    slug=tag.lower(),
                    summary_tr=f"Diğer sınıflar bu günü resmi tatil ({tag}) gösterirken {mc} programında ders görünüyor.",
                    summary_en=f"Other classes mark this date as a holiday ({tag}), while {mc} lists regular sessions.",
                    exam_val=f"Other classes: {maj_d} (RT)",
                    timetable_val=f"{mc}: missing holiday on {maj_d}",
                )
                for other_d, other_cs in by_date.items():
                    if other_d != maj_d and mc in other_cs and abs((date.fromisoformat(other_d) - maj_dt).days) <= 3:
                        add_conflict(
                            cls=mc,
                            d_str=other_d,
                            severity="HIGH",
                            category="HOLIDAY_DAY_SHIFT",
                            slug=f"{tag.lower()}_shifted",
                            summary_tr=f"{mc} bu tatili ({tag}) {maj_d} yerine {other_d} gününe yazmış.",
                            summary_en=f"{mc} lists this holiday ({tag}) on {other_d} instead of {maj_d}.",
                            exam_val=f"Other classes: {maj_d} (RT)",
                            timetable_val=f"{mc}: {other_d} (RT)",
                        )

    # Committee %20 formula anomaly warnings
    for comm_entry in committees:
        if comm_entry["hasPctAnomaly"]:
            cls = comm_entry["classCode"]
            cc = comm_entry["committeeCode"]
            rep = comm_entry["excelReported20Pct"]
            comp = comm_entry["computedTheoretical20Pct"]
            add_conflict(
                cls=cls,
                d_str=min_date_str or "2026-09-21",
                severity="MINOR",
                category="PCT_ANOMALY",
                slug=f"k{cc}_pct20",
                summary_tr=f"{cc}. kurul %20 teorik sınırı Excel'de {rep:g}, hesaplanan {comp:g} saat.",
                summary_en=f"Committee {cc} 20% theoretical limit is {rep:g}h in Excel vs {comp:g}h computed.",
                exam_val=f"Excel %20: {rep:g}h",
                timetable_val=f"20% of {comm_entry['theoreticalHours']:g}h = {comp:g}h",
            )

    return classes_out, slots_out, exams_out, conflicts


def build_schedule_bundle(xlsx_path: pathlib.Path) -> dict[str, Any]:
    raw_bytes = xlsx_path.read_bytes()
    sha256_hex = hashlib.sha256(raw_bytes).hexdigest()

    wb = openpyxl.load_workbook(xlsx_path, read_only=True, data_only=True)
    try:
        sched_name, exam_name, comm_name = detect_sheets(wb)
        committees = parse_committees(wb[comm_name])
        classes_out, slots_out, exams_out, conflicts = parse_schedule_and_exams(
            wb[sched_name], wb[exam_name], committees
        )
    finally:
        wb.close()

    # Derive academicYear from schedule dates (avoid KAPAK typo!)
    all_dates = [s["date"] for s in slots_out]
    start_year = int(min(all_dates)[:4])
    end_year = int(max(all_dates)[:4])
    academic_year = f"{start_year}-{end_year}"

    return {
        "schemaVersion": SCHEMA_VERSION,
        "academicYear": academic_year,
        "sourceFileName": xlsx_path.name,
        "sourceSha256": sha256_hex,
        "generatedAt": datetime.now(ISTANBUL_TZ).isoformat(timespec="seconds"),
        "classes": classes_out,
        "committees": committees,
        "slots": slots_out,
        "exams": exams_out,
        "conflicts": conflicts,
    }


def build_audit_report(bundle: dict[str, Any]) -> dict[str, Any]:
    by_cat = Counter(c["category"] for c in bundle["conflicts"])
    by_sev = Counter(c["severity"] for c in bundle["conflicts"])
    by_type = Counter(s["slotType"] for s in bundle["slots"])
    by_cls = Counter(s["classCode"] for s in bundle["slots"])
    return {
        "schemaVersion": bundle["schemaVersion"],
        "academicYear": bundle["academicYear"],
        "sourceFileName": bundle["sourceFileName"],
        "sourceSha256": bundle["sourceSha256"],
        "totalClasses": len(bundle["classes"]),
        "totalCommittees": len(bundle["committees"]),
        "totalSlots": len(bundle["slots"]),
        "totalExams": len(bundle["exams"]),
        "totalConflicts": len(bundle["conflicts"]),
        "slotsByClass": dict(sorted(by_cls.items())),
        "slotsByType": dict(sorted(by_type.items())),
        "conflictsByCategory": dict(sorted(by_cat.items())),
        "conflictsBySeverity": dict(sorted(by_sev.items())),
        "classes": bundle["classes"],
        "highSeverityConflicts": [
            c for c in bundle["conflicts"] if c["severity"] == "HIGH"
        ],
    }


def main() -> int:
    repo_root = pathlib.Path(__file__).resolve().parent.parent
    ap = argparse.ArgumentParser(description="Audit curriculum .xlsx and build default_schedule.json")
    ap.add_argument(
        "--input",
        type=pathlib.Path,
        default=repo_root / "tools" / "fixtures" / "2026-2027-atauni-tip.xlsx",
    )
    ap.add_argument(
        "--output",
        type=pathlib.Path,
        default=repo_root / "app" / "src" / "main" / "assets" / "default_schedule.json",
    )
    ap.add_argument(
        "--audit-out",
        type=pathlib.Path,
        default=repo_root / "tools" / "audit_report.json",
    )
    args = ap.parse_args()

    bundle = build_schedule_bundle(args.input)
    report = build_audit_report(bundle)

    args.output.parent.mkdir(parents=True, exist_ok=True)
    args.output.write_text(
        json.dumps(bundle, ensure_ascii=False, separators=(",", ":")),
        encoding="utf-8",
    )

    args.audit_out.parent.mkdir(parents=True, exist_ok=True)
    args.audit_out.write_text(
        json.dumps(report, ensure_ascii=False, indent=2),
        encoding="utf-8",
    )

    print(
        f"Wrote {args.output} ({args.output.stat().st_size:,} bytes): "
        f"{report['totalClasses']} classes, {report['totalCommittees']} committees, "
        f"{report['totalSlots']} slots, {report['totalExams']} exams, "
        f"{report['totalConflicts']} conflicts."
    )
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
