import { useCallback, useEffect, useMemo, useState } from "react";
import { Activity, AlertCircle, Eye, RefreshCw, Shield, Users } from "lucide-react";
import { DataTable, type DataTableColumn } from "@/components/common/DataTable";
import { StatCard } from "@/components/common/StatCard";
import { Badge } from "@/components/ui/badge";
import { Button } from "@/components/ui/button";
import { Modal } from "@/components/ui/modal";
import { useAuth } from "@/context/AuthContext";
import { fetchAuditLogs } from "@/services/settingsService";
import { fetchUniversities } from "@/services/universityService";
import type { AuditLogEntry } from "@/types/academics";
import type { University } from "@/types/university";

function formatTimestamp(ms: number): string {
  if (!ms) return "Pending timestamp";
  return new Intl.DateTimeFormat("en-IN", {
    dateStyle: "medium",
    timeStyle: "short",
  }).format(new Date(ms));
}

function getActionBadgeVariant(
  action: string
): "default" | "success" | "warning" | "destructive" | "outline" {
  const upper = action.toUpperCase();
  if (upper.includes("REJECT") || upper.includes("SUSPEND") || upper.includes("DELETE") || upper.includes("REVOKE")) {
    return "destructive";
  }
  if (upper.includes("APPROV") || upper.includes("VERIF") || upper.includes("ACTIVAT")) {
    return "success";
  }
  if (upper.includes("UPDATE") || upper.includes("ASSIGN")) {
    return "warning";
  }
  return "default";
}

