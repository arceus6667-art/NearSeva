import { createServiceClient, resolveServerIdentity } from "../_shared/auth.ts";

function toHex(buf: ArrayBuffer): string {
  return Array.from(new Uint8Array(buf))
    .map((b) => b.toString(16).padStart(2, "0"))
    .join("");
}

function timingSafeEqualStr(a: string, b: string): boolean {
  if (a.length !== b.length) return false;
  let diff = 0;
  for (let i = 0; i < a.length; i++) {
    diff |= a.charCodeAt(i) ^ b.charCodeAt(i);
  }
  return diff === 0;
}

async function hmacOtp(secret: string, bookingId: string, partnerId: string, otp: string): Promise<string> {
  const key = await crypto.subtle.importKey(
    "raw",
    new TextEncoder().encode(secret),
    { name: "HMAC", hash: "SHA-256" },
    false,
    ["sign"],
  );
  const sig = await crypto.subtle.sign(
    "HMAC",
    key,
    new TextEncoder().encode(`${bookingId}:${partnerId}:job_start:${otp}`),
  );
  return toHex(sig);
}

// Partner-only endpoint after marking arrival: validates OTP against booking, partner, purpose, state, expiry, and retry limit.
Deno.serve(async (req: Request) => {
  try {
    if (req.method !== "POST") return new Response("Method Not Allowed", { status: 405 });
    const identity = await resolveServerIdentity(req);
    const { booking_id, otp_code } = await req.json();
    const secret = Deno.env.get("JOB_OTP_HMAC_SECRET");
    if (!secret) return new Response(JSON.stringify({ error: "server_misconfigured" }), { status: 500 });

    if (!identity.roles.includes("partner")) {
      return new Response(JSON.stringify({ error: "forbidden" }), { status: 403 });
    }

    const serviceClient = createServiceClient();
    const { data: booking } = await serviceClient
      .from("bookings")
      .select("id, partner_id, city_id, status")
      .eq("id", booking_id)
      .single();

    if (!booking) return new Response(JSON.stringify({ error: "not_found" }), { status: 404 });
    if (booking.partner_id !== identity.userId) {
      return new Response(JSON.stringify({ error: "wrong_partner" }), { status: 403 });
    }
    if (booking.status !== "arrived") {
      return new Response(JSON.stringify({ error: "must_mark_arrived_first" }), { status: 400 });
    }

    const { data: challenge } = await serviceClient
      .from("booking_otp_challenges")
      .select("*")
      .eq("booking_id", booking_id)
      .eq("partner_id", identity.userId)
      .eq("purpose", "job_start")
      .is("consumed_at_utc", null)
      .is("invalidated_at_utc", null)
      .order("created_at", { ascending: false })
      .limit(1)
      .maybeSingle();

    if (!challenge) {
      return new Response(JSON.stringify({ error: "no_active_otp" }), { status: 400 });
    }
    if (new Date(challenge.expires_at_utc).getTime() <= Date.now()) {
      return new Response(JSON.stringify({ error: "otp_expired" }), { status: 400 });
    }
    if (challenge.attempt_count >= challenge.max_attempts) {
      await serviceClient
        .from("booking_otp_challenges")
        .update({ invalidated_at_utc: new Date().toISOString() })
        .eq("id", challenge.id);
      return new Response(JSON.stringify({ error: "otp_attempts_exceeded" }), { status: 429 });
    }

    const candidate = await hmacOtp(secret, booking.id, identity.userId, String(otp_code ?? "").trim());
    if (!timingSafeEqualStr(candidate, challenge.otp_hmac_sha256)) {
      await serviceClient
        .from("booking_otp_challenges")
        .update({ attempt_count: challenge.attempt_count + 1 })
        .eq("id", challenge.id);
      return new Response(JSON.stringify({ error: "invalid_otp" }), { status: 403 });
    }

    // Consume one-time OTP & transition booking to in_progress
    await serviceClient
      .from("booking_otp_challenges")
      .update({ consumed_at_utc: new Date().toISOString() })
      .eq("id", challenge.id);

    await serviceClient
      .from("bookings")
      .update({ status: "in_progress", en_route_sharing_active: false, updated_at: new Date().toISOString() })
      .eq("id", booking_id);

    await serviceClient.from("booking_events").insert({
      booking_id,
      actor_id: identity.userId,
      actor_role: "partner",
      from_status: "arrived",
      to_status: "in_progress",
      note: "Job-start OTP verified",
    });

    return new Response(JSON.stringify({ ok: true, status: "in_progress" }), {
      status: 200,
      headers: { "Content-Type": "application/json" },
    });
  } catch (err) {
    if (err instanceof Response) return err;
    return new Response(JSON.stringify({ error: "internal_error" }), { status: 500 });
  }
});
