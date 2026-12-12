const ORGANIZER_ROLES = ["ORGANIZER", "ADMIN"];

/** Organizers and admins may create events (the backend enforces this too). */
export const canCreateEvents = (user) => ORGANIZER_ROLES.includes(user?.role);