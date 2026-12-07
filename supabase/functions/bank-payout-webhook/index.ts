import { createServiceClient } from "../_shared/auth.ts";

function toHex(buf: ArrayBuffer): string {
  return Array.from(new Uint8Array(buf))
    .map((b) => b.toString(16).padStart(2, "0"))
    .join("");
}

function timingSafeEqualStr(a: string, b: string): boolean {
  if (a.length !== b.length) return false;
  let diff = 0;
  for (let i = 0; i < a.length; i++) diff |= a.charCodeAt(i) ^ b.charCodeAt(i);
  return diff === 0;
}

// Verified payout/bank verification callback handler.
// Handles duplicate delivery, out-of-order timestamps, name mismatches (routes to review), and account change payout pause.
Deno.serve(async (req: Request) => {
  try {
    if (req.method !== "POST") return new Response("Method Not Allowed", { status: 405 });
    const rawBody = await req.text();
    const signature = req.headers.get("X-Payout-Signature") ?? "";
    const secret = Deno.env.get("PAYOUT_WEBHOOK_SECRET");
    if (!secret) return new Response(JSON.stringify({ error: "missing_secret" }), { status: 500 });

    const key = await crypto.subtle.importKey(
      "raw",
      new TextEncoder().encode(secret),
      { name: "HMAC", hash: "SHA-256" },
      false,
      ["sign"],
    );
    const expected = toHex(await crypto.subtle.sign("HMAC", key, new TextEncoder().encode(rawBody)));
    if (!timingSafeEqualStr(signature, expected)) {
      return new Response(JSON.stringify({ error: "invalid_signature" }), { status: 401 });
    }

    const body = JSON.parse(rawBody);
    const {
      event_id,
      event_timestamp_utc,
      partner_id,
      provider_fund_account_ref,
      masked_account_label,
      outcome,
      name_match_status,
    } = body;

    const serviceClient = createServiceClient();

    // Deduplicate callback
    const { data: dup } = await serviceClient
      .from("webhook_events")
      .select("id")
      .eq("provider_event_id", event_id)
      .maybeSingle();

    if (dup) return new Response(JSON.stringify({ ok: true, duplicate: true }), { status: 200 });

    await serviceClient.from("webhook_events").insert({
      provider: "razorpay_payouts",
      provider_event_id: event_id,
      event_type: `payout_account.${outcome}`,
      signature_verified: true,
      payload_sanitized: { partner_id, masked_account_label, outcome, name_match_status },
    });

    const { data: existing } = await serviceClient
      .from("payout_accounts")
      .select("*")
      .eq("partner_id", partner_id)
      .maybeSingle();

    // Ignore out-of-order stale events
    if (
      existing?.last_event_timestamp_utc &&
      new Date(event_timestamp_utc).getTime() <= new Date(existing.last_event_timestamp_utc).getTime()
    ) {
      return new Response(JSON.stringify({ ok: true, ignored_out_of_order: true }), { status: 200 });
    }

    const isAccountChanged =
      existing?.provider_fund_account_ref &&
      existing.provider_fund_account_ref !== provider_fund_account_ref;

    let status = "pending";
    let payoutsPaused = true;
    let hint = "Verification in progress.";

    if (isAccountChanged) {
      status = "pending";
      payoutsPaused = true;
      hint = "Bank account changed. Reverification required; payouts paused until confirmed.";
    } else if (name_match_status === "name_mismatch") {
      status = "under_review";
      payoutsPaused = true;
      hint = "Account holder name differs from profile. Routed to Operations Finance review.";
    } else if (outcome === "verified") {
      status = "verified";
      payoutsPaused = false;
      hint = "Bank payout account verified.";
    } else if (outcome === "failed") {
      status = "action_required";
      payoutsPaused = true;
      hint = "Bank verification failed. Re-enter account details or retry.";
    }

    await serviceClient.from("payout_accounts").upsert(
      {
        partner_id,
        provider_fund_account_ref,
        masked_account_label,
        beneficiary_name_match_status: name_match_status ?? "pending",
        status,
        payouts_paused: payoutsPaused,
        next_action_hint: hint,
        last_event_timestamp_utc: event_timestamp_utc,
        updated_at: new Date().toISOString(),
      },
      { onConflict: "partner_id" },
    );

    const eventType = isAccountChanged
      ? "bank_changed_reverification"
      : name_match_status === "name_mismatch"
      ? "bank_name_mismatch"
      : outcome === "verified"
      ? "bank_verified"
      : "bank_failed";

    await serviceClient.from("payout_events").insert({
      partner_id,
      event_type: eventType,
      masked_destination: masked_account_label,
      provider_ref: provider_fund_account_ref,
      detail: hint,
    });

    await serviceClient.from("notifications").insert({
      user_id: partner_id,
      title: `Bank check: ${status}`,
      body: hint,
      type: "payout_update",
      reference_id: partner_id,
    });

    return new Response(JSON.stringify({ ok: true, status, payouts_paused: payoutsPaused }), { status: 200 });
  } catch {
    return new Response(JSON.stringify({ error: "internal_error" }), { status: 500 });
  }
});
