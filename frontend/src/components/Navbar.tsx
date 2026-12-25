"use client";

import Link from "next/link";
import { usePathname } from "next/navigation";
import { useAuth } from "@/context/AuthContext";

const LINKS = [
  { href: "/", label: "Parcelles & Carte", roles: ["AGRICULTEUR", "AGRONOME", "DATA_SCIENTIST", "ADMIN"] },
  { href: "/harvests", label: "Recoltes (P1)", roles: ["AGRICULTEUR", "AGRONOME", "DATA_SCIENTIST", "ADMIN"] },
  { href: "/data", label: "Donnees & ML", roles: ["DATA_SCIENTIST", "ADMIN"] },
  { href: "/forecasts", label: "Previsions (P2)", roles: ["AGRICULTEUR", "AGRONOME", "DATA_SCIENTIST", "ADMIN"] },
  { href: "/planning", label: "Planification (P3)", roles: ["AGRICULTEUR", "AGRONOME", "ADMIN"] },
  { href: "/notifications", label: "Alertes", roles: ["AGRICULTEUR", "AGRONOME", "DATA_SCIENTIST", "ADMIN"] },
];

export function Navbar() {
  const { user, logout } = useAuth();
  const pathname = usePathname();

  if (!user || pathname === "/login") return null;

  return (
    <header className="bg-emerald-900 text-white shadow">
      <div className="max-w-7xl mx-auto px-4 py-3 flex flex-wrap items-center justify-between gap-4">
        <div className="flex items-center gap-6">
          <Link href="/" className="font-bold text-lg tracking-tight">
            OliveSmart <span className="text-emerald-300 text-xs font-normal">[OLV-5]</span>
          </Link>
          <nav className="flex flex-wrap gap-3 text-sm">
            {LINKS.filter((l) => l.roles.includes(user.role)).map((l) => (
              <Link
                key={l.href}
                href={l.href}
                className={`px-2 py-1 rounded ${
                  pathname === l.href ? "bg-emerald-700 font-semibold" : "hover:bg-emerald-800"
                }`}
              >
                {l.label}
              </Link>
            ))}
          </nav>
        </div>
        <div className="flex items-center gap-3 text-xs">
          <span className="bg-emerald-800 px-2 py-1 rounded">
            {user.username} ({user.role})
          </span>
          <button
            onClick={logout}
            className="bg-red-600 hover:bg-red-700 px-2.5 py-1 rounded font-medium"
          >
            Deconnexion
          </button>
        </div>
      </div>
    </header>
  );
}
