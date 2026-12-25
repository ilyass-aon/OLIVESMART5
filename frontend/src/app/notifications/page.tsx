"use client";

import React, { useEffect, useState } from "react";
import { useRouter } from "next/navigation";
import { useAuth } from "@/context/AuthContext";
import { apiFetch, ApiError } from "@/lib/api";
import { SERVICE_URLS } from "@/lib/config";

interface NotificationItem {
  id: string;
  parcelId: string;
  eventType: string;
  title: string;
  message: string;
  isRead: boolean;
  createdAt: string;
}

export default function NotificationsPage() {
  const { token, user, loading } = useAuth();
  const router = useRouter();
  const [items, setItems] = useState<NotificationItem[]>([]);
  const [error, setError] = useState<string | null>(null);

  const load = async () => {
    if (!token) return;
    setError(null);
    try {
      const data = await apiFetch<NotificationItem[]>(`${SERVICE_URLS.forecastPlanning}/api/notifications`, {}, token);
      setItems(data);
    } catch (err) {
      setError(err instanceof ApiError ? err.message : "Erreur chargement alertes");
    }
  };

  useEffect(() => {
    if (!loading && !token) router.push("/login");
    if (token) load();
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [loading, token]);

  const markRead = async (id: string) => {
    if (!token) return;
    try {
      await apiFetch(`${SERVICE_URLS.forecastPlanning}/api/notifications/${id}/read`, { method: "PATCH" }, token);
      await load();
    } catch (err) {
      setError(err instanceof ApiError ? err.message : "Erreur mise a jour");
    }
  };

  if (loading || !user) return <p className="text-sm text-slate-500">Chargement...</p>;

  return (
    <div className="space-y-4">
      <h1 className="text-2xl font-bold">Centre d&apos;alertes</h1>
      {error && <div className="p-3 rounded bg-red-50 border border-red-200 text-red-700 text-sm">{error}</div>}
      {items.length === 0 ? (
        <p className="text-sm text-slate-500">Aucune alerte sur votre perimetre.</p>
      ) : (
        <div className="space-y-3">
          {items.map((n) => (
            <div key={n.id} className={`p-4 rounded-lg border ${n.isRead ? "bg-slate-50 border-slate-200" : "bg-white border-emerald-300 shadow-sm"} flex items-start justify-between gap-4`}>
              <div className="space-y-1 text-sm">
                <div className="flex items-center gap-2">
                  <span className="text-xs font-mono bg-slate-200 px-1.5 py-0.5 rounded">{n.eventType}</span>
                  <strong>{n.title}</strong>
                </div>
                <p className="text-slate-700">{n.message}</p>
                <p className="text-xs text-slate-500">Parcelle : {n.parcelId}</p>
              </div>
              {!n.isRead && (
                <button onClick={() => markRead(n.id)} className="bg-emerald-700 text-white px-2.5 py-1 rounded text-xs shrink-0">
                  Marquer lu
                </button>
              )}
            </div>
          ))}
        </div>
      )}
    </div>
  );
}
