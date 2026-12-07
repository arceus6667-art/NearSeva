import { createServiceClient, requireOperationsMfa, resolveServerIdentity } from "../_shared/auth.ts";

// Granular Operations Staff Actions gated by MFA (aal2), city scope, and specific ops_scopes.
Deno.serve(async (req: Request) => {
  try {
    if (req.method !== "POST") return new Response("Method Not Allowed", { status: 405 });
    const identity = await resolveServerIdentity(req);
    const body = await req.json();
    const { action, city_id, target_id, reason, is_enabled, commission_bps, urgency_enabled } = body;

    if (!city_id || !action) {
      return new Response(JSON.stringify({ error: "validation_error" }), { status: 400 });
    }

    requireOperationsMfa(identity, city_id);
    const serviceClient = createServiceClient();

    const { data: grant } = await serviceClient
      .from("role_grants")
      .select("ops_scopes")
      .eq("user_id", identity.userId)
      .eq("role", "operations")
      .eq("is_active", true)
      .maybeSingle();

    const scopes: string[] = grant?.ops_scopes ?? [];
    const hasScope = (required: string) => scopes.includes("owner") || scopes.includes(required);

    if (action === "approve_partner" || action === "reject_partner") {
      if (!hasScope("partner_review")) return new Response(JSON.stringify({ error: "scope_denied" }), { status: 403 });
      const approved = action === "approve_partner";
      if (approved) {
        const [{ data: prof }, { data: payout }, { count: svcCount }, { count: availCount }] = await Promise.all([
          serviceClient.from("profiles").select("phone_verified").eq("id", target_id).single(),
          serviceClient.from("payout_accounts").select("status, payouts_paused").eq("partner_id", target_id).maybeSingle(),
          serviceClient.from("partner_services").select("id", { count: "exact", head: true }).eq("partner_id", target_id).eq("is_active", true),
          serviceClient.from("availability").select("id", { count: "exact", head: true }).eq("partner_id", target_id).eq("is_available", true),
        ]);
        if (!prof?.phone_verified || payout?.status !== "verified" || (svcCount ?? 0) < 1 || (availCount ?? 0) < 1) {
          return new Response(
            JSON.stringify({
              error: "publish_gate_incomplete",
              message: "Phone, ID, verified bank, active service, and availability slot are all required to publish.",
            }),
            { status: 409 },
          );
        }
      }
      await serviceClient
        .from("verification_status")
        .update({
          status: approved ? "approved" : "rejected",
          reviewer_id: identity.userId,
          rejection_reason: approved ? null : (reason ?? "Verification documents unclear"),
          next_action_hint: approved ? "Verified for Shirpur bookings" : (reason ?? "Re-submit valid ID"),
          reviewed_at: new Date().toISOString(),
          updated_at: new Date().toISOString(),
        })
        .eq("partner_id", target_id);

      await serviceClient
        .from("partner_profiles")
        .update({ is_published: approved, updated_at: new Date().toISOString() })
        .eq("user_id", target_id)
        .eq("city_id", city_id);

      await serviceClient.from("notifications").insert({
        user_id: target_id,
        title: approved ? "KYC & Profile Approved" : "KYC Action Required",
        body: approved
          ? "Your Shirpur partner profile is now verified and live."
          : (reason ?? "Please review your verification checklist and resubmit."),
        type: "kyc_decision",
        reference_id: target_id,
      });
    } else if (action === "suspend_partner" || action === "reinstate_partner") {
      if (!hasScope("partner_review")) return new Response(JSON.stringify({ error: "scope_denied" }), { status: 403 });
      const suspend = action === "suspend_partner";
      await serviceClient
        .from("partner_profiles")
        .update({
          is_suspended: suspend,
          suspended_reason: suspend ? (reason ?? "Suspended by Shirpur Operations") : null,
          suspended_at: suspend ? new Date().toISOString() : null,
          updated_at: new Date().toISOString(),
        })
        .eq("user_id", target_id)
        .eq("city_id", city_id);

      await serviceClient.from("notifications").insert({
        user_id: target_id,
        title: suspend ? "Listing Suspended" : "Listing Reinstated",
        body: suspend
          ? (reason ?? "Suspended by Shirpur Operations.")
          : "Your Shirpur partner profile has been reinstated.",
        type: "partner_status",
        reference_id: target_id,
      });
    } else if (action === "resolve_dispute" || action === "moderate_review") {
      if (!hasScope("support")) return new Response(JSON.stringify({ error: "scope_denied" }), { status: 403 });
      if (action === "resolve_dispute") {
        await serviceClient
          .from("disputes")
          .update({
            status: "resolved",
            resolution_note: reason ?? "Resolved by Shirpur Support",
            resolved_by: identity.userId,
            resolved_at: new Date().toISOString(),
          })
          .eq("id", target_id)
          .eq("city_id", city_id);
      } else {
        await serviceClient
          .from("content_reports")
          .update({
            status: "actioned",
            reviewed_by: identity.userId,
            resolution_note: reason ?? "Removed under moderation policy",
            resolved_at: new Date().toISOString(),
          })
          .eq("id", target_id);
      }
    } else if (action === "approve_bank_review" || action === "reconcile_refund") {
      if (!hasScope("finance")) return new Response(JSON.stringify({ error: "scope_denied" }), { status: 403 });
      if (action === "approve_bank_review") {
        await serviceClient
          .from("payout_accounts")
          .update({ status: "verified", payouts_paused: false, next_action_hint: "Verified by Finance" })
          .eq("partner_id", target_id);
      }
    } else if (action === "toggle_locality_serviceability" || action === "update_pricing_config") {
      if (!hasScope("configuration")) return new Response(JSON.stringify({ error: "scope_denied" }), { status: 403 });
      if (action === "toggle_locality_serviceability") {
        await serviceClient
          .from("localities")
          .update({ is_serviceable: Boolean(is_enabled) })
          .eq("id", target_id)
          .eq("city_id", city_id);
      } else {
        await serviceClient
          .from("pricing_rules")
          .update({
            commission_bps: Number(commission_bps ?? 800),
            urgency_enabled: Boolean(urgency_enabled ?? true),
            updated_by: identity.userId,
            change_reason: reason ?? "Configuration update",
          })
          .eq("city_id", city_id)
          .eq("is_active", true);
      }
    } else {
      return new Response(JSON.stringify({ error: "unknown_action" }), { status: 400 });
    }

    await serviceClient.from("audit_events").insert({
      actor_id: identity.userId,
      actor_role: "operations",
      city_id,
      action,
      target_table: "operations",
      target_id,
      metadata: { reason: reason ?? null, scopes },
    });

    return new Response(JSON.stringify({ ok: true }), { status: 200 });
  } catch (err) {
    if (err instanceof Response) return err;
    return new Response(JSON.stringify({ error: "internal_error" }), { status: 500 });
  }
});
