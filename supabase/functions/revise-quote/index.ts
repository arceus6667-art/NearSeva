import { createServiceClient, resolveServerIdentity } from "../_shared/auth.ts";

Deno.serve(async (req: Request) => {
  try {
    if (req.method !== "POST") return new Response("Method Not Allowed", { status: 405 });
    const identity = await resolveServerIdentity(req);
    const body = await req.json();
    const { action, booking_id, added_minutes, materials_paise, materials_description, revision_id } = body;
    const serviceClient = createServiceClient();

    const { data: booking } = await serviceClient.from("bookings").select("*").eq("id", booking_id).single();
    if (!booking) return new Response(JSON.stringify({ error: "not_found" }), { status: 404 });

    if (action === "propose") {
      if (booking.partner_id !== identity.userId) {
        return new Response(JSON.stringify({ error: "forbidden" }), { status: 403 });
      }
      const nextVersion = Number(booking.quote_version ?? 1) + 1;
      const extraMins = Math.max(0, Number(added_minutes ?? 0));
      const addedLabour = Math.round(((booking.accepted_rate_paise ?? 0) * extraMins) / 60);
      const mats = Math.max(0, Number(materials_paise ?? 0));
      const taxDelta = Math.round((addedLabour + mats) * 0.18);
      const newTotal = Number(booking.quoted_price_paise) + addedLabour + mats + taxDelta;

      const { data: rev, error } = await serviceClient
        .from("quote_revisions")
        .insert({
          booking_id,
          quote_version: nextVersion,
          proposed_by: identity.userId,
          added_minutes: extraMins,
          added_labour_paise: addedLabour,
          materials_paise: mats,
          materials_description: materials_description ?? "",
          tax_delta_paise: taxDelta,
          new_total_paise: newTotal,
          status: "pending_customer_approval",
        })
        .select()
        .single();

      if (error) return new Response(JSON.stringify({ error: error.message }), { status: 400 });
      return new Response(JSON.stringify({ revision: rev }), { status: 201 });
    }

    if (action === "approve" || action === "reject") {
      if (booking.customer_id !== identity.userId) {
        return new Response(JSON.stringify({ error: "forbidden" }), { status: 403 });
      }
      const { data: rev } = await serviceClient
        .from("quote_revisions")
        .select("*")
        .eq("id", revision_id)
        .eq("booking_id", booking_id)
        .single();

      if (!rev || rev.status !== "pending_customer_approval") {
        return new Response(JSON.stringify({ error: "invalid_revision" }), { status: 400 });
      }

      const approved = action === "approve";
      await serviceClient
        .from("quote_revisions")
        .update({
          status: approved ? "approved" : "rejected",
          approved_by: identity.userId,
          responded_at: new Date().toISOString(),
        })
        .eq("id", rev.id);

      if (approved) {
        await serviceClient
          .from("bookings")
          .update({
            quoted_price_paise: rev.new_total_paise,
            quote_version: rev.quote_version,
            updated_at: new Date().toISOString(),
          })
          .eq("id", booking_id);
      }
      return new Response(JSON.stringify({ ok: true, approved }), { status: 200 });
    }

    return new Response(JSON.stringify({ error: "unknown_action" }), { status: 400 });
  } catch (err) {
    if (err instanceof Response) return err;
    return new Response(JSON.stringify({ error: "internal_error" }), { status: 500 });
  }
});
