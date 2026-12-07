import { createServiceClient, requireOperationsMfa, resolveServerIdentity } from "../_shared/auth.ts";

const ALLOWED_TRANSITIONS: Record<string, string[]> = {
  requested: ["accepted", "declined", "expired", "cancelled"],
  accepted: ["en_route", "cancelled"],
  en_route: ["arrived", "cancelled"],
  arrived: ["in_progress", "cancelled"], // in_progress ONLY via verify-job-otp
  in_progress: ["completion_requested", "disputed"],
  completion_requested: ["completed", "disputed"],
  completed: ["disputed"],
};

Deno.serve(async (req: Request) => {
  try {
    if (req.method !== "POST") return new Response("Method Not Allowed", { status: 405 });
    const identity = await resolveServerIdentity(req);
    const { booking_id, to_status, note } = await req.json();
    const serviceClient = createServiceClient();

    const { data: booking } = await serviceClient
      .from("bookings")
      .select("*")
      .eq("id", booking_id)
      .single();

    if (!booking) return new Response(JSON.stringify({ error: "not_found" }), { status: 404 });

    // Check acceptance expiry before allowing acceptance
    if (
      booking.status === "requested" &&
      booking.acceptance_deadline_utc &&
      new Date(booking.acceptance_deadline_utc).getTime() <= Date.now()
    ) {
      await serviceClient
        .from("bookings")
        .update({ status: "expired", updated_at: new Date().toISOString() })
        .eq("id", booking_id);
      return new Response(JSON.stringify({ error: "hold_expired", message: "Booking hold expired" }), { status: 409 });
    }

    // Job start MUST go through verify-job-otp
    if (to_status === "in_progress") {
      return new Response(
        JSON.stringify({ error: "otp_required", message: "Submit the customer's 6-digit job-start OTP to begin work." }),
        { status: 400 },
      );
    }

    const isCustomer = booking.customer_id === identity.userId;
    const isPartner = booking.partner_id === identity.userId && identity.roles.includes("partner");
    let actorRole = "";
    let cancellationFeePaise = booking.cancellation_fee_paise ?? 0;

    if (["accepted", "declined", "en_route", "arrived", "completion_requested"].includes(to_status)) {
      if (!isPartner) return new Response(JSON.stringify({ error: "forbidden" }), { status: 403 });
      if (to_status === "accepted") {
        const { data: partnerProfile } = await serviceClient
          .from("partner_profiles")
          .select("is_published, is_suspended")
          .eq("user_id", identity.userId)
          .maybeSingle();
        if (!partnerProfile || !partnerProfile.is_published || partnerProfile.is_suspended) {
          return new Response(
            JSON.stringify({ error: "partner_suspended_or_unpublished", message: "Partner listing must be active and unsuspended to accept jobs." }),
            { status: 403, headers: { "Content-Type": "application/json" } },
          );
        }
      }
      actorRole = "partner";
    } else if (to_status === "completed") {
      if (!isCustomer) return new Response(JSON.stringify({ error: "forbidden" }), { status: 403 });
      actorRole = "customer";
    } else if (to_status === "cancelled") {
      if (!isCustomer && !isPartner) return new Response(JSON.stringify({ error: "forbidden" }), { status: 403 });
      actorRole = isCustomer ? "customer" : "partner";
      if (isCustomer && ["accepted", "en_route", "arrived"].includes(booking.status)) {
        cancellationFeePaise = 4900; // ₹49 late cancellation fee after partner accepted
      }
    } else if (to_status === "disputed") {
      if (!isCustomer && !isPartner) return new Response(JSON.stringify({ error: "forbidden" }), { status: 403 });
      actorRole = isCustomer ? "customer" : "partner";
    } else if (identity.roles.includes("operations")) {
      requireOperationsMfa(identity, booking.city_id);
      actorRole = "operations";
    } else {
      return new Response(JSON.stringify({ error: "forbidden" }), { status: 403 });
    }

    const validNext = ALLOWED_TRANSITIONS[booking.status] ?? [];
    if (!validNext.includes(to_status)) {
      return new Response(JSON.stringify({ error: "invalid_transition" }), { status: 400 });
    }

    const stopSharing = ["arrived", "cancelled", "completed", "declined", "expired"].includes(to_status);
    const { data: updated, error } = await serviceClient
      .from("bookings")
      .update({
        status: to_status,
        cancellation_fee_paise: cancellationFeePaise,
        en_route_sharing_active: stopSharing ? false : booking.en_route_sharing_active,
        updated_at: new Date().toISOString(),
      })
      .eq("id", booking_id)
      .select()
      .single();

    if (error) return new Response(JSON.stringify({ error: error.message }), { status: 400 });

    await serviceClient.from("booking_events").insert({
      booking_id,
      actor_id: identity.userId,
      actor_role: actorRole,
      from_status: booking.status,
      to_status,
      note: note ?? null,
    });

    if (to_status === "disputed") {
      await serviceClient.from("disputes").insert({
        booking_id,
        city_id: booking.city_id,
        raised_by: identity.userId,
        reason: "completion_disagreement",
        description: note ?? "Customer/Partner flagged disagreement on final summary",
        status: "open",
      });
    }

    if (to_status === "completed") {
      await serviceClient.from("payment_events").update({ status: "captured" }).eq("booking_id", booking_id);
    }

    // Minimal notifications (NO OTPs, full street addresses, or bank numbers in push payloads)
    const tokenLabel = booking.booking_token ?? booking.booking_code;
    const notifTarget = actorRole === "partner" ? booking.customer_id : booking.partner_id;
    const notifMap: Record<string, { title: string; body: string; type: string }> = {
      accepted: {
        title: `Booking accepted (${tokenLabel})`,
        body: "Partner accepted your Shirpur service request.",
        type: "booking_accepted",
      },
      declined: {
        title: `Request declined (${tokenLabel})`,
        body: "Partner declined this slot. Choose another partner.",
        type: "booking_declined",
      },
      en_route: {
        title: `Partner on the way (${tokenLabel})`,
        body: "Open NearSeva to view live visit status.",
        type: "visit_en_route",
      },
      arrived: {
        title: `Partner arrived (${tokenLabel})`,
        body: "Open NearSeva to share your job-start OTP in person.",
        type: "visit_arrived",
      },
      completion_requested: {
        title: `Confirm service completion (${tokenLabel})`,
        body: "Review the final summary and confirm completion.",
        type: "visit_completion_requested",
      },
      completed: {
        title: `Job completed (${tokenLabel})`,
        body: "Earnings ledger updated in NearSeva.",
        type: "booking_completed",
      },
      cancelled: {
        title: `Booking cancelled (${tokenLabel})`,
        body: "Open NearSeva to inspect cancellation details.",
        type: "booking_cancelled",
      },
    };
    const msg = notifMap[to_status];
    if (msg) {
      await serviceClient.from("notifications").insert({
        user_id: notifTarget,
        title: msg.title,
        body: msg.body,
        type: msg.type,
        reference_id: booking_id,
      });
    }

    return new Response(JSON.stringify({ booking: updated }), {
      status: 200,
      headers: { "Content-Type": "application/json" },
    });
  } catch (err) {
    if (err instanceof Response) return err;
    return new Response(JSON.stringify({ error: "internal_error" }), { status: 500 });
  }
});
