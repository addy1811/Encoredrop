import api from "./client";

export const registerUser = async (body) => (await api.post("/auth/register", body)).data;
export const registerOrganizer = async (body) => (await api.post("/auth/register-organizer", body)).data;
export const loginUser = async (email, password) => (await api.post("/auth/login", { email, password })).data;
export const lookupUsers = async (ids) => (await api.post("/auth/users/lookup", ids)).data;
export const updateMe = async (changes) => (await api.patch("/auth/me", changes)).data;
export const fetchMe = async () => (await api.get("/auth/me")).data;