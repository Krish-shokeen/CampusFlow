import React, { createContext, useContext, useEffect, useState } from "react";
import {
  sendAdminPasswordReset,
  signInAdmin,
  signOutAdmin,
  subscribeToAdminAuth,
} from "@/services/authService";
import type { AdminSession } from "@/types/auth";

interface AuthContextValue {
  session: AdminSession | null;
  loading: boolean;
  authError: string | null;
  signIn: (email: string, password: string) => Promise<AdminSession>;
  signOut: () => Promise<void>;
  sendPasswordReset: (email: string) => Promise<void>;
  clearAuthError: () => void;
}

const AuthContext = createContext<AuthContextValue | undefined>(undefined);

export function AuthProvider({ children }: { children: React.ReactNode }) {
  const [session, setSession] = useState<AdminSession | null>(null);
  const [loading, setLoading] = useState(true);
  const [authError, setAuthError] = useState<string | null>(null);

  useEffect(() => {
    const unsubscribe = subscribeToAdminAuth((nextSession, err) => {
      setSession(nextSession);
      if (err) {
        setAuthError(err);
      }
      setLoading(false);
    });
    return unsubscribe;
  }, []);

  const signIn = async (email: string, password: string) => {
    setAuthError(null);
    const nextSession = await signInAdmin(email, password);
    setSession(nextSession);
    return nextSession;
  };

  const signOut = async () => {
    await signOutAdmin();
    setSession(null);
  };

  const sendPasswordReset = async (email: string) => {
    await sendAdminPasswordReset(email);
  };

  const clearAuthError = () => setAuthError(null);

  return (
    <AuthContext.Provider
      value={{
        session,
        loading,
        authError,
        signIn,
        signOut,
        sendPasswordReset,
        clearAuthError,
      }}
    >
      {children}
    </AuthContext.Provider>
  );
}

export function useAuth() {
  const ctx = useContext(AuthContext);
  if (!ctx) {
    throw new Error("useAuth must be used within AuthProvider");
  }
  return ctx;
}
