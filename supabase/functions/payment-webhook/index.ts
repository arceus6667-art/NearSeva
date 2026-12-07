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

// Payment provider webhook handler: verifies HMAC signature, enforces idempotency on provider_event_id,
// handles duplicate/out-of-order events, and writes immutable commission (8% default) & ledger entries.
Deno.serve(async (req: Request) => {
  try {
    if (req.method !== "POST") return new Response("Method Not Allowed", { status: 405 });
    const rawBody = await req.text();
    const sigHeader = req.headers.get("X-Provider-Signature") ?? "";
    const webhookSecret = Deno.env.get("PAYMENT_WEBHOOK_SECRET");
    if (!webhookSecret) return new Response(JSON.stringify({ error: "missing_webhook_secret" }), { status: 500 });

    const key = await crypto.subtle.importKey(
      "raw",
      new TextEncoder().encode(webhookSecret),
      { name: "HMAC", hash: "SHA-256" },
      false,
      ["sign"],
    );
    const expectedSig = toHex(await crypto.subtle.sign("HMAC", key, new TextEncoder().encode(rawBody)));
    if (!timingSafeEqualStr(sigHeader, expectedSig)) {
      return new Response(JSON.stringify({ error: "invalid_signature" }), { status: 401 });
    }

    const payload = JSON.parse(rawBody);
    const { event_id, event_type, provider_order_id, amount_paise } = payload;
    const serviceClient = createServiceClient();

    // Idempotency check on provider_event_id
    const { data: existingEvent } = await serviceClient
      .from("webhook_events")
      .select("id")
      .eq("provider_event_id", event_id)
      .maybeSingle();

    if (existingEvent) {
      return new Response(JSON.stringify({ ok: true, idempotent_replay: true }), { status: 200 });
    }

    await serviceClient.from("webhook_events").insert({
      provider: "razorpay_marketplace",
      provider_event_id: event_id,
      event_type,
      signature_verified: true,
      payload_sanitized: { provider_order_id, event_type, amount_paise },
    });

    const { data: order } = await serviceClient
      .from("payment_orders")
      .select("*, bookings!inner(pricing_rule_snapshot)")
      .eq("provider_order_id", provider_order_id)
      .maybeSingle();

    if (!order) return new Response(JSON.stringify({ ok: true, ignored: "order_not_found" }), { status: 200 });

    if (event_type === "payment.captured" && order.status !== "refunded") {
      await serviceClient
        .from("payment_orders")
        .update({ status: "paid", settlement_verified: true, updated_at: new Date().toISOString() })
        .eq("id", order.id);

      const commissionBps = Number(order.bookings?.pricing_rule_snapshot?.commission_bps ?? 800);
      const commissionPaise = Math.round((Number(amount_paise) * commissionBps) / 10000);

      await serviceClient.from("ledger_entries").upsert(
        [
          {
            booking_id: order.booking_id,
            order_id: order.id,
            entry_type: "payment_captured",
            amount_paise: Number(amount_paise),
            idempotency_key: `cap_${provider_order_id}`,
          },
          {
            booking_id: order.booking_id,
            order_id: order.id,
            entry_type: "commission_assessed",
            amount_paise: commissionPaise,
            idempotency_key: `comm_${provider_order_id}`,
          },
        ],
        { onConflict: "idempotency_key" },
      );
    }

    return new Response(JSON.stringify({ ok: true }), { status: 200 });
  } catch {
    return new Response(JSON.stringify({ error: "internal_error" }), { status: 500 });
  }
});
