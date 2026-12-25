"use client";

import React, { createContext, useContext, useEffect, useState } from "react";
import { useRouter } from "next/navigation";
import { decodeJwt, isTokenExpired, JwtClaims, setUnauthorizedHandler } from "@/lib/api";

interface AuthContextValue {
  token: string | null;
  user: JwtClaims | null;
  loading: boolean;
  login: (token: string) => void;
  logout: () => void;
}

const AuthContext = createContext<AuthContextValue | null>(null);
const TOKEN_KEY = "olivesmart_jwt";

export function AuthProvider({ children }: { children: React.ReactNode }) {
  const [token, setToken] = useState<string | null>(null);
  const [user, setUser] = useState<JwtClaims | null>(null);
  const [loading, setLoading] = useState(true);
  const router = useRouter();

  const logout = () => {
    localStorage.removeItem(TOKEN_KEY);
    setToken(null);
    setUser(null);
    router.push("/login");
  };

  useEffect(() => {
    setUnauthorizedHandler(logout);
    const saved = localStorage.getItem(TOKEN_KEY);
    if (saved && !isTokenExpired(saved)) {
      const claims = decodeJwt(saved);
      if (claims) {
        setToken(saved);
        setUser(claims);
      } else {
        localStorage.removeItem(TOKEN_KEY);
      }
    } else if (saved) {
      localStorage.removeItem(TOKEN_KEY);
    }
    setLoading(false);
    return () => setUnauthorizedHandler(null);
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, []);

  const login = (newToken: string) => {
    const claims = decodeJwt(newToken);
    if (!claims) return;
    localStorage.setItem(TOKEN_KEY, newToken);
    setToken(newToken);
    setUser(claims);
    router.push("/");
  };

  return (
    <AuthContext.Provider value={{ token, user, loading, login, logout }}>
      {children}
    </AuthContext.Provider>
  );
}

export function useAuth() {
  const ctx = useContext(AuthContext);
  if (!ctx) throw new Error("useAuth doit etre utilise dans AuthProvider");
  return ctx;
}
