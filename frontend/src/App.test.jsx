import { cleanup, fireEvent, render, screen } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { Provider } from "react-redux";
import { MemoryRouter } from "react-router-dom";
import { afterEach, beforeEach, describe, expect, it, vi } from "vitest";
import App from "./App";
import { tokenStore } from "./api/client";
import * as authApi from "./api/auth";
import * as eventsApi from "./api/events";
import * as ordersApi from "./api/orders";
import * as queueApi from "./api/waitingRoom";
import { createStore } from "./store/store";

// The network layer is mocked; everything else (store, router, hooks, components) is real.
vi.mock("./api/auth");
vi.mock("./api/events");
vi.mock("./api/orders");
vi.mock("./api/waitingRoom");

const USER = { id: "u-1", email: "adi@example.com", fullName: "Adi Tester", role: "USER" };
const EVENT_ID = "6d0a887a-dfa4-45c7-a0e2-aae1c1509aed";
const SEATS = [
  { id: "s-2", seatLabel: "A-2", priceCents: 5000, status: "AVAILABLE" },
  { id: "s-10", seatLabel: "A-10", priceCents: 5000, status: "AVAILABLE" },
  { id: "s-1", seatLabel: "A-1", priceCents: 5000, status: "AVAILABLE" },
  { id: "s-3", seatLabel: "A-3", priceCents: 5000, status: "SOLD" },
];
const EVENT = {
  id: EVENT_ID, name: "Test Concert", venue: "Test Arena", status: "LIVE",
  eventTime: "2026-12-01T18:00:00Z", dropTime: "2026-11-01T10:00:00Z",
};
const CONFIRMED_ORDER = {
  id: "o-1", eventId: EVENT_ID, seatId: "s-1", amountCents: 5000,
  status: "CONFIRMED", createdAt: "2026-10-03T10:00:00.123456Z",
};

const renderApp = (route) =>
  render(
    <Provider store={createStore()}>
      <MemoryRouter initialEntries={[route]}>
        <App />
      </MemoryRouter>
    </Provider>,
  );

/** Pretend a previous visit left a saved session. */
const signedIn = (role = "USER") => {
  tokenStore.save({ accessToken: "a", refreshToken: "r" });
  authApi.fetchMe.mockResolvedValue({ ...USER, role });
};

const accountButton = () => screen.findByRole("button", { name: "Account menu" });

const openAccountMenu = async (user) => {
  await user.click(await accountButton());
  return screen.findByRole("menu");
};

const accountButtonState = () => screen.getByRole("button", { name: "Account menu" }).getAttribute("aria-expanded");

const seatLabelsInOrder = () =>
  screen.getAllByRole("button", { name: /^A-\d+$/ }).map((button) => button.getAttribute("aria-label"));

afterEach(cleanup); // vitest has no globals here, so Testing Library cannot clean up by itself

beforeEach(() => {
  localStorage.clear();
  sessionStorage.clear();
  vi.resetAllMocks();
  eventsApi.listSeats.mockResolvedValue(SEATS.map((seat) => ({ ...seat })));
});

