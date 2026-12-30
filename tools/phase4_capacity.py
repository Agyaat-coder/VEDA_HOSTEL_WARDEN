#!/usr/bin/env python3
"""Illustrative quota model, not a measured Firebase usage report."""
import argparse

def string_bytes(value):
    return len(value.encode("utf-8")) + 1

def estimate_storage():
    hostel, student, uid = "H"*20, "S"*28, "U"*28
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
    parser.add_argument("--session-checks", type=float, default=2, help="Direct active-session record listener starts/reconnects per student/day")
    parser.add_argument("--journal-opens", type=float, default=0.1, help="Recent Activity journal query starts per student/day")
    parser.add_argument("--marks-per-student", type=float, default=2)
    parser.add_argument("--student-listener-rule-reads", type=float, default=2,
                        help="Estimated additional dependent reads when an attendance listener updates")
    parser.add_argument("--warden-listener-rule-reads", type=float, default=1,
                        help="Estimated additional dependent reads per Warden attendance update")
    parser.add_argument("--export-rows", type=int, default=0, help="Additional records fetched by historical exports on this day")
    parser.add_argument("--read-budget", type=int, default=40000, help="Planning threshold under the 50k quota")
    parser.add_argument("--rule-reads-per-query", type=float, default=2)
    parser.add_argument("--rule-reads-per-mark", type=float, default=3, help="Estimated dependent reads on successful create")
    parser.add_argument("--extra-reads", type=int, default=5000, help="Wardens, report queries, paging, other traffic")
    parser.add_argument("--days", type=int, default=30)
    a = parser.parse_args()
    if any(value < 0 for value in vars(a).values()):
        parser.error("Usage inputs must be non-negative")
    # Returning student's shared live queries: profile, schedule, notices, today's menu.
    # Empty query results still incur a minimum document read.
    docs_per_start = 1 + 1 + max(1, a.active_notices) + 1
    requests_per_start = 4
    marks = a.daily_students * a.marks_per_student
    shared_per_student = a.opens * (docs_per_start + requests_per_start * a.rule_reads_per_query)
    current_per_student = a.session_checks * (1 + a.rule_reads_per_query)
    journal_per_student = a.journal_opens * (3 + a.rule_reads_per_query)
    # Include successful write validation and a student + Warden listener delivery per mark.
    mark_per_student = a.marks_per_student * (
        a.rule_reads_per_mark + 2 + a.student_listener_rule_reads + a.warden_listener_rule_reads)
    per_student = shared_per_student + current_per_student + journal_per_student + mark_per_student
    fixed_reads = a.extra_reads + a.export_rows
    reads = a.daily_students * per_student + fixed_reads
    safe_students = max(0, int((a.read_budget - fixed_reads) / per_student)) if per_student else 0
    before, after = estimate_storage()
    print(f"Estimated reads/day: {reads:,.0f} / 50,000")
    print(f"Attendance writes/day (other writes excluded): {marks:,.0f} / 20,000")
    print(f"Modeled daily students within {a.read_budget:,} read budget: {safe_students:,}")
    print(f"Read components per student/day: shared={shared_per_student:.1f}, active session={current_per_student:.1f}, journal={journal_per_student:.1f}, marks & updates={mark_per_student:.1f}")
    print(f"Sample attendance document + default indexes: {before:,} bytes")
    print(f"Sample after deployed exemptions: {after:,} bytes ({100*(1-after/before):.1f}% smaller)")
    print(f"Attendance storage over {a.days} days (no deletions): {marks*a.days*after/1024**3:.3f} GiB / 1 GiB")
    print("Excludes other stored collections, retries, unusual notice edits, and rule reads for report pages beyond the extra-read allowance.")
    print("Validate with Firebase Usage before treating any estimate as capacity.")
if __name__ == "__main__":
    main()
