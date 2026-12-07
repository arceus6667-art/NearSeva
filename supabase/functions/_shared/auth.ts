import { createClient, SupabaseClient } from "https://esm.sh/@supabase/supabase-js@2.49.1";

export interface ResolvedIdentity {
  userId: string;
  email: string | null;
  phone: string | null;
  aal: string;
  roles: string[];
  opsScopes: string[];
  operationsCityIds: string[];
}

export function createServiceClient(): SupabaseClient {
  const url = Deno.env.get("SUPABASE_URL") ?? "";
  const serviceRoleKey = Deno.env.get("SUPABASE_SERVICE_ROLE_KEY") ?? "";
  if (!url || !serviceRoleKey) {
    throw new Error("Missing SUPABASE_URL or SUPABASE_SERVICE_ROLE_KEY in Edge Function environment.");
  }
  return createClient(url, serviceRoleKey, { auth: { persistSession: false } });
}

export function decodeJwtClaims(token: string): Record<string, unknown> {
  const parts = token.split(".");
  if (parts.length !== 3) return {};
  const payload = parts[1].replace(/-/g, "+").replace(/_/g, "/");
  const decoded = atob(payload.padEnd(payload.length + ((4 - (payload.length % 4)) % 4), "="));
  return JSON.parse(decoded);
}

export async function resolveServerIdentity(req: Request): Promise<ResolvedIdentity> {
  const authHeader = req.headers.get("Authorization") ?? "";
  if (!authHeader.startsWith("Bearer ")) {
    throw new Response(JSON.stringify({ error: "unauthorized", message: "Missing bearer token" }), {
      status: 401,
      headers: { "Content-Type": "application/json" },
    });
  }

  const jwt = authHeader.slice(7).trim();
  const serviceClient = createServiceClient();
  const { data: userData, error: userErr } = await serviceClient.auth.getUser(jwt);
  if (userErr || !userData.user) {
    throw new Response(JSON.stringify({ error: "unauthorized", message: "Invalid session token" }), {
      status: 401,
      headers: { "Content-Type": "application/json" },
    });
  }

  const claims = decodeJwtClaims(jwt);
  const aal = typeof claims.aal === "string" ? claims.aal : "aal1";

  const { data: grants, error: grantErr } = await serviceClient
    .from("role_grants")
    .select("role, city_id, is_active, ops_scopes")
    .eq("user_id", userData.user.id)
    .eq("is_active", true);

  if (grantErr) {
    throw new Response(JSON.stringify({ error: "server_error", message: grantErr.message }), {
      status: 500,
      headers: { "Content-Type": "application/json" },
    });
  }

  const roles = Array.from(new Set((grants ?? []).map((g) => g.role as string)));
  const opsScopes = Array.from(
    new Set(
      (grants ?? [])
        .filter((g) => g.role === "operations")
        .flatMap((g) => (Array.isArray(g.ops_scopes) ? (g.ops_scopes as string[]) : [])),
    ),
  );
  const operationsCityIds = (grants ?? [])
    .filter((g) => g.role === "operations" && g.city_id)
    .map((g) => g.city_id as string);

  return {
    userId: userData.user.id,
    email: userData.user.email ?? null,
    phone: userData.user.phone ?? null,
    aal,
    roles,
    opsScopes,
    operationsCityIds,
  };
}

export function requireOperationsMfa(identity: ResolvedIdentity, cityId: string): void {
  if (!identity.roles.includes("operations")) {
    throw new Response(JSON.stringify({ error: "forbidden", message: "Operations role required" }), {
      status: 403,
      headers: { "Content-Type": "application/json" },
    });
  }
  if (identity.aal !== "aal2") {
    throw new Response(JSON.stringify({ error: "mfa_required", message: "MFA (aal2) required for Operations" }), {
      status: 403,
      headers: { "Content-Type": "application/json" },
    });
  }
  if (identity.operationsCityIds.length > 0 && !identity.operationsCityIds.includes(cityId)) {
    throw new Response(JSON.stringify({ error: "city_scope_denied", message: "City outside Operations scope" }), {
      status: 403,
      headers: { "Content-Type": "application/json" },
    });
  }
}
