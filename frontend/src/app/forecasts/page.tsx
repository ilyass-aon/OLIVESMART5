"use client";

import React, { useEffect, useState } from "react";
import { useRouter } from "next/navigation";
import { useAuth } from "@/context/AuthContext";
import { apiFetch, ApiError } from "@/lib/api";
import { SERVICE_URLS } from "@/lib/config";
import type { ParcelItem } from "@/components/ParcelMap";

interface ForecastItem {
  id: string;
  parcelId: string;
  campaignYear: number;
  forecastDate: string;
  horizonMonths: number;
  country: string;
  scope: string;
  disclaimer: string;
  status: "EN_ATTENTE" | "TERMINE" | "ECHEC";
  predictedYieldKgHa: number | null;
  baselineY1KgHa: number | null;
  lowerBound90: number | null;
  upperBound90: number | null;
  shapValues: Record<string, number> | null;
  warnings: string[] | null;
  modelVersion: string | null;
  errorMessage: string | null;
}

export default function ForecastsPage() {
  const { token, user, loading } = useAuth();
  const router = useRouter();
  const [parcels, setParcels] = useState<ParcelItem[]>([]);
  const [forecasts, setForecasts] = useState<ForecastItem[]>([]);
  const [parcelId, setParcelId] = useState("");
  const [campaignYear, setCampaignYear] = useState(2021);
  const [horizonMonths, setHorizonMonths] = useState(6);
  const [country, setCountry] = useState("Morocco");
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState<string | null>(null);

  const loadAll = async () => {
    if (!token) return;
    try {
      const [ps, fs] = await Promise.all([
        apiFetch<ParcelItem[]>(`${SERVICE_URLS.farmHarvest}/api/parcels`, {}, token),
        apiFetch<ForecastItem[]>(`${SERVICE_URLS.forecastPlanning}/api/yield-forecasts`, {}, token),
      ]);
      setParcels(ps);
      setForecasts(fs);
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

  useEffect(() => {
    if (!token || !forecasts.some((f) => f.status === "EN_ATTENTE")) return;
    const id = setInterval(loadAll, 2000);
    return () => clearInterval(id);
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [forecasts, token]);

  const requestForecast = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!token) return;
    setBusy(true);
    setError(null);
    try {
      await apiFetch(`${SERVICE_URLS.forecastPlanning}/api/yield-forecasts`, {
        method: "POST",
        body: JSON.stringify({ parcelId, campaignYear, horizonMonths, country }),
      }, token);
      await loadAll();
    } catch (err) {
      setError(err instanceof ApiError ? err.message : "Erreur lors de la demande");
    } finally {
      setBusy(false);
    }
  };

  if (loading || !user) return <p className="text-sm text-slate-500">Chargement...</p>;

  return (
    <div className="space-y-6">
      <div>
        <h1 className="text-2xl font-bold">Previsions de rendement (BPMN P2)</h1>
        <p className="text-sm text-amber-800 bg-amber-50 border border-amber-200 inline-block px-2 py-1 rounded mt-1">
          Estimation nationale, pas propre a la parcelle.
        </p>
      </div>

      {error && <div className="p-3 rounded bg-red-50 border border-red-200 text-red-700 text-sm">{error}</div>}

      <form onSubmit={requestForecast} className="bg-white p-4 rounded-lg border border-slate-200 grid grid-cols-1 md:grid-cols-5 gap-3 items-end">
        <div>
          <label className="block text-xs font-medium mb-1">Parcelle</label>
          <select value={parcelId} onChange={(e) => setParcelId(e.target.value)} className="w-full border rounded px-2 py-1.5 text-sm" required>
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
          <label className="block text-xs font-medium mb-1">Horizon</label>
          <select value={horizonMonths} onChange={(e) => setHorizonMonths(Number(e.target.value))} className="w-full border rounded px-2 py-1.5 text-sm">
            <option value={6}>6 mois (1er mai)</option>
            <option value={3}>3 mois (1er aout)</option>
            <option value={1}>1 mois (1er octobre)</option>
          </select>
        </div>
        <div>
          <label className="block text-xs font-medium mb-1">Pays</label>
          <input type="text" value={country} onChange={(e) => setCountry(e.target.value)} className="w-full border rounded px-2 py-1.5 text-sm" required />
        </div>
        <button disabled={busy || !parcelId} className="bg-emerald-700 text-white rounded px-3 py-1.5 text-sm font-medium disabled:opacity-50">
          {busy ? "Demande..." : "Lancer prevision (202)"}
        </button>
      </form>

      {forecasts.length === 0 ? (
        <p className="text-sm text-slate-500">Aucune prevision disponible.</p>
      ) : (
        <div className="space-y-4">
          {forecasts.map((f) => (
            <div key={f.id} className="bg-white p-4 rounded-lg border border-slate-200 space-y-3">
              <div className="flex flex-wrap items-center justify-between gap-2">
                <div className="font-semibold text-sm">
                  Parcelle {f.parcelId.slice(0, 8)}... — Campagne {f.campaignYear} (horizon {f.horizonMonths}m, {f.country})
                </div>
                <span className={`px-2 py-0.5 rounded text-xs font-semibold ${
                  f.status === "TERMINE" ? "bg-emerald-100 text-emerald-800" :
                  f.status === "ECHEC" ? "bg-red-100 text-red-800" : "bg-sky-100 text-sky-800"
                }`}>
                  {f.status}
                </span>
              </div>

              <div className="text-xs text-amber-900 bg-amber-50 border border-amber-200 px-2 py-1 rounded">
                Estimation nationale, pas propre a la parcelle.
              </div>

              {f.status === "EN_ATTENTE" && (
                <p className="text-sm text-slate-600">Calcul ML asynchrone en cours...</p>
              )}

              {f.status === "ECHEC" && (
                <p className="text-sm text-red-700">Echec : {f.errorMessage || "Erreur inconnue"}</p>
              )}

              {f.status === "TERMINE" && (
                <div className="grid grid-cols-1 md:grid-cols-3 gap-3 text-sm">
                  <div className="p-2 bg-slate-50 rounded">
                    <strong>Prevision XGBoost:</strong> {f.predictedYieldKgHa?.toFixed(1)} kg/ha
                  </div>
                  <div className="p-2 bg-slate-50 rounded">
                    <strong>Baseline y1:</strong> {f.baselineY1KgHa != null ? `${f.baselineY1KgHa.toFixed(1)} kg/ha` : "N/A"}
                  </div>
                  <div className="p-2 bg-slate-50 rounded">
                    <strong>Intervalle 90%:</strong> [{f.lowerBound90?.toFixed(1)} ; {f.upperBound90?.toFixed(1)}] kg/ha
                  </div>
                </div>
              )}

              {f.warnings && f.warnings.length > 0 && (
                <div className="p-2 rounded bg-orange-50 border border-orange-200 text-xs text-orange-900">
                  <p className="font-semibold mb-1">Avertissements (metriques du modele actif)</p>
                  <ul className="list-disc pl-4 space-y-0.5">
                    {f.warnings.map((w, i) => <li key={i}>{w}</li>)}
                  </ul>
                </div>
              )}

              {f.shapValues && Object.keys(f.shapValues).length > 0 && (
                <div>
                  <p className="text-xs font-semibold text-slate-700 mb-1">Principaux facteurs SHAP</p>
                  <div className="space-y-1">
                    {Object.entries(f.shapValues)
                      .sort((a, b) => Math.abs(b[1]) - Math.abs(a[1]))
                      .slice(0, 6)
                      .map(([k, v]) => (
                        <div key={k} className="flex items-center gap-2 text-xs">
                          <span className="w-36 truncate font-mono">{k}</span>
                          <div className="flex-1 bg-slate-100 h-2 rounded overflow-hidden">
                            <div
                              className={v >= 0 ? "bg-emerald-600 h-2" : "bg-red-500 h-2"}
                              style={{ width: `${Math.min(100, Math.abs(v) / 4)}%` }}
                            />
                          </div>
                          <span className="w-16 text-right font-mono">{v > 0 ? `+${v}` : v}</span>
                        </div>
                      ))}
                  </div>
                </div>
              )}
            </div>
          ))}
        </div>
      )}
    </div>
  );
}
