import { createServiceClient, resolveServerIdentity } from "../_shared/auth.ts";

// Records partner identity consent and invokes the authorized KYC route.
// Rejects any raw Aadhaar number, Aadhaar OTP, or biometric payload.
Deno.serve(async (req: Request) => {
  try {
    if (req.method !== "POST") return new Response("Method Not Allowed", { status: 405 });
    const identity = await resolveServerIdentity(req);
    const body = await req.json();
    const { id_route, consent_accepted, consent_language, doc_path } = body;

    if (!consent_accepted) {
      return new Response(
        JSON.stringify({ error: "consent_required", message: "Explicit consent is required before verification." }),
        { status: 400, headers: { "Content-Type": "application/json" } },
      );
    }

    // Explicitly block raw Aadhaar numbers / OTPs / biometrics from ever reaching server storage or logs
    if (body.aadhaar_number || body.aadhaar_otp || body.biometric_data) {
      return new Response(
        JSON.stringify({ error: "prohibited_aadhaar_payload", message: "Raw Aadhaar data cannot be stored." }),
        { status: 400, headers: { "Content-Type": "application/json" } },
      );
    }

    const aadhaarEnabled = Deno.env.get("AADHAAR_VERIFICATION_ENABLED") === "true";
    if (id_route === "aadhaar_voluntary" && !aadhaarEnabled) {
      return new Response(
        JSON.stringify({
          error: "aadhaar_route_disabled",
          message: "Voluntary Aadhaar route requires UIDAI authorization. Use alternative government ID.",
        }),
        { status: 403, headers: { "Content-Type": "application/json" } },
      );
    }

    const route = id_route === "aadhaar_voluntary" ? "aadhaar_voluntary" : "alt_govt_id";
    const serviceClient = createServiceClient();
    const opaqueRef = `KYC-${crypto.randomUUID().slice(0, 12).toUpperCase()}`;

    await serviceClient.from("verification_status").upsert(
      {
        partner_id: identity.userId,
        id_route: route,
        status: "under_review",
        opaque_provider_ref: opaqueRef,
        kyc_doc_path: route === "alt_govt_id" ? (doc_path ?? null) : null,
        consent_recorded_at_utc: new Date().toISOString(),
        consent_language: consent_language ?? "en",
        consent_purpose: "Shirpur partner identity verification",
        next_action_hint: "Under Operations review. You can continue setting rates and availability.",
        updated_at: new Date().toISOString(),
      },
      { onConflict: "partner_id" },
    );

    return new Response(
      JSON.stringify({ ok: true, status: "under_review", opaque_provider_ref: opaqueRef }),
      { status: 200, headers: { "Content-Type": "application/json" } },
    );
  } catch (err) {
    if (err instanceof Response) return err;
    return new Response(JSON.stringify({ error: "internal_error" }), { status: 500 });
  }
});
