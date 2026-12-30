#!/usr/bin/env python3
"""Illustrative quota model, not a measured Firebase usage report."""
import argparse

def string_bytes(value):
    return len(value.encode("utf-8")) + 1

def estimate_storage():
    hostel, student, uid = "H"*20, "S"*20, "U"*28
    session = "2026-12-30_MORNING"
    record_id = session + "_" + student
    fields = dict(recordId=record_id, sessionId=session, studentId=student,
                  studentUid=uid, hostelId=hostel, sessionType="MORNING",
                  status="PRESENT", markedAt=8)
    def value_bytes(value):
        return string_bytes(value) if isinstance(value, str) else value
    doc = 16 + sum(map(string_bytes, ["hostels", hostel, "attendanceRecords", record_id]))
    parent = 16 + sum(map(string_bytes, ["hostels", hostel]))
    body = doc + 32 + sum(string_bytes(k) + value_bytes(v) for k,v in fields.items())
    def index_entry(k):
        return doc + parent + 32 + string_bytes(k) + value_bytes(fields[k])
    before = body + 2 * sum(map(index_entry, fields))
    after = body + 2 * sum(map(index_entry, ("studentId", "sessionId")))
    return before, after

def main():
    parser = argparse.ArgumentParser()
    parser.add_argument("--daily-students", type=int, default=1000)
    parser.add_argument("--opens", type=float, default=2, help="Server reconnect/startup queries per student per day")
    parser.add_argument("--active-notices", type=float, default=2)
    parser.add_argument("--rule-reads-per-query", type=float, default=2)
    parser.add_argument("--rule-reads-per-mark", type=float, default=3, help="Estimated dependent reads on successful create")
    parser.add_argument("--extra-reads", type=int, default=5000, help="Wardens, report queries, paging, other traffic")
    parser.add_argument("--days", type=int, default=30)
    a = parser.parse_args()
    # Returning student: profile, schedule, active notices, today menu, recent attendance.
    docs_per_start = 1 + 1 + a.active_notices + 1 + 2
    requests_per_start = 5
    marks = a.daily_students * 2
    student_start_reads = a.daily_students * a.opens * (docs_per_start + requests_per_start * a.rule_reads_per_query)
    mark_reads = marks * a.rule_reads_per_mark
    # Warden listener receives each new record at least once if a warden is online.
    reads = student_start_reads + mark_reads + marks + a.extra_reads
    before, after = estimate_storage()
    print(f"Estimated reads/day: {reads:,.0f} / 50,000")
    print(f"Attendance writes/day (other writes excluded): {marks:,} / 20,000")
    print(f"Sample attendance document + default indexes: {before:,} bytes")
    print(f"Sample after proposed exemptions: {after:,} bytes ({100*(1-after/before):.1f}% smaller)")
    print(f"Attendance storage over {a.days} days (no deletions): {marks*a.days*after/1024**3:.3f} GiB / 1 GiB")
    print("Excludes other stored collections, manual corrections, retries and any additional indexes.")
    print("Validate with Firebase Usage before treating any estimate as capacity.")
if __name__ == "__main__":
    main()
