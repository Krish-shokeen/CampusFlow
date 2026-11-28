import React, { useCallback, useEffect, useState } from "react";
import { Link } from "react-router-dom";
import {
  AlertCircle,
  Building2,
  KeyRound,
  RefreshCw,
  Save,
  Settings,
  ShieldCheck,
  User,
} from "lucide-react";
import { Badge } from "@/components/ui/badge";
import { Button } from "@/components/ui/button";
import { Card, CardContent, CardDescription, CardHeader, CardTitle } from "@/components/ui/card";
import { Input, Label } from "@/components/ui/input";
import { useToast } from "@/components/ui/toast";
import { useAuth } from "@/context/AuthContext";
import {
  fetchPlatformSettings,
  savePlatformSettings,
  saveUniversitySettings,
} from "@/services/settingsService";
import { fetchUniversities } from "@/services/universityService";
import type { PlatformSettings } from "@/types/academics";
import type { University } from "@/types/university";

export function SettingsPage() {
  const { session, sendPasswordReset } = useAuth();
  const { toast } = useToast();

  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);
  const [resettingPassword, setResettingPassword] = useState(false);

  // University settings state
  const [universities, setUniversities] = useState<University[]>([]);
  const [selectedUniId, setSelectedUniId] = useState<string>(session?.universityId || "");
  const [activeUniversity, setActiveUniversity] = useState<University | null>(null);
  const [contactEmail, setContactEmail] = useState("");
  const [contactPhone, setContactPhone] = useState("");
  const [website, setWebsite] = useState("");
  const [city, setCity] = useState("");
  const [stateName, setStateName] = useState("");
  const [country, setCountry] = useState("");
  const [address, setAddress] = useState("");
  const [verificationEnabled, setVerificationEnabled] = useState(true);
  const [savingUni, setSavingUni] = useState(false);

  // Platform settings state (Super Admin only)
  const [platformSettings, setPlatformSettings] = useState<PlatformSettings>({
    platformName: "CampusFlow",
    supportEmail: "support@campusflow.app",
    allowInstitutionOnboardingRequests: true,
    requireManualStudentVerification: true,
    maintenanceNotice: "",
  });
  const [savingPlatform, setSavingPlatform] = useState(false);

  const hydrateUniversityForm = (uni: University | null) => {
    setActiveUniversity(uni);
    setContactEmail(uni?.contactEmail || "");
    setContactPhone(uni?.contactPhone || "");
    setWebsite(uni?.website || "");
    setCity(uni?.city || "");
    setStateName(uni?.state || "");
    setCountry(uni?.country || "");
    setAddress(uni?.address || "");
    setVerificationEnabled(uni?.verificationEnabled ?? true);
  };

  const loadSettings = useCallback(async () => {
    if (!session) return;
    setLoading(true);
    setError(null);
    try {
      if (session.role === "SUPER_ADMIN") {
        const [uniList, globalCfg] = await Promise.all([
          fetchUniversities(),
          fetchPlatformSettings(),
        ]);
        setUniversities(uniList);
        setPlatformSettings(globalCfg);

        const targetId = selectedUniId || uniList[0]?.universityId || "";
        if (targetId && !selectedUniId) {
          setSelectedUniId(targetId);
        }
        const matched = uniList.find((u) => u.universityId === targetId) || null;
        hydrateUniversityForm(matched);
      } else if (session.universityId) {
        const uniList = await fetchUniversities();
        const uni = uniList.find((u) => u.universityId === session.universityId) || null;
        hydrateUniversityForm(uni);
      }
    } catch (err) {
      setError(err instanceof Error ? err.message : "Failed to load settings.");
    } finally {
      setLoading(false);
    }
  }, [session, selectedUniId]);

  useEffect(() => {
    void loadSettings();
  }, [loadSettings]);

  const handleUniversityChange = (nextId: string) => {
    setSelectedUniId(nextId);
    const matched = universities.find((u) => u.universityId === nextId) || null;
    hydrateUniversityForm(matched);
  };

  const handlePasswordReset = async () => {
    if (!session?.email) return;
    setResettingPassword(true);
    try {
      await sendPasswordReset(session.email);
      toast({
        variant: "success",
        title: "Password reset email sent",
        description: `Check ${session.email} for the secure password reset link.`,
      });
    } catch (err) {
      toast({
        variant: "error",
        title: "Could not send reset email",
        description: err instanceof Error ? err.message : "Unknown error.",
      });
    } finally {
      setResettingPassword(false);
    }
  };

  const handleSaveUniversity = async (e: React.FormEvent) => {
    e.preventDefault();
    const targetUniId = activeUniversity?.universityId || selectedUniId;
    if (!targetUniId) return;

    setSavingUni(true);
    try {
      await saveUniversitySettings({
        universityId: targetUniId,
        contactEmail: contactEmail.trim(),
        contactPhone: contactPhone.trim(),
        website: website.trim(),
        city: city.trim(),
        state: stateName.trim(),
        country: country.trim(),
        address: address.trim(),
        verificationEnabled,
      });
      toast({
        variant: "success",
        title: "University settings updated",
        description: "Institutional contact and verification settings have been saved.",
      });
      await loadSettings();
    } catch (err) {
      toast({
        variant: "error",
        title: "Failed to save university settings",
        description: err instanceof Error ? err.message : "Unknown error.",
      });
    } finally {
      setSavingUni(false);
    }
  };

  const handleSavePlatform = async (e: React.FormEvent) => {
    e.preventDefault();
    setSavingPlatform(true);
    try {
      await savePlatformSettings(platformSettings);
      toast({
        variant: "success",
        title: "Platform settings saved",
        description: "Global CampusFlow configuration updated.",
      });
    } catch (err) {
      toast({
        variant: "error",
        title: "Failed to save platform settings",
        description: err instanceof Error ? err.message : "Unknown error.",
      });
    } finally {
      setSavingPlatform(false);
    }
  };

  if (!session) return null;

  return (
    <div className="space-y-6">
      <div className="flex flex-col gap-3 sm:flex-row sm:items-center sm:justify-between">
        <div>
          <h2 className="text-xl font-bold tracking-tight text-foreground">
            Portal & Institutional Settings
          </h2>
          <p className="text-sm text-muted-foreground">
            Manage your administrator security credentials, university profile, and platform controls.
          </p>
        </div>
        <Button variant="outline" size="sm" onClick={() => void loadSettings()} disabled={loading}>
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

      {/* Administrator Profile Card */}
      <Card>
        <CardHeader>
          <div className="flex items-center justify-between gap-4">
            <div className="flex items-center gap-2.5">
              <div className="flex h-9 w-9 items-center justify-center rounded-lg bg-primary/10 text-primary">
                <User className="h-4 w-4" />
              </div>
              <div>
                <CardTitle>Administrator Account</CardTitle>
                <CardDescription>
                  Authenticated session backed by Firebase Custom Claims.
                </CardDescription>
              </div>
            </div>
            <Badge variant={session.role === "SUPER_ADMIN" ? "default" : "secondary"}>
              {session.role === "SUPER_ADMIN" ? "Super Admin" : "University Admin"}
            </Badge>
          </div>
        </CardHeader>
        <CardContent className="space-y-4">
          <div className="grid gap-4 rounded-xl border border-border bg-muted/30 p-4 sm:grid-cols-3">
            <div>
              <p className="text-xs text-muted-foreground">Display Name</p>
              <p className="font-medium text-foreground">{session.displayName}</p>
            </div>
            <div>
              <p className="text-xs text-muted-foreground">Email Address</p>
              <p className="break-all font-medium text-foreground">{session.email}</p>
            </div>
            <div>
              <p className="text-xs text-muted-foreground">Assigned Scope</p>
              <p className="font-medium text-foreground">
                {session.role === "SUPER_ADMIN"
                  ? "Platform-Wide"
                  : activeUniversity?.universityName || session.universityId || "Unassigned"}
              </p>
            </div>
          </div>

          <div className="flex flex-wrap items-center justify-between gap-3 pt-1">
            <p className="text-xs text-muted-foreground">
              Need to rotate your credentials? Send a password reset link to your verified email.
            </p>
            <div className="flex flex-wrap items-center gap-2">
              {session.role === "SUPER_ADMIN" && (
                <Link to="/admins">
                  <Button variant="outline" size="sm">
                    <ShieldCheck className="h-4 w-4" />
                    Manage Administrators
                  </Button>
                </Link>
              )}
              <Button
                variant="outline"
                size="sm"
                onClick={() => void handlePasswordReset()}
                disabled={resettingPassword}
              >
                <KeyRound className="h-4 w-4" />
                {resettingPassword ? "Sending…" : "Send Password Reset Email"}
              </Button>
            </div>
          </div>
        </CardContent>
      </Card>

      {/* University Settings Card */}
      <Card>
        <CardHeader>
          <div className="flex flex-col gap-3 sm:flex-row sm:items-center sm:justify-between">
            <div className="flex items-center gap-2.5">
              <div className="flex h-9 w-9 items-center justify-center rounded-lg bg-emerald-500/10 text-emerald-600 dark:text-emerald-400">
                <Building2 className="h-4 w-4" />
              </div>
              <div>
                <CardTitle>University Profile & Verification Policy</CardTitle>
                <CardDescription>
                  Update institutional contact details and student verification requirements.
                </CardDescription>
              </div>
            </div>
            {session.role === "SUPER_ADMIN" && universities.length > 0 && (
              <select
                value={selectedUniId}
                onChange={(e) => handleUniversityChange(e.target.value)}
                className="h-9 w-full rounded-md border border-input bg-card px-3 text-sm text-foreground shadow-sm focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-ring sm:w-64"
                aria-label="Select university for settings"
              >
                {universities.map((u) => (
                  <option key={u.universityId} value={u.universityId}>
                    {u.universityName}
                  </option>
                ))}
              </select>
            )}
          </div>
        </CardHeader>
        <CardContent>
          {activeUniversity ? (
            <form onSubmit={handleSaveUniversity} className="space-y-4">
              <div className="grid gap-4 sm:grid-cols-2">
                <div className="space-y-1.5">
                  <Label>Institution Name</Label>
                  <Input value={activeUniversity.universityName} disabled />
                </div>
                <div className="space-y-1.5">
                  <Label>Institution Code</Label>
                  <Input value={activeUniversity.institutionCode} disabled />
                </div>
              </div>

              <div className="grid gap-4 sm:grid-cols-3">
                <div className="space-y-1.5">
                  <Label htmlFor="uniContactEmail">Contact Email</Label>
                  <Input
                    id="uniContactEmail"
                    type="email"
                    value={contactEmail}
                    onChange={(e) => setContactEmail(e.target.value)}
                    placeholder="registrar@university.edu"
                  />
                </div>
                <div className="space-y-1.5">
                  <Label htmlFor="uniContactPhone">Contact Phone</Label>
                  <Input
                    id="uniContactPhone"
                    value={contactPhone}
                    onChange={(e) => setContactPhone(e.target.value)}
                    placeholder="+91-000-000-0000"
                  />
                </div>
                <div className="space-y-1.5">
                  <Label htmlFor="uniWebsite">Official Website</Label>
                  <Input
                    id="uniWebsite"
                    value={website}
                    onChange={(e) => setWebsite(e.target.value)}
                    placeholder="https://university.edu"
                  />
                </div>
              </div>

              <div className="grid gap-4 sm:grid-cols-3">
                <div className="space-y-1.5">
                  <Label htmlFor="uniCity">City</Label>
                  <Input
                    id="uniCity"
                    value={city}
                    onChange={(e) => setCity(e.target.value)}
                    placeholder="Gurugram"
                  />
                </div>
                <div className="space-y-1.5">
                  <Label htmlFor="uniState">State / Region</Label>
                  <Input
                    id="uniState"
                    value={stateName}
                    onChange={(e) => setStateName(e.target.value)}
                    placeholder="Haryana"
                  />
                </div>
                <div className="space-y-1.5">
                  <Label htmlFor="uniCountry">Country</Label>
                  <Input
                    id="uniCountry"
                    value={country}
                    onChange={(e) => setCountry(e.target.value)}
                    placeholder="India"
                  />
                </div>
              </div>

              <div className="space-y-1.5">
                <Label htmlFor="uniAddress">Campus Address</Label>
                <Input
                  id="uniAddress"
                  value={address}
                  onChange={(e) => setAddress(e.target.value)}
                  placeholder="Main institutional campus address"
                />
              </div>

              <label className="flex cursor-pointer items-start gap-3 rounded-xl border border-border bg-muted/30 p-3.5 text-sm">
                <input
                  type="checkbox"
                  checked={verificationEnabled}
                  onChange={(e) => setVerificationEnabled(e.target.checked)}
                  className="mt-1 rounded border-border"
                />
                <div>
                  <span className="font-medium text-foreground">
                    Require Institutional Student Verification
                  </span>
                  <p className="text-xs text-muted-foreground">
                    Students selecting this university in the Android app stay in PENDING status until approved by an administrator.
                  </p>
                </div>
              </label>

              <div className="flex justify-end">
                <Button type="submit" disabled={savingUni}>
                  <Save className="h-4 w-4" />
                  {savingUni ? "Saving…" : "Save University Settings"}
                </Button>
              </div>
            </form>
          ) : (
            <p className="text-sm text-muted-foreground">
              {loading
                ? "Loading institutional settings…"
                : "No university selected or assigned to this account."}
            </p>
          )}
        </CardContent>
      </Card>

      {/* Global Platform Settings (Super Admin Only) */}
      {session.role === "SUPER_ADMIN" && (
        <Card>
          <CardHeader>
            <div className="flex items-center gap-2.5">
              <div className="flex h-9 w-9 items-center justify-center rounded-lg bg-amber-500/10 text-amber-600 dark:text-amber-400">
                <Settings className="h-4 w-4" />
              </div>
              <div>
                <CardTitle>Platform-Wide Controls</CardTitle>
                <CardDescription>
                  Global governance settings for CampusFlow multi-university onboarding.
                </CardDescription>
              </div>
            </div>
          </CardHeader>
          <CardContent>
            <form onSubmit={handleSavePlatform} className="space-y-4">
              <div className="grid gap-4 sm:grid-cols-2">
                <div className="space-y-1.5">
                  <Label htmlFor="platformName">Platform Display Name</Label>
                  <Input
                    id="platformName"
                    value={platformSettings.platformName}
                    onChange={(e) =>
                      setPlatformSettings((prev) => ({ ...prev, platformName: e.target.value }))
                    }
                    required
                  />
                </div>
                <div className="space-y-1.5">
                  <Label htmlFor="supportEmail">Platform Support Email</Label>
                  <Input
                    id="supportEmail"
                    type="email"
                    value={platformSettings.supportEmail}
                    onChange={(e) =>
                      setPlatformSettings((prev) => ({ ...prev, supportEmail: e.target.value }))
                    }
                    required
                  />
                </div>
              </div>

              <div className="grid gap-3 sm:grid-cols-2">
                <label className="flex cursor-pointer items-start gap-3 rounded-xl border border-border bg-muted/30 p-3.5 text-sm">
                  <input
                    type="checkbox"
                    checked={platformSettings.allowInstitutionOnboardingRequests}
                    onChange={(e) =>
                      setPlatformSettings((prev) => ({
                        ...prev,
                        allowInstitutionOnboardingRequests: e.target.checked,
                      }))
                    }
                    className="mt-1 rounded border-border"
                  />
                  <div>
                    <span className="font-medium text-foreground">
                      Allow Institution Onboarding Requests
                    </span>
                    <p className="text-xs text-muted-foreground">
                      Permit Android users to submit new university requests when unlisted.
                    </p>
                  </div>
                </label>

                <label className="flex cursor-pointer items-start gap-3 rounded-xl border border-border bg-muted/30 p-3.5 text-sm">
                  <input
                    type="checkbox"
                    checked={platformSettings.requireManualStudentVerification}
                    onChange={(e) =>
                      setPlatformSettings((prev) => ({
                        ...prev,
                        requireManualStudentVerification: e.target.checked,
                      }))
                    }
                    className="mt-1 rounded border-border"
                  />
                  <div>
                    <span className="font-medium text-foreground">
                      Enforce Manual Student Verification
                    </span>
                    <p className="text-xs text-muted-foreground">
                      Require admin approval before institutional access is granted.
                    </p>
                  </div>
                </label>
              </div>

              <div className="space-y-1.5">
                <Label htmlFor="maintenanceNotice">Global Maintenance / System Notice</Label>
                <textarea
                  id="maintenanceNotice"
                  rows={2}
                  value={platformSettings.maintenanceNotice}
                  onChange={(e) =>
                    setPlatformSettings((prev) => ({ ...prev, maintenanceNotice: e.target.value }))
                  }
                  className="flex w-full rounded-md border border-input bg-card px-3 py-2 text-sm text-foreground shadow-sm placeholder:text-muted-foreground focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-ring"
                  placeholder="Optional banner notice for platform maintenance or announcements…"
                />
              </div>

              <div className="flex justify-end">
                <Button type="submit" disabled={savingPlatform}>
                  <Save className="h-4 w-4" />
                  {savingPlatform ? "Saving…" : "Save Platform Settings"}
                </Button>
              </div>
            </form>
          </CardContent>
        </Card>
      )}
    </div>
  );
}