export function AuditLogsPage() {
  const { session } = useAuth();

  const [logs, setLogs] = useState<AuditLogEntry[]>([]);
  const [universities, setUniversities] = useState<University[]>([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);

  const [search, setSearch] = useState("");
  const [universityFilter, setUniversityFilter] = useState("ALL");
  const [targetTypeFilter, setTargetTypeFilter] = useState("ALL");
  const [selectedLog, setSelectedLog] = useState<AuditLogEntry | null>(null);

  const loadData = useCallback(async () => {
    if (!session) return;
    setLoading(true);
    setError(null);
    try {
      const [logRows, uniRows] = await Promise.all([
        fetchAuditLogs(session),
        session.role === "SUPER_ADMIN" ? fetchUniversities() : Promise.resolve([]),
      ]);
      setLogs(logRows);
      setUniversities(uniRows);
    } catch (err) {
      setError(err instanceof Error ? err.message : "Failed to load audit logs.");
    } finally {
      setLoading(false);
    }
  }, [session]);

  useEffect(() => {
    void loadData();
  }, [loadData]);

  const universityMap = useMemo(() => {
    const map = new Map<string, string>();
    for (const u of universities) {
      map.set(u.universityId, u.universityName);
    }
    return map;
  }, [universities]);

  const targetTypes = useMemo(() => {
    return Array.from(new Set(logs.map((l) => l.targetType).filter(Boolean))).sort();
  }, [logs]);

  const filteredLogs = useMemo(() => {
    const q = search.trim().toLowerCase();
    return logs.filter((entry) => {
      if (session?.role === "SUPER_ADMIN" && universityFilter !== "ALL") {
        if (universityFilter === "GLOBAL" && entry.universityId) return false;
        if (universityFilter !== "GLOBAL" && entry.universityId !== universityFilter) return false;
      }
      if (targetTypeFilter !== "ALL" && entry.targetType !== targetTypeFilter) {
        return false;
      }
      if (!q) return true;
      return (
        entry.action.toLowerCase().includes(q) ||
        entry.actorEmail.toLowerCase().includes(q) ||
        entry.targetType.toLowerCase().includes(q) ||
        entry.targetId.toLowerCase().includes(q) ||
        entry.summary.toLowerCase().includes(q)
      );
    });
  }, [logs, search, session?.role, targetTypeFilter, universityFilter]);

  const stats = useMemo(() => {
    const verificationEvents = logs.filter((l) => l.action.includes("STUDENT") || l.action.includes("VERIF")).length;
    const uniqueActors = new Set(logs.map((l) => l.actorUid).filter(Boolean)).size;
    const academicEvents = logs.filter((l) =>
      ["DEPARTMENT", "COURSE", "FACULTY", "RESOURCE"].includes(l.targetType)
    ).length;
    return {
      total: logs.length,
      verificationEvents,
      academicEvents,
      uniqueActors,
    };
  }, [logs]);

  const columns: DataTableColumn<AuditLogEntry>[] = [
    {
      key: "timestamp",
      header: "Timestamp",
      render: (row) => (
        <span className="whitespace-nowrap text-xs text-muted-foreground">
          {formatTimestamp(row.createdAtMillis)}
        </span>
      ),
    },
    {
      key: "actor",
      header: "Actor",
      render: (row) => (
        <div className="min-w-0">
          <p className="truncate text-sm font-medium text-foreground">
            {row.actorEmail || row.actorUid || "System"}
          </p>
          <Badge variant="outline" className="mt-1 text-[10px]">
            {row.actorRole || "SYSTEM"}
          </Badge>
        </div>
      ),
    },
    {
      key: "action",
      header: "Action",
      render: (row) => (
        <Badge variant={getActionBadgeVariant(row.action)}>{row.action}</Badge>
      ),
    },
    {
      key: "target",
      header: "Target",
      render: (row) => (
        <div>
          <p className="text-xs font-semibold text-foreground">{row.targetType}</p>
          <p className="font-mono text-[11px] text-muted-foreground">{row.targetId}</p>
        </div>
      ),
    },
    {
      key: "scope",
      header: "Scope",
      render: (row) => (
        <span className="text-xs text-muted-foreground">
          {row.universityId
            ? universityMap.get(row.universityId) || row.universityId
            : "Platform Global"}
        </span>
      ),
    },
    {
      key: "summary",
      header: "Summary",
      render: (row) => (
        <p className="max-w-xs truncate text-xs text-foreground" title={row.summary}>
          {row.summary}
        </p>
      ),
    },
    {
      key: "inspect",
      header: "Details",
      className: "text-right",
      render: (row) => (
        <div className="flex justify-end">
          <Button variant="ghost" size="sm" onClick={() => setSelectedLog(row)}>
            <Eye className="h-3.5 w-3.5" />
            Inspect
          </Button>
        </div>
      ),
    },
  ];

  return (
    <div className="space-y-6">
      <div className="flex flex-col gap-3 sm:flex-row sm:items-center sm:justify-between">
        <div>
          <h2 className="text-xl font-bold tracking-tight text-foreground">
            Immutable Audit Logs
          </h2>
          <p className="text-sm text-muted-foreground">
            Server-authored record of privileged Cloud Function actions across CampusFlow.
          </p>
        </div>
        <Button variant="outline" size="sm" onClick={() => void loadData()} disabled={loading}>
          <RefreshCw className={`h-4 w-4 ${loading ? "animate-spin" : ""}`} />
          Refresh
        </Button>
      </div>

      {error && (
        <div className="flex items-start gap-2.5 rounded-xl border border-destructive/30 bg-destructive/10 p-4 text-sm text-destructive">
          <AlertCircle className="mt-0.5 h-4 w-4 shrink-0" />
          <span>{error}</span>
        </div>
      )}

      <div className="grid gap-4 sm:grid-cols-2 lg:grid-cols-4">
        <StatCard title="Events Loaded" value={stats.total} icon={Activity} accent="primary" />
        <StatCard
          title="Verification Events"
          value={stats.verificationEvents}
          icon={Shield}
          accent="success"
        />
        <StatCard
          title="Academic Changes"
          value={stats.academicEvents}
          icon={Activity}
          accent="secondary"
        />
        <StatCard
          title="Active Admins"
          value={stats.uniqueActors}
          icon={Users}
          accent="warning"
        />
      </div>

      <DataTable
        data={filteredLogs}
        columns={columns}
        keyExtractor={(row) => row.id}
        loading={loading}
        searchPlaceholder="Search action, actor email, target ID, or summary…"
        searchValue={search}
        onSearchChange={setSearch}
        pageSize={15}
        emptyTitle="No audit events found"
        emptyDescription="Administrative operations executed through Cloud Functions appear here automatically."
        toolbarExtra={
          <div className="flex flex-wrap items-center gap-2">
            {session?.role === "SUPER_ADMIN" && (
              <select
                value={universityFilter}
                onChange={(e) => setUniversityFilter(e.target.value)}
                className="h-9 w-52 rounded-md border border-input bg-card px-3 text-sm text-foreground shadow-sm focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-ring"
                aria-label="Filter by university"
              >
                <option value="ALL">All Scopes</option>
                <option value="GLOBAL">Platform Global</option>
                {universities.map((u) => (
                  <option key={u.universityId} value={u.universityId}>
                    {u.universityName}
                  </option>
                ))}
              </select>
            )}
            <select
              value={targetTypeFilter}
              onChange={(e) => setTargetTypeFilter(e.target.value)}
              className="h-9 w-44 rounded-md border border-input bg-card px-3 text-sm text-foreground shadow-sm focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-ring"
              aria-label="Filter by target type"
            >
              <option value="ALL">All Target Types</option>
              {targetTypes.map((type) => (
                <option key={type} value={type}>
                  {type}
                </option>
              ))}
            </select>
          </div>
        }
      />

      <Modal
        open={Boolean(selectedLog)}
        onClose={() => setSelectedLog(null)}
        title="Audit Event Record"
        description="Audit logs are write-protected by Firestore Security Rules and cannot be altered."
      >
        {selectedLog && (
          <div className="space-y-3 text-sm">
            <div className="grid grid-cols-2 gap-3 rounded-lg border border-border bg-muted/30 p-3">
              <div>
                <p className="text-xs text-muted-foreground">Action</p>
                <p className="font-semibold">{selectedLog.action}</p>
              </div>
              <div>
                <p className="text-xs text-muted-foreground">Timestamp</p>
                <p className="font-medium">{formatTimestamp(selectedLog.createdAtMillis)}</p>
              </div>
              <div>
                <p className="text-xs text-muted-foreground">Actor Email</p>
                <p className="break-all font-medium">{selectedLog.actorEmail || "—"}</p>
              </div>
              <div>
                <p className="text-xs text-muted-foreground">Actor UID</p>
                <p className="break-all font-mono text-xs">{selectedLog.actorUid || "—"}</p>
              </div>
              <div>
                <p className="text-xs text-muted-foreground">Role</p>
                <p className="font-medium">{selectedLog.actorRole}</p>
              </div>
              <div>
                <p className="text-xs text-muted-foreground">University Scope</p>
                <p className="font-medium">
                  {selectedLog.universityId
                    ? universityMap.get(selectedLog.universityId) || selectedLog.universityId
                    : "Platform Global"}
                </p>
              </div>
              <div>
                <p className="text-xs text-muted-foreground">Target Type</p>
                <p className="font-medium">{selectedLog.targetType}</p>
              </div>
              <div>
                <p className="text-xs text-muted-foreground">Target ID</p>
                <p className="break-all font-mono text-xs">{selectedLog.targetId}</p>
              </div>
            </div>
            <div>
              <p className="mb-1 text-xs font-medium text-muted-foreground">Event Summary</p>
              <p className="rounded-lg border border-border p-3 text-foreground">
                {selectedLog.summary}
              </p>
            </div>
            <div className="flex justify-end pt-2">
              <Button variant="outline" onClick={() => setSelectedLog(null)}>
                Close
              </Button>
            </div>
          </div>
        )}
      </Modal>
    </div>
  );
}
