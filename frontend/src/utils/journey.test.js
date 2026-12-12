import { describe, expect, it } from "vitest";
import * as J from "./journey";

const frames = (count) => Array.from({ length: count + 1 }, (_, i) => i / count);

describe("camera rail", () => {
  it("starts at the queue and ends at the ticket", () => {
    const start = J.cameraPose(0);
    const end = J.cameraPose(1);
    expect(start.target[0]).toBeCloseTo(0, 0); // looking at the queue (the camera itself stands a little to the side)
    expect(end.position[0]).toBeCloseTo(J.STATION_X[3], 0);
    expect(end.target[0]).toBe(J.STATION_X[3]);
  });

  it("moves forward along the track the whole way, never backward", () => {
    const xs = frames(500).map((p) => J.cameraPose(p).target[0]);
    expect(xs).toEqual([...xs].sort((a, b) => a - b));
  });

  it("moves smoothly: no jump between scroll positions that are 0.2% apart", () => {
    const poses = frames(500).map((p) => J.cameraPose(p));
    for (let i = 1; i < poses.length; i += 1) {
      poses[i].position.forEach((value, axis) => expect(Math.abs(value - poses[i - 1].position[axis])).toBeLessThan(0.6));
    }
  });

  it("always gives real numbers, even when scrolled past either end", () => {
    [-0.5, 0, 0.3, 1, 1.5].forEach((p) => {
      const { position, target } = J.cameraPose(p);
      [...position, ...target].forEach((value) => expect(Number.isFinite(value)).toBe(true));
    });
  });

  it("arcs up while flying between stations", () => {
    const hold = J.cameraPose(0.31).position[1]; // settled at the seat map
    const flying = J.cameraPose(0.5).position[1]; // between the seat map and the hold timer
    const settled = J.cameraPose(0.62).position[1];
    expect(flying).toBeGreaterThan(Math.max(settled, 0) + 1);
    expect(hold).toBeGreaterThan(0);
  });
});

describe("station clocks", () => {
  it("each runs from 0 to 1 in its own part of the scroll", () => {
    for (let i = 0; i < J.STEP_COUNT; i += 1) {
      expect(J.stationProgress(i, i / J.STEP_COUNT)).toBe(0);
      expect(J.stationProgress(i, (i + 1) / J.STEP_COUNT)).toBe(1);
    }
  });

  it("finishes before the camera leaves for the next station, so every animation completes on screen", () => {
    for (let i = 0; i < J.STEP_COUNT - 1; i += 1) {
      expect(J.stationProgress(i, (i + 1) / J.STEP_COUNT - 0.08)).toBe(1);
    }
  });

  it("only ever moves forward", () => {
    for (let i = 0; i < J.STEP_COUNT; i += 1) {
      const values = frames(200).map((p) => J.stationProgress(i, p));
      expect(values).toEqual([...values].sort((a, b) => a - b));
    }
  });
});

describe("station 1: the queue", () => {
  const members = (local) => Array.from({ length: J.QUEUE_LENGTH }, (_, i) => J.queueMember(i, local));

  it("starts outside the gate with nobody admitted", () => {
    expect(members(0).some(({ admitted }) => admitted)).toBe(false);
  });

  it("admits people at the gate as the line moves, and never un-admits them", () => {
    for (let i = 0; i < J.QUEUE_LENGTH; i += 1) {
      const flags = frames(100).map((local) => J.queueMember(i, local).admitted);
      expect(flags).toEqual([...flags].sort());
    }
    expect(members(1).filter(({ admitted }) => admitted).length).toBeGreaterThan(5);
  });

  it("shrinks people away once they are through, so none pass through the camera", () => {
    members(1).forEach(({ z, scale }) => {
      if (z > 3.5) expect(scale).toBe(0);
      expect(scale).toBeGreaterThanOrEqual(0);
      expect(scale).toBeLessThanOrEqual(1);
    });
  });

  it("curves in the distance and runs straight through the gate", () => {
    const near = J.queueMember(0, 0.5);
    expect(Math.abs(near.x)).toBeLessThan(0.1);
    expect(members(0).some(({ x }) => Math.abs(x) > 1.5)).toBe(true);
  });
});

describe("station 2: the seat map", () => {
  const all = (local) => {
    const seats = [];
    for (let row = 0; row < J.GRID.rows; row += 1) for (let col = 0; col < J.GRID.cols; col += 1) seats.push(J.gridSeat(col, row, local));
    return seats;
  };

  it("builds up from nothing to a full map", () => {
    expect(all(0).every(({ scale }) => scale === 0)).toBe(true);
    expect(all(1).every(({ scale }) => scale >= 1)).toBe(true);
  });

  it("builds outward from the middle", () => {
    const middle = J.gridSeat(5, 3, 0.15).scale;
    const corner = J.gridSeat(0, 0, 0.15).scale;
    expect(middle).toBeGreaterThan(corner);
  });

  it("selects exactly one seat, which lifts, and about a third are sold", () => {
    const seats = all(1);
    expect(seats.filter(({ state }) => state === "mine")).toHaveLength(1);
    expect(J.gridSeat(J.MY_SEAT.col, J.MY_SEAT.row, 1).y).toBeGreaterThan(0.5);
    const soldShare = seats.filter(({ state }) => state === "sold").length / seats.length;
    expect(soldShare).toBeGreaterThan(0.15);
    expect(soldShare).toBeLessThan(0.45);
  });
});

describe("station 3: the hold timer", () => {
  const lit = (local) => Array.from({ length: J.RING_DOTS }, (_, k) => J.ringDot(k, local)).filter((dot) => dot.lit).length;

  it("lights the ring clockwise as the timer runs down", () => {
    expect(lit(0)).toBe(0);
    expect(lit(0.5)).toBe(J.RING_DOTS / 2);
    expect(lit(1)).toBe(J.RING_DOTS);
  });

  it("starts at the top of the ring and keeps every dot on the circle", () => {
    const top = J.ringDot(0, 0);
    expect(top.x).toBeCloseTo(0);
    expect(top.y).toBeCloseTo(J.RING_CENTER_Y + J.RING_RADIUS);
    for (let k = 0; k < J.RING_DOTS; k += 1) {
      const { x, y } = J.ringDot(k, 0);
      expect(Math.hypot(x, y - J.RING_CENTER_Y)).toBeCloseTo(J.RING_RADIUS);
    }
  });
});

describe("station 4: the ticket", () => {
  it("turns once, goes from held to paid, then sends out a ring", () => {
    expect(J.ticketPose(0)).toEqual({ rotationY: 0, paid: 0, pulse: 0 });
    const end = J.ticketPose(1);
    expect(end.rotationY).toBeCloseTo(Math.PI * 2);
    expect(end.paid).toBe(1);
    expect(end.pulse).toBe(1);
    expect(J.ticketPose(0.5).pulse).toBe(0);
  });
});

describe("backdrop", () => {
  it("is the same every time", () => {
    expect(J.decorBlocks(2)).toEqual(J.decorBlocks(2));
  });

  it("covers the gaps between stations, so a fly-over is never empty", () => {
    const xs = [0, 1, 2, 3].flatMap((station) => J.decorBlocks(station).map(({ x }) => x));
    for (let x = 0; x <= 90; x += 10) expect(xs.some((blockX) => Math.abs(blockX - x) < 8)).toBe(true);
  });

  it("lays a dotted track that runs past the last station", () => {
    expect(J.trackDot(0).x).toBeLessThan(0);
    expect(J.trackDot(J.TRACK_DOTS - 1).x).toBeGreaterThan(J.STATION_X[3]);
  });
});