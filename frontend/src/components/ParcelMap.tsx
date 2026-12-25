"use client";

import { useEffect, useRef } from "react";
import L from "leaflet";
import "leaflet/dist/leaflet.css";

export interface ParcelItem {
  id: string;
  name: string;
  variety: string;
  irrigationMode: string;
  treeCount: number;
  areaHa: number;
  centroidLat: number;
  centroidLon: number;
  geoJsonPolygon: {
    type: string;
    coordinates: number[][][];
  };
}

export function ParcelMap({ parcels }: { parcels: ParcelItem[] }) {
  const containerRef = useRef<HTMLDivElement | null>(null);
  const mapRef = useRef<L.Map | null>(null);

  useEffect(() => {
    if (!containerRef.current) return;
    if (!mapRef.current) {
      mapRef.current = L.map(containerRef.current).setView([31.63, -7.98], 10);
      L.tileLayer("https://{s}.tile.openstreetmap.org/{z}/{x}/{y}.png", {
        attribution: "&copy; OpenStreetMap",
      }).addTo(mapRef.current);
    }

    const map = mapRef.current;
    const layerGroup = L.layerGroup().addTo(map);

    if (parcels.length > 0) {
      const bounds: L.LatLngBoundsExpression[] = [];
      for (const p of parcels) {
        if (p.geoJsonPolygon?.coordinates?.[0]) {
          const latlngs = p.geoJsonPolygon.coordinates[0].map(
            (pt) => [pt[1], pt[0]] as [number, number]
          );
          const poly = L.polygon(latlngs, { color: "#047857", fillOpacity: 0.35 }).addTo(layerGroup);
          poly.bindPopup(
            `<strong>${p.name}</strong><br/>Variete: ${p.variety}<br/>Surface: ${p.areaHa} ha<br/>Arbres: ${p.treeCount}`
          );
          bounds.push(latlngs);
        }
      }
      if (bounds.length > 0) {
        const allPts = bounds.flat() as [number, number][];
        map.fitBounds(L.latLngBounds(allPts), { padding: [24, 24], maxZoom: 15 });
      }
    }

    return () => {
      layerGroup.remove();
    };
  }, [parcels]);

  return <div ref={containerRef} className="w-full h-96 rounded-lg border border-slate-200 z-0" />;
}
