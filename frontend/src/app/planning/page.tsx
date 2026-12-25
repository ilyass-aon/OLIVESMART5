"use client";

import React, { useEffect, useState } from "react";
import { useRouter } from "next/navigation";
import { useAuth } from "@/context/AuthContext";
import { apiFetch, ApiError } from "@/lib/api";
import { SERVICE_URLS } from "@/lib/config";

interface ForecastRef {
  id: string;
  parcelId: string;
  campaignYear: number;
  status: string;
  predictedYieldKgHa: number | null;
}

interface Scenario {
  id: string;
  scenarioType: string;
  yieldKgHa: number;
  estimatedKg: number;
  estimatedWorkers: number;
  estimatedDays: number;
  logisticsNotes: string;
}

interface PlanBundle {
  plan: { id: string; parcelId: string; campaignYear: number; areaHa: number };
  scenarios: Scenario[];
}

export default function PlanningPage() {
  const { token, user, loading } = useAuth();
  const router = useRouter();
  const [campaignYear, setCampaignYear] = useState(2021);
  const [forecasts, setForecasts] = useState<ForecastRef[]>([]);
  const [selectedForecastId, setSelectedForecastId] = useState("");
  const [plans, setPlans] = useState<PlanBundle[]>([]);
  const [error, setError] = useState<string | null>(null);
  const [busy, setBusy] = useState(false);

  const loadData = async () => {
    if (!token) return;
    setError(null);
    try {
      const [fs, ps] = await Promise.all([
        apiFetch<ForecastRef[]>(`${SERVICE_URLS.forecastPlanning}/api/yield-forecasts`, {}, token),
        apiFetch<PlanBundle[]>(`${SERVICE_URLS.forecastPlanning}/api/plans/${campaignYear}`, {}, token),
      ]);
      const completed = fs.filter((f) => f.status === "TERMINE");
      setForecasts(completed);
      if (!selectedForecastId && completed.length > 0) setSelectedForecastId(completed[0].id);
      setPlans(ps);
    } catch (err) {
      setError(err instanceof ApiError ? err.message : "Erreur de chargement");
    }
  };

  useEffect(() => {
    if (!loading && !token) router.push("/login");
    if (token) loadData();
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [loading, token, campaignYear]);

  const generate = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!token) return;
    const fc = forecasts.find((f) => f.id === selectedForecastId);
    if (!fc) return;
    setBusy(true);
    setError(null);
    try {
      await apiFetch(`${SERVICE_URLS.forecastPlanning}/api/plans/generate`, {
        method: "POST",
        body: JSON.stringify({
          parcelId: fc.parcelId,
          campaignYear: fc.campaignYear,
          forecastId: fc.id,
        }),
      }, token);
      await loadData();
    } catch (err) {
      setError(err instanceof ApiError ? err.message : "Erreur generation plan");
    } finally {
      setBusy(false);
    }
  };

  if (loading || !user) return <p className="text-sm text-slate-500">Chargement...</p>;
  const canGenerate = ["AGRONOME", "ADMIN"].includes(user.role);

  return (
    <div className="space-y-6">
      <h1 className="text-2xl font-bold">Planification de campagne (BPMN P3)</h1>
      {error && <div className="p-3 rounded bg-red-50 border border-red-200 text-red-700 text-sm">{error}</div>}

      <div className="flex items-center gap-3">
        <label className="text-sm font-medium">Campagne :</label>
        <input type="number" value={campaignYear} onChange={(e) => setCampaignYear(Number(e.target.value))} className="border rounded px-2 py-1 text-sm w-28" />
      </div>

      {canGenerate && (
        <form onSubmit={generate} className="bg-white p-4 rounded-lg border border-slate-200 flex flex-wrap gap-3 items-end">
          <div className="flex-1 min-w-[260px]">
            <label className="block text-xs font-medium mb-1">Prevision TERMINE</label>
            <select value={selectedForecastId} onChange={(e) => setSelectedForecastId(e.target.value)} className="w-full border rounded px-2 py-1.5 text-sm">
              {forecasts.length === 0 && <option value="">Aucune prevision terminee</option>}
              {forecasts.map((f) => (
                <option key={f.id} value={f.id}>
                  {f.parcelId.slice(0, 8)}... — {f.campaignYear} ({f.predictedYieldKgHa?.toFixed(1)} kg/ha)
                </option>
              ))}
            </select>
          </div>
          <button disabled={busy || !selectedForecastId} className="bg-emerald-700 text-white px-4 py-1.5 rounded text-sm font-medium disabled:opacity-50">
            {busy ? "Generation..." : "Generer 3 scenarios"}
          </button>
        </form>
      )}

      {plans.length === 0 ? (
        <p className="text-sm text-slate-500">Aucun plan genere pour la campagne {campaignYear}.</p>
      ) : (
        <div className="space-y-4">
          {plans.map((b) => (
            <div key={b.plan.id} className="bg-white p-4 rounded-lg border border-slate-200 space-y-3">
              <div className="font-semibold text-sm">
                Parcelle {b.plan.parcelId.slice(0, 8)}... — Surface {b.plan.areaHa} ha (campagne {b.plan.campaignYear})
              </div>
              <div className="grid grid-cols-1 md:grid-cols-3 gap-3">
                {b.scenarios.map((s) => (
                  <div key={s.id} className="p-3 rounded border border-slate-200 bg-slate-50 text-sm space-y-1">
                    <div className="font-bold text-emerald-900">{s.scenarioType}</div>
                    <div>Rendement : {s.yieldKgHa.toFixed(1)} kg/ha</div>
                    <div>Volume : {s.estimatedKg.toFixed(1)} kg</div>
                    <div>Ouvriers : {s.estimatedWorkers}</div>
                    <div>Jours : {s.estimatedDays}</div>
                    <p className="text-xs text-slate-600">{s.logisticsNotes}</p>
                  </div>
                ))}
              </div>
            </div>
          ))}
        </div>
      )}
    </div>
  );
}
