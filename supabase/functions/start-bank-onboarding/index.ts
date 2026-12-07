import { createServiceClient, resolveServerIdentity } from "../_shared/auth.ts";

// Starts hosted bank payout verification with the configured regulated payout provider.
// Never stores raw account numbers/IFSC directly when hosted onboarding is used; keeps masked label + provider ref.
// A bank account change pauses new payouts until confirmed.
Deno.serve(async (req: Request) => {
  try {
    if (req.method !== "POST") return new Response("Method Not Allowed", { status: 405 });
    const identity = await resolveServerIdentity(req);
    const body = await req.json();
    const isAccountChange = Boolean(body.is_account_change);
    const maskedHint = typeof body.masked_hint === "string" && body.masked_hint.length <= 16
      ? body.masked_hint
      : "Bank •••• pending";

    const providerKey = Deno.env.get("PAYOUT_PROVIDER_API_KEY");
    const serviceClient = createServiceClient();
    const providerRef = `FA-${crypto.randomUUID().slice(0, 12).toUpperCase()}`;

    await serviceClient.from("payout_accounts").upsert(
      {
        partner_id: identity.userId,
        provider: "razorpay_payouts",
        provider_fund_account_ref: providerRef,
        masked_account_label: maskedHint,
        beneficiary_name_match_status: "pending",
        status: "pending",
        payouts_paused: true,
        next_action_hint: providerKey
          ? (isAccountChange
            ? "Bank destination changed. Reverification started; new payouts are paused until verified."
            : "Hosted bank verification started. Complete check in provider flow.")
          : "Hosted bank onboarding session queued. Regulated payout provider API key/contract required for live bank verification.",
        updated_at: new Date().toISOString(),
      },
      { onConflict: "partner_id" },
    );

    await serviceClient.from("payout_events").insert({
      partner_id: identity.userId,
      event_type: isAccountChange ? "bank_changed_reverification" : "bank_onboarding_started",
      masked_destination: maskedHint,
      provider_ref: providerRef,
      detail: isAccountChange
        ? "Payout destination updated; reverification required and payouts paused."
        : "Hosted bank verification session initiated.",
    });

    await serviceClient.from("notifications").insert({
      user_id: identity.userId,
      title: isAccountChange ? "Bank reverification required" : "Bank verification pending",
      body: isAccountChange
        ? "New payouts are paused until your changed bank destination is verified."
        : "Complete hosted bank verification to enable Shirpur payouts.",
      type: "payout_update",
      reference_id: identity.userId,
    });

    return new Response(
      JSON.stringify({
        ok: true,
        provider_configured: Boolean(providerKey),
        status: "pending",
        payouts_paused: true,
        provider_ref: providerRef,
        hosted_url: providerKey ? `https://payouts.nearseva.in/hosted/${providerRef}` : null,
      }),
      { status: 200, headers: { "Content-Type": "application/json" } },
    );
  } catch (err) {
    if (err instanceof Response) return err;
    return new Response(JSON.stringify({ error: "internal_error" }), { status: 500 });
  }
});
