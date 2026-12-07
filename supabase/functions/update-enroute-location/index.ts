import { createServiceClient, resolveServerIdentity } from "../_shared/auth.ts";

Deno.serve(async (req: Request) => {
  try {
    if (req.method !== "POST") return new Response("Method Not Allowed", { status: 405 });
    const identity = await resolveServerIdentity(req);
    const { booking_id, is_sharing, lat, lng } = await req.json();
    const serviceClient = createServiceClient();

    const { data: booking } = await serviceClient
      .from("bookings")
      .select("id, partner_id, status")
      .eq("id", booking_id)
      .single();

    if (!booking || booking.partner_id !== identity.userId) {
      return new Response(JSON.stringify({ error: "forbidden" }), { status: 403 });
    }
    if (booking.status !== "en_route") {
      return new Response(JSON.stringify({ error: "sharing_only_allowed_en_route" }), { status: 400 });
    }

    await serviceClient
      .from("bookings")
      .update({
        en_route_sharing_active: Boolean(is_sharing),
        en_route_lat: Boolean(is_sharing) ? Number(lat) : null,
        en_route_lng: Boolean(is_sharing) ? Number(lng) : null,
        en_route_updated_at_utc: new Date().toISOString(),
      })
      .eq("id", booking_id);

    return new Response(JSON.stringify({ ok: true }), { status: 200 });
  } catch (err) {
    if (err instanceof Response) return err;
    return new Response(JSON.stringify({ error: "internal_error" }), { status: 500 });
  }
});
