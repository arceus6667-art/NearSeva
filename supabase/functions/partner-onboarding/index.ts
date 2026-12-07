import { createServiceClient, resolveServerIdentity } from "../_shared/auth.ts";

// Resume-later Partner onboarding edge function:
// Saves profile, photo, experience, languages, Shirpur service areas, per-service ₹/hr rates,
// and weekly + one-off IST schedules. NEVER grants 'operations' and NEVER self-publishes.
Deno.serve(async (req: Request) => {
  try {
    if (req.method !== "POST") return new Response("Method Not Allowed", { status: 405 });
    const identity = await resolveServerIdentity(req);
    const body = await req.json();
    const {
      display_name,
      bio,
      avatar_path,
      experience_years,
      languages,
      city_id,
      primary_locality_id,
      service_locality_ids,
      service_rates,
      weekly_availability,
      one_off_overrides,
      kyc_doc_path,
      submit_for_review,
    } = body;

    if (!display_name || !city_id || !primary_locality_id) {
      return new Response(JSON.stringify({ error: "validation_error" }), { status: 400 });
    }

    const serviceClient = createServiceClient();

    const { data: city } = await serviceClient.from("cities").select("id, is_active").eq("id", city_id).single();
    if (!city || !city.is_active) {
      return new Response(JSON.stringify({ error: "city_not_active" }), { status: 400 });
    }

    // Preserve server-owned flags (is_published, is_suspended) on update
    const { data: existingProfile } = await serviceClient
      .from("partner_profiles")
      .select("is_published, is_suspended, hourly_rate_paise")
      .eq("user_id", identity.userId)
      .maybeSingle();

    const validRates = Array.isArray(service_rates) ? service_rates : [];
    const primaryHourlyPaise = validRates.length > 0
      ? Math.max(10000, Number(validRates[0].hourly_rate_paise ?? 24900))
      : (existingProfile?.hourly_rate_paise ?? 24900);

    const acceptedCategories = validRates.map((r: { category_id: string }) => r.category_id).filter(Boolean);
    const areaIds = Array.isArray(service_locality_ids) && service_locality_ids.length > 0
      ? service_locality_ids
      : [primary_locality_id];

    await serviceClient.from("partner_profiles").upsert({
      user_id: identity.userId,
      display_name,
      bio: bio ?? "",
      avatar_path: avatar_path ?? null,
      experience_years: Math.max(0, Number(experience_years ?? 0)),
      languages: Array.isArray(languages) && languages.length > 0 ? languages : ["Marathi", "Hindi"],
      city_id,
      primary_locality_id,
      service_locality_ids: areaIds,
      accepted_categories: acceptedCategories,
      hourly_rate_paise: primaryHourlyPaise,
      is_published: existingProfile?.is_published ?? false,
      is_suspended: existingProfile?.is_suspended ?? false,
      updated_at: new Date().toISOString(),
    });

    // Save partner-entered hourly rate per service category (applies to future unconfirmed quotes)
    for (const rate of validRates) {
      if (!rate?.category_id) continue;
      await serviceClient.from("partner_services").upsert(
        {
          partner_id: identity.userId,
          category_id: rate.category_id,
          locality_id: primary_locality_id,
          price_paise: Math.max(10000, Number(rate.hourly_rate_paise ?? 24900)),
          duration_minutes: Math.max(30, Number(rate.min_billable_minutes ?? 60)),
          is_active: true,
        },
        { onConflict: "partner_id,category_id,locality_id" },
      );
    }

    // Save weekly IST availability slots
    if (Array.isArray(weekly_availability)) {
      for (const slot of weekly_availability) {
        await serviceClient.from("availability").upsert(
          {
            partner_id: identity.userId,
            day_of_week: Number(slot.day_of_week),
            start_time_ist: String(slot.start_time_ist ?? "09:00"),
            end_time_ist: String(slot.end_time_ist ?? "19:30"),
            is_available: Boolean(slot.is_available ?? true),
            updated_at: new Date().toISOString(),
          },
          { onConflict: "partner_id,day_of_week" },
        );
      }
      await serviceClient.from("notifications").insert({
        user_id: identity.userId,
        title: "Schedule updated",
        body: "Your weekly Shirpur IST availability and rates were saved for future quotes.",
        type: "schedule_updated",
        reference_id: identity.userId,
      });
    }

    // Save one-off IST schedule overrides
    if (Array.isArray(one_off_overrides)) {
      for (const ov of one_off_overrides) {
        if (!ov?.date_ist) continue;
        await serviceClient.from("one_off_availability").upsert(
          {
            partner_id: identity.userId,
            date_ist: ov.date_ist,
            start_time_ist: String(ov.start_time_ist ?? "09:00"),
            end_time_ist: String(ov.end_time_ist ?? "19:00"),
            is_available: Boolean(ov.is_available ?? true),
            note: ov.note ?? null,
            updated_at: new Date().toISOString(),
          },
          { onConflict: "partner_id,date_ist" },
        );
      }
    }

    const { data: currentVerif } = await serviceClient
      .from("verification_status")
      .select("status, kyc_doc_path")
      .eq("partner_id", identity.userId)
      .maybeSingle();

    const nextVerifStatus =
      currentVerif?.status === "approved" || currentVerif?.status === "verified"
        ? currentVerif.status
        : (submit_for_review ? "under_review" : (currentVerif?.status ?? "pending"));

    await serviceClient.from("verification_status").upsert(
      {
        partner_id: identity.userId,
        status: nextVerifStatus,
        kyc_doc_path: kyc_doc_path ?? currentVerif?.kyc_doc_path ?? null,
        next_action_hint: submit_for_review
          ? "Submitted for Shirpur Operations review. You may refine rates and availability while pending."
          : "Draft saved. Complete phone, Govt ID consent, bank check, and submit for Operations review.",
        updated_at: new Date().toISOString(),
      },
      { onConflict: "partner_id" },
    );

    // Ensure bank verification row exists in pending state
    await serviceClient.from("payout_accounts").upsert(
      { partner_id: identity.userId },
      { onConflict: "partner_id", ignoreDuplicates: true },
    );

    await serviceClient.from("role_grants").upsert(
      {
        user_id: identity.userId,
        role: "partner",
        city_id,
        granted_by: identity.userId,
        is_active: true,
      },
      { onConflict: "user_id,role,city_id" },
    );

    await serviceClient.from("audit_events").insert({
      actor_id: identity.userId,
      actor_role: "partner",
      city_id,
      action: submit_for_review ? "partner_onboarding_submitted" : "partner_onboarding_saved",
      target_table: "partner_profiles",
      target_id: identity.userId,
      metadata: { status: nextVerifStatus, service_count: validRates.length },
    });

    return new Response(JSON.stringify({ ok: true, status: nextVerifStatus }), {
      status: 200,
      headers: { "Content-Type": "application/json" },
    });
  } catch (err) {
    if (err instanceof Response) return err;
    return new Response(JSON.stringify({ error: "internal_error" }), { status: 500 });
  }
});
