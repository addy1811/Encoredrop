import { describe, expect, it } from "vitest";
import { initials } from "./format";

describe("initials", () => {
  it("uses the first letters of the first and last word, in capitals", () => {
    expect(initials("Priya Nair")).toBe("PN");
    expect(initials("priya nair")).toBe("PN");
    expect(initials("Mary Jane Watson")).toBe("MW");
  });

  it("uses one letter for a single name", () => {
    expect(initials("Adi")).toBe("A");
  });

  it("ignores extra spaces", () => {
    expect(initials("  Priya    Nair  ")).toBe("PN");
  });

  it("copes with names that are empty or missing", () => {
    expect(initials("")).toBe("?");
    expect(initials("   ")).toBe("?");
    expect(initials(undefined)).toBe("?");
    expect(initials(null)).toBe("?");
  });

  it("does not split characters that are two code units wide", () => {
    expect(initials("Smile")).toBe("S");
  });
});