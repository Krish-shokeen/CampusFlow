import React from "react";
import { Navigate, useLocation } from "react-router-dom";
import { useAuth } from "@/context/AuthContext";
import { AdminLayout } from "@/layouts/AdminLayout";
import { UnauthorizedPage } from "@/pages/common/UnauthorizedPage";
import type { AdminRole } from "@/types/auth";

export function ProtectedRoute({
  children,
  allowedRoles,
}: {
  children: React.ReactNode;
  allowedRoles?: AdminRole[];
}) {
  const { session, loading } = useAuth();
  const location = useLocation();

  if (loading) {
    return (
      <div className="flex min-h-screen items-center justify-center bg-background">
        <div className="flex flex-col items-center gap-3">
          <div className="h-8 w-8 animate-spin rounded-full border-2 border-primary border-t-transparent" />
          <p className="text-sm text-muted-foreground">Verifying administrator session…</p>
        </div>
      </div>
    );
  }

  if (!session) {
    return <Navigate to="/login" state={{ from: location }} replace />;
  }

  if (allowedRoles && !allowedRoles.includes(session.role)) {
    return (
      <AdminLayout>
        <UnauthorizedPage requiredRoles={allowedRoles} currentRole={session.role} />
      </AdminLayout>
    );
  }

  return <AdminLayout>{children}</AdminLayout>;
}
