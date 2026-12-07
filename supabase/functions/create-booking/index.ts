import { createServiceClient, resolveServerIdentity } from "../_shared/auth.ts";

function generateBookingToken(): string {
  const alphabet = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789";
  const bytes = new Uint8Array(8);
  crypto.getRandomValues(bytes);
  let raw = "";
  for (let i = 0; i < 8; i++) {
    raw += alphabet[bytes[i] % alphabet.length];
  }
  return `NS-${raw.slice(0, 4)}-${raw.slice(4, 8)}`;
}

Deno.serve(async (req: Request) => {
  try {
    if (req.method !== "POST") {
      return new Response(JSON.stringify({ error: "method_not_allowed" }), { status: 405 });
    }
    const identity = await resolveServerIdentity(req);
    const body = await req.json();
    const serviceClient = createServiceClient();

    const {
      partner_id,
      locality_id,
      category_id,
      service_address,
      scheduled_start_utc,
      duration_minutes,
      is_urgent,
      idempotency_key,
      notes,
    } = body;

    if (!partner_id || !locality_id || !category_id || !service_address || !scheduled_start_utc) {
      return new Response(JSON.stringify({ error: "validation_error", message: "Missing required booking fields" }), {
        status: 400,
        headers: { "Content-Type": "application/json" },
      });
    }

    const { data: locality } = await serviceClient
      .from("localities")
      .select("id, city_id, is_serviceable, cities!inner(is_active)")
      .eq("id", locality_id)
      .maybeSingle();

    if (!locality || !locality.is_serviceable) {
      return new Response(JSON.stringify({ error: "outside_shirpur_coverage" }), { status: 400 });
    }

    const { data: partner } = await serviceClient
      .from("partner_profiles")
      .select("user_id, hourly_rate_paise, min_billable_minutes, is_published, is_suspended, is_available_now")
      .eq("user_id", partner_id)
      .eq("is_published", true)
      .eq("is_suspended", false)
      .maybeSingle();

    if (!partner) {
      return new Response(JSON.stringify({ error: "partner_not_eligible" }), { status: 400 });
    }

    const { data: svcRate } = await serviceClient
      .from("partner_services")
      .select("price_paise, duration_minutes")
      .eq("partner_id", partner_id)
      .eq("category_id", category_id)
      .eq("is_active", true)
      .order("created_at", { ascending: false })
      .limit(1)
      .maybeSingle();

    const effectiveMinDuration = svcRate?.duration_minutes ?? partner.min_billable_minutes ?? 60;
    const effectiveDuration = Math.max(Number(duration_minutes ?? effectiveMinDuration), effectiveMinDuration);
    const hourlyRate = svcRate?.price_paise ?? partner.hourly_rate_paise;
    const labourPaise = Math.round((hourlyRate * effectiveDuration) / 60);
    const platformFeePaise = 2900; // ₹29 platform convenience fee
    const urgencyFeePaise = Boolean(is_urgent) ? 4900 : 0; // ₹49 urgent booking fee
    const taxPaise = Math.round((labourPaise + platformFeePaise + urgencyFeePaise) * 0.18);
    const totalPaise = labourPaise + platformFeePaise + urgencyFeePaise + taxPaise;

    const bookingToken = generateBookingToken();
    const bookingCode = bookingToken;

    const { data: booking, error: rpcErr } = await serviceClient.rpc("create_booking_atomic", {
      p_customer_id: identity.userId,
      p_partner_id: partner_id,
      p_city_id: locality.city_id,
      p_locality_id: locality_id,
      p_category_id: category_id,
      p_service_address: service_address,
      p_start_utc: new Date(scheduled_start_utc).toISOString(),
      p_duration_minutes: effectiveDuration,
      p_is_urgent: Boolean(is_urgent),
      p_rate_paise: hourlyRate,
      p_labour_paise: labourPaise,
      p_platform_fee_paise: platformFeePaise,
      p_urgency_fee_paise: urgencyFeePaise,
      p_tax_paise: taxPaise,
      p_total_paise: totalPaise,
      p_booking_token: bookingToken,
      p_booking_code: bookingCode,
      p_idempotency_key: idempotency_key ?? null,
      p_notes: notes ?? null,
    });

    if (rpcErr) {
      const isOverlap = rpcErr.message?.includes("bookings_no_partner_slot_overlap") || rpcErr.code === "23P01";
      return new Response(
        JSON.stringify({
          error: isOverlap ? "slot_already_booked" : "booking_failed",
          message: isOverlap ? "Selected slot is no longer available. Choose another IST slot." : rpcErr.message,
        }),
        { status: isOverlap ? 409 : 400, headers: { "Content-Type": "application/json" } },
      );
    }

    await serviceClient.from("booking_events").insert({
      booking_id: booking.id,
      actor_id: identity.userId,
      actor_role: "customer",
      from_status: null,
      to_status: "requested",
      note: `Token ${bookingToken} • Quote v1 locked`,
    });

    await serviceClient.from("payment_events").insert({
      booking_id: booking.id,
      customer_id: identity.userId,
      partner_id,
      amount_paise: totalPaise,
      currency: "INR",
      method: "pay_after_service",
      status: "pending",
    });

    // Notify partner WITHOUT full street address before acceptance
    await serviceClient.from("notifications").insert({
      user_id: partner_id,
      title: `New Shirpur request (${bookingToken})`,
      body: "Review & accept before the deadline. Full address releases after acceptance.",
      type: "booking_requested",
      reference_id: booking.id,
    });

    return new Response(JSON.stringify({ booking }), {
      status: 201,
      headers: { "Content-Type": "application/json" },
    });
  } catch (err) {
    if (err instanceof Response) return err;
    return new Response(JSON.stringify({ error: "internal_error" }), { status: 500 });
  }
});