describe("home page", () => {
  const SOON = (days) => new Date(Date.now() + days * 86_400_000).toISOString();
  const drop = (id, name, status, days, dropDays = -1) => ({
    id, name, status, venue: "Test Arena", eventTime: SOON(days), dropTime: SOON(dropDays),
  });

  it("presents the product, with a way in for browsing", async () => {
    eventsApi.listEvents.mockResolvedValue([]);

    renderApp("/");

    expect(await screen.findByRole("heading", { name: "A fair line for every seat." })).toBeTruthy();
    const browse = screen.getAllByRole("link", { name: "Browse events" }); // hero and closing banner
    expect(browse.length).toBeGreaterThan(1);
    browse.forEach((link) => expect(link.getAttribute("href")).toBe("/events"));
    expect(screen.getByRole("img", { name: /arena of about 900 seats/ })).toBeTruthy();
    expect(screen.getByRole("heading", { name: "How a drop works" })).toBeTruthy();
    ["Join the line", "Pick your seat", "We hold it for you", "Pay once"].forEach((step) =>
      expect(screen.getByRole("heading", { name: step })).toBeTruthy(),
    );
  });

  it("lists the next three events that are on sale or scheduled, soonest first", async () => {
    eventsApi.listEvents.mockResolvedValue([
      drop("e-4", "Fourth Show", "LIVE", 40),
      drop("e-1", "Closed Show", "CLOSED", 1),
      drop("e-2", "Second Show", "LIVE", 20),
      drop("e-3", "Third Show", "SCHEDULED", 30, 5),
      drop("e-0", "First Show", "LIVE", 10),
    ]);

    renderApp("/");

    expect(await screen.findByText("First Show")).toBeTruthy();
    const names = screen.getAllByRole("heading", { level: 3 }).map((heading) => heading.textContent);
    expect(names.filter((name) => name.endsWith("Show"))).toEqual(["First Show", "Second Show", "Third Show"]);
    expect(screen.queryByText("Closed Show")).toBeNull();
    expect(screen.queryByText("Fourth Show")).toBeNull();
    expect(screen.getAllByText("On sale now")).toHaveLength(2);
    expect(screen.getByText(/^On sale \d/)).toBeTruthy(); // the scheduled one shows when sales open
    expect(screen.getByRole("link", { name: /First Show/ }).getAttribute("href")).toBe("/events/e-0");
  });

  it("says so when nothing is on sale, and when events cannot be loaded", async () => {
    eventsApi.listEvents.mockResolvedValue([]);
    renderApp("/");
    expect(await screen.findByText(/No events are on sale yet/)).toBeTruthy();
    cleanup();

    eventsApi.listEvents.mockRejectedValue(new Error("down"));
    renderApp("/");
    expect(await screen.findByText(/could not be loaded right now/)).toBeTruthy();
  });

  it("offers the organizer button to visitors and organizers, but not to customers", async () => {
    eventsApi.listEvents.mockResolvedValue([]);

    renderApp("/");
    expect((await screen.findByRole("link", { name: "Organize an event" })).getAttribute("href")).toBe("/organizer/register");
    cleanup();

    signedIn("ORGANIZER");
    renderApp("/");
    const open = await screen.findAllByRole("link", { name: "Open your dashboard" });
    expect(open[0].getAttribute("href")).toBe("/organizer");
    cleanup();

    signedIn("USER");
    renderApp("/");
    await accountButton();
    expect(screen.queryByRole("link", { name: "Organize an event" })).toBeNull();
    expect(screen.queryByRole("link", { name: "Open your dashboard" })).toBeNull();
  });

  it("the brand link leads home, and logged-in users get an Events link", async () => {
    eventsApi.listEvents.mockResolvedValue([]);
    signedIn("USER");

    renderApp("/");

    expect((await screen.findByRole("link", { name: "EncoreDrop" })).getAttribute("href")).toBe("/");
    await openAccountMenu(userEvent.setup());
    expect(screen.getByRole("menuitem", { name: "Events" }).getAttribute("href")).toBe("/events");
  });
});

describe("login", () => {
  it("sends anonymous visitors to the login page", async () => {
    renderApp("/events");
    expect(await screen.findByRole("heading", { name: "Log in" })).toBeTruthy();
  });

  it("logs in and shows the events list", async () => {
    authApi.loginUser.mockResolvedValue({ accessToken: "a", refreshToken: "r" });
    authApi.fetchMe.mockResolvedValue(USER);
    eventsApi.listEvents.mockResolvedValue([EVENT]);
    const user = userEvent.setup();

    renderApp("/login");
    await user.type(screen.getByLabelText("Email"), "adi@example.com");
    await user.type(screen.getByLabelText("Password"), "Password123");
    await user.click(screen.getByRole("button", { name: "Log in" }));

    expect(await screen.findByText("Test Concert")).toBeTruthy();
    expect(authApi.loginUser).toHaveBeenCalledWith("adi@example.com", "Password123");
    const menu = await openAccountMenu(user);
    expect(menu.textContent).toContain("Adi Tester");
  });

  it("shows a friendly message for wrong credentials", async () => {
    authApi.loginUser.mockRejectedValue({ response: { status: 401 } });
    const user = userEvent.setup();

    renderApp("/login");
    await user.type(screen.getByLabelText("Email"), "adi@example.com");
    await user.type(screen.getByLabelText("Password"), "nope");
    await user.click(screen.getByRole("button", { name: "Log in" }));

    expect(await screen.findByText("Invalid email or password.")).toBeTruthy();
  });
});

describe("events", () => {
  it("falls back to opening an event by id when GET /events does not exist", async () => {
    signedIn();
    eventsApi.listEvents.mockRejectedValue({ response: { status: 404 } });

    renderApp("/events");

    expect(await screen.findByRole("heading", { name: "Open an event" })).toBeTruthy();
  });
});

