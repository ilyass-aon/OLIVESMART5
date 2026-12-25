export class ApiError extends Error {
  status: number;
  code: string;

  constructor(status: number, code: string, message: string) {
    super(message);
    this.status = status;
    this.code = code;
  }
}

export interface JwtClaims {
  sub: string;
  username: string;
  role: "AGRICULTEUR" | "AGRONOME" | "DATA_SCIENTIST" | "ADMIN";
  parcel_ids: string[];
  exp: number;
}

export function decodeJwt(token: string): JwtClaims | null {
  try {
    const parts = token.split(".");
    if (parts.length !== 3) return null;
    const base64 = parts[1].replace(/-/g, "+").replace(/_/g, "/");
    const json = atob(base64);
    return JSON.parse(json) as JwtClaims;
  } catch {
    return null;
  }
}

export function isTokenExpired(token: string, nowSec = Math.floor(Date.now() / 1000)): boolean {
  const claims = decodeJwt(token);
  if (!claims || typeof claims.exp !== "number") return true;
  return claims.exp <= nowSec;
}

type UnauthorizedHandler = () => void;
let onUnauthorized: UnauthorizedHandler | null = null;

export function setUnauthorizedHandler(handler: UnauthorizedHandler | null) {
  onUnauthorized = handler;
}

export async function apiFetch<T>(
  url: string,
  options: RequestInit = {},
  token?: string | null
): Promise<T> {
  if (token && isTokenExpired(token)) {
    onUnauthorized?.();
    throw new ApiError(401, "TOKEN_EXPIRE", "Session expiree. Veuillez vous reconnecter.");
  }

  const headers = new Headers(options.headers);
  if (!headers.has("Content-Type") && options.body && !(options.body instanceof FormData)) {
    headers.set("Content-Type", "application/json");
  }
  if (token) {
    headers.set("Authorization", `Bearer ${token}`);
  }

  const res = await fetch(url, { ...options, headers });

  if (res.status === 401) {
    onUnauthorized?.();
    let msg = "Authentification requise ou session expiree.";
    try {
      const data = await res.json();
      msg = data.message || data.detail || msg;
    } catch {
      // ignore parse error
    }
    throw new ApiError(401, "NON_AUTHENTIFIE", msg);
  }

  if (!res.ok) {
    let code = `HTTP_${res.status}`;
    let msg = `Erreur HTTP ${res.status}`;
    try {
      const data = await res.json();
      code = data.error || code;
      msg = data.message || data.detail || msg;
    } catch {
      // ignore parse error
    }
    throw new ApiError(res.status, code, msg);
  }

  return (await res.json()) as T;
}
