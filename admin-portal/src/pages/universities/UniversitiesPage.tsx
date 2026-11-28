import React, { useCallback, useEffect, useMemo, useState } from "react";
import {
  AlertCircle,
  Ban,
  Building2,
  CheckCircle2,
  Clock,
  Edit3,
  Eye,
  Globe,
  Mail,
  MapPin,
  Phone,
  Plus,
  RefreshCw,
  ShieldCheck,
  XCircle,
} from "lucide-react";
import { DataTable, type DataTableColumn } from "@/components/common/DataTable";
import { StatCard } from "@/components/common/StatCard";
import { Badge } from "@/components/ui/badge";
import { Button } from "@/components/ui/button";
import { Card, CardContent, CardDescription, CardHeader, CardTitle } from "@/components/ui/card";
import { Input, Label } from "@/components/ui/input";
import { Modal } from "@/components/ui/modal";
import { useToast } from "@/components/ui/toast";
import {
  changeUniversityStatus,
  fetchInstitutionRequests,
  fetchUniversities,
  fetchUniversityStatistics,
  reviewInstitutionRequest,
  saveUniversity,
} from "@/services/universityService";
import type {
  InstitutionRequest,
  University,
  UniversityStatistics,
  UniversityStatus,
  UpsertUniversityInput,
} from "@/types/university";
import { formatRelativeTime } from "@/utils/cn";

type PageTab = "DIRECTORY" | "REQUESTS";

const EMPTY_FORM: UpsertUniversityInput = {
  universityName: "",
  institutionCode: "",
  officialEmailDomains: [],
  logoUrl: "",
  website: "",
  country: "",
  state: "",
  city: "",
  address: "",
  contactEmail: "",
  contactPhone: "",
  status: "ACTIVE",
  verificationEnabled: true,
};

function statusBadgeVariant(status: UniversityStatus | string) {
  switch (status) {
    case "ACTIVE":
    case "APPROVED":
      return "success" as const;
    case "PENDING":
    case "PENDING_REVIEW":
      return "warning" as const;
    case "REJECTED":
    case "SUSPENDED":
      return "destructive" as const;
    default:
      return "outline" as const;
  }
}