describe("creating events", () => {
  it("shows the Create event button to organizers only", async () => {
    eventsApi.listEvents.mockResolvedValue([EVENT]);
    signedIn("ORGANIZER");
    renderApp("/events");
    expect(await screen.findByRole("link", { name: "Create event" })).toBeTruthy();
    cleanup();

    signedIn("USER");
    renderApp("/events");
    await screen.findByText("Test Concert");
    expect(screen.queryByRole("link", { name: "Create event" })).toBeNull();
  });

  it("tells ordinary users that only organizers can create events", async () => {
    signedIn("USER");

    renderApp("/events/new");

    expect(await screen.findByText("Only organizers can create events.")).toBeTruthy();
    expect(screen.queryByRole("button", { name: "Create event" })).toBeNull();
  });

  it("an organizer creates an event with 800 tickets and lands on its seat page", async () => {
    signedIn("ORGANIZER");
    eventsApi.createEvent.mockResolvedValue({ id: EVENT_ID, name: "Rock Night" });
    queueApi.queueStatus.mockResolvedValue({ admitted: false, position: null });
    const user = userEvent.setup();

    renderApp("/events/new");
    await user.type(await screen.findByLabelText("Event name"), "Rock Night");
    await user.type(screen.getByLabelText("Venue"), "Main Arena");
    await user.clear(screen.getByLabelText(/Number of tickets/));
    await user.type(screen.getByLabelText(/Number of tickets/), "800");
    await user.type(screen.getByLabelText("Price per ticket"), "499.50");
    await user.click(screen.getByRole("button", { name: "Create event" }));

    expect(eventsApi.createEvent).toHaveBeenCalledWith({
      name: "Rock Night",
      venue: "Main Arena",
      eventTime: expect.stringMatching(/Z$/),
      dropTime: expect.stringMatching(/Z$/),
      seatCount: 800,
      priceCents: 49950,
      soldPercent: 25,
    });
    expect(await screen.findByRole("heading", { name: "Choose your seat" })).toBeTruthy();
  });

  it("rejects tickets that go on sale after the event, without calling the backend", async () => {
    signedIn("ORGANIZER");
    const user = userEvent.setup();

    renderApp("/events/new");
    await user.type(await screen.findByLabelText("Event name"), "Rock Night");
    await user.type(screen.getByLabelText("Venue"), "Main Arena");
    await user.type(screen.getByLabelText("Price per ticket"), "100");
    fireEvent.change(screen.getByLabelText("Tickets go on sale at"), { target: { value: "2099-01-01T10:00" } });
    await user.click(screen.getByRole("button", { name: "Create event" }));

    expect(await screen.findByText(/must go on sale before the event/)).toBeTruthy();
    expect(eventsApi.createEvent).not.toHaveBeenCalled();
  });

  it("shows the backend's message when creating fails", async () => {
    signedIn("ORGANIZER");
    eventsApi.createEvent.mockRejectedValue({ response: { status: 403, data: { message: "Only organizers can create events." } } });
    const user = userEvent.setup();

    renderApp("/events/new");
    await user.type(await screen.findByLabelText("Event name"), "Rock Night");
    await user.type(screen.getByLabelText("Venue"), "Main Arena");
    await user.type(screen.getByLabelText("Price per ticket"), "100");
    await user.click(screen.getByRole("button", { name: "Create event" }));

    expect(await screen.findByText("Only organizers can create events.")).toBeTruthy();
  });
});

describe("organizer login, sign-up and dashboard", () => {
  const ORGANIZER = { id: "org-1", email: "olivia@example.com", fullName: "Olivia Organizer", role: "ORGANIZER" };
  const OWN_EVENT = { ...EVENT, organizerId: "org-1" };
  const OTHER_EVENT = { ...EVENT, id: "other-event", name: "Someone Else's Show", organizerId: "org-2" };

  it("an organizer logs in on the organizer page and lands on their dashboard", async () => {
    authApi.loginUser.mockResolvedValue({ accessToken: "a", refreshToken: "r" });
    authApi.fetchMe.mockResolvedValue(ORGANIZER);
    eventsApi.listEvents.mockResolvedValue([OWN_EVENT, OTHER_EVENT]);
    const user = userEvent.setup();

    renderApp("/organizer/login");
    await user.type(screen.getByLabelText("Email"), "olivia@example.com");
    await user.type(screen.getByLabelText("Password"), "Password123");
    await user.click(screen.getByRole("button", { name: "Log in as organizer" }));

    expect(await screen.findByRole("heading", { name: "Organizer dashboard" })).toBeTruthy();
    expect(await screen.findByText("Test Concert")).toBeTruthy(); // the list loads after the page appears
    expect(screen.queryByText("Someone Else's Show")).toBeNull(); // only their own events
    expect(screen.getByRole("link", { name: "Sales log" })).toBeTruthy();
    expect(screen.getByRole("link", { name: "Create event" })).toBeTruthy();
  });

  it("a customer account cannot use the organizer login, and is signed back out", async () => {
    authApi.loginUser.mockResolvedValue({ accessToken: "a", refreshToken: "r" });
    authApi.fetchMe.mockResolvedValue(USER);
    const user = userEvent.setup();

    renderApp("/organizer/login");
    await user.type(screen.getByLabelText("Email"), "adi@example.com");
    await user.type(screen.getByLabelText("Password"), "Password123");
    await user.click(screen.getByRole("button", { name: "Log in as organizer" }));

    expect(await screen.findByText(/not an organizer account/)).toBeTruthy();
    expect(screen.queryByText("Adi Tester")).toBeNull();
    expect(localStorage.getItem("accessToken")).toBeNull();
  });

  it("organizer sign-up sends the invite code and lands on the dashboard", async () => {
    authApi.registerOrganizer.mockResolvedValue(ORGANIZER);
    authApi.loginUser.mockResolvedValue({ accessToken: "a", refreshToken: "r" });
    authApi.fetchMe.mockResolvedValue(ORGANIZER);
    eventsApi.listEvents.mockResolvedValue([]);
    const user = userEvent.setup();

    renderApp("/organizer/register");
    await user.type(screen.getByLabelText("Full name"), "Olivia Organizer");
    await user.type(screen.getByLabelText("Email"), "olivia@example.com");
    await user.type(screen.getByLabelText(/^Password/), "Password123");
    await user.type(screen.getByLabelText("Organizer invite code"), "let-me-in");
    await user.click(screen.getByRole("button", { name: "Sign up as organizer" }));

    expect(authApi.registerOrganizer).toHaveBeenCalledWith({
      fullName: "Olivia Organizer", email: "olivia@example.com", password: "Password123", inviteCode: "let-me-in",
    });
    expect(await screen.findByRole("heading", { name: "Organizer dashboard" })).toBeTruthy();
    expect(await screen.findByText("You have not created any events yet.")).toBeTruthy();
  });

  it("a wrong invite code shows a clear message and signs nobody in", async () => {
    authApi.registerOrganizer.mockRejectedValue({ response: { status: 403, data: { message: "Invalid organizer invite code" } } });
    const user = userEvent.setup();

    renderApp("/organizer/register");
    await user.type(screen.getByLabelText("Full name"), "Olivia Organizer");
    await user.type(screen.getByLabelText("Email"), "olivia@example.com");
    await user.type(screen.getByLabelText(/^Password/), "Password123");
    await user.type(screen.getByLabelText("Organizer invite code"), "wrong");
    await user.click(screen.getByRole("button", { name: "Sign up as organizer" }));

    expect(await screen.findByText("Invalid organizer invite code.")).toBeTruthy();
    expect(authApi.loginUser).not.toHaveBeenCalled();
  });

  it("an admin sees every event on the dashboard", async () => {
    signedIn("ADMIN");
    eventsApi.listEvents.mockResolvedValue([OWN_EVENT, OTHER_EVENT]);

    renderApp("/organizer");

    expect(await screen.findByText("Someone Else's Show")).toBeTruthy();
    expect(screen.getByText("Test Concert")).toBeTruthy();
  });

  it("customers are turned away from the dashboard", async () => {
    signedIn("USER");

    renderApp("/organizer");

    expect(await screen.findByText("This area is for organizers only.")).toBeTruthy();
    expect(eventsApi.listEvents).not.toHaveBeenCalled();
  });

  it("logged-out visitors are sent to the organizer login", async () => {
    renderApp("/organizer");

    expect(await screen.findByRole("heading", { name: "Organizer log in" })).toBeTruthy();
  });

  it("the navbar offers the organizer door when logged out and a Dashboard link to organizers", async () => {
    renderApp("/login");
    expect(await screen.findByRole("link", { name: "Organizer" })).toBeTruthy();
    expect(screen.getByRole("link", { name: "User" })).toBeTruthy();
    cleanup();

    signedIn("ORGANIZER");
    eventsApi.listEvents.mockResolvedValue([]);
    renderApp("/events");
    await openAccountMenu(userEvent.setup());
    expect(screen.getByRole("menuitem", { name: "Organizer dashboard" }).getAttribute("href")).toBe("/organizer");
  });
});

