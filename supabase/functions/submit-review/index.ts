import { createServiceClient, resolveServerIdentity } from "../_shared/auth.ts";

Deno.serve(async (req: Request) => {
  try {
    if (req.method !== "POST") return new Response("Method Not Allowed", { status: 405 });
    const identity = await resolveServerIdentity(req);
    const { booking_id, rating, comment, accepted_content_rules } = await req.json();
    if (!accepted_content_rules) {
      return new Response(JSON.stringify({ error: "must_accept_content_rules" }), { status: 400 });
    }
    const r = Number(rating);
    if (!Number.isInteger(r) || r < 1 || r > 5) {
      return new Response(JSON.stringify({ error: "invalid_rating" }), { status: 400 });
    }

    const serviceClient = createServiceClient();
    const { data: booking } = await serviceClient
      .from("bookings")
      .select("id, customer_id, partner_id, status")
      .eq("id", booking_id)
      .single();

    if (!booking || booking.customer_id !== identity.userId) {
      return new Response(JSON.stringify({ error: "forbidden" }), { status: 403 });
    }
    if (booking.status !== "completed") {
      return new Response(JSON.stringify({ error: "booking_not_completed" }), { status: 400 });
    }

    const { data: review, error } = await serviceClient
      .from("reviews")
      .insert({
        booking_id,
        customer_id: identity.userId,
        partner_id: booking.partner_id,
        rating: r,
        comment: String(comment ?? "").slice(0, 500),
        is_verified_booking: true,
        accepted_content_rules: true,
        is_published: true,
        moderation_status: "approved",
      })
      .select()
      .single();

    if (error) return new Response(JSON.stringify({ error: error.message }), { status: 409 });
    return new Response(JSON.stringify({ review }), { status: 201 });
  } catch (err) {
    if (err instanceof Response) return err;
    return new Response(JSON.stringify({ error: "internal_error" }), { status: 500 });
  }
});
