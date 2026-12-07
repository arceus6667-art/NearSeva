import { createServiceClient, resolveServerIdentity } from "../_shared/auth.ts";

Deno.serve(async (req: Request) => {
  try {
    if (req.method !== "POST") return new Response("Method Not Allowed", { status: 405 });
    const identity = await resolveServerIdentity(req);
    const { fcm_token } = await req.json();
    if (!fcm_token || typeof fcm_token !== "string") {
      return new Response(JSON.stringify({ error: "invalid_token" }), { status: 400 });
    }

    const serviceClient = createServiceClient();
    await serviceClient
      .from("profiles")
      .update({ fcm_token, updated_at: new Date().toISOString() })
      .eq("id", identity.userId);

    return new Response(JSON.stringify({ ok: true }), {
      status: 200,
      headers: { "Content-Type": "application/json" },
    });
  } catch (err) {
    if (err instanceof Response) return err;
    return new Response(JSON.stringify({ error: "internal_error" }), { status: 500 });
  }
});
