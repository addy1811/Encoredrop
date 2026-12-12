import api from "./client";
import { getOrder } from "./orders";

// Uses the shared axios client, so the login token is attached and refreshed automatically.
// Requires <script src="https://checkout.razorpay.com/v1/checkout.js"></script> in index.html.

const post = async (path, body) => {
  try {
    return (await api.post(`/payments/razorpay/${path}`, body)).data;
  } catch (e) {
    throw new Error(e.response?.data?.message ?? `Payment request failed (${e.response?.status ?? "network error"})`);
  }
};

/**
 * Opens the Razorpay popup for an order that already exists (POST /api/orders succeeded).
 * Resolves with "CAPTURED" or "PENDING" once the payment was reported to the server.
 * Rejects if the popup is closed, the payment is refunded, or a request fails.
 */
export function payWithRazorpay({ orderId, name, email }) {
  if (!window.Razorpay) {
    return Promise.reject(new Error("Razorpay checkout did not load. Turn off your ad blocker for localhost and reload."));
  }

  return post("order", { orderId }).then(
    (rp) =>
      new Promise((resolve, reject) => {
        let finished = false;

        const checkout = new window.Razorpay({
          key: rp.keyId,
          amount: rp.amount,
          currency: rp.currency,
          order_id: rp.razorpayOrderId,
          name: "EncoreDrop",
          description: "Ticket purchase",
          prefill: { name, email },
          theme: { color: "#6d28d9" },
          handler: async (response) => {
            finished = true;
            try {
              const result = await post("verify", {
                orderId,
                razorpayOrderId: response.razorpay_order_id,
                razorpayPaymentId: response.razorpay_payment_id,
                razorpaySignature: response.razorpay_signature,
              });
              if (result.status === "REFUNDED" || result.status === "REFUNDED_DUPLICATE") {
                reject(new Error("Your seat reservation expired, so the payment was refunded. Please pick the seat again."));
              } else {
                resolve(result.status); // CAPTURED or PENDING; the order becomes CONFIRMED a moment later
              }
            } catch (e) {
              reject(e);
            }
          },
          modal: {
            // Closing the popup proves nothing about payment, so the server is not told anything.
            // An unpaid order expires on its own and the seat is released.
            ondismiss: () => {
              if (!finished) {
                finished = true;
                reject(new Error("Payment window closed"));
              }
            },
          },
        });

        checkout.on("payment.failed", (r) => console.warn("Razorpay attempt failed:", r.error?.description));
        checkout.open();
      }),
  );
}

/** Polls the order until the server marks it CONFIRMED (Kafka makes this a second or two late). */
export async function waitForOrderConfirmed(orderId, { timeoutMs = 30000, intervalMs = 1500 } = {}) {
  const deadline = Date.now() + timeoutMs;
  while (Date.now() < deadline) {
    const order = await getOrder(orderId);
    if (order.status === "CONFIRMED") return order;
    if (order.status === "PAYMENT_FAILED" || order.status === "COMPENSATED") {
      throw new Error("The payment was not completed and your seat was released.");
    }
    await new Promise((resolve) => setTimeout(resolve, intervalMs));
  }
  throw new Error("Payment received, but confirmation is taking longer than expected. Check your orders in a moment.");
}