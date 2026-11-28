import React, { useState } from "react";
import { NavLink, useLocation } from "react-router-dom";
import {
  Activity,
  BookOpen,
  Building2,
  Calendar,
  ChevronLeft,
  ChevronRight,
  FileText,
  GraduationCap,
  LayoutDashboard,
  LogOut,
  Menu,
  Moon,
  Settings,
  ShieldCheck,
  Sun,
  UserCheck,
  Users,
  X,
} from "lucide-react";
import { ConfirmDialog } from "@/components/common/ConfirmDialog";
import { Badge } from "@/components/ui/badge";
import { Button } from "@/components/ui/button";
import { useAuth } from "@/context/AuthContext";
import { useTheme } from "@/context/ThemeContext";
import type { AdminRole } from "@/types/auth";
import { cn } from "@/utils/cn";

interface NavItem {
  label: string;
  to: string;
  icon: React.ComponentType<{ className?: string }>;
  roles: AdminRole[];
  phaseTag?: string;
}

const NAV_ITEMS: NavItem[] = [
  {
    label: "Dashboard",
    to: "/dashboard",
    icon: LayoutDashboard,
    roles: ["SUPER_ADMIN", "UNIVERSITY_ADMIN"],
  },
  {
    label: "Universities",
    to: "/universities",
    icon: Building2,
    roles: ["SUPER_ADMIN"],
  },
  {
    label: "Student Verifications",
    to: "/verifications",
    icon: UserCheck,
    roles: ["SUPER_ADMIN", "UNIVERSITY_ADMIN"],
  },
  {
    label: "Students",
    to: "/students",
    icon: GraduationCap,
    roles: ["SUPER_ADMIN", "UNIVERSITY_ADMIN"],
  },
  {
    label: "Faculty",
    to: "/faculty",
    icon: Users,
    roles: ["SUPER_ADMIN", "UNIVERSITY_ADMIN"],
  },
  {
    label: "Departments",
    to: "/departments",
    icon: Building2,
    roles: ["SUPER_ADMIN", "UNIVERSITY_ADMIN"],
  },
  {
    label: "Courses",
    to: "/courses",
    icon: BookOpen,
    roles: ["SUPER_ADMIN", "UNIVERSITY_ADMIN"],
  },
  {
    label: "Semesters",
    to: "/semesters",
    icon: Calendar,
    roles: ["SUPER_ADMIN", "UNIVERSITY_ADMIN"],
  },
  {
    label: "Resources & Notices",
    to: "/resources",
    icon: FileText,
    roles: ["SUPER_ADMIN", "UNIVERSITY_ADMIN"],
  },
  {
    label: "Administrators",
    to: "/admins",
    icon: ShieldCheck,
    roles: ["SUPER_ADMIN"],
  },
  {
    label: "Audit Logs",
    to: "/audit-logs",
    icon: Activity,
    roles: ["SUPER_ADMIN", "UNIVERSITY_ADMIN"],
  },
  {
    label: "Settings",
    to: "/settings",
    icon: Settings,
    roles: ["SUPER_ADMIN", "UNIVERSITY_ADMIN"],
  },
];