export function UniversitiesPage() {
  const { toast } = useToast();

  const [tab, setTab] = useState<PageTab>("DIRECTORY");
  const [universities, setUniversities] = useState<University[]>([]);
  const [requests, setRequests] = useState<InstitutionRequest[]>([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);

  const [search, setSearch] = useState("");
  const [statusFilter, setStatusFilter] = useState<"ALL" | UniversityStatus>("ALL");

  // Add / Edit modal
  const [formOpen, setFormOpen] = useState(false);
  const [editingUniId, setEditingUniId] = useState<string | undefined>(undefined);
  const [formState, setFormState] = useState<UpsertUniversityInput>(EMPTY_FORM);
  const [domainsInput, setDomainsInput] = useState("");
  const [saving, setSaving] = useState(false);

  // Details modal
  const [selectedUni, setSelectedUni] = useState<University | null>(null);
  const [uniStats, setUniStats] = useState<UniversityStatistics | null>(null);
  const [statsLoading, setStatsLoading] = useState(false);

  // Reason modal for reject/suspend or request review
  const [statusAction, setStatusAction] = useState<{
    type: "UNI_STATUS" | "REQ_REJECT";
    id: string;
    name: string;
    targetStatus?: UniversityStatus;
  } | null>(null);
  const [actionReason, setActionReason] = useState("");
  const [actionBusy, setActionBusy] = useState(false);

  const loadData = useCallback(async () => {
    setLoading(true);
    setError(null);
    try {
      const [unis, reqs] = await Promise.all([
        fetchUniversities(),
        fetchInstitutionRequests(),
      ]);
      setUniversities(unis);
      setRequests(reqs);
    } catch (err) {
      setError(err instanceof Error ? err.message : "Failed to load universities.");
    } finally {
      setLoading(false);
    }
  }, []);

  useEffect(() => {
    loadData();
  }, [loadData]);

  const filteredUniversities = useMemo(() => {
    const q = search.trim().toLowerCase();
    return universities.filter((u) => {
      if (statusFilter !== "ALL" && u.status !== statusFilter) return false;
      if (!q) return true;
      return (
        u.universityName.toLowerCase().includes(q) ||
        u.institutionCode.toLowerCase().includes(q) ||
        u.city.toLowerCase().includes(q) ||
        u.officialEmailDomains.some((d) => d.includes(q))
      );
    });
  }, [universities, search, statusFilter]);

  const filteredRequests = useMemo(() => {
    const q = search.trim().toLowerCase();
    return requests.filter((r) => {
      if (!q) return true;
      return (
        r.universityName.toLowerCase().includes(q) ||
        r.contactEmail.toLowerCase().includes(q) ||
        r.officialDomain.toLowerCase().includes(q)
      );
    });
  }, [requests, search]);

  const pendingRequestCount = useMemo(
    () => requests.filter((r) => r.status === "PENDING_REVIEW").length,
    [requests]
  );

  const openCreateModal = () => {
    setEditingUniId(undefined);
    setFormState(EMPTY_FORM);
    setDomainsInput("");
    setFormOpen(true);
  };

  const openEditModal = (uni: University) => {
    setEditingUniId(uni.universityId);
    setFormState({
      universityId: uni.universityId,
      universityName: uni.universityName,
      institutionCode: uni.institutionCode,
      officialEmailDomains: uni.officialEmailDomains,
      logoUrl: uni.logoUrl,
      website: uni.website,
      country: uni.country,
      state: uni.state,
      city: uni.city,
      address: uni.address,
      contactEmail: uni.contactEmail,
      contactPhone: uni.contactPhone,
      status: uni.status,
      verificationEnabled: uni.verificationEnabled,
    });
    setDomainsInput(uni.officialEmailDomains.join(", "));
    setFormOpen(true);
  };

  const openDetailsModal = async (uni: University) => {
    setSelectedUni(uni);
    setUniStats(null);
    setStatsLoading(true);
    try {
      const stats = await fetchUniversityStatistics(uni.universityId);
      setUniStats(stats);
    } catch (err) {
      toast({
        title: "Could not load university statistics",
        description: err instanceof Error ? err.message : undefined,
        variant: "error",
      });
    } finally {
      setStatsLoading(false);
    }
  };

  const handleSaveUniversity = async (e: React.FormEvent) => {
    e.preventDefault();
    const domains = domainsInput
      .split(",")
      .map((s) => s.trim().toLowerCase())
      .filter(Boolean);

    setSaving(true);
    try {
      await saveUniversity({
        ...formState,
        universityId: editingUniId,
        officialEmailDomains: domains,
      });
      toast({
        title: editingUniId ? "University updated" : "University registered",
        description: `${formState.universityName} has been saved via trusted backend functions.`,
        variant: "success",
      });
      setFormOpen(false);
      await loadData();
    } catch (err) {
      toast({
        title: "Failed to save university",
        description: err instanceof Error ? err.message : "Unknown error",
        variant: "error",
      });
    } finally {
      setSaving(false);
    }
  };

  const handleImmediateStatusChange = async (
    uni: University,
    targetStatus: UniversityStatus
  ) => {
    if (targetStatus === "REJECTED" || targetStatus === "SUSPENDED") {
      setStatusAction({
        type: "UNI_STATUS",
        id: uni.universityId,
        name: uni.universityName,
        targetStatus,
      });
      setActionReason("");
      return;
    }

    try {
      await changeUniversityStatus(uni.universityId, targetStatus);
      toast({
        title: `University set to ${targetStatus}`,
        description: uni.universityName,
        variant: "success",
      });
      await loadData();
      if (selectedUni?.universityId === uni.universityId) {
        setSelectedUni((prev) => (prev ? { ...prev, status: targetStatus } : null));
      }
    } catch (err) {
      toast({
        title: "Status update failed",
        description: err instanceof Error ? err.message : undefined,
        variant: "error",
      });
    }
  };

  const handleApproveRequest = async (req: InstitutionRequest) => {
    try {
      const res = await reviewInstitutionRequest({
        requestId: req.requestId,
        decision: "APPROVE",
      });
      toast({
        title: "Institution onboarding approved",
        description: `${req.universityName} is now active (${res.universityId}).`,
        variant: "success",
      });
      await loadData();
    } catch (err) {
      toast({
        title: "Approval failed",
        description: err instanceof Error ? err.message : undefined,
        variant: "error",
      });
    }
  };

  const handleConfirmReasonAction = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!statusAction) return;
    if (actionReason.trim().length < 3) {
      toast({
        title: "Reason required",
        description: "Please provide a clear reason (at least 3 characters).",
        variant: "error",
      });
      return;
    }

    setActionBusy(true);
    try {
      if (statusAction.type === "UNI_STATUS" && statusAction.targetStatus) {
        await changeUniversityStatus(
          statusAction.id,
          statusAction.targetStatus,
          actionReason.trim()
        );
        toast({
          title: `University ${statusAction.targetStatus.toLowerCase()}`,
          description: statusAction.name,
          variant: "success",
        });
      } else if (statusAction.type === "REQ_REJECT") {
        await reviewInstitutionRequest({
          requestId: statusAction.id,
          decision: "REJECT",
          reason: actionReason.trim(),
        });
        toast({
          title: "Onboarding request rejected",
          description: statusAction.name,
          variant: "success",
        });
      }
      setStatusAction(null);
      await loadData();
    } catch (err) {
      toast({
        title: "Action failed",
        description: err instanceof Error ? err.message : undefined,
        variant: "error",
      });
    } finally {
      setActionBusy(false);
    }
  };

  const uniColumns: DataTableColumn<University>[] = [
    {
      key: "name",
      header: "Institution",
      render: (u) => (
        <div>
          <p className="font-semibold text-foreground">{u.universityName}</p>
          <p className="text-xs text-muted-foreground">
            {u.institutionCode}
            {u.city || u.country ? ` · ${[u.city, u.country].filter(Boolean).join(", ")}` : ""}
          </p>
        </div>
      ),
    },
    {
      key: "domains",
      header: "Domains & Contact",
      render: (u) => (
        <div className="space-y-0.5 text-xs">
          <p className="text-foreground">{u.contactEmail || "—"}</p>
          <p className="text-muted-foreground">
            {u.officialEmailDomains.length > 0 ? u.officialEmailDomains.join(", ") : "No domain listed"}
          </p>
        </div>
      ),
    },
    {
      key: "status",
      header: "Status",
      render: (u) => (
        <div className="flex flex-col gap-1">
          <Badge variant={statusBadgeVariant(u.status)}>{u.status}</Badge>
          <span className="text-[11px] text-muted-foreground">
            {u.verificationEnabled ? "Verification On" : "Verification Off"}
          </span>
        </div>
      ),
    },
    {
      key: "actions",
      header: "Actions",
      className: "text-right",
      render: (u) => (
        <div className="flex flex-wrap justify-end gap-1.5">
          <Button variant="ghost" size="sm" onClick={() => openDetailsModal(u)} title="View details">
            <Eye className="h-3.5 w-3.5" />
            <span>Details</span>
          </Button>
          <Button variant="outline" size="sm" onClick={() => openEditModal(u)} title="Edit">
            <Edit3 className="h-3.5 w-3.5" />
            <span>Edit</span>
          </Button>
          {u.status === "PENDING" && (
            <Button
              variant="secondary"
              size="sm"
              onClick={() => handleImmediateStatusChange(u, "ACTIVE")}
            >
              Approve
            </Button>
          )}
          {u.status === "ACTIVE" ? (
            <Button
              variant="outline"
              size="sm"
              onClick={() => handleImmediateStatusChange(u, "SUSPENDED")}
            >
              <Ban className="h-3.5 w-3.5 text-destructive" />
              <span>Suspend</span>
            </Button>
          ) : (
            <Button
              variant="outline"
              size="sm"
              onClick={() => handleImmediateStatusChange(u, "ACTIVE")}
            >
              <CheckCircle2 className="h-3.5 w-3.5 text-emerald-600" />
              <span>Activate</span>
            </Button>
          )}
        </div>
      ),
    },
  ];

  const reqColumns: DataTableColumn<InstitutionRequest>[] = [
    {
      key: "institution",
      header: "Requested University",
      render: (r) => (
        <div>
          <p className="font-semibold text-foreground">{r.universityName}</p>
          <p className="text-xs text-muted-foreground">
            {r.officialDomain ? `Domain: ${r.officialDomain}` : "No domain provided"}
          </p>
        </div>
      ),
    },
    {
      key: "contact",
      header: "Requester Email",
      render: (r) => <span className="text-xs text-foreground">{r.contactEmail}</span>,
    },
    {
      key: "submitted",
      header: "Submitted",
      render: (r) => (
        <span className="text-xs text-muted-foreground">
          {formatRelativeTime(r.createdAtMillis)}
        </span>
      ),
    },
    {
      key: "status",
      header: "Status",
      render: (r) => (
        <div>
          <Badge variant={statusBadgeVariant(r.status)}>{r.status.replace("_", " ")}</Badge>
          {r.rejectionReason && (
            <p className="mt-1 max-w-[180px] truncate text-[11px] text-destructive">
              {r.rejectionReason}
            </p>
          )}
        </div>
      ),
    },
    {
      key: "actions",
      header: "Actions",
      className: "text-right",
      render: (r) =>
        r.status === "PENDING_REVIEW" ? (
          <div className="flex justify-end gap-1.5">
            <Button variant="secondary" size="sm" onClick={() => handleApproveRequest(r)}>
              <CheckCircle2 className="h-3.5 w-3.5" />
              <span>Approve</span>
            </Button>
            <Button
              variant="destructive"
              size="sm"
              onClick={() => {
                setStatusAction({
                  type: "REQ_REJECT",
                  id: r.requestId,
                  name: r.universityName,
                });
                setActionReason("");
              }}
            >
              <XCircle className="h-3.5 w-3.5" />
              <span>Reject</span>
            </Button>
          </div>
        ) : (
          <span className="text-xs text-muted-foreground">Reviewed</span>
        ),
    },
  ];

  return (
    <div className="space-y-6">
      <div className="flex flex-col gap-4 sm:flex-row sm:items-center sm:justify-between">
        <div>
          <h2 className="text-2xl font-bold tracking-tight text-foreground">
            University Management
          </h2>
          <p className="text-sm text-muted-foreground">
            Register participating institutions, manage status, and review onboarding requests.
          </p>
        </div>
        <div className="flex flex-wrap items-center gap-2">
          <Button variant="outline" size="sm" onClick={loadData} disabled={loading}>
            <RefreshCw className={`h-4 w-4 ${loading ? "animate-spin" : ""}`} />
            <span>Refresh</span>
          </Button>
          <Button size="sm" onClick={openCreateModal}>
            <Plus className="h-4 w-4" />
            <span>Add University</span>
          </Button>
        </div>
      </div>

      {error && (
        <div className="flex items-start gap-2.5 rounded-xl border border-destructive/30 bg-destructive/10 p-4 text-sm text-destructive">
          <AlertCircle className="mt-0.5 h-4 w-4 shrink-0" />
          <span>{error}</span>
        </div>
      )}

      {/* Summary Stats */}
      <div className="grid grid-cols-1 gap-4 sm:grid-cols-3">
        <StatCard
          title="Partner Universities"
          value={universities.length}
          subtitle={`${universities.filter((u) => u.status === "ACTIVE").length} active`}
          icon={Building2}
          accent="primary"
        />
        <StatCard
          title="Suspended / Pending"
          value={universities.filter((u) => u.status !== "ACTIVE").length}
          subtitle="Non-active institutions"
          icon={ShieldCheck}
          accent="warning"
        />
        <StatCard
          title="Onboarding Requests"
          value={pendingRequestCount}
          subtitle="Pending Super Admin review"
          icon={Clock}
          accent="secondary"
        />
      </div>

      {/* Tabs */}
      <div className="flex gap-2 border-b border-border">
        <button
          type="button"
          onClick={() => setTab("DIRECTORY")}
          className={`border-b-2 px-4 py-2.5 text-sm font-medium transition-colors ${
            tab === "DIRECTORY"
              ? "border-primary text-primary"
              : "border-transparent text-muted-foreground hover:text-foreground"
          }`}
        >
          University Directory ({universities.length})
        </button>
        <button
          type="button"
          onClick={() => setTab("REQUESTS")}
          className={`flex items-center gap-2 border-b-2 px-4 py-2.5 text-sm font-medium transition-colors ${
            tab === "REQUESTS"
              ? "border-primary text-primary"
              : "border-transparent text-muted-foreground hover:text-foreground"
          }`}
        >
          <span>Onboarding Requests</span>
          {pendingRequestCount > 0 && <Badge variant="warning">{pendingRequestCount}</Badge>}
        </button>
      </div>

      {tab === "DIRECTORY" ? (
        <DataTable
          data={filteredUniversities}
          columns={uniColumns}
          keyExtractor={(u) => u.universityId}
          loading={loading}
          searchPlaceholder="Search by name, code, city, or domain…"
          searchValue={search}
          onSearchChange={setSearch}
          emptyTitle="No universities found"
          emptyDescription="Register a new partner university or adjust your status filter."
          toolbarExtra={
            <div className="flex flex-wrap gap-1.5">
              {(["ALL", "ACTIVE", "PENDING", "SUSPENDED", "REJECTED"] as const).map((status) => (
                <Button
                  key={status}
                  variant={statusFilter === status ? "default" : "outline"}
                  size="sm"
                  onClick={() => setStatusFilter(status)}
                >
                  {status}
                </Button>
              ))}
            </div>
          }
        />
      ) : (
        <DataTable
          data={filteredRequests}
          columns={reqColumns}
          keyExtractor={(r) => r.requestId}
          loading={loading}
          searchPlaceholder="Search onboarding requests…"
          searchValue={search}
          onSearchChange={setSearch}
          emptyTitle="No onboarding requests"
          emptyDescription="Requests submitted by students from the Android app will appear here."
        />
      )}

      {/* Add / Edit University Modal */}
      <Modal
        open={formOpen}
        title={editingUniId ? "Edit University" : "Register New University"}
        description="Only Super Admins can create or modify authorized CampusFlow partner institutions."
        onClose={() => setFormOpen(false)}
      >
        <form onSubmit={handleSaveUniversity} className="space-y-4">
          <div className="grid grid-cols-1 gap-4 sm:grid-cols-2">
            <div className="space-y-1.5 sm:col-span-2">
              <Label htmlFor="uni-name">University Name *</Label>
              <Input
                id="uni-name"
                required
                value={formState.universityName}
                onChange={(e) =>
                  setFormState((s) => ({ ...s, universityName: e.target.value }))
                }
                placeholder="e.g., Northbridge Institute of Technology"
              />
            </div>

            <div className="space-y-1.5">
              <Label htmlFor="uni-code">Institution Code *</Label>
              <Input
                id="uni-code"
                required
                value={formState.institutionCode}
                onChange={(e) =>
                  setFormState((s) => ({ ...s, institutionCode: e.target.value.toUpperCase() }))
                }
                placeholder="e.g., NIT01"
              />
            </div>

            <div className="space-y-1.5">
              <Label htmlFor="uni-status">Status *</Label>
              <select
                id="uni-status"
                value={formState.status}
                onChange={(e) =>
                  setFormState((s) => ({
                    ...s,
                    status: e.target.value as UniversityStatus,
                  }))
                }
                className="flex h-9 w-full rounded-md border border-input bg-card px-3 text-sm focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-ring"
              >
                <option value="ACTIVE">ACTIVE</option>
                <option value="PENDING">PENDING</option>
                <option value="SUSPENDED">SUSPENDED</option>
                <option value="REJECTED">REJECTED</option>
              </select>
            </div>

            <div className="space-y-1.5 sm:col-span-2">
              <Label htmlFor="uni-domains">Official Email Domains (comma-separated)</Label>
              <Input
                id="uni-domains"
                value={domainsInput}
                onChange={(e) => setDomainsInput(e.target.value)}
                placeholder="e.g., northbridge.edu, students.northbridge.edu"
              />
            </div>

            <div className="space-y-1.5">
              <Label htmlFor="uni-email">Contact Email *</Label>
              <Input
                id="uni-email"
                type="email"
                required
                value={formState.contactEmail}
                onChange={(e) => setFormState((s) => ({ ...s, contactEmail: e.target.value }))}
                placeholder="registrar@university.edu"
              />
            </div>

            <div className="space-y-1.5">
              <Label htmlFor="uni-phone">Contact Phone</Label>
              <Input
                id="uni-phone"
                value={formState.contactPhone}
                onChange={(e) => setFormState((s) => ({ ...s, contactPhone: e.target.value }))}
                placeholder="+1 555 010 2020"
              />
            </div>

            <div className="space-y-1.5">
              <Label htmlFor="uni-website">Website</Label>
              <Input
                id="uni-website"
                value={formState.website}
                onChange={(e) => setFormState((s) => ({ ...s, website: e.target.value }))}
                placeholder="https://university.edu"
              />
            </div>

            <div className="space-y-1.5">
              <Label htmlFor="uni-logo">Logo URL</Label>
              <Input
                id="uni-logo"
                value={formState.logoUrl}
                onChange={(e) => setFormState((s) => ({ ...s, logoUrl: e.target.value }))}
                placeholder="https://…"
              />
            </div>

            <div className="space-y-1.5">
              <Label htmlFor="uni-city">City</Label>
              <Input
                id="uni-city"
                value={formState.city}
                onChange={(e) => setFormState((s) => ({ ...s, city: e.target.value }))}
              />
            </div>

            <div className="space-y-1.5">
              <Label htmlFor="uni-state">State / Province</Label>
              <Input
                id="uni-state"
                value={formState.state}
                onChange={(e) => setFormState((s) => ({ ...s, state: e.target.value }))}
              />
            </div>

            <div className="space-y-1.5">
              <Label htmlFor="uni-country">Country</Label>
              <Input
                id="uni-country"
                value={formState.country}
                onChange={(e) => setFormState((s) => ({ ...s, country: e.target.value }))}
              />
            </div>

            <div className="space-y-1.5">
              <Label htmlFor="uni-address">Address</Label>
              <Input
                id="uni-address"
                value={formState.address}
                onChange={(e) => setFormState((s) => ({ ...s, address: e.target.value }))}
              />
            </div>
          </div>

          <label className="flex items-center gap-2 text-sm text-foreground">
            <input
              type="checkbox"
              checked={formState.verificationEnabled}
              onChange={(e) =>
                setFormState((s) => ({ ...s, verificationEnabled: e.target.checked }))
              }
              className="h-4 w-4 rounded border-input text-primary"
            />
            <span>Require university verification for student access</span>
          </label>

          <div className="flex justify-end gap-2 pt-2">
            <Button type="button" variant="outline" onClick={() => setFormOpen(false)}>
              Cancel
            </Button>
            <Button type="submit" disabled={saving}>
              {saving ? "Saving…" : editingUniId ? "Save Changes" : "Register University"}
            </Button>
          </div>
        </form>
      </Modal>

      {/* University Details & Live Stats Modal */}
      <Modal
        open={Boolean(selectedUni)}
        title={selectedUni?.universityName || "University Details"}
        description={selectedUni ? `ID: ${selectedUni.universityId} · Code: ${selectedUni.institutionCode}` : ""}
        onClose={() => setSelectedUni(null)}
      >
        {selectedUni && (
          <div className="space-y-5">
            <div className="flex flex-wrap items-center justify-between gap-2">
              <Badge variant={statusBadgeVariant(selectedUni.status)}>{selectedUni.status}</Badge>
              <div className="flex gap-2">
                <Button
                  variant="outline"
                  size="sm"
                  onClick={() => {
                    setSelectedUni(null);
                    openEditModal(selectedUni);
                  }}
                >
                  Edit Details
                </Button>
                {selectedUni.status !== "ACTIVE" && (
                  <Button
                    size="sm"
                    onClick={() => handleImmediateStatusChange(selectedUni, "ACTIVE")}
                  >
                    Activate
                  </Button>
                )}
                {selectedUni.status === "ACTIVE" && (
                  <Button
                    variant="destructive"
                    size="sm"
                    onClick={() => handleImmediateStatusChange(selectedUni, "SUSPENDED")}
                  >
                    Suspend
                  </Button>
                )}
              </div>
            </div>

            {selectedUni.statusReason && (
              <div className="rounded-lg border border-destructive/30 bg-destructive/10 p-3 text-xs text-destructive">
                Status reason: {selectedUni.statusReason}
              </div>
            )}

            <Card>
              <CardHeader className="pb-3">
                <CardTitle>Institution Telemetry</CardTitle>
                <CardDescription>Live Firestore counts scoped to this university</CardDescription>
              </CardHeader>
              <CardContent>
                {statsLoading ? (
                  <p className="text-xs text-muted-foreground">Loading statistics…</p>
                ) : uniStats ? (
                  <div className="grid grid-cols-2 gap-3 sm:grid-cols-4">
                    <div className="rounded-lg bg-muted/60 p-3">
                      <p className="text-[11px] text-muted-foreground">Students</p>
                      <p className="mt-1 text-lg font-bold">{uniStats.totalStudents}</p>
                    </div>
                    <div className="rounded-lg bg-muted/60 p-3">
                      <p className="text-[11px] text-muted-foreground">Verified</p>
                      <p className="mt-1 text-lg font-bold text-emerald-600">
                        {uniStats.verifiedStudents}
                      </p>
                    </div>
                    <div className="rounded-lg bg-muted/60 p-3">
                      <p className="text-[11px] text-muted-foreground">Pending</p>
                      <p className="mt-1 text-lg font-bold text-amber-600">
                        {uniStats.pendingVerifications}
                      </p>
                    </div>
                    <div className="rounded-lg bg-muted/60 p-3">
                      <p className="text-[11px] text-muted-foreground">Faculty / Courses</p>
                      <p className="mt-1 text-lg font-bold">
                        {uniStats.facultyCount} / {uniStats.coursesCount}
                      </p>
                    </div>
                  </div>
                ) : null}
              </CardContent>
            </Card>

            <div className="grid grid-cols-1 gap-3 text-sm sm:grid-cols-2">
              <div className="flex items-center gap-2 text-muted-foreground">
                <Mail className="h-4 w-4 shrink-0" />
                <span>{selectedUni.contactEmail || "No contact email"}</span>
              </div>
              <div className="flex items-center gap-2 text-muted-foreground">
                <Phone className="h-4 w-4 shrink-0" />
                <span>{selectedUni.contactPhone || "No phone"}</span>
              </div>
              <div className="flex items-center gap-2 text-muted-foreground">
                <Globe className="h-4 w-4 shrink-0" />
                <span>{selectedUni.website || "No website"}</span>
              </div>
              <div className="flex items-center gap-2 text-muted-foreground">
                <MapPin className="h-4 w-4 shrink-0" />
                <span>
                  {[selectedUni.city, selectedUni.state, selectedUni.country]
                    .filter(Boolean)
                    .join(", ") || "Location not specified"}
                </span>
              </div>
            </div>
          </div>
        )}
      </Modal>

      {/* Reason Modal for Suspend / Reject */}
      <Modal
        open={Boolean(statusAction)}
        title={
          statusAction?.type === "REQ_REJECT"
            ? "Reject Onboarding Request"
            : `Set ${statusAction?.name} to ${statusAction?.targetStatus}`
        }
        description="This action is logged to the immutable platform audit log."
        maxWidth="max-w-md"
        onClose={() => setStatusAction(null)}
      >
        <form onSubmit={handleConfirmReasonAction} className="space-y-4">
          <div className="space-y-1.5">
            <Label htmlFor="action-reason">Reason *</Label>
            <Input
              id="action-reason"
              required
              value={actionReason}
              onChange={(e) => setActionReason(e.target.value)}
              placeholder="Provide a clear administrative reason…"
            />
          </div>
          <div className="flex justify-end gap-2">
            <Button type="button" variant="outline" onClick={() => setStatusAction(null)}>
              Cancel
            </Button>
            <Button type="submit" variant="destructive" disabled={actionBusy}>
              {actionBusy ? "Submitting…" : "Confirm"}
            </Button>
          </div>
        </form>
      </Modal>
    </div>
  );
}
