// @vitest-environment jsdom
import "@testing-library/jest-dom/vitest";
import { cleanup, render, screen } from "@testing-library/react";
import { MemoryRouter, Route, Routes } from "react-router-dom";
import { afterEach, describe, expect, it, vi } from "vitest";
import type { AdminSession } from "../src/types/auth";

const mockUseAuth = vi.fn();

vi.mock("@/context/AuthContext", () => ({
  useAuth: () => mockUseAuth(),
}));

vi.mock("@/layouts/AdminLayout", () => ({
  AdminLayout: ({ children }: { children: React.ReactNode }) => (
    <div data-testid="admin-layout">{children}</div>
  ),
}));

import { ProtectedRoute } from "../src/routes/ProtectedRoute";

afterEach(() => {
  cleanup();
  vi.clearAllMocks();
});

describe("ProtectedRoute RBAC guard", () => {
  it("redirects unauthenticated visitors to /login", () => {
    mockUseAuth.mockReturnValue({ session: null, loading: false });

    render(
      <MemoryRouter initialEntries={["/dashboard"]}>
        <Routes>
          <Route path="/login" element={<div>Login Screen</div>} />
          <Route
            path="/dashboard"
            element={
              <ProtectedRoute>
                <div>Dashboard Content</div>
              </ProtectedRoute>
            }
          />
        </Routes>
      </MemoryRouter>
    );

    expect(screen.getByText("Login Screen")).toBeInTheDocument();
    expect(screen.queryByText("Dashboard Content")).not.toBeInTheDocument();
  });

  it("blocks UNIVERSITY_ADMIN from SUPER_ADMIN-only routes", () => {
    const uniAdminSession: AdminSession = {
      uid: "u1",
      email: "registrar@uni.edu",
      displayName: "Uni Admin",
      role: "UNIVERSITY_ADMIN",
      universityId: "uni-1",
      universityName: "Test University",
    };
    mockUseAuth.mockReturnValue({ session: uniAdminSession, loading: false });

    render(
      <MemoryRouter initialEntries={["/universities"]}>
        <ProtectedRoute allowedRoles={["SUPER_ADMIN"]}>
          <div>Universities Management</div>
        </ProtectedRoute>
      </MemoryRouter>
    );

    expect(screen.queryByText("Universities Management")).not.toBeInTheDocument();
    expect(screen.getByText(/Access Restricted/i)).toBeInTheDocument();
  });

  it("renders protected view when role matches allowedRoles", () => {
    const superSession: AdminSession = {
      uid: "s1",
      email: "super@campusflow.app",
      displayName: "Super Admin",
      role: "SUPER_ADMIN",
      universityId: null,
      universityName: null,
    };
    mockUseAuth.mockReturnValue({ session: superSession, loading: false });

    render(
      <MemoryRouter initialEntries={["/universities"]}>
        <ProtectedRoute allowedRoles={["SUPER_ADMIN"]}>
          <div>Universities Management</div>
        </ProtectedRoute>
      </MemoryRouter>
    );

    expect(screen.getByText("Universities Management")).toBeInTheDocument();
  });
});