export function AdminLayout({ children }: { children: React.ReactNode }) {
  const { session, signOut } = useAuth();
  const { theme, toggleTheme } = useTheme();
  const location = useLocation();
  const [collapsed, setCollapsed] = useState(false);
  const [mobileOpen, setMobileOpen] = useState(false);
  const [confirmLogout, setConfirmLogout] = useState(false);

  if (!session) return null;

  const visibleItems = NAV_ITEMS.filter((item) => item.roles.includes(session.role));
  const currentItem = visibleItems.find((item) => location.pathname.startsWith(item.to));

  const SidebarContent = (isMobile = false) => (
    <div className="flex h-full flex-col bg-card">
      {/* Brand Header */}
      <div className="flex h-16 items-center justify-between border-b border-border px-4">
        <div className="flex items-center gap-2.5 overflow-hidden">
          <div className="flex h-8 w-8 shrink-0 items-center justify-center rounded-lg bg-primary text-primary-foreground shadow-sm">
            <ShieldCheck className="h-4 w-4" />
          </div>
          {(!collapsed || isMobile) && (
            <div className="min-w-0">
              <p className="truncate text-sm font-bold tracking-tight text-foreground">
                CampusFlow
              </p>
              <p className="truncate text-[11px] text-muted-foreground">Admin Console</p>
            </div>
          )}
        </div>
        {isMobile ? (
          <Button
            variant="ghost"
            size="icon"
            onClick={() => setMobileOpen(false)}
            aria-label="Close navigation"
          >
            <X className="h-4 w-4" />
          </Button>
        ) : (
          <Button
            variant="ghost"
            size="icon"
            onClick={() => setCollapsed((prev) => !prev)}
            aria-label={collapsed ? "Expand sidebar" : "Collapse sidebar"}
          >
            {collapsed ? (
              <ChevronRight className="h-4 w-4" />
            ) : (
              <ChevronLeft className="h-4 w-4" />
            )}
          </Button>
        )}
      </div>

      {/* Role & Tenant Context Pill */}
      {(!collapsed || isMobile) && (
        <div className="border-b border-border px-4 py-3">
          <div className="rounded-lg bg-muted/70 p-2.5">
            <div className="flex items-center justify-between gap-2">
              <Badge variant={session.role === "SUPER_ADMIN" ? "default" : "secondary"}>
                {session.role === "SUPER_ADMIN" ? "Super Admin" : "University Admin"}
              </Badge>
            </div>
            <p className="mt-1.5 truncate text-xs font-medium text-foreground">
              {session.role === "SUPER_ADMIN"
                ? "Platform-Wide Scope"
                : session.universityName || session.universityId || "Assigned University"}
            </p>
          </div>
        </div>
      )}

      {/* Navigation Links */}
      <nav className="flex-1 space-y-1 overflow-y-auto p-3">
        {visibleItems.map((item) => {
          const Icon = item.icon;
          return (
            <NavLink
              key={item.to}
              to={item.to}
              onClick={() => setMobileOpen(false)}
              className={({ isActive }) =>
                cn(
                  "flex items-center justify-between rounded-lg px-3 py-2 text-sm font-medium transition-colors",
                  isActive
                    ? "bg-primary/10 text-primary"
                    : "text-muted-foreground hover:bg-muted hover:text-foreground"
                )
              }
            >
              <div className="flex items-center gap-3 overflow-hidden">
                <Icon className="h-4 w-4 shrink-0" />
                {(!collapsed || isMobile) && <span className="truncate">{item.label}</span>}
              </div>
              {(!collapsed || isMobile) && item.phaseTag && (
                <span className="rounded bg-muted px-1.5 py-0.5 text-[10px] font-semibold text-muted-foreground">
                  {item.phaseTag}
                </span>
              )}
            </NavLink>
          );
        })}
      </nav>

      {/* Footer User Card */}
      <div className="border-t border-border p-3">
        {(!collapsed || isMobile) && (
          <div className="mb-2 px-2">
            <p className="truncate text-xs font-semibold text-foreground">
              {session.displayName}
            </p>
            <p className="truncate text-[11px] text-muted-foreground">{session.email}</p>
          </div>
        )}
        <Button
          variant="outline"
          size={collapsed && !isMobile ? "icon" : "sm"}
          onClick={() => setConfirmLogout(true)}
          className="w-full justify-center"
          title="Sign Out"
        >
          <LogOut className="h-4 w-4 shrink-0" />
          {(!collapsed || isMobile) && <span>Sign Out</span>}
        </Button>
      </div>
    </div>
  );

  return (
    <div className="flex min-h-screen bg-background text-foreground">
      {/* Desktop Sidebar */}
      <aside
        className={cn(
          "hidden shrink-0 border-r border-border transition-all duration-200 lg:block",
          collapsed ? "w-[72px]" : "w-64"
        )}
      >
        <div className="sticky top-0 h-screen">{SidebarContent(false)}</div>
      </aside>

      {/* Mobile Drawer */}
      {mobileOpen && (
        <div className="fixed inset-0 z-40 flex lg:hidden">
          <div
            className="fixed inset-0 bg-black/50 backdrop-blur-xs"
            onClick={() => setMobileOpen(false)}
          />
          <aside className="relative z-50 w-72 border-r border-border bg-card shadow-xl">
            {SidebarContent(true)}
          </aside>
        </div>
      )}

      {/* Main Content Shell */}
      <div className="flex min-w-0 flex-1 flex-col">
        {/* Top Header */}
        <header className="sticky top-0 z-30 flex h-16 items-center justify-between border-b border-border bg-card/90 px-4 backdrop-blur-md sm:px-6">
          <div className="flex items-center gap-3">
            <Button
              variant="ghost"
              size="icon"
              className="lg:hidden"
              onClick={() => setMobileOpen(true)}
              aria-label="Open navigation"
            >
              <Menu className="h-5 w-5" />
            </Button>
            <div>
              <h1 className="text-base font-semibold tracking-tight text-foreground sm:text-lg">
                {currentItem?.label || "CampusFlow Admin"}
              </h1>
              <p className="hidden text-xs text-muted-foreground sm:block">
                {session.role === "SUPER_ADMIN"
                  ? "Multi-University Platform Control Center"
                  : `${session.universityName || "University"} Administration`}
              </p>
            </div>
          </div>

          <div className="flex items-center gap-2">
            <Badge
              variant={session.role === "SUPER_ADMIN" ? "default" : "secondary"}
              className="hidden sm:inline-flex"
            >
              {session.role === "SUPER_ADMIN" ? "SUPER_ADMIN" : "UNIVERSITY_ADMIN"}
            </Badge>
            <Button
              variant="outline"
              size="icon"
              onClick={toggleTheme}
              aria-label="Toggle dark mode"
              title="Toggle theme"
            >
              {theme === "dark" ? <Sun className="h-4 w-4" /> : <Moon className="h-4 w-4" />}
            </Button>
          </div>
        </header>

        {/* Page Body */}
        <main className="flex-1 p-4 sm:p-6 lg:p-8">{children}</main>
      </div>

      <ConfirmDialog
        open={confirmLogout}
        title="Sign Out of Admin Portal"
        description="Are you sure you want to end your administrator session?"
        confirmLabel="Sign Out"
        destructive
        onCancel={() => setConfirmLogout(false)}
        onConfirm={async () => {
          setConfirmLogout(false);
          await signOut();
        }}
      />
    </div>
  );
}
