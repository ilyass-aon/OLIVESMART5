"use client";

import React, { useState } from "react";
import { useAuth } from "@/context/AuthContext";
import { apiFetch, ApiError } from "@/lib/api";
import { SERVICE_URLS } from "@/lib/config";

export default function LoginPage() {
  const { login } = useAuth();
  const [username, setUsername] = useState("");
  const [password, setPassword] = useState("");
  const [error, setError] = useState<string | null>(null);
  const [submitting, setSubmitting] = useState(false);

  const handleSubmit = async (e: React.FormEvent) => {
    e.preventDefault();
    setError(null);
    setSubmitting(true);
    try {
      const data = await apiFetch<{ token: string }>(
        `${SERVICE_URLS.farmHarvest}/api/auth/login`,
        {
          method: "POST",
          body: JSON.stringify({ username, password }),
        }
      );
      login(data.token);
    } catch (err) {
      setError(err instanceof ApiError ? err.message : "Erreur de connexion");
    } finally {
      setSubmitting(false);
    }
  };

  return (
    <div className="max-w-md mx-auto mt-16 bg-white p-6 rounded-xl shadow border border-slate-200">
      <h1 className="text-2xl font-bold text-emerald-900 mb-1">OliveSmart [OLV-5]</h1>
      <p className="text-sm text-slate-600 mb-6">
        Connexion securisee par JWT RS256.
      </p>

      {error && (
        <div className="mb-4 p-3 rounded bg-red-50 border border-red-200 text-red-700 text-sm">
          {error}
        </div>
      )}

      <form onSubmit={handleSubmit} className="space-y-4">
        <div>
          <label className="block text-sm font-medium mb-1">Nom d&apos;utilisateur</label>
          <input
            type="text"
            value={username}
            onChange={(e) => setUsername(e.target.value)}
            required
            className="w-full border border-slate-300 rounded px-3 py-2 text-sm"
          />
        </div>
        <div>
          <label className="block text-sm font-medium mb-1">Mot de passe</label>
          <input
            type="password"
            value={password}
            onChange={(e) => setPassword(e.target.value)}
            required
            className="w-full border border-slate-300 rounded px-3 py-2 text-sm"
          />
        </div>
        <button
          type="submit"
          disabled={submitting}
          className="w-full bg-emerald-700 hover:bg-emerald-800 text-white font-medium py-2 rounded text-sm disabled:opacity-50"
        >
          {submitting ? "Connexion..." : "Se connecter"}
        </button>
      </form>

      <div className="mt-6 p-3 rounded bg-amber-50 border border-amber-200 text-xs text-amber-900">
        <p className="font-semibold mb-1">Comptes de demonstration (donnees fictives)</p>
        <ul className="space-y-0.5 font-mono">
          <li>farmer1 / farmer123 (AGRICULTEUR)</li>
          <li>agronomist1 / agro123 (AGRONOME)</li>
          <li>ds1 / ds123 (DATA_SCIENTIST)</li>
          <li>admin1 / admin123 (ADMIN)</li>
        </ul>
      </div>
    </div>
  );
}
