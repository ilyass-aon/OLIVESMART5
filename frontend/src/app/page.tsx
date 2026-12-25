"use client";

import dynamic from "next/dynamic";
import { useEffect, useState } from "react";
import { useRouter } from "next/navigation";
import { useAuth } from "@/context/AuthContext";
import { apiFetch, ApiError } from "@/lib/api";
import { SERVICE_URLS } from "@/lib/config";
import type { ParcelItem } from "@/components/ParcelMap";

const ParcelMap = dynamic(
  () => import("@/components/ParcelMap").then((m) => m.ParcelMap),
  { ssr: false, loading: () => <p className="text-sm text-slate-500">Chargement de la carte...</p> }
);

export default function DashboardPage() {
  const { token, user, loading } = useAuth();
  const router = useRouter();
  const [parcels, setParcels] = useState<ParcelItem[]>([]);
  const [fetching, setFetching] = useState(true);
  const [error, setError] = useState<string | null>(null);

  useEffect(() => {
    if (!loading && !token) {
      router.push("/login");
    }
  }, [loading, token, router]);

  useEffect(() => {
    if (!token) return;
    setFetching(true);
    setError(null);
    apiFetch<ParcelItem[]>(`${SERVICE_URLS.farmHarvest}/api/parcels`, {}, token)
      .then(setParcels)
      .catch((err) => setError(err instanceof ApiError ? err.message : "Erreur de chargement"))
      .finally(() => setFetching(false));
  }, [token]);

  if (loading || !user) return <p className="text-sm text-slate-500">Chargement...</p>;

  return (
    <div className="space-y-6">
      <div className="flex flex-wrap items-center justify-between gap-2">
        <div>
          <h1 className="text-2xl font-bold text-slate-900">Parcelles &amp; Carte PostGIS</h1>
          <p className="text-sm text-slate-600">
            Role actif : <strong>{user.role}</strong> — Perimetre :{" "}
            {user.parcel_ids.includes("*") ? "Toutes les parcelles" : `${user.parcel_ids.length} parcelle(s) assignee(s)`}
          </p>
        </div>
      </div>

      {error && (
        <div className="p-3 rounded bg-red-50 border border-red-200 text-red-700 text-sm">
          {error}
        </div>
      )}

      {fetching ? (
        <p className="text-sm text-slate-500">Chargement des parcelles...</p>
      ) : (
        <>
          <ParcelMap parcels={parcels} />

          <div className="bg-white rounded-lg border border-slate-200 overflow-hidden">
            <div className="px-4 py-3 border-b border-slate-200 font-semibold text-sm">
              Parcelles accessibles ({parcels.length})
            </div>
            {parcels.length === 0 ? (
              <p className="p-4 text-sm text-slate-500">Aucune parcelle assignee ou creee.</p>
            ) : (
              <div className="overflow-x-auto">
                <table className="w-full text-sm text-left">
                  <thead className="bg-slate-50 text-slate-600">
                    <tr>
                      <th className="px-4 py-2">Nom</th>
                      <th className="px-4 py-2">Variete</th>
                      <th className="px-4 py-2">Irrigation</th>
                      <th className="px-4 py-2">Surface (ha)</th>
                      <th className="px-4 py-2">Arbres</th>
                      <th className="px-4 py-2">Centroide</th>
                    </tr>
                  </thead>
                  <tbody className="divide-y divide-slate-100">
                    {parcels.map((p) => (
                      <tr key={p.id}>
                        <td className="px-4 py-2 font-medium">{p.name}</td>
                        <td className="px-4 py-2">{p.variety}</td>
                        <td className="px-4 py-2">{p.irrigationMode}</td>
                        <td className="px-4 py-2">{p.areaHa}</td>
                        <td className="px-4 py-2">{p.treeCount}</td>
                        <td className="px-4 py-2 font-mono text-xs">
                          {p.centroidLat.toFixed(4)}, {p.centroidLon.toFixed(4)}
                        </td>
                      </tr>
                    ))}
                  </tbody>
                </table>
              </div>
            )}
          </div>
        </>
      )}
    </div>
  );
}
