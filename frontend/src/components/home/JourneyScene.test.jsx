// @vitest-environment node
import ReactThreeTestRenderer from "@react-three/test-renderer";
import { useThree } from "@react-three/fiber";
import { describe, expect, it } from "vitest";
import { Scene } from "./JourneyScene";
import * as J from "../../utils/journey";

globalThis.IS_REACT_ACT_ENVIRONMENT = true; // the test renderer drives React itself

// Runs the whole scroll scene's frame loop with a stand-in for WebGL, to catch crashes in the drawing code.
const mount = async (progress) => {
  const progressRef = { current: progress };
  let camera;
  const Probe = () => {
    camera = useThree((state) => state.camera);
    return null;
  };
  const renderer = await ReactThreeTestRenderer.create(
    <>
      <Scene progressRef={progressRef} />
      <Probe />
    </>,
  );
  return { renderer, progressRef, getCamera: () => camera };
};

const instanced = (renderer) => renderer.scene.findAllByType("Mesh").filter((node) => node.instance.isInstancedMesh);
const withCount = (renderer, count) => instanced(renderer).find((node) => node.instance.count === count);

describe("scroll scene", () => {
  it("builds every group of objects the story needs", async () => {
    const { renderer } = await mount(0);

    expect(withCount(renderer, J.QUEUE_LENGTH)).toBeTruthy();
    expect(withCount(renderer, J.GRID.cols * J.GRID.rows)).toBeTruthy();
    expect(withCount(renderer, J.RING_DOTS)).toBeTruthy();
    expect(withCount(renderer, J.TRACK_DOTS)).toBeTruthy();
    await renderer.unmount();
  });

  it("keeps every position and colour a real number for the whole scroll", async () => {
    const { renderer, progressRef } = await mount(0);

    for (let p = 0; p <= 1.0001; p += 0.05) {
      progressRef.current = p;
      await renderer.advanceFrames(8, 1 / 60);
      instanced(renderer).forEach(({ instance }) => {
        expect(instance.instanceMatrix.array.every(Number.isFinite)).toBe(true);
        if (instance.instanceColor) expect(instance.instanceColor.array.every(Number.isFinite)).toBe(true);
      });
    }
    await renderer.unmount();
  });

  it("flies the camera from the queue to the ticket as the page scrolls", async () => {
    const { renderer, progressRef, getCamera } = await mount(0);
    await renderer.advanceFrames(5, 1 / 60);
    expect(getCamera().position.x).toBeLessThan(10);

    progressRef.current = 1;
    await renderer.advanceFrames(400, 1 / 60);
    expect(getCamera().position.x).toBeGreaterThan(J.STATION_X[3] - 2);
    await renderer.unmount();
  });

  it("eases toward the scroll position instead of jumping to it", async () => {
    const { renderer, progressRef, getCamera } = await mount(0);
    progressRef.current = 1;
    await renderer.advanceFrames(1, 1 / 60);

    expect(getCamera().position.x).toBeGreaterThan(0);
    expect(getCamera().position.x).toBeLessThan(J.STATION_X[3] / 2); // one frame later it is only part of the way
    await renderer.unmount();
  });

  it("starts where the page already is, with no fly-in when you load mid-scroll", async () => {
    const { renderer, getCamera } = await mount(1);
    await renderer.advanceFrames(2, 1 / 60);

    expect(getCamera().position.x).toBeGreaterThan(J.STATION_X[3] - 2);
    await renderer.unmount();
  });

  it("turns the ticket mint by the end", async () => {
    const { renderer, progressRef } = await mount(0);
    progressRef.current = 1;
    await renderer.advanceFrames(400, 1 / 60);

    const slab = renderer.scene.findAllByType("Mesh").find((node) => node.instance.geometry.parameters?.width === 3.4);
    expect(slab.instance.material.color.getHexString()).toBe("35d6a5");
    await renderer.unmount();
  });
});