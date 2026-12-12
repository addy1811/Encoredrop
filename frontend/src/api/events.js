import api from "./client";

export const listEvents = async () => (await api.get("/events")).data;
export const createEvent = async (payload) => (await api.post("/events", payload)).data;
export const getSalesReport = async (eventId) => (await api.get(`/events/${eventId}/sales`)).data;
export const listSeats = async (eventId) => (await api.get(`/events/${eventId}/seats`)).data;
export const holdSeat = async (seatId, admissionToken) =>
  (await api.post(`/seats/${seatId}/hold`, null, { headers: { "X-Admission-Token": admissionToken } })).data;