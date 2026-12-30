#!/usr/bin/env python3
"""Validate the actual scoped DAO query strings against local synthetic SQLite rows."""
import re
import sqlite3
from pathlib import Path

root = Path(__file__).resolve().parents[1] / "app/src/main/java/com/devesh/vedahostelwarden/data/local/dao"

def dao_query(file, function):
    source = (root / file).read_text()
    match = re.search(r'@Query\("([^"]+)"\)\s+(?:suspend )?fun ' + function + r'\(', source)
    assert match, function
    return match.group(1)

def main():
    db = sqlite3.connect(":memory:")
    db.executescript("""
        CREATE TABLE students(studentId TEXT PRIMARY KEY, hostelId TEXT);
        CREATE TABLE attendance_records(recordId TEXT PRIMARY KEY, hostelId TEXT, sessionId TEXT);
        INSERT INTO students VALUES ('a','H1'),('b','H2'),('c','H1');
        INSERT INTO attendance_records VALUES
          ('r1','H1','2026-12-30_MORNING'),('r2','H2','2026-12-30_EVENING'),
          ('r3','H1','2026-12-29_EVENING'),('r4','H1','2026-10-01_MORNING');
    """)
    students = dao_query("StudentDao.kt", "getStudentsByIds").replace(":studentIds", ":a, :b")
    rows = db.execute(students, {"hostelId": "H1", "a": "a", "b": "b"}).fetchall()
    assert rows == [("a", "H1")], rows
    records = dao_query("AttendanceRecordDao.kt", "getRecordsByIds").replace(":recordIds", ":a, :b")
    rows = db.execute(records, {"hostelId": "H1", "a": "r1", "b": "r2"}).fetchall()
    assert [r[0] for r in rows] == ["r1"], rows
    visible = dao_query("AttendanceRecordDao.kt", "getVisibleRecordsFlow")
    rows = db.execute(visible, {"hostelId": "H1", "today": "2026-12-30", "history": "2026-12-29"}).fetchall()
    assert {r[0] for r in rows} == {"r1", "r3"}, rows
    rows = db.execute(visible, {"hostelId": "H1", "today": "2026-12-30", "history": ""}).fetchall()
    assert [r[0] for r in rows] == ["r1"], rows
    print("PASS tenant-scoped roster ID lookup, record ID lookup, current/selected day query, empty history scope")

if __name__ == "__main__":
    main()
