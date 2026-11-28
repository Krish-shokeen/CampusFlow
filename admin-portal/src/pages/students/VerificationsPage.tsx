import React, { useCallback, useEffect, useMemo, useState } from "react";
import {
  AlertCircle,
  CheckCircle2,
  Clock,
  Eye,
  History,
  MessageSquareWarning,
  RefreshCw,
  ShieldCheck,
  UserCheck,
  XCircle,
} from "lucide-react";
import { ConfirmDialog } from "@/components/common/ConfirmDialog";
import { DataTable, type DataTableColumn } from "@/components/common/DataTable";
import { StatCard } from "@/components/common/StatCard";
import { Badge } from "@/components/ui/badge";
import { Button } from "@/components/ui/button";
import { Input, Label } from "@/components/ui/input";
import { Modal } from "@/components/ui/modal";
import { useToast } from "@/components/ui/toast";
import { useAuth } from "@/context/AuthContext";
import {
  fetchUniversityStudents,
  fetchVerificationHistory,
  reviewStudentVerification,
} from "@/services/studentService";
import { fetchUniversities } from "@/services/universityService";
import type {
  UniversityStudent,
  VerificationHistoryItem,
  VerificationStatus,
} from "@/types/student";
import type { University } from "@/types/university";
import { formatRelativeTime } from "@/utils/cn";

type VerificationTab = "QUEUE" | "HISTORY";

function verificationBadgeVariant(status: VerificationStatus) {
  switch (status) {
    case "VERIFIED":
      return "success" as const;
    case "PENDING":
    case "NEEDS_REVIEW":
      return "warning" as const;
    case "REJECTED":
      return "destructive" as const;
    default:
      return "outline" as const;
  }
}