describe("organizer sales log", () => {
  const REPORT = {
    eventName: "Test Concert", totalSeats: 10, soldSeats: 3, heldSeats: 1, availableSeats: 6, onlineRevenueCents: 10000,
    sales: [
      { seatLabel: "A-1", priceCents: 5000, buyerUserId: "u-9", soldAt: "2026-10-03T10:00:00.123456Z" },
      { seatLabel: "A-2", priceCents: 5000, buyerUserId: "u-8", soldAt: "2026-10-03T09:00:00Z" },
      { seatLabel: "B-1", priceCents: 5000, buyerUserId: null, soldAt: "2026-10-01T09:00:00Z" },
    ],
  };

  it("shows totals, who bought each seat, and marks pre-sold seats", async () => {
    signedIn("ORGANIZER");
    eventsApi.getSalesReport.mockResolvedValue(REPORT);
    authApi.lookupUsers.mockResolvedValue([
      { id: "u-9", fullName: "Priya Buyer", email: "priya@example.com" },
      { id: "u-8", fullName: "Sam Buyer", email: "sam@example.com" },
    ]);

    renderApp(`/events/${EVENT_ID}/sales`);

    expect(await screen.findByText("Priya Buyer")).toBeTruthy();
    expect(screen.getByText("(sam@example.com)")).toBeTruthy();
    expect(screen.getByText("Pre-sold")).toBeTruthy();
    expect(screen.getByText("In checkout")).toBeTruthy();
    expect(authApi.lookupUsers).toHaveBeenCalledWith(["u-9", "u-8"]);
    expect(eventsApi.getSalesReport).toHaveBeenCalledWith(EVENT_ID);
  });

  it("shows a message when nothing has sold yet", async () => {
    signedIn("ORGANIZER");
    eventsApi.getSalesReport.mockResolvedValue({ ...REPORT, soldSeats: 0, onlineRevenueCents: 0, sales: [] });

    renderApp(`/events/${EVENT_ID}/sales`);

    expect(await screen.findByText("No tickets sold yet.")).toBeTruthy();
    expect(authApi.lookupUsers).not.toHaveBeenCalled();
  });

  it("does not show the sales log to ordinary users, and never calls the backend", async () => {
    signedIn("USER");

    renderApp(`/events/${EVENT_ID}/sales`);

    expect(await screen.findByText("Only organizers can view sales.")).toBeTruthy();
    expect(eventsApi.getSalesReport).not.toHaveBeenCalled();
  });

  it("shows the backend's message when it refuses (someone else's event)", async () => {
    signedIn("ORGANIZER");
    eventsApi.getSalesReport.mockRejectedValue({ response: { status: 403, data: { message: "You can only view sales for your own events." } } });

    renderApp(`/events/${EVENT_ID}/sales`);

    expect(await screen.findByText("You can only view sales for your own events.")).toBeTruthy();
  });

  it("links to the sales log from the event page, for organizers only", async () => {
    queueApi.queueStatus.mockResolvedValue({ admitted: false, position: null });
    signedIn("ORGANIZER");
    renderApp(`/events/${EVENT_ID}`);
    expect(await screen.findByRole("link", { name: /View sales log/ })).toBeTruthy();
    cleanup();

    signedIn("USER");
    renderApp(`/events/${EVENT_ID}`);
    await screen.findByRole("heading", { name: "Choose your seat" });
    expect(screen.queryByRole("link", { name: /View sales log/ })).toBeNull();
  });

  it("shows the account's role in the navbar for organizers", async () => {
    signedIn("ORGANIZER");
    eventsApi.listEvents.mockResolvedValue([EVENT]);

    renderApp("/events");

    const menu = await openAccountMenu(userEvent.setup());
    expect(menu.textContent).toContain("ORGANIZER");
  });
});

describe("invalid or missing events", () => {
  it("rejects a malformed event id in the form without calling the backend", async () => {
    signedIn();
    eventsApi.listEvents.mockRejectedValue({ response: { status: 404 } });
    const user = userEvent.setup();

    renderApp("/events");
    await user.type(await screen.findByLabelText("Event id"), "123");
    await user.click(screen.getByRole("button", { name: "Open" }));

    expect(await screen.findByText(/not a valid event id/)).toBeTruthy();
    expect(eventsApi.listSeats).not.toHaveBeenCalled();
  });

  it("shows 'Event not found' for a malformed id in the URL without any backend calls", async () => {
    signedIn();

    renderApp("/events/123");

    expect(await screen.findByText("Event not found.")).toBeTruthy();
    expect(eventsApi.listSeats).not.toHaveBeenCalled();
    expect(queueApi.queueStatus).not.toHaveBeenCalled();
  });

  it("shows 'Event not found' and hides the queue when the backend has no such event", async () => {
    signedIn();
    queueApi.queueStatus.mockResolvedValue({ admitted: false, position: null });
    eventsApi.listSeats.mockRejectedValue({ response: { status: 404 } });

    renderApp(`/events/${EVENT_ID}`);

    expect(await screen.findByText("Event not found.")).toBeTruthy();
    expect(screen.queryByRole("button", { name: "Join queue" })).toBeNull();
  });
});

describe("event page and waiting room", () => {
  it("lists seats in natural order, disabled until admitted, and lets you join the queue", async () => {
    signedIn();
    queueApi.queueStatus.mockResolvedValue({ admitted: false, position: null });
    queueApi.joinQueue.mockResolvedValue({ position: 3, estimatedWaitSeconds: 2 });
    const user = userEvent.setup();

    renderApp(`/events/${EVENT_ID}`);

    await user.click(await screen.findByRole("button", { name: "Join queue" }));
    expect(await screen.findByText("#3")).toBeTruthy();
    expect(queueApi.joinQueue).toHaveBeenCalledWith(EVENT_ID, "u-1");

    expect(seatLabelsInOrder()).toEqual(["A-1", "A-2", "A-3", "A-10"]);
    screen.getAllByRole("button", { name: /^A-\d+$/ }).forEach((seat) => expect(seat.disabled).toBe(true));
  });

  it("tells you when someone else took the seat", async () => {
    signedIn();
    queueApi.queueStatus.mockResolvedValue({ admitted: true, admissionToken: "adm", tokenExpiresInSeconds: 100 });
    eventsApi.holdSeat.mockRejectedValue({ response: { data: { error: "SEAT_UNAVAILABLE" } } });
    const user = userEvent.setup();

    renderApp(`/events/${EVENT_ID}`);
    await user.click(await screen.findByRole("button", { name: "A-1" }));
    await user.click(screen.getByRole("button", { name: "Hold this seat" }));

    expect(await screen.findByText(/Someone just took that seat/)).toBeTruthy();
  });
});

describe("buying a ticket", () => {
  it("runs the whole flow: admitted, hold, pay, confirmed", async () => {
    signedIn();
    queueApi.queueStatus.mockResolvedValue({ admitted: true, admissionToken: "adm-token", tokenExpiresInSeconds: 100 });
    // a Java Instant has microsecond precision: exercise the parsing too
    const expiredAt = new Date(Date.now() + 300_000).toISOString().replace("Z", "123Z");
    eventsApi.holdSeat.mockResolvedValue({ seatId: "s-1", holdId: "h-1", expiredAt });
    ordersApi.createOrder.mockResolvedValue({ id: "o-1" });
    ordersApi.getOrder.mockResolvedValue(CONFIRMED_ORDER);
    const user = userEvent.setup();

    renderApp(`/events/${EVENT_ID}`);
    expect(await screen.findByText(/You're in!/)).toBeTruthy();

    await user.click(screen.getByRole("button", { name: "A-1" }));
    await user.click(screen.getByRole("button", { name: "Hold this seat" }));
    expect(eventsApi.holdSeat).toHaveBeenCalledWith("s-1", "adm-token");

    expect(await screen.findByRole("heading", { name: "Checkout" })).toBeTruthy();
    expect(screen.getByText("A-1")).toBeTruthy();
    expect(screen.queryByText("expired")).toBeNull(); // the hold expiry was parsed correctly

    await user.click(screen.getByRole("button", { name: /^Pay/ }));
    expect(ordersApi.createOrder).toHaveBeenCalledWith({
      idempotencyKey: expect.any(String),
      userId: "u-1",
      eventId: EVENT_ID,
      seatId: "s-1",
      holdId: "h-1",
      amountCents: 5000,
    });

    expect(await screen.findByText("You're going!")).toBeTruthy();
    expect(sessionStorage.getItem("checkout")).toBeNull(); // checkout is cleared after paying
  });

  it("shows the refund screen when payment fails", async () => {
    signedIn();
    sessionStorage.setItem(
      "checkout",
      JSON.stringify({
        eventId: EVENT_ID, seat: { id: "s-1", seatLabel: "A-1", priceCents: 5000 },
        holdId: "h-1", expiresAt: Date.now() + 200_000, idempotencyKey: "key-1",
      }),
    );
    ordersApi.createOrder.mockResolvedValue({ id: "o-2" });
    ordersApi.getOrder.mockResolvedValue({ ...CONFIRMED_ORDER, id: "o-2", status: "COMPENSATED" });
    const user = userEvent.setup();

    renderApp("/checkout");
    await user.click(await screen.findByRole("button", { name: /^Pay/ }));

    expect(await screen.findByText("Payment failed")).toBeTruthy();
    expect(screen.getByRole("link", { name: "Try again" })).toBeTruthy();
  });

  it("does not offer payment once the hold has expired", async () => {
    signedIn();
    sessionStorage.setItem(
      "checkout",
      JSON.stringify({
        eventId: EVENT_ID, seat: { id: "s-1", seatLabel: "A-1", priceCents: 5000 },
        holdId: "h-1", expiresAt: Date.now() - 1000, idempotencyKey: "key-1",
      }),
    );

    renderApp("/checkout");

    expect(await screen.findByText(/hold expired/)).toBeTruthy();
    expect(screen.queryByRole("button", { name: /^Pay/ })).toBeNull();
  });
});

describe("navbar for visitors", () => {
  it("has white User and Organizer links, and a menu button that opens and closes them on small screens", async () => {
    renderApp("/");
    const user = userEvent.setup();

    expect((await screen.findByRole("link", { name: "User" })).getAttribute("href")).toBe("/login");
    expect(screen.getByRole("link", { name: "Organizer" }).getAttribute("href")).toBe("/organizer/login");

    const toggle = screen.getByRole("button", { name: "Open menu" });
    expect(toggle.getAttribute("aria-expanded")).toBe("false");
    await user.click(toggle);
    expect(screen.getByRole("button", { name: "Close menu" }).getAttribute("aria-expanded")).toBe("true");
    await user.click(screen.getByRole("button", { name: "Close menu" }));
    expect(screen.getByRole("button", { name: "Open menu" }).getAttribute("aria-expanded")).toBe("false");
  });

  it("closes the menu when you pick a link", async () => {
    renderApp("/");
    const user = userEvent.setup();

    await user.click(await screen.findByRole("button", { name: "Open menu" }));
    await user.click(screen.getByRole("link", { name: "User" }));

    expect(await screen.findByRole("heading", { name: "Log in" })).toBeTruthy();
    expect(screen.getByRole("button", { name: "Open menu" }).getAttribute("aria-expanded")).toBe("false");
  });

  it("shows no visitor links while a saved session is still loading", async () => {
    tokenStore.save({ accessToken: "a", refreshToken: "r" });
    authApi.fetchMe.mockReturnValue(new Promise(() => {})); // never answers

    renderApp("/");

    expect(screen.queryByRole("link", { name: "User" })).toBeNull();
    expect(screen.queryByRole("button", { name: "Account menu" })).toBeNull();
  });
});

describe("profile picture menu", () => {
  it("shows only a profile picture with your initials, not the visitor links", async () => {
    signedIn("USER");
    eventsApi.listEvents.mockResolvedValue([]);

    renderApp("/events");

    await accountButton();
    expect(screen.getByText("AT")).toBeTruthy();
    expect(screen.queryByRole("link", { name: "User" })).toBeNull();
    expect(screen.queryByRole("link", { name: "Organizer" })).toBeNull();
    expect(screen.queryByRole("menu")).toBeNull(); // closed until you press it
  });

  it("opens with Events, Update profile details and Log out", async () => {
    signedIn("USER");
    eventsApi.listEvents.mockResolvedValue([]);
    const user = userEvent.setup();

    renderApp("/events");
    const menu = await openAccountMenu(user);

    expect(accountButtonState()).toBe("true");
    expect(menu.textContent).toContain("adi@example.com");
    ["Events", "Update profile details", "Log out"].forEach((name) =>
      expect(screen.getByRole("menuitem", { name })).toBeTruthy(),
    );
    expect(screen.queryByRole("menuitem", { name: "Organizer dashboard" })).toBeNull();
  });

  it("closes with Escape and gives focus back to the picture", async () => {
    signedIn("USER");
    eventsApi.listEvents.mockResolvedValue([]);
    const user = userEvent.setup();

    renderApp("/events");
    await openAccountMenu(user);
    await user.keyboard("{Escape}");

    expect(screen.queryByRole("menu")).toBeNull();
    expect(document.activeElement).toBe(await accountButton());
  });

  it("closes when you press anywhere else", async () => {
    signedIn("USER");
    eventsApi.listEvents.mockResolvedValue([]);
    const user = userEvent.setup();

    renderApp("/events");
    await openAccountMenu(user);
    await user.click(document.body);

    expect(screen.queryByRole("menu")).toBeNull();
  });

  it("goes to the profile page from the menu, and the menu closes behind you", async () => {
    signedIn("USER");
    eventsApi.listEvents.mockResolvedValue([]);
    const user = userEvent.setup();

    renderApp("/events");
    await openAccountMenu(user);
    await user.click(screen.getByRole("menuitem", { name: "Update profile details" }));

    expect(await screen.findByRole("heading", { name: "Adi Tester" })).toBeTruthy();
    expect(screen.queryByRole("menu")).toBeNull();
  });

  it("logs you out and returns to the home page with the visitor links", async () => {
    signedIn("USER");
    eventsApi.listEvents.mockResolvedValue([]);
    const user = userEvent.setup();

    renderApp("/events");
    await openAccountMenu(user);
    await user.click(screen.getByRole("menuitem", { name: "Log out" }));

    expect(await screen.findByRole("heading", { name: "A fair line for every seat." })).toBeTruthy();
    expect(screen.getByRole("link", { name: "User" })).toBeTruthy();
    expect(localStorage.getItem("accessToken")).toBeNull();
  });

  it("logging out from the organizer dashboard also lands on the home page", async () => {
    signedIn("ORGANIZER");
    eventsApi.listEvents.mockResolvedValue([]);
    const user = userEvent.setup();

    renderApp("/organizer");
    await openAccountMenu(user);
    await user.click(screen.getByRole("menuitem", { name: "Log out" }));

    expect(await screen.findByRole("heading", { name: "A fair line for every seat." })).toBeTruthy();
  });

  it("gives organizers a dashboard entry and a role tag", async () => {
    signedIn("ORGANIZER");
    eventsApi.listEvents.mockResolvedValue([]);
    const user = userEvent.setup();

    renderApp("/events");
    const menu = await openAccountMenu(user);

    expect(menu.textContent).toContain("ORGANIZER");
    expect(screen.getByRole("menuitem", { name: "Organizer dashboard" })).toBeTruthy();
  });
});

describe("login and sign-up cards", () => {
  it("put the field names inside the boxes as placeholders, with no labels above them", async () => {
    const { container } = renderApp("/login");

    expect(await screen.findByPlaceholderText("Email")).toBeTruthy();
    expect(screen.getByPlaceholderText("Password")).toBeTruthy();
    expect(container.querySelector("label")).toBeNull();
    // still named for screen readers
    expect(screen.getByLabelText("Email")).toBe(screen.getByPlaceholderText("Email"));
  });

  it("use the same card on the sign-up and organizer pages", async () => {
    renderApp("/register");
    expect(await screen.findByPlaceholderText("Full name")).toBeTruthy();
    expect(screen.getByPlaceholderText("Password (8-72 characters)")).toBeTruthy();
    cleanup();

    renderApp("/organizer/register");
    expect(await screen.findByPlaceholderText("Organizer invite code")).toBeTruthy();
    cleanup();

    renderApp("/organizer/login");
    expect(await screen.findByPlaceholderText("Email")).toBeTruthy();
  });

  it("show and hide the password from a button inside the box", async () => {
    const user = userEvent.setup();
    renderApp("/login");
    const input = await screen.findByPlaceholderText("Password");
    expect(input.getAttribute("type")).toBe("password");

    await user.click(screen.getByRole("button", { name: "Show password" }));
    expect(input.getAttribute("type")).toBe("text");
    expect(screen.getByRole("button", { name: "Hide password" }).getAttribute("aria-pressed")).toBe("true");

    await user.click(screen.getByRole("button", { name: "Hide password" }));
    expect(input.getAttribute("type")).toBe("password");
  });
});

describe("profile page", () => {
  const CHANGED = { ...USER, fullName: "Adi Sharma" };

  const renderProfile = async () => {
    signedIn("USER");
    const user = userEvent.setup();
    renderApp("/profile");
    await screen.findByRole("heading", { name: "Adi Tester" });
    return user;
  };

  it("shows who you are, and asks for a change before saving", async () => {
    const user = await renderProfile();

    expect(screen.getByText("adi@example.com")).toBeTruthy();
    expect(screen.getByLabelText("Full name").value).toBe("Adi Tester");

    await user.click(screen.getByRole("button", { name: "Save changes" }));
    expect(await screen.findByText("Nothing to update yet.")).toBeTruthy();
    expect(authApi.updateMe).not.toHaveBeenCalled();
  });

  it("saves a new name, shows it everywhere, and sends only what changed", async () => {
    authApi.updateMe.mockResolvedValue(CHANGED);
    const user = await renderProfile();

    await user.clear(screen.getByLabelText("Full name"));
    await user.type(screen.getByLabelText("Full name"), "  Adi Sharma ");
    await user.click(screen.getByRole("button", { name: "Save changes" }));

    expect(await screen.findByText("Profile updated.")).toBeTruthy();
    expect(authApi.updateMe).toHaveBeenCalledWith({ fullName: "Adi Sharma" });
    expect(screen.getByRole("heading", { name: "Adi Sharma" })).toBeTruthy();
    expect(screen.getAllByText("AS")).toHaveLength(2); // the navbar picture and the profile one both follow the new name
  });

  it("changes the password only with the current one, a long enough new one and a matching repeat", async () => {
    const user = await renderProfile();
    const save = () => user.click(screen.getByRole("button", { name: "Save changes" }));

    await user.type(screen.getByLabelText("New password (8-72 characters)"), "NewPassword1");
    await save();
    expect(await screen.findByText("Enter your current password to set a new one.")).toBeTruthy();

    await user.type(screen.getByLabelText("Current password"), "OldPassword1");
    await user.clear(screen.getByLabelText("New password (8-72 characters)"));
    await user.type(screen.getByLabelText("New password (8-72 characters)"), "short");
    await save();
    expect(await screen.findByText("New password must be 8 to 72 characters.")).toBeTruthy();

    await user.clear(screen.getByLabelText("New password (8-72 characters)"));
    await user.type(screen.getByLabelText("New password (8-72 characters)"), "NewPassword1");
    await user.type(screen.getByLabelText("Repeat new password"), "Different123");
    await save();
    expect(await screen.findByText("The new passwords do not match.")).toBeTruthy();
    expect(authApi.updateMe).not.toHaveBeenCalled();
  });

  it("sends the password change, then clears the fields", async () => {
    authApi.updateMe.mockResolvedValue(USER);
    const user = await renderProfile();

    await user.type(screen.getByLabelText("Current password"), "OldPassword1");
    await user.type(screen.getByLabelText("New password (8-72 characters)"), "NewPassword1");
    await user.type(screen.getByLabelText("Repeat new password"), "NewPassword1");
    await user.click(screen.getByRole("button", { name: "Save changes" }));

    expect(await screen.findByText("Profile updated.")).toBeTruthy();
    expect(authApi.updateMe).toHaveBeenCalledWith({ currentPassword: "OldPassword1", newPassword: "NewPassword1" });
    expect(screen.getByLabelText("Current password").value).toBe("");
  });

  it("says so when the current password is wrong", async () => {
    authApi.updateMe.mockRejectedValue({ response: { status: 400, data: { error: "INCORRECT_PASSWORD" } } });
    const user = await renderProfile();

    await user.type(screen.getByLabelText("Current password"), "WrongPassword1");
    await user.type(screen.getByLabelText("New password (8-72 characters)"), "NewPassword1");
    await user.type(screen.getByLabelText("Repeat new password"), "NewPassword1");
    await user.click(screen.getByRole("button", { name: "Save changes" }));

    expect(await screen.findByText("Current password is incorrect.")).toBeTruthy();
    expect(screen.queryByText("Profile updated.")).toBeNull();
  });

  it("needs a login", async () => {
    renderApp("/profile");

    expect(await screen.findByRole("heading", { name: "Log in" })).toBeTruthy();
  });
});