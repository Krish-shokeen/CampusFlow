import { describe, expect, it, vi } from "vitest";
import { FirebaseError } from "firebase/app";
import type { User } from "firebase/auth";
import { resolveAdminSession } from "../src/services/authService";
import { mapFirebaseError } from "../src/utils/errors";
import { cn } from "../src/utils/cn";

function makeMockUser(
  claims: Record<string, unknown>,
  overrides?: Partial<User>
): User {
  return {
    uid: "uid-test-1",
    email: "admin@campusflow.app",
    displayName: "Test Admin",
    metadata: {
      lastSignInTime: "2026-11-28T10:00:00Z",
    },
    getIdTokenResult: vi.fn().mockResolvedValue({
      claims,
    }),
    ...overrides,
  } as unknown as User;
}

describe("resolveAdminSession custom claim enforcement", () => {
  it("rejects standard users without an admin role claim", async () => {
    const user = makeMockUser({});
    await expect(resolveAdminSession(user)).rejects.toThrow(
      /does not hold Super Admin or University Admin/i
    );
  });

  it("rejects unrecognized or non-portal roles (e.g. STUDENT or FACULTY)", async () => {
    const student = makeMockUser({ role: "STUDENT" });
    const faculty = makeMockUser({ role: "FACULTY", universityId: "uni-1" });

    await expect(resolveAdminSession(student)).rejects.toThrow(/Access denied/i);
    await expect(resolveAdminSession(faculty)).rejects.toThrow(/Access denied/i);
  });

  it("rejects UNIVERSITY_ADMIN missing a universityId claim", async () => {
    const brokenUniAdmin = makeMockUser({ role: "UNIVERSITY_ADMIN" });
    await expect(resolveAdminSession(brokenUniAdmin)).rejects.toThrow(
      /must be assigned a universityId claim/i
    );
  });

  it("resolves valid SUPER_ADMIN session cleanly", async () => {
    const superAdmin = makeMockUser({ role: "SUPER_ADMIN" });
    const session = await resolveAdminSession(superAdmin, true);

    expect(session.role).toBe("SUPER_ADMIN");
    expect(session.universityId).toBeNull();
    expect(session.uid).toBe("uid-test-1");
    expect(session.email).toBe("admin@campusflow.app");
  });

  it("resolves valid UNIVERSITY_ADMIN scoped to assigned universityId", async () => {
    const uniAdmin = makeMockUser({
      role: "UNIVERSITY_ADMIN",
      universityId: "krmu-01",
    });
    const session = await resolveAdminSession(uniAdmin);

    expect(session.role).toBe("UNIVERSITY_ADMIN");
    expect(session.universityId).toBe("krmu-01");
  });
});

describe("utility & Firebase error mapping", () => {
  it("maps permission-denied cleanly without exposing internals", () => {
    const err = new FirebaseError("permission-denied", "Missing or insufficient permissions");
    expect(mapFirebaseError(err)).toBe("You do not have permission to access this resource.");
  });

  it("maps invalid credentials to user-friendly message", () => {
    const err = new FirebaseError("auth/invalid-credential", "INVALID_LOGIN_CREDENTIALS");
    expect(mapFirebaseError(err)).toBe("Invalid administrator email or password.");
  });

  it("merges tailwind classes cleanly with cn()", () => {
    expect(cn("px-4 py-2", "px-6")).toBe("py-2 px-6");
  });
});
