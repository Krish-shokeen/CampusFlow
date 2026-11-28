import {
  onIdTokenChanged,
  sendPasswordResetEmail,
  signInWithEmailAndPassword,
  signOut,
  type User,
} from "firebase/auth";
import { doc, getDoc } from "firebase/firestore";
import { auth, db, isFirebaseConfigured } from "@/firebase/config";
import type { AdminRole, AdminSession } from "@/types/auth";
import { mapFirebaseError } from "@/utils/errors";

function parseAdminRole(value: unknown): AdminRole | null {
  if (value === "SUPER_ADMIN" || value === "UNIVERSITY_ADMIN") {
    return value;
  }
  return null;
}

/**
 * Extracts and validates the user's trusted Firebase Custom Claims.
 * Never trusts roles or universityId stored in browser state or user-editable fields.
 */
export async function resolveAdminSession(user: User, forceRefresh = false): Promise<AdminSession> {
  const tokenResult = await user.getIdTokenResult(forceRefresh);
  const role = parseAdminRole(tokenResult.claims.role);

  if (!role) {
    throw new Error(
      "Access denied. Your account does not hold Super Admin or University Admin authorization claims."
    );
  }

  const claimUniversityId =
    typeof tokenResult.claims.universityId === "string" && tokenResult.claims.universityId.trim()
      ? tokenResult.claims.universityId.trim()
      : null;

  if (role === "UNIVERSITY_ADMIN" && !claimUniversityId) {
    throw new Error(
      "Account configuration incomplete. University Admin accounts must be assigned a universityId claim."
    );
  }

  let displayName = user.displayName || user.email?.split("@")[0] || "Administrator";
  let universityName: string | null = null;

  if (db) {
    try {
      const profileSnap = await getDoc(doc(db, "adminProfiles", user.uid));
      if (profileSnap.exists()) {
        const data = profileSnap.data();
        if (data.isActive === false) {
          throw new Error("Your administrator account has been suspended.");
        }
        if (typeof data.fullName === "string" && data.fullName.trim()) {
          displayName = data.fullName.trim();
        }
      }
      if (claimUniversityId) {
        const uniSnap = await getDoc(doc(db, "universities", claimUniversityId));
        if (uniSnap.exists()) {
          const uniName = uniSnap.data().name ?? uniSnap.data().universityName;
          if (typeof uniName === "string" && uniName.trim()) {
            universityName = uniName.trim();
          }
        }
      }
    } catch (err) {
      if (err instanceof Error && err.message.includes("suspended")) {
        throw err;
      }
    }
  }

  return {
    uid: user.uid,
    email: user.email || "",
    displayName,
    role,
    universityId: claimUniversityId,
    universityName,
    lastSignInTime: user.metadata.lastSignInTime,
  };
}

export async function signInAdmin(email: string, password: string): Promise<AdminSession> {
  if (!isFirebaseConfigured || !auth) {
    throw new Error(
      "Firebase Web configuration is missing. Copy admin-portal/.env.example to admin-portal/.env and add your Firebase Web App credentials."
    );
  }

  const cleanEmail = email.trim();
  if (!cleanEmail || !password) {
    throw new Error("Email and password are required.");
  }

  try {
    const credential = await signInWithEmailAndPassword(auth, cleanEmail, password);
    try {
      return await resolveAdminSession(credential.user, true);
    } catch (claimError) {
      await signOut(auth);
      throw claimError;
    }
  } catch (error) {
    throw new Error(mapFirebaseError(error));
  }
}

export async function signOutAdmin(): Promise<void> {
  if (auth) {
    await signOut(auth);
  }
}

export async function sendAdminPasswordReset(email: string): Promise<void> {
  if (!isFirebaseConfigured || !auth) {
    throw new Error("Firebase Web configuration is not initialized.");
  }
  const cleanEmail = email.trim();
  if (!cleanEmail) {
    throw new Error("Please enter your administrator email address.");
  }
  try {
    await sendPasswordResetEmail(auth, cleanEmail);
  } catch (error) {
    throw new Error(mapFirebaseError(error));
  }
}

export function subscribeToAdminAuth(
  onSession: (session: AdminSession | null, authError?: string) => void
): () => void {
  if (!isFirebaseConfigured || !auth) {
    onSession(null);
    return () => {};
  }

  const firebaseAuth = auth;
  return onIdTokenChanged(firebaseAuth, async (user) => {
    if (!user) {
      onSession(null);
      return;
    }
    try {
      const session = await resolveAdminSession(user, false);
      onSession(session);
    } catch (error) {
      await signOut(firebaseAuth);
      onSession(null, mapFirebaseError(error));
    }
  });
}
