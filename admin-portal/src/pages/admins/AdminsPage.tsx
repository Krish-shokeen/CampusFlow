import React, { useCallback, useEffect, useMemo, useState } from "react";
import { AlertCircle, Ban, Check, CheckCircle2, Copy, Plus, RefreshCw, ShieldCheck, UserCog } from "lucide-react";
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
  buildClaimCliCommand,
  fetchAdminProfiles,
  toggleAdminStatus,
  type AdminProfileRow,
} from "@/services/adminService";
import { fetchUniversities } from "@/services/universityService";
import type { AdminRole } from "@/types/auth";
import type { University } from "@/types/university";

export function AdminsPage() {
  const { session } = useAuth();
  const { toast } = useToast();

  const [admins, setAdmins] = useState<AdminProfileRow[]>([]);
  const [universities, setUniversities] = useState<University[]>([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);

  const [search, setSearch] = useState("");
  const [roleFilter, setRoleFilter] = useState<"ALL" | AdminRole>("ALL");

  const [createOpen, setCreateOpen] = useState(false);
  const [email, setEmail] = useState("");
  const [fullName, setFullName] = useState("");
  const [role, setRole] = useState<AdminRole>("UNIVERSITY_ADMIN");
  const [universityId, setUniversityId] = useState("");
  const [generatedCmd, setGeneratedCmd] = useState("");
  const [copiedCmd, setCopiedCmd] = useState(false);

  const [confirmToggle, setConfirmToggle] = useState<AdminProfileRow | null>(null);

  const loadData = useCallback(async () => {
    setLoading(true);
    setError(null);
    try {
      const [adminRows, uniRows] = await Promise.all([
        fetchAdminProfiles(),
        fetchUniversities(),
      ]);
      setAdmins(adminRows);
      setUniversities(uniRows.filter((u) => u.status === "ACTIVE"));
    } catch (err) {
      setError(err instanceof Error ? err.message : "Failed to load administrators.");
    } finally {
      setLoading(false);
    }
  }, []);

  useEffect(() => {
    loadData();
  }, [loadData]);

  const filteredAdmins = useMemo(() => {
    const q = search.trim().toLowerCase();
    return admins.filter((a) => {
      if (roleFilter !== "ALL" && a.role !== roleFilter) return false;
      if (!q) return true;
      return (
        a.fullName.toLowerCase().includes(q) ||
        a.email.toLowerCase().includes(q) ||
        (a.universityName || "").toLowerCase().includes(q)
      );
    });
  }, [admins, search, roleFilter]);

  const handleProvisionAdmin = (e: React.FormEvent) => {
    e.preventDefault();
    if (role === "UNIVERSITY_ADMIN" && !universityId) {
      toast({
        title: "University required",
        description: "Select an active university for a University Admin.",
        variant: "error",
      });
      return;
    }

    const cmd = buildClaimCliCommand({
      email: email.trim(),
      fullName: fullName.trim(),
      role,
      universityId: role === "UNIVERSITY_ADMIN" ? universityId : null,
    });
    setGeneratedCmd(cmd);
    setCopiedCmd(false);
  };

  const handleCopyCommand = async () => {
    if (!generatedCmd) return;
    await navigator.clipboard.writeText(generatedCmd);
    setCopiedCmd(true);
    toast({
      title: "CLI command copied",
      description: "Run it in Backend/functions to assign Firebase Custom Claims.",
      variant: "success",
    });
  };

  const handleConfirmToggle = async () => {
    if (!confirmToggle) return;
    const nextActive = !confirmToggle.isActive;
    try {
      await toggleAdminStatus(confirmToggle.uid, nextActive);
      toast({
        title: nextActive ? "Administrator reactivated" : "Administrator suspended",
        description: confirmToggle.email,
        variant: "success",
      });
      setConfirmToggle(null);
      await loadData();
    } catch (err) {
      toast({
        title: "Status update failed",
        description: err instanceof Error ? err.message : undefined,
        variant: "error",
      });
    }
  };

  const columns: DataTableColumn<AdminProfileRow>[] = [
    {
      key: "admin",
      header: "Administrator",
      render: (a) => (
        <div>
          <p className="font-semibold text-foreground">{a.fullName}</p>
          <p className="text-xs text-muted-foreground">{a.email}</p>
        </div>
      ),
    },
    {
      key: "role",
      header: "Role & Scope",
      render: (a) => (
        <div className="space-y-1">
          <Badge variant={a.role === "SUPER_ADMIN" ? "default" : "secondary"}>
            {a.role}
          </Badge>
          <p className="text-xs text-muted-foreground">
            {a.role === "SUPER_ADMIN"
              ? "Platform-Wide"
              : a.universityName || a.universityId || "—"}
          </p>
        </div>
      ),
    },
    {
      key: "status",
      header: "Status",
      render: (a) => (
        <Badge variant={a.isActive ? "success" : "destructive"}>
          {a.isActive ? "ACTIVE" : "SUSPENDED"}
        </Badge>
      ),
    },
    {
      key: "actions",
      header: "Actions",
      className: "text-right",
      render: (a) => {
        const isSelf = session?.uid === a.uid;
        return (
          <Button
            variant="outline"
            size="sm"
            disabled={isSelf && a.isActive}
            onClick={() => setConfirmToggle(a)}
          >
            {a.isActive ? (
              <>
                <Ban className="h-3.5 w-3.5 text-destructive" />
                <span>{isSelf ? "Current User" : "Suspend"}</span>
              </>
            ) : (
              <>
                <CheckCircle2 className="h-3.5 w-3.5 text-emerald-600" />
                <span>Reactivate</span>
              </>
            )}
          </Button>
        );
      },
    },
  ];

  return (
    <div className="space-y-6">
      <div className="flex flex-col gap-4 sm:flex-row sm:items-center sm:justify-between">
        <div>
          <h2 className="text-2xl font-bold tracking-tight text-foreground">
            Administrator Management
          </h2>
          <p className="text-sm text-muted-foreground">
            Provision Super Admins and University Admins with server-verified Firebase Custom Claims.
          </p>
        </div>
        <div className="flex flex-wrap items-center gap-2">
          <Button variant="outline" size="sm" onClick={loadData} disabled={loading}>
            <RefreshCw className={`h-4 w-4 ${loading ? "animate-spin" : ""}`} />
            <span>Refresh</span>
          </Button>
          <Button size="sm" onClick={() => setCreateOpen(true)}>
            <Plus className="h-4 w-4" />
            <span>Provision Admin</span>
          </Button>
        </div>
      </div>

      {error && (
        <div className="flex items-start gap-2.5 rounded-xl border border-destructive/30 bg-destructive/10 p-4 text-sm text-destructive">
          <AlertCircle className="mt-0.5 h-4 w-4 shrink-0" />
          <span>{error}</span>
        </div>
      )}

      <div className="grid grid-cols-1 gap-4 sm:grid-cols-3">
        <StatCard
          title="Total Administrators"
          value={admins.length}
          subtitle={`${admins.filter((a) => a.isActive).length} active accounts`}
          icon={UserCog}
          accent="primary"
        />
        <StatCard
          title="Super Admins"
          value={admins.filter((a) => a.role === "SUPER_ADMIN").length}
          subtitle="Platform owners"
          icon={ShieldCheck}
          accent="success"
        />
        <StatCard
          title="University Admins"
          value={admins.filter((a) => a.role === "UNIVERSITY_ADMIN").length}
          subtitle="Institution-scoped admins"
          icon={UserCog}
          accent="secondary"
        />
      </div>

      <DataTable
        data={filteredAdmins}
        columns={columns}
        keyExtractor={(a) => a.uid}
        loading={loading}
        searchPlaceholder="Search administrators by name, email, or university…"
        searchValue={search}
        onSearchChange={setSearch}
        emptyTitle="No administrators found"
        emptyDescription="Provision a University Admin or Super Admin to get started."
        toolbarExtra={
          <div className="flex gap-1.5">
            {(["ALL", "SUPER_ADMIN", "UNIVERSITY_ADMIN"] as const).map((r) => (
              <Button
                key={r}
                variant={roleFilter === r ? "default" : "outline"}
                size="sm"
                onClick={() => setRoleFilter(r)}
              >
                {r}
              </Button>
            ))}
          </div>
        }
      />

      <Modal
        open={createOpen}
        title="Provision Administrator"
        description="On Firebase Spark Plan, create the user in Firebase Console → Authentication, then run the generated Admin SDK script in Backend/functions."
        maxWidth="max-w-lg"
        onClose={() => {
          setCreateOpen(false);
          setGeneratedCmd("");
          setCopiedCmd(false);
        }}
      >
        <form onSubmit={handleProvisionAdmin} className="space-y-4">
          <div className="space-y-1.5">
            <Label htmlFor="admin-name">Display Name (optional)</Label>
            <Input
              id="admin-name"
              value={fullName}
              onChange={(e) => setFullName(e.target.value)}
              placeholder="Dr. Ananya Mehta"
            />
          </div>
          <div className="space-y-1.5">
            <Label htmlFor="admin-email-input">Email Address *</Label>
            <Input
              id="admin-email-input"
              type="email"
              required
              value={email}
              onChange={(e) => setEmail(e.target.value)}
              placeholder="registrar@university.edu"
            />
          </div>
          <div className="space-y-1.5">
            <Label htmlFor="admin-role-select">Role *</Label>
            <select
              id="admin-role-select"
              value={role}
              onChange={(e) => setRole(e.target.value as AdminRole)}
              className="flex h-9 w-full rounded-md border border-input bg-card px-3 text-sm focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-ring"
            >
              <option value="UNIVERSITY_ADMIN">UNIVERSITY_ADMIN</option>
              <option value="SUPER_ADMIN">SUPER_ADMIN</option>
            </select>
          </div>

          {role === "UNIVERSITY_ADMIN" && (
            <div className="space-y-1.5">
              <Label htmlFor="admin-uni-select">Assigned University *</Label>
              <select
                id="admin-uni-select"
                required
                value={universityId}
                onChange={(e) => setUniversityId(e.target.value)}
                className="flex h-9 w-full rounded-md border border-input bg-card px-3 text-sm focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-ring"
              >
                <option value="">Select an active university…</option>
                {universities.map((u) => (
                  <option key={u.universityId} value={u.universityId}>
                    {u.universityName} ({u.institutionCode})
                  </option>
                ))}
              </select>
            </div>
          )}

          {generatedCmd && (
            <div className="space-y-2 rounded-lg border border-primary/30 bg-primary/5 p-3 text-xs">
              <p className="font-semibold text-foreground">
                Run in <code className="rounded bg-muted px-1">Backend/functions</code> after creating the Auth user:
              </p>
              <pre className="overflow-x-auto rounded bg-card p-2 font-mono text-[11px] text-foreground">
                {generatedCmd}
              </pre>
              <Button type="button" variant="outline" size="sm" onClick={() => void handleCopyCommand()}>
                {copiedCmd ? <Check className="h-3.5 w-3.5" /> : <Copy className="h-3.5 w-3.5" />}
                {copiedCmd ? "Copied" : "Copy Command"}
              </Button>
            </div>
          )}

          <div className="flex justify-end gap-2 pt-2">
            <Button
              type="button"
              variant="outline"
              onClick={() => {
                setCreateOpen(false);
                setGeneratedCmd("");
              }}
            >
              Close
            </Button>
            <Button type="submit">Generate Claim Command</Button>
          </div>
        </form>
      </Modal>

      <ConfirmDialog
        open={Boolean(confirmToggle)}
        title={confirmToggle?.isActive ? "Suspend Administrator" : "Reactivate Administrator"}
        description={
          confirmToggle?.isActive
            ? `Disable sign-in access for ${confirmToggle.email}?`
            : `Restore sign-in access for ${confirmToggle?.email}?`
        }
        confirmLabel={confirmToggle?.isActive ? "Suspend" : "Reactivate"}
        destructive={Boolean(confirmToggle?.isActive)}
        onCancel={() => setConfirmToggle(null)}
        onConfirm={handleConfirmToggle}
      />
    </div>
  );
}
