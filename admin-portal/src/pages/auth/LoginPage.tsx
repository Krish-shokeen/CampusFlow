import React, { useEffect, useState } from "react";
import { useNavigate } from "react-router-dom";
import { AlertCircle, Eye, EyeOff, Lock, Mail, Moon, ShieldCheck, Sun } from "lucide-react";
import { Button } from "@/components/ui/button";
import { Card, CardContent, CardDescription, CardHeader, CardTitle } from "@/components/ui/card";
import { Input, Label } from "@/components/ui/input";
import { useToast } from "@/components/ui/toast";
import { useAuth } from "@/context/AuthContext";
import { useTheme } from "@/context/ThemeContext";
import { isFirebaseConfigured } from "@/firebase/config";

export function LoginPage() {
  const { session, loading, authError, signIn, sendPasswordReset, clearAuthError } = useAuth();
  const { theme, toggleTheme } = useTheme();
  const { toast } = useToast();
  const navigate = useNavigate();

  const [email, setEmail] = useState("");
  const [password, setPassword] = useState("");
  const [showPassword, setShowPassword] = useState(false);
  const [submitting, setSubmitting] = useState(false);
  const [formError, setFormError] = useState<string | null>(null);
  const [resetMode, setResetMode] = useState(false);

  useEffect(() => {
    if (!loading && session) {
      navigate("/dashboard", { replace: true });
    }
  }, [loading, session, navigate]);

  const activeError = formError || authError;

  const handleSubmit = async (e: React.FormEvent) => {
    e.preventDefault();
    setFormError(null);
    clearAuthError();

    const cleanEmail = email.trim();
    if (!cleanEmail) {
      setFormError("Please enter your administrator email address.");
      return;
    }

    if (resetMode) {
      setSubmitting(true);
      try {
        await sendPasswordReset(cleanEmail);
        toast({
          title: "Password reset email sent",
          description: `Check ${cleanEmail} for instructions to reset your password.`,
          variant: "success",
        });
        setResetMode(false);
      } catch (err) {
        setFormError(err instanceof Error ? err.message : "Failed to send password reset email.");
      } finally {
        setSubmitting(false);
      }
      return;
    }

    if (!password) {
      setFormError("Please enter your password.");
      return;
    }

    setSubmitting(true);
    try {
      const signedIn = await signIn(cleanEmail, password);
      toast({
        title: "Signed in successfully",
        description: `Authenticated as ${signedIn.role === "SUPER_ADMIN" ? "Super Admin" : "University Admin"}`,
        variant: "success",
      });
      navigate("/dashboard", { replace: true });
    } catch (err) {
      setFormError(err instanceof Error ? err.message : "Unable to authenticate.");
    } finally {
      setSubmitting(false);
    }
  };

  return (
    <div className="relative flex min-h-screen flex-col items-center justify-center bg-background px-4 py-12">
      <div className="absolute right-4 top-4">
        <Button variant="outline" size="icon" onClick={toggleTheme} aria-label="Toggle theme">
          {theme === "dark" ? <Sun className="h-4 w-4" /> : <Moon className="h-4 w-4" />}
        </Button>
      </div>

      <div className="w-full max-w-md space-y-6">
        {/* Brand Header */}
        <div className="flex flex-col items-center text-center">
          <div className="flex h-12 w-12 items-center justify-center rounded-xl bg-primary text-primary-foreground shadow-md">
            <ShieldCheck className="h-6 w-6" />
          </div>
          <h1 className="mt-4 text-2xl font-bold tracking-tight text-foreground">
            CampusFlow Admin Portal
          </h1>
          <p className="mt-1 text-sm text-muted-foreground">
            Multi-university administration &amp; verification control plane
          </p>
        </div>

        {!isFirebaseConfigured && (
          <div className="rounded-xl border border-amber-500/40 bg-amber-500/10 p-4 text-xs text-amber-800 dark:text-amber-200">
            <p className="font-semibold">Firebase Web Configuration Required</p>
            <p className="mt-1 leading-relaxed">
              Copy <code className="font-mono">admin-portal/.env.example</code> to{" "}
              <code className="font-mono">admin-portal/.env</code> and add your Firebase Web App
              credentials for project <code className="font-mono">campusflow-c936d</code>.
            </p>
          </div>
        )}

        <Card className="shadow-md">
          <CardHeader>
            <CardTitle>{resetMode ? "Reset Administrator Password" : "Sign In"}</CardTitle>
            <CardDescription>
              {resetMode
                ? "Enter your administrator email to receive a Firebase password reset link."
                : "Restricted to authorized Super Admins and University Admins."}
            </CardDescription>
          </CardHeader>
          <CardContent>
            <form onSubmit={handleSubmit} className="space-y-4">
              <div className="space-y-2">
                <Label htmlFor="admin-email">Work or Institutional Email</Label>
                <div className="relative">
                  <Mail className="pointer-events-none absolute left-3 top-2.5 h-4 w-4 text-muted-foreground" />
                  <Input
                    id="admin-email"
                    type="email"
                    autoComplete="email"
                    placeholder="admin@campusflow.app"
                    value={email}
                    onChange={(e) => setEmail(e.target.value)}
                    className="pl-9"
                  />
                </div>
              </div>

              {!resetMode && (
                <div className="space-y-2">
                  <div className="flex items-center justify-between">
                    <Label htmlFor="admin-password">Password</Label>
                    <button
                      type="button"
                      onClick={() => {
                        setResetMode(true);
                        setFormError(null);
                      }}
                      className="text-xs font-medium text-primary hover:underline"
                    >
                      Forgot password?
                    </button>
                  </div>
                  <div className="relative">
                    <Lock className="pointer-events-none absolute left-3 top-2.5 h-4 w-4 text-muted-foreground" />
                    <Input
                      id="admin-password"
                      type={showPassword ? "text" : "password"}
                      autoComplete="current-password"
                      placeholder="••••••••••••"
                      value={password}
                      onChange={(e) => setPassword(e.target.value)}
                      className="pl-9 pr-10"
                    />
                    <button
                      type="button"
                      onClick={() => setShowPassword((prev) => !prev)}
                      className="absolute right-3 top-2.5 text-muted-foreground hover:text-foreground"
                      aria-label={showPassword ? "Hide password" : "Show password"}
                    >
                      {showPassword ? <EyeOff className="h-4 w-4" /> : <Eye className="h-4 w-4" />}
                    </button>
                  </div>
                </div>
              )}

              {activeError && (
                <div className="flex items-start gap-2 rounded-lg border border-destructive/30 bg-destructive/10 p-3 text-xs text-destructive">
                  <AlertCircle className="mt-0.5 h-4 w-4 shrink-0" />
                  <span>{activeError}</span>
                </div>
              )}

              <Button type="submit" className="w-full" disabled={submitting}>
                {submitting
                  ? resetMode
                    ? "Sending Reset Link…"
                    : "Verifying Credentials & Claims…"
                  : resetMode
                    ? "Send Password Reset Link"
                    : "Sign In to Admin Portal"}
              </Button>

              {resetMode && (
                <Button
                  type="button"
                  variant="ghost"
                  className="w-full"
                  onClick={() => {
                    setResetMode(false);
                    setFormError(null);
                  }}
                >
                  Back to Sign In
                </Button>
              )}
            </form>
          </CardContent>
        </Card>

        <p className="text-center text-xs text-muted-foreground">
          Public registration is disabled. Administrator roles are provisioned exclusively via
          verified Firebase Custom Claims (<code className="font-mono">SUPER_ADMIN</code> /{" "}
          <code className="font-mono">UNIVERSITY_ADMIN</code>).
        </p>
      </div>
    </div>
  );
}
