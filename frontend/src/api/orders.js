import api from "./client";

export const createOrder = async (payload) => (await api.post("/orders", payload)).data;
export const getOrder = async (orderId) => (await api.get(`/orders/${orderId}`)).data;
