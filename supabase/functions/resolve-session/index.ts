import { createServiceClient, resolveServerIdentity } from "../_shared/auth.ts";

Deno.serve(async (req: Request) => {
  try {
    const identity = await resolveServerIdentity(req);
    const serviceClient = createServiceClient();

    const { data: verification } = await serviceClient
      .from("verification_status")
      .select("status")
      .eq("partner_id", identity.userId)
      .maybeSingle();

    const hasOperationsRole = identity.roles.includes("operations");
    const mfaVerified = identity.aal === "aal2";

    // Operations workspace is ONLY unlocked if role is granted AND MFA is verified.
    const eligibleWorkspaces = ["customer"];
    if (identity.roles.includes("partner")) {
      eligibleWorkspaces.push("partner");
    }
    if (hasOperationsRole && mfaVerified) {
      eligibleWorkspaces.push("operations");
    }

    return new Response(
      JSON.stringify({
        user_id: identity.userId,
        eligible_workspaces: eligibleWorkspaces,
        mfa_required_for_operations: hasOperationsRole && !mfaVerified,
        mfa_verified: mfaVerified,
        ops_scopes: hasOperationsRole && mfaVerified ? identity.opsScopes : [],
        operations_city_ids: hasOperationsRole && mfaVerified ? identity.operationsCityIds : [],
        partner_verification_status: verification?.status ?? null,
      }),
      { status: 200, headers: { "Content-Type": "application/json" } },
    );
  } catch (err) {
    if (err instanceof Response) return err;
    return new Response(JSON.stringify({ error: "internal_error" }), {
      status: 500,
      headers: { "Content-Type": "application/json" },
    });
  }
});