export function VerificationsPage() {
  const { session } = useAuth();
  const { toast } = useToast();

  const [tab, setTab] = useState<VerificationTab>("QUEUE");
  const [students, setStudents] = useState<UniversityStudent[]>([]);
  const [history, setHistory] = useState<VerificationHistoryItem[]>([]);
  const [universities, setUniversities] = useState<University[]>([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);

  const [search, setSearch] = useState("");
  const [universityFilter, setUniversityFilter] = useState("ALL");
  const [statusFilter, setStatusFilter] = useState<"PENDING_QUEUE" | "ALL" | VerificationStatus>(
    "PENDING_QUEUE"
  );

  const [selectedStudent, setSelectedStudent] = useState<UniversityStudent | null>(null);
  const [approveTarget, setApproveTarget] = useState<UniversityStudent | null>(null);
  const [decisionTarget, setDecisionTarget] = useState<{
    student: UniversityStudent;
    decision: "REJECT" | "NEEDS_REVIEW";
  } | null>(null);
  const [reason, setReason] = useState("");
  const [busy, setBusy] = useState(false);

  const loadData = useCallback(async () => {
    if (!session) return;
    setLoading(true);
    setError(null);
    try {
      const [studentRows, historyRows, uniRows] = await Promise.all([
        fetchUniversityStudents(session),
        fetchVerificationHistory(session),
        session.role === "SUPER_ADMIN" ? fetchUniversities() : Promise.resolve([]),
      ]);
      setStudents(studentRows);
      setHistory(historyRows);
      setUniversities(uniRows);
    } catch (err) {
      setError(err instanceof Error ? err.message : "Failed to load verification requests.");
    } finally {
      setLoading(false);
    }
  }, [session]);

  useEffect(() => {
    loadData();
  }, [loadData]);

  const filteredStudents = useMemo(() => {
    const q = search.trim().toLowerCase();
    return students.filter((s) => {
      if (universityFilter !== "ALL" && s.universityId !== universityFilter) return false;
      if (statusFilter === "PENDING_QUEUE") {
        if (s.verificationStatus !== "PENDING" && s.verificationStatus !== "NEEDS_REVIEW") {
          return false;
        }
      } else if (statusFilter !== "ALL" && s.verificationStatus !== statusFilter) {
        return false;
      }
      if (!q) return true;
      return (
        s.fullName.toLowerCase().includes(q) ||
        s.studentId.toLowerCase().includes(q) ||
        s.email.toLowerCase().includes(q)
      );
    });
  }, [students, search, universityFilter, statusFilter]);

  const filteredHistory = useMemo(() => {
    const q = search.trim().toLowerCase();
    return history.filter((h) => {
      if (universityFilter !== "ALL" && h.universityId !== universityFilter) return false;
      if (!q) return true;
      return (
        h.summary.toLowerCase().includes(q) ||
        h.actorEmail.toLowerCase().includes(q) ||
        h.action.toLowerCase().includes(q)
      );
    });
  }, [history, search, universityFilter]);

  const handleApprove = async () => {
    if (!approveTarget) return;
    setBusy(true);
    try {
      await reviewStudentVerification({
        studentUid: approveTarget.uid,
        decision: "APPROVE",
      });
      toast({
        title: "Student verified",
        description: `${approveTarget.fullName} is now verified for ${approveTarget.universityName}.`,
        variant: "success",
      });
      setApproveTarget(null);
      setSelectedStudent(null);
      await loadData();
    } catch (err) {
      toast({
        title: "Approval failed",
        description: err instanceof Error ? err.message : undefined,
        variant: "error",
      });
    } finally {
      setBusy(false);
    }
  };

  const handleDecisionWithReason = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!decisionTarget) return;
    if (reason.trim().length < 3) {
      toast({
        title: "Reason required",
        description: "Please provide a clear explanation for the student.",
        variant: "error",
      });
      return;
    }

    setBusy(true);
    try {
      await reviewStudentVerification({
        studentUid: decisionTarget.student.uid,
        decision: decisionTarget.decision,
        reason: reason.trim(),
      });
      toast({
        title:
          decisionTarget.decision === "REJECT"
            ? "Verification rejected"
            : "Additional information requested",
        description: decisionTarget.student.fullName,
        variant: "success",
      });
      setDecisionTarget(null);
      setSelectedStudent(null);
      await loadData();
    } catch (err) {
      toast({
        title: "Action failed",
        description: err instanceof Error ? err.message : undefined,
        variant: "error",
      });
    } finally {
      setBusy(false);
    }
  };

  const queueColumns: DataTableColumn<UniversityStudent>[] = [
    {
      key: "student",
      header: "Student",
      render: (s) => (
        <div>
          <p className="font-semibold text-foreground">{s.fullName}</p>
          <p className="text-xs text-muted-foreground">{s.email}</p>
        </div>
      ),
    },
    {
      key: "institution",
      header: "University & Student ID",
      render: (s) => (
        <div>
          <p className="text-sm font-medium text-foreground">{s.universityName || s.universityId}</p>
          <p className="font-mono text-xs text-muted-foreground">ID: {s.studentId || "—"}</p>
        </div>
      ),
    },
    {
      key: "program",
      header: "Program",
      render: (s) => (
        <div className="text-xs text-muted-foreground">
          <p>{s.course || "Not specified"}</p>
          <p>{s.enrollmentYear ? `Class of ${s.enrollmentYear}` : "Year not set"}</p>
        </div>
      ),
    },
    {
      key: "status",
      header: "Status",
      render: (s) => (
        <div>
          <Badge variant={verificationBadgeVariant(s.verificationStatus)}>
            {s.verificationStatus.replace("_", " ")}
          </Badge>
          {s.verificationMessage && (
            <p className="mt-1 max-w-[180px] truncate text-[11px] text-muted-foreground">
              {s.verificationMessage}
            </p>
          )}
        </div>
      ),
    },
    {
      key: "actions",
      header: "Actions",
      className: "text-right",
      render: (s) => (
        <div className="flex flex-wrap justify-end gap-1.5">
          <Button variant="ghost" size="sm" onClick={() => setSelectedStudent(s)}>
            <Eye className="h-3.5 w-3.5" />
            <span>Inspect</span>
          </Button>
          {s.verificationStatus !== "VERIFIED" && (
            <Button variant="secondary" size="sm" onClick={() => setApproveTarget(s)}>
              <CheckCircle2 className="h-3.5 w-3.5" />
              <span>Approve</span>
            </Button>
          )}
          <Button
            variant="outline"
            size="sm"
            onClick={() => {
              setDecisionTarget({ student: s, decision: "NEEDS_REVIEW" });
              setReason("");
            }}
          >
            <MessageSquareWarning className="h-3.5 w-3.5 text-amber-600" />
            <span>Request Info</span>
          </Button>
          {s.verificationStatus !== "REJECTED" && (
            <Button
              variant="destructive"
              size="sm"
              onClick={() => {
                setDecisionTarget({ student: s, decision: "REJECT" });
                setReason("");
              }}
            >
              <XCircle className="h-3.5 w-3.5" />
              <span>Reject</span>
            </Button>
          )}
        </div>
      ),
    },
  ];

  const historyColumns: DataTableColumn<VerificationHistoryItem>[] = [
    {
      key: "action",
      header: "Event",
      render: (h) => <Badge variant="outline">{h.action.replace(/_/g, " ")}</Badge>,
    },
    {
      key: "summary",
      header: "Summary",
      render: (h) => <span className="text-sm text-foreground">{h.summary}</span>,
    },
    {
      key: "actor",
      header: "Reviewed By",
      render: (h) => <span className="text-xs text-muted-foreground">{h.actorEmail || "—"}</span>,
    },
    {
      key: "time",
      header: "When",
      render: (h) => (
        <span className="text-xs text-muted-foreground">
          {formatRelativeTime(h.createdAtMillis)}
        </span>
      ),
    },
  ];

  const pendingCount = students.filter(
    (s) => s.verificationStatus === "PENDING" || s.verificationStatus === "NEEDS_REVIEW"
  ).length;
  const verifiedCount = students.filter((s) => s.verificationStatus === "VERIFIED").length;
  const rejectedCount = students.filter((s) => s.verificationStatus === "REJECTED").length;

  return (
    <div className="space-y-6">
      <div className="flex flex-col gap-4 sm:flex-row sm:items-center sm:justify-between">
        <div>
          <h2 className="text-2xl font-bold tracking-tight text-foreground">
            Student Verifications
          </h2>
          <p className="text-sm text-muted-foreground">
            Verify institution-linked student applications before unlocking campus resources.
          </p>
        </div>
        <Button variant="outline" size="sm" onClick={loadData} disabled={loading}>
          <RefreshCw className={`h-4 w-4 ${loading ? "animate-spin" : ""}`} />
          <span>Refresh</span>
        </Button>
      </div>

      {error && (
        <div className="flex items-start gap-2.5 rounded-xl border border-destructive/30 bg-destructive/10 p-4 text-sm text-destructive">
          <AlertCircle className="mt-0.5 h-4 w-4 shrink-0" />
          <span>{error}</span>
        </div>
      )}

      <div className="grid grid-cols-1 gap-4 sm:grid-cols-3">
        <StatCard
          title="Pending Review"
          value={pendingCount}
          subtitle="PENDING & NEEDS_REVIEW"
          icon={Clock}
          accent="warning"
        />
        <StatCard
          title="Verified Students"
          value={verifiedCount}
          subtitle="Approved affiliations"
          icon={ShieldCheck}
          accent="success"
        />
        <StatCard
          title="Rejected Applications"
          value={rejectedCount}
          subtitle="Account remains active for personal use"
          icon={UserCheck}
          accent="primary"
        />
      </div>

      <div className="flex gap-2 border-b border-border">
        <button
          type="button"
          onClick={() => setTab("QUEUE")}
          className={`flex items-center gap-2 border-b-2 px-4 py-2.5 text-sm font-medium transition-colors ${
            tab === "QUEUE"
              ? "border-primary text-primary"
              : "border-transparent text-muted-foreground hover:text-foreground"
          }`}
        >
          <span>Applications</span>
          {pendingCount > 0 && <Badge variant="warning">{pendingCount}</Badge>}
        </button>
        <button
          type="button"
          onClick={() => setTab("HISTORY")}
          className={`flex items-center gap-2 border-b-2 px-4 py-2.5 text-sm font-medium transition-colors ${
            tab === "HISTORY"
              ? "border-primary text-primary"
              : "border-transparent text-muted-foreground hover:text-foreground"
          }`}
        >
          <History className="h-4 w-4" />
          <span>Verification History ({history.length})</span>
        </button>
      </div>

      {tab === "QUEUE" ? (
        <DataTable
          data={filteredStudents}
          columns={queueColumns}
          keyExtractor={(s) => s.uid}
          loading={loading}
          searchPlaceholder="Search by student name, student ID, or email…"
          searchValue={search}
          onSearchChange={setSearch}
          emptyTitle="No verification applications found"
          emptyDescription="Pending university student applications will appear here."
          toolbarExtra={
            <div className="flex flex-wrap items-center gap-2">
              {session?.role === "SUPER_ADMIN" && universities.length > 0 && (
                <select
                  value={universityFilter}
                  onChange={(e) => setUniversityFilter(e.target.value)}
                  className="h-8 rounded-md border border-input bg-card px-2.5 text-xs focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-ring"
                >
                  <option value="ALL">All Universities</option>
                  {universities.map((u) => (
                    <option key={u.universityId} value={u.universityId}>
                      {u.universityName}
                    </option>
                  ))}
                </select>
              )}
              {(["PENDING_QUEUE", "ALL", "VERIFIED", "REJECTED"] as const).map((st) => (
                <Button
                  key={st}
                  variant={statusFilter === st ? "default" : "outline"}
                  size="sm"
                  onClick={() => setStatusFilter(st)}
                >
                  {st === "PENDING_QUEUE" ? "Pending Queue" : st}
                </Button>
              ))}
            </div>
          }
        />
      ) : (
        <DataTable
          data={filteredHistory}
          columns={historyColumns}
          keyExtractor={(h) => h.id}
          loading={loading}
          searchPlaceholder="Search verification history…"
          searchValue={search}
          onSearchChange={setSearch}
          emptyTitle="No verification history yet"
          emptyDescription="Approvals, rejections, and info requests are logged automatically."
        />
      )}

      {/* Inspect Student Application Modal */}
      <Modal
        open={Boolean(selectedStudent)}
        title={selectedStudent?.fullName || "Student Application"}
        description={selectedStudent?.email || ""}
        onClose={() => setSelectedStudent(null)}
      >
        {selectedStudent && (
          <div className="space-y-4 text-sm">
            <div className="grid grid-cols-1 gap-3 rounded-lg bg-muted/50 p-4 sm:grid-cols-2">
              <div>
                <p className="text-xs text-muted-foreground">University</p>
                <p className="font-medium">{selectedStudent.universityName}</p>
              </div>
              <div>
                <p className="text-xs text-muted-foreground">Submitted Student ID</p>
                <p className="font-mono font-medium">{selectedStudent.studentId || "—"}</p>
              </div>
              <div>
                <p className="text-xs text-muted-foreground">Institutional Email</p>
                <p className="font-medium">{selectedStudent.universityEmail || "Same as login"}</p>
              </div>
              <div>
                <p className="text-xs text-muted-foreground">Course / Enrollment Year</p>
                <p className="font-medium">
                  {[selectedStudent.course, selectedStudent.enrollmentYear]
                    .filter(Boolean)
                    .join(" · ") || "Not specified"}
                </p>
              </div>
              <div>
                <p className="text-xs text-muted-foreground">Current Status</p>
                <Badge variant={verificationBadgeVariant(selectedStudent.verificationStatus)}>
                  {selectedStudent.verificationStatus}
                </Badge>
              </div>
              <div>
                <p className="text-xs text-muted-foreground">Submitted</p>
                <p className="font-medium">{formatRelativeTime(selectedStudent.createdAtMillis)}</p>
              </div>
            </div>

            {selectedStudent.verificationMessage && (
              <div className="rounded-lg border border-border bg-muted/40 p-3 text-xs">
                <span className="font-semibold">Note / Reason: </span>
                {selectedStudent.verificationMessage}
              </div>
            )}

            <div className="flex flex-wrap justify-end gap-2 pt-2">
              {selectedStudent.verificationStatus !== "VERIFIED" && (
                <Button
                  variant="secondary"
                  onClick={() => setApproveTarget(selectedStudent)}
                  disabled={busy}
                >
                  Approve Student
                </Button>
              )}
              <Button
                variant="outline"
                onClick={() => {
                  setDecisionTarget({ student: selectedStudent, decision: "NEEDS_REVIEW" });
                  setReason("");
                }}
                disabled={busy}
              >
                Request Info
              </Button>
              {selectedStudent.verificationStatus !== "REJECTED" && (
                <Button
                  variant="destructive"
                  onClick={() => {
                    setDecisionTarget({ student: selectedStudent, decision: "REJECT" });
                    setReason("");
                  }}
                  disabled={busy}
                >
                  Reject
                </Button>
              )}
            </div>
          </div>
        )}
      </Modal>

      <ConfirmDialog
        open={Boolean(approveTarget)}
        title="Approve Student Verification"
        description={`Confirm that ${approveTarget?.fullName} (ID: ${approveTarget?.studentId}) belongs to ${approveTarget?.universityName}? This unlocks institutional resources and records your approval in the audit log.`}
        confirmLabel={busy ? "Approving…" : "Approve Student"}
        onCancel={() => setApproveTarget(null)}
        onConfirm={handleApprove}
      />

      <Modal
        open={Boolean(decisionTarget)}
        title={
          decisionTarget?.decision === "REJECT"
            ? "Reject Student Verification"
            : "Request Additional Information"
        }
        description={
          decisionTarget?.decision === "REJECT"
            ? "The student's personal account stays active, and they can review/resubmit their university details."
            : "Sets status to NEEDS_REVIEW and shows your message to the student."
        }
        maxWidth="max-w-md"
        onClose={() => setDecisionTarget(null)}
      >
        <form onSubmit={handleDecisionWithReason} className="space-y-4">
          <div className="space-y-1.5">
            <Label htmlFor="verification-reason">Message / Reason *</Label>
            <Input
              id="verification-reason"
              required
              value={reason}
              onChange={(e) => setReason(e.target.value)}
              placeholder={
                decisionTarget?.decision === "REJECT"
                  ? "e.g., Student ID does not match registrar records"
                  : "e.g., Please update your official university email address"
              }
            />
          </div>
          <div className="flex justify-end gap-2">
            <Button type="button" variant="outline" onClick={() => setDecisionTarget(null)}>
              Cancel
            </Button>
            <Button
              type="submit"
              variant={decisionTarget?.decision === "REJECT" ? "destructive" : "default"}
              disabled={busy}
            >
              {busy ? "Submitting…" : "Submit Decision"}
            </Button>
          </div>
        </form>
      </Modal>
    </div>
  );
}
