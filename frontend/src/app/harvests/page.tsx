"use client";

import React, { useEffect, useState } from "react";
import { useRouter } from "next/navigation";
import { useAuth } from "@/context/AuthContext";
import { apiFetch, ApiError } from "@/lib/api";
import { SERVICE_URLS } from "@/lib/config";
import type { ParcelItem } from "@/components/ParcelMap";

interface HarvestItem {
  id: string;
  parcelId: string;
  campaignYear: number;
  harvestDate: string;
  quantityKg: number;
  yieldKgHa: number;
  plausibilityStatus: string;
  validationStatus: string;
  comment: string | null;
}

export default function HarvestsPage() {
  const { token, user, loading } = useAuth();
  const router = useRouter();
  const [parcels, setParcels] = useState<ParcelItem[]>([]);
  const [harvests, setHarvests] = useState<HarvestItem[]>([]);
  const [parcelId, setParcelId] = useState("");
  const [campaignYear, setCampaignYear] = useState(2026);
  const [harvestDate, setHarvestDate] = useState("2026-11-15");
  const [quantityKg, setQuantityKg] = useState(10000);
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const [notice, setNotice] = useState<string | null>(null);

  const loadAll = async () => {
    if (!token) return;
    setError(null);
    try {
      const [ps, hs] = await Promise.all([
        apiFetch<ParcelItem[]>(`${SERVICE_URLS.farmHarvest}/api/parcels`, {}, token),
        apiFetch<HarvestItem[]>(`${SERVICE_URLS.farmHarvest}/api/harvests`, {}, token),
      ]);
      setParcels(ps);
      setHarvests(hs);
      if (!parcelId && ps.length > 0) setParcelId(ps[0].id);
    } catch (err) {
      setError(err instanceof ApiError ? err.message : "Erreur de chargement");
    }
  };

  useEffect(() => {
    if (!loading && !token) router.push("/login");
    if (token) loadAll();
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [loading, token]);

  const declareHarvest = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!token) return;
    setBusy(true);
    setError(null);
    setNotice(null);
    try {
      await apiFetch(`${SERVICE_URLS.farmHarvest}/api/harvests`, {
        method: "POST",
        body: JSON.stringify({ parcelId, campaignYear, harvestDate, quantityKg }),
      }, token);
      setNotice("Recolte declaree (EN_ATTENTE de validation agronomique).");
      await loadAll();
    } catch (err) {
      setError(err instanceof ApiError ? err.message : "Erreur lors de la declaration");
    } finally {
      setBusy(false);
    }
  };

  const validateHarvest = async (id: string, approved: boolean) => {
    if (!token) return;
    setError(null);
    try {
      await apiFetch(`${SERVICE_URLS.farmHarvest}/api/harvests/${id}/validate`, {
        method: "PATCH",
        body: JSON.stringify({
          approved,
          comment: approved ? "Valide via interface" : "Rejete via interface",
        }),
      }, token);
      await loadAll();
    } catch (err) {
      setError(err instanceof ApiError ? err.message : "Erreur de validation");
    }
  };

  if (loading || !user) return <p className="text-sm text-slate-500">Chargement...</p>;

  const canDeclare = ["AGRICULTEUR", "AGRONOME", "ADMIN"].includes(user.role);
  const canValidate = ["AGRONOME", "ADMIN"].includes(user.role);

  return (
    <div className="space-y-6">
      <h1 className="text-2xl font-bold">Recoltes &amp; Validation (BPMN P1)</h1>
      {error && <div className="p-3 rounded bg-red-50 border border-red-200 text-red-700 text-sm">{error}</div>}
      {notice && <div className="p-3 rounded bg-emerald-50 border border-emerald-200 text-emerald-800 text-sm">{notice}</div>}

      {canDeclare && (
        <form onSubmit={declareHarvest} className="bg-white p-4 rounded-lg border border-slate-200 grid grid-cols-1 md:grid-cols-5 gap-3 items-end">
          <div>
            <label className="block text-xs font-medium mb-1">Parcelle</label>
            <select value={parcelId} onChange={(e) => setParcelId(e.target.value)} className="w-full border rounded px-2 py-1.5 text-sm" required>
              {parcels.length === 0 && <option value="">Aucune parcelle</option>}
              {parcels.map((p) => (
                <option key={p.id} value={p.id}>{p.name}</option>
              ))}
            </select>
          </div>
          <div>
            <label className="block text-xs font-medium mb-1">Campagne</label>
            <input type="number" value={campaignYear} onChange={(e) => setCampaignYear(Number(e.target.value))} className="w-full border rounded px-2 py-1.5 text-sm" required />
          </div>
          <div>
            <label className="block text-xs font-medium mb-1">Date recolte</label>
            <input type="date" value={harvestDate} onChange={(e) => setHarvestDate(e.target.value)} className="w-full border rounded px-2 py-1.5 text-sm" required />
          </div>
          <div>
            <label className="block text-xs font-medium mb-1">Quantite (kg)</label>
            <input type="number" min={0} value={quantityKg} onChange={(e) => setQuantityKg(Number(e.target.value))} className="w-full border rounded px-2 py-1.5 text-sm" required />
          </div>
          <button disabled={busy || !parcelId} className="bg-emerald-700 hover:bg-emerald-800 text-white rounded px-3 py-1.5 text-sm font-medium disabled:opacity-50">
            {busy ? "Envoi..." : "Declarer"}
          </button>
        </form>
      )}

      <div className="bg-white rounded-lg border border-slate-200 overflow-hidden">
        {harvests.length === 0 ? (
          <p className="p-4 text-sm text-slate-500">Aucune recolte enregistree sur votre perimetre.</p>
        ) : (
          <div className="overflow-x-auto">
            <table className="w-full text-sm text-left">
              <thead className="bg-slate-50 text-slate-600">
                <tr>
                  <th className="px-4 py-2">Parcelle</th>
                  <th className="px-4 py-2">Campagne</th>
                  <th className="px-4 py-2">Quantite (kg)</th>
                  <th className="px-4 py-2">Rendement (kg/ha)</th>
                  <th className="px-4 py-2">Plausibilite</th>
                  <th className="px-4 py-2">Statut</th>
                  {canValidate && <th className="px-4 py-2">Actions</th>}
                </tr>
              </thead>
              <tbody className="divide-y divide-slate-100">
                {harvests.map((h) => (
                  <tr key={h.id}>
                    <td className="px-4 py-2 font-mono text-xs">{h.parcelId.slice(0, 8)}...</td>
                    <td className="px-4 py-2">{h.campaignYear}</td>
                    <td className="px-4 py-2">{h.quantityKg.toFixed(1)}</td>
                    <td className="px-4 py-2">{h.yieldKgHa.toFixed(1)}</td>
                    <td className="px-4 py-2">{h.plausibilityStatus}</td>
                    <td className="px-4 py-2 font-medium">{h.validationStatus}</td>
                    {canValidate && (
                      <td className="px-4 py-2 space-x-2">
                        {h.validationStatus === "EN_ATTENTE" && (
                          <>
                            <button onClick={() => validateHarvest(h.id, true)} className="bg-emerald-600 text-white px-2 py-1 rounded text-xs">
                              Valider
                            </button>
                            <button onClick={() => validateHarvest(h.id, false)} className="bg-red-600 text-white px-2 py-1 rounded text-xs">
                              Rejeter
                            </button>
                          </>
                        )}
                      </td>
                    )}
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        )}
      </div>
    </div>
  );
}
