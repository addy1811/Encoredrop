import api from "./client";

export const joinQueue = async (eventId, userId) =>
  (await api.post("/waiting-room/join", { eventId, userId })).data;
export const queueStatus = async (eventId, userId) =>
  (await api.get("/waiting-room/status", { params: { eventId, userId } })).data;
