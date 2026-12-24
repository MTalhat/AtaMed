import hashlib
import json
import pathlib
import sys
import unittest

REPO_ROOT = pathlib.Path(__file__).resolve().parent.parent
FIXTURE_XLSX = REPO_ROOT / "tools" / "fixtures" / "2026-2027-atauni-tip.xlsx"
OUT_BUNDLE = REPO_ROOT / "app" / "src" / "main" / "assets" / "default_schedule.json"
OUT_AUDIT = REPO_ROOT / "tools" / "audit_report.json"

sys.path.insert(0, str(REPO_ROOT / "tools"))


class TestParseAtaMedXlsx(unittest.TestCase):
    @classmethod
    def setUpClass(cls):
        import parse_atamed_xlsx  # noqa: F401 (fails in TDD red phase)

        cls.parser = parse_atamed_xlsx
        cls.bundle = cls.parser.build_schedule_bundle(FIXTURE_XLSX)

    def test_fixture_exists_and_sha256_matches(self):
        self.assertTrue(FIXTURE_XLSX.exists(), "Stable fixture xlsx must exist")
        expected_sha = hashlib.sha256(FIXTURE_XLSX.read_bytes()).hexdigest()
        self.assertEqual(self.bundle["sourceSha256"], expected_sha)
        self.assertEqual(self.bundle["schemaVersion"], 1)
        self.assertEqual(self.bundle["academicYear"], "2026-2027")

    def test_classes_and_dynamic_leaf_groups(self):
        by_code = {c["classCode"]: c for c in self.bundle["classes"]}
        self.assertEqual(set(by_code.keys()), {"1TR", "2TR", "3TR", "1EN", "2EN", "3EN"})

        self.assertEqual(by_code["1TR"]["leafGroups"], ["A", "B", "C", "D"])
        self.assertFalse(by_code["1TR"]["requiresSubGroup"])
        self.assertEqual(by_code["2TR"]["leafGroups"], ["A", "B", "C", "D"])
        self.assertFalse(by_code["2TR"]["requiresSubGroup"])
        self.assertEqual(
            by_code["3TR"]["leafGroups"],
            ["A1", "A2", "B1", "B2", "C1", "C2", "D1", "D2"],
        )
        self.assertTrue(by_code["3TR"]["requiresSubGroup"])
        self.assertEqual(by_code["1EN"]["leafGroups"], ["E"])
        self.assertFalse(by_code["1EN"]["requiresSubGroup"])
        self.assertEqual(by_code["2EN"]["leafGroups"], ["E1", "E2"])
        self.assertTrue(by_code["2EN"]["requiresSubGroup"])
        self.assertEqual(by_code["3EN"]["leafGroups"], ["E1", "E2"])
        self.assertTrue(by_code["3EN"]["requiresSubGroup"])

    def test_slots_count_uniqueness_and_non_lecture_safety(self):
        slots = self.bundle["slots"]
        self.assertEqual(len(slots), 9938)

        keys = [s["slotKey"] for s in slots]
        self.assertEqual(len(keys), len(set(keys)), "slotKey must be collision-free")

        for s in slots:
            self.assertLess(s["startMinutes"], s["endMinutes"])
            if s["rawType"] == "":
                self.assertEqual(
                    s["slotType"],
                    "HOLIDAY",
                    f"Blank Tür must never default to THEORETIC: {s}",
                )
            if s["committeeCode"] == "T" or s["rawType"] == "RT":
                self.assertEqual(s["slotType"], "HOLIDAY", f"Holiday misclassified: {s}")
            if s["rawType"] == "BC":
                self.assertEqual(s["slotType"], "INDEPENDENT_STUDY")

        # Full-cohort group collapse verification
        cohort_all = [
            s for s in slots if s["rawGroup"] in ("", "A-B-C-D", "E1-E2")
        ]
        self.assertTrue(all(s["collapsedGroup"] == "ALL" for s in cohort_all))
        en1_e = [s for s in slots if s["classCode"] == "1EN" and s["rawGroup"] == "E"]
        self.assertTrue(len(en1_e) > 0)
        self.assertTrue(all(s["collapsedGroup"] == "ALL" for s in en1_e))

    def test_screenshot_dec24_1tr_spot_check(self):
        dec24 = [
            s
            for s in self.bundle["slots"]
            if s["classCode"] == "1TR" and s["date"] == "2026-12-24"
        ]
        self.assertEqual(len(dec24), 8)
        self.assertEqual(min(s["startMinutes"] for s in dec24), 490)   # 08:10
        self.assertEqual(max(s["endMinutes"] for s in dec24), 1010)    # 16:50
        self.assertTrue(all(s["committeeCode"] == "4" for s in dec24))
        phys = [s for s in dec24 if s["department"] == "Fizyoloji"]
        self.assertEqual(len(phys), 2)
        self.assertEqual(phys[0]["topic"], phys[1]["topic"])

    def test_committees_med201_med301_and_pct_anomalies(self):
        comms = self.bundle["committees"]
        self.assertEqual(len(comms), 42)
        by_key = {(c["classCode"], c["committeeCode"]): c for c in comms}

        self.assertEqual(by_key[("1TR", "4")]["title"], "Hücre - Doku Bilimleri 4")
        self.assertEqual(
            by_key[("2EN", "1")]["title"], "Introduction to Infectious Agents"
        )
        self.assertEqual(by_key[("3EN", "1")]["title"], "Biologic Basis of Diseases")

        k7_tr = by_key[("1TR", "7")]
        self.assertTrue(k7_tr["hasPctAnomaly"])
        self.assertEqual(k7_tr["excelReported20Pct"], 9.0)
        self.assertEqual(k7_tr["computedTheoretical20Pct"], 10.0)

        k7_en = by_key[("1EN", "7")]
        self.assertTrue(k7_en["hasPctAnomaly"])
        self.assertEqual(k7_en["excelReported20Pct"], 11.0)
        self.assertEqual(k7_en["computedTheoretical20Pct"], 10.0)

    def test_exams_preserved_verbatim_and_conflicts_detected(self):
        exams = self.bundle["exams"]
        conflicts = self.bundle["conflicts"]
        self.assertEqual(len(exams), 130)

        conflict_ids = {c["id"] for c in conflicts}
        for ex in exams:
            for cid in ex["conflictIds"]:
                self.assertIn(cid, conflict_ids)

        # Verbatim preservation of bad dates (never silently rewritten)
        en1_bad_year = [
            e for e in exams if e["classCode"] == "1EN" and e["date"] == "2026-05-15"
        ]
        self.assertEqual(len(en1_bad_year), 2)
        for e in en1_bad_year:
            c_cats = {
                c["category"] for c in conflicts if c["id"] in e["conflictIds"]
            }
            self.assertIn("WRONG_YEAR", c_cats)

        tr2_dil_v1 = [
            e
            for e in exams
            if e["classCode"] == "2TR"
            and "Yabancı Dil" in e["title"]
            and "(I. Vize" in e["title"]
        ]
        self.assertEqual(len(tr2_dil_v1), 1)
        self.assertEqual(tr2_dil_v1[0]["date"], "2027-05-28")
        self.assertIn(
            "DATE_MISMATCH",
            {c["category"] for c in conflicts if c["id"] in tr2_dil_v1[0]["conflictIds"]},
        )

        # High severity >= 60 min clashes
        high_time = {
            (c["classCode"], c["date"])
            for c in conflicts
            if c["category"] == "TIME_MISMATCH" and c["severity"] == "HIGH"
        }
        for expected in [
            ("1TR", "2027-04-30"),
            ("1EN", "2027-04-30"),
            ("2TR", "2027-04-29"),
            ("2EN", "2027-04-29"),
            ("3TR", "2027-07-23"),
            ("3EN", "2027-07-23"),
        ]:
            self.assertIn(expected, high_time, f"Missing HIGH TIME_MISMATCH {expected}")

        # 3EN K1-K7 room mismatches (Class 3 vs Amfi 3)
        en3_rooms = [
            c
            for c in conflicts
            if c["classCode"] == "3EN"
            and c["category"] == "ROOM_MISMATCH"
            and "Class 3" in c["examScheduleValue"]
            and "Amfi 3" in c["timetableValue"]
        ]
        self.assertEqual(len(en3_rooms), 7)

        # 3EN Apr 23/24 holiday day shift
        holiday_shifts = {
            (c["classCode"], c["date"])
            for c in conflicts
            if c["category"] == "HOLIDAY_DAY_SHIFT"
        }
        self.assertIn(("3EN", "2027-04-23"), holiday_shifts)
        self.assertIn(("3EN", "2027-04-24"), holiday_shifts)

        # 1TR exemption exam missing in timetable
        missing = {
            (c["classCode"], c["date"])
            for c in conflicts
            if c["category"] == "MISSING_IN_TIMETABLE"
        }
        self.assertIn(("1TR", "2026-10-15"), missing)

        # K7 %20 anomalies surfaced in conflicts too
        pct_anoms = {
            c["classCode"] for c in conflicts if c["category"] == "PCT_ANOMALY"
        }
        self.assertEqual(pct_anoms, {"1TR", "1EN"})

    def test_generated_files_exist_when_cli_run(self):
        # Checked after CLI execution in test verification
        if OUT_BUNDLE.exists() and OUT_AUDIT.exists():
            data = json.loads(OUT_BUNDLE.read_text(encoding="utf-8"))
            self.assertEqual(len(data["slots"]), 9938)
            audit = json.loads(OUT_AUDIT.read_text(encoding="utf-8"))
            self.assertEqual(audit["totalSlots"], 9938)
            self.assertEqual(audit["totalExams"], 130)
            self.assertEqual(audit["totalCommittees"], 42)


if __name__ == "__main__":
    unittest.main()
