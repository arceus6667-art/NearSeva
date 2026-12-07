import { createServiceClient, resolveServerIdentity } from "../_shared/auth.ts";

function toHex(buf: ArrayBuffer): string {
  return Array.from(new Uint8Array(buf))
    .map((b) => b.toString(16).padStart(2, "0"))
    .join("");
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

function generateSixDigitOtp(): string {
  const arr = new Uint32Array(1);
  crypto.getRandomValues(arr);
  return String(arr[0] % 1_000_000).padStart(6, "0");
}

// Customer-only endpoint: generates a fresh 6-digit job-start OTP, invalidates prior codes,
// stores ONLY the HMAC-SHA256 digest, and returns the code strictly to the booking customer.
Deno.serve(async (req: Request) => {
  try {
    if (req.method !== "POST") return new Response("Method Not Allowed", { status: 405 });
    const identity = await resolveServerIdentity(req);
    const { booking_id } = await req.json();
    const secret = Deno.env.get("JOB_OTP_HMAC_SECRET");
    if (!secret) {
      return new Response(JSON.stringify({ error: "server_misconfigured" }), { status: 500 });
    }

    const serviceClient = createServiceClient();
    const { data: booking } = await serviceClient
      .from("bookings")
      .select("id, customer_id, partner_id, status")
      .eq("id", booking_id)
      .single();

    if (!booking) return new Response(JSON.stringify({ error: "not_found" }), { status: 404 });

    // Strictly ONLY the signed-in booking customer may request/view the job-start OTP
    if (booking.customer_id !== identity.userId) {
      return new Response(JSON.stringify({ error: "forbidden" }), { status: 403 });
    }
    if (!["accepted", "en_route", "arrived"].includes(booking.status)) {
      return new Response(JSON.stringify({ error: "invalid_state_for_otp" }), { status: 400 });
    }

    // Resend invalidates all previous unconsumed challenges for this booking
    await serviceClient
      .from("booking_otp_challenges")
      .update({ invalidated_at_utc: new Date().toISOString() })
      .eq("booking_id", booking_id)
      .is("consumed_at_utc", null)
      .is("invalidated_at_utc", null);

    const otp = generateSixDigitOtp();
    const digest = await hmacOtp(secret, booking.id, booking.partner_id, otp);
    const expiresAt = new Date(Date.now() + 10 * 60_000).toISOString();

    await serviceClient.from("booking_otp_challenges").insert({
      booking_id: booking.id,
      customer_id: booking.customer_id,
      partner_id: booking.partner_id,
      purpose: "job_start",
      otp_hmac_sha256: digest,
      expires_at_utc: expiresAt,
    });

    // NEVER log otp, NEVER push otp to FCM, NEVER return to partner
    return new Response(
      JSON.stringify({
        booking_id: booking.id,
        purpose: "job_start",
        otp_code: otp,
        expires_at_utc: expiresAt,
      }),
      { status: 200, headers: { "Content-Type": "application/json" } },
    );
  } catch (err) {
    if (err instanceof Response) return err;
    return new Response(JSON.stringify({ error: "internal_error" }), { status: 500 });
  }
});
