import { createServiceClient, resolveServerIdentity } from "../_shared/auth.ts";

Deno.serve(async (req: Request) => {
  try {
    if (req.method !== "POST") return new Response("Method Not Allowed", { status: 405 });
    const identity = await resolveServerIdentity(req);
    const serviceClient = createServiceClient();

    // Check active bookings & pending payouts before allowing deletion
    const { data: activeBookings } = await serviceClient
      .from("bookings")
      .select("id")
      .or(`customer_id.eq.${identity.userId},partner_id.eq.${identity.userId}`)
      .in("status", ["requested", "accepted", "en_route", "arrived", "in_progress", "completion_requested"]);

    const { data: pendingPayments } = await serviceClient
      .from("payment_orders")
      .select("id")
      .or(`customer_id.eq.${identity.userId},partner_id.eq.${identity.userId}`)
      .in("status", ["pending", "authorized"]);

    const hasActive = (activeBookings?.length ?? 0) > 0;
    const hasPending = (pendingPayments?.length ?? 0) > 0;
    const refCode = `DEL-${crypto.randomUUID().slice(0, 8).toUpperCase()}`;

    const status = hasActive || hasPending ? "blocked_active_obligations" : "scheduled";
    const blockerReason = hasActive
      ? "Complete or cancel active bookings before deleting your account."
      : hasPending
      ? "Pending settlements/payouts must finish before account deletion."
      : null;

    await serviceClient.from("deletion_requests").insert({
      user_id: identity.userId,
      contact_identifier: identity.phone ?? identity.email ?? identity.userId,
      external_reference_code: refCode,
      verification_status: "verified",
      status,
      blocker_reason: blockerReason,
    });

    if (status === "scheduled") {
      // Scrub non-statutory PII immediately while retaining anonymized statutory ledger/audit references
      await serviceClient
        .from("profiles")
        .update({
          full_name: "Deleted User",
          phone: null,
          email: null,
          fcm_token: null,
          updated_at: new Date().toISOString(),
        })
        .eq("id", identity.userId);
    }

    return new Response(
      JSON.stringify({ reference_code: refCode, status, blocker_reason: blockerReason }),
      { status: 200, headers: { "Content-Type": "application/json" } },
    );
  } catch (err) {
    if (err instanceof Response) return err;
    return new Response(JSON.stringify({ error: "internal_error" }), { status: 500 });
  }
});
