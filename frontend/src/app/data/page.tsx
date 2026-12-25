"use client";

import React, { useEffect, useState } from "react";
import { useRouter } from "next/navigation";
import { useAuth } from "@/context/AuthContext";
import { apiFetch, ApiError } from "@/lib/api";
import { SERVICE_URLS } from "@/lib/config";
import type { ParcelItem } from "@/components/ParcelMap";

interface Metrics {
  modelVersion: string;
  scope: string;
  disclaimer: string;
  limitations: string[];
  samplesCount: number;
  splitSizes: { train: number; calibration: number; test: number };
  splitYears: { train: string; calibration: string; test: string };
  mae: number;
  rmse: number;
  r2: number | null;
  baselineY1Mae: number;
  baselineY1Rmse: number;
  conformalQ90: number;
  actualCoverage90: number;
}

export default function DataMlPage() {
  const { token, user, loading } = useAuth();
  const router = useRouter();
  const [parcels, setParcels] = useState<ParcelItem[]>([]);
  const [parcelId, setParcelId] = useState("");
  const [startDate, setStartDate] = useState("2020-11-01");
  const [endDate, setEndDate] = useState("2021-10-31");
  const [metrics, setMetrics] = useState<Metrics | null>(null);
  const [statusMsg, setStatusMsg] = useState<string | null>(null);
  const [error, setError] = useState<string | null>(null);
  const [busy, setBusy] = useState<string | null>(null);

  useEffect(() => {
    if (!loading && !token) router.push("/login");
    if (!token) return;
    apiFetch<ParcelItem[]>(`${SERVICE_URLS.farmHarvest}/api/parcels`, {}, token)
      .then((ps) => {
        setParcels(ps);
        if (ps.length > 0) setParcelId(ps[0].id);
      })
      .catch(() => {});
    apiFetch<Metrics>(`${SERVICE_URLS.mlWorker}/ml/metrics`, {}, token)
      .then(setMetrics)
      .catch(() => {});
  }, [loading, token, router]);

  const importCsv = async () => {
    if (!token) return;
    setBusy("csv");
    setError(null);
    setStatusMsg(null);
    try {
      const res = await apiFetch<Record<string, unknown>>(
        `${SERVICE_URLS.dataFeature}/api/data/import-csv`,
        { method: "POST" },
        token
      );
      setStatusMsg(`Import CSV termine : ${res.validCampaignsCount} campagnes valides, ${res.trainingRowsStored} lignes stockees. ${res.note}`);
    } catch (err) {
      setError(err instanceof ApiError ? err.message : "Erreur import CSV");
    } finally {
      setBusy(null);
    }
  };

  const syncNasa = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!token || !parcelId) return;
    setBusy("nasa");
    setError(null);
    setStatusMsg(null);
    try {
      const res = await apiFetch<{ recordsCount: number; status: string }>(
        `${SERVICE_URLS.dataFeature}/api/data/sync/nasa-power`,
        {
          method: "POST",
          body: JSON.stringify({ parcelId, startDate, endDate }),
        },
        token
      );
      setStatusMsg(`Synchronisation NASA POWER ${res.status} : ${res.recordsCount} observation(s) inseree(s).`);
    } catch (err) {
      setError(err instanceof ApiError ? `${err.code}: ${err.message}` : "Erreur NASA POWER");
    } finally {
      setBusy(null);
    }
  };

  const syncFaostat = async () => {
    if (!token) return;
    setBusy("fao");
    setError(null);
    setStatusMsg(null);
    try {
      const res = await apiFetch<{ recordsCount: number; status: string }>(
        `${SERVICE_URLS.dataFeature}/api/data/sync/faostat`,
        {
          method: "POST",
          body: JSON.stringify({ countryCode: "143", startYear: 1995, endYear: 1997 }),
        },
        token
      );
      setStatusMsg(`Synchronisation FAOSTAT ${res.status} : ${res.recordsCount} ligne(s).`);
    } catch (err) {
      setError(err instanceof ApiError ? `${err.code}: ${err.message}` : "Erreur FAOSTAT");
    } finally {
      setBusy(null);
    }
  };

  const trainModel = async () => {
    if (!token) return;
    setBusy("train");
    setError(null);
    setStatusMsg(null);
    try {
      const m = await apiFetch<Metrics>(
        `${SERVICE_URLS.mlWorker}/ml/train`,
        { method: "POST" },
        token
      );
      setMetrics(m);
      setStatusMsg(`Entrainement termine (${m.modelVersion}). Couverture reelle 90%: ${(m.actualCoverage90 * 100).toFixed(1)}%.`);
    } catch (err) {
      setError(err instanceof ApiError ? err.message : "Erreur entrainement ML");
    } finally {
      setBusy(null);
    }
  };

  if (loading || !user) return <p className="text-sm text-slate-500">Chargement...</p>;

  return (
    <div className="space-y-6">
      <h1 className="text-2xl font-bold">Donnees &amp; Entrainement XGBoost</h1>
      {error && <div className="p-3 rounded bg-red-50 border border-red-200 text-red-700 text-sm">{error}</div>}
      {statusMsg && <div className="p-3 rounded bg-emerald-50 border border-emerald-200 text-emerald-800 text-sm">{statusMsg}</div>}

      <div className="grid grid-cols-1 md:grid-cols-3 gap-4">
        <div className="bg-white p-4 rounded-lg border border-slate-200 space-y-3">
          <h2 className="font-semibold text-sm">1. CSV dataset_10pays</h2>
          <p className="text-xs text-slate-600">Import synchrone avec realignement Maroc (non confirme par FAOSTAT QCL).</p>
          <button disabled={busy !== null} onClick={importCsv} className="bg-emerald-700 text-white px-3 py-1.5 rounded text-sm disabled:opacity-50">
            {busy === "csv" ? "Import..." : "Importer CSV"}
          </button>
        </div>

        <div className="bg-white p-4 rounded-lg border border-slate-200 space-y-3">
          <h2 className="font-semibold text-sm">2. FAOSTAT QCL</h2>
          <p className="text-xs text-slate-600">Synchronisation Maroc (143, 1995-1997).</p>
          <button disabled={busy !== null} onClick={syncFaostat} className="bg-slate-700 text-white px-3 py-1.5 rounded text-sm disabled:opacity-50">
            {busy === "fao" ? "Sync..." : "Synchroniser FAOSTAT"}
          </button>
        </div>

        <div className="bg-white p-4 rounded-lg border border-slate-200 space-y-3">
          <h2 className="font-semibold text-sm">3. Modele XGBoost</h2>
          <p className="text-xs text-slate-600">Decoupage temporel fixe (train/cal/test par annee).</p>
          <button disabled={busy !== null} onClick={trainModel} className="bg-indigo-700 text-white px-3 py-1.5 rounded text-sm disabled:opacity-50">
            {busy === "train" ? "Entrainement..." : "Entrainer XGBoost"}
          </button>
        </div>
      </div>

      <form onSubmit={syncNasa} className="bg-white p-4 rounded-lg border border-slate-200 grid grid-cols-1 md:grid-cols-4 gap-3 items-end">
        <div>
          <label className="block text-xs font-medium mb-1">Parcelle (NASA POWER)</label>
          <select value={parcelId} onChange={(e) => setParcelId(e.target.value)} className="w-full border rounded px-2 py-1.5 text-sm" required>
            {parcels.map((p) => (
              <option key={p.id} value={p.id}>{p.name}</option>
            ))}
          </select>
        </div>
        <div>
          <label className="block text-xs font-medium mb-1">Debut</label>
          <input type="date" value={startDate} onChange={(e) => setStartDate(e.target.value)} className="w-full border rounded px-2 py-1.5 text-sm" required />
        </div>
        <div>
          <label className="block text-xs font-medium mb-1">Fin</label>
          <input type="date" value={endDate} onChange={(e) => setEndDate(e.target.value)} className="w-full border rounded px-2 py-1.5 text-sm" required />
        </div>
        <button disabled={busy !== null || !parcelId} className="bg-sky-700 text-white px-3 py-1.5 rounded text-sm font-medium disabled:opacity-50">
          {busy === "nasa" ? "Sync..." : "Synchroniser NASA POWER"}
        </button>
      </form>

      {metrics && (
        <div className="bg-white p-4 rounded-lg border border-slate-200 space-y-3 text-sm">
          <div className="flex flex-wrap justify-between items-center gap-2">
            <h2 className="font-bold">Modele actif : {metrics.modelVersion}</h2>
            <span className="bg-amber-100 text-amber-900 px-2 py-0.5 rounded text-xs font-medium">
              Estimation nationale, pas propre a la parcelle
            </span>
          </div>
          <div className="grid grid-cols-2 md:grid-cols-4 gap-3">
            <div className="p-2 bg-slate-50 rounded"><strong>MAE XGB:</strong> {metrics.mae} (y1: {metrics.baselineY1Mae})</div>
            <div className="p-2 bg-slate-50 rounded"><strong>RMSE XGB:</strong> {metrics.rmse} (y1: {metrics.baselineY1Rmse})</div>
            <div className="p-2 bg-slate-50 rounded"><strong>Couv. 90% reelle:</strong> {(metrics.actualCoverage90 * 100).toFixed(1)}%</div>
            <div className="p-2 bg-slate-50 rounded"><strong>Split:</strong> {metrics.splitSizes.train}/{metrics.splitSizes.calibration}/{metrics.splitSizes.test}</div>
          </div>
          <ul className="list-disc pl-5 text-xs text-slate-600 space-y-1">
            {metrics.limitations.map((l, i) => <li key={i}>{l}</li>)}
          </ul>
        </div>
      )}
    </div>
  );
}
