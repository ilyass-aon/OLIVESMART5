import { describe, expect, it, vi } from "vitest";
import { apiFetch, decodeJwt, isTokenExpired, setUnauthorizedHandler } from "../lib/api";

function fakeJwt(payload: Record<string, unknown>): string {
  const header = btoa(JSON.stringify({ alg: "RS256", typ: "JWT" }));
  const body = btoa(JSON.stringify(payload));
  return `${header}.${body}.signature`;
}

describe("api utils", () => {
  it("decodes JWT claims and detects expiration", () => {
    const expired = fakeJwt({ sub: "1", username: "farmer1", role: "AGRICULTEUR", parcel_ids: [], exp: 100 });
    expect(decodeJwt(expired)?.role).toBe("AGRICULTEUR");
    expect(isTokenExpired(expired, 200)).toBe(true);
    expect(isTokenExpired(expired, 50)).toBe(false);
  });

  it("triggers unauthorized handler on expired token before fetch", async () => {
    const handler = vi.fn();
    setUnauthorizedHandler(handler);
    const expired = fakeJwt({ sub: "1", username: "farmer1", role: "AGRICULTEUR", parcel_ids: [], exp: 1 });
    await expect(apiFetch("http://localhost:18081/api/parcels", {}, expired)).rejects.toThrow("Session expiree");
    expect(handler).toHaveBeenCalledTimes(1);
    setUnauthorizedHandler(null);
  });
});
