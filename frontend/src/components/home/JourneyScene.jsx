import { useLayoutEffect, useMemo, useRef } from "react";
import { Canvas, useFrame, useThree } from "@react-three/fiber";
import { Color, MathUtils, Object3D } from "three";
import { journeyShift } from "../../utils/arenaFraming";
import * as J from "../../utils/journey";
import { PALETTE } from "../../utils/palette";

const COLOR = Object.fromEntries(Object.entries(PALETTE).map(([name, hex]) => [name, new Color(hex)]));
const DECOR_COLOR = new Color("#2a2a2a");
const TRACK_COLOR = new Color("#555555");
const STATIONS = J.STATION_X;

const useTools = () => useMemo(() => ({ dummy: new Object3D() }), []);

// Writes one instance of an instanced mesh: where it is, how big, what colour.
const setInstance = (mesh, { dummy }, index, [x, y, z], [sx, sy, sz], color) => {
  dummy.position.set(x, y, z);
  dummy.rotation.set(0, 0, 0);
  dummy.scale.set(sx, sy, sz);
  dummy.updateMatrix();
  mesh.setMatrixAt(index, dummy.matrix);
  mesh.setColorAt(index, color);
};

const commit = (mesh) => {
  mesh.instanceMatrix.needsUpdate = true;
  if (mesh.instanceColor) mesh.instanceColor.needsUpdate = true;
};

/** Eases toward the real scroll position and flies the camera along the rail. */
const Rig = ({ progressRef, smooth }) => {
  const camera = useThree((state) => state.camera);
  const size = useThree((state) => state.size);

  useFrame((_, rawDelta) => {
    const delta = Math.min(rawDelta, 0.05);
    // easing the scroll value is what keeps the camera from looking jittery on a notched mouse wheel
    smooth.current = MathUtils.damp(smooth.current, progressRef.current, 5, delta);

    const { position, target } = J.cameraPose(smooth.current);
    camera.position.set(...position);
    camera.lookAt(...target);

    const { shiftX, shiftY } = journeyShift(size.width / size.height);
    camera.setViewOffset(size.width, size.height, -shiftX * size.width, shiftY * size.height, size.width, size.height);
  });
  return null;
};

const Queue = ({ smooth }) => {
  const mesh = useRef(null);
  const tools = useTools();

  useFrame(() => {
    const local = J.stationProgress(0, smooth.current);
    for (let i = 0; i < J.QUEUE_LENGTH; i += 1) {
      const m = J.queueMember(i, local);
      const size = 0.7 * m.scale;
      setInstance(mesh.current, tools, i, [m.x, m.y, m.z], [size, size, size], m.admitted ? COLOR.mint : COLOR.white);
    }
    commit(mesh.current);
  });

  return (
    <>
      <instancedMesh ref={mesh} args={[undefined, undefined, J.QUEUE_LENGTH]} frustumCulled={false}>
        <boxGeometry args={[1, 1, 1]} />
        <meshStandardMaterial roughness={0.5} />
      </instancedMesh>
      <mesh position={[0, J.GATE.y, J.GATE.z]}>
        <torusGeometry args={[J.GATE.radius, 0.05, 12, 64]} />
        <meshBasicMaterial color={PALETTE.white} />
      </mesh>
    </>
  );
};

const SeatGrid = ({ smooth }) => {
  const mesh = useRef(null);
  const tools = useTools();

  useFrame(() => {
    const local = J.stationProgress(1, smooth.current);
    for (let row = 0; row < J.GRID.rows; row += 1) {
      for (let col = 0; col < J.GRID.cols; col += 1) {
        const s = J.gridSeat(col, row, local);
        const color = s.state === "mine" ? COLOR.white : s.state === "sold" ? COLOR.sold : COLOR.mint;
        setInstance(
          mesh.current, tools, row * J.GRID.cols + col,
          [STATIONS[1] + s.x, s.y, s.z], [0.9 * s.scale, 0.28 * s.scale, 0.9 * s.scale], color,
        );
      }
    }
    commit(mesh.current);
  });

  return (
    <instancedMesh ref={mesh} args={[undefined, undefined, J.GRID.cols * J.GRID.rows]} frustumCulled={false}>
      <boxGeometry args={[1, 1, 1]} />
      <meshStandardMaterial roughness={0.5} />
    </instancedMesh>
  );
};

const HoldTimer = ({ smooth }) => {
  const dots = useRef(null);
  const seat = useRef(null);
  const tools = useTools();

  useFrame(() => {
    const local = J.stationProgress(2, smooth.current);
    for (let k = 0; k < J.RING_DOTS; k += 1) {
      const d = J.ringDot(k, local);
      const size = 0.16 * d.scale;
      setInstance(dots.current, tools, k, [STATIONS[2] + d.x, d.y, d.z], [size, size, size], d.lit ? COLOR.amber : COLOR.sold);
    }
    commit(dots.current);

    const held = J.heldSeat(local);
    seat.current.position.y = held.y;
    seat.current.scale.set(held.scale, held.scale * 0.32, held.scale);
  });

  return (
    <>
      <instancedMesh ref={dots} args={[undefined, undefined, J.RING_DOTS]} frustumCulled={false}>
        <boxGeometry args={[1, 1, 1]} />
        <meshStandardMaterial roughness={0.4} />
      </instancedMesh>
      <mesh ref={seat} position={[STATIONS[2], J.RING_CENTER_Y, 0]}>
        <boxGeometry args={[1, 1, 1]} />
        <meshStandardMaterial color={PALETTE.amber} roughness={0.4} />
      </mesh>
    </>
  );
};

const TEAR_X = 0.9;
const STUB_BARS = [1.18, 1.3, 1.38, 1.5, 1.58];

const Ticket = ({ smooth }) => {
  const group = useRef(null);
  const slab = useRef(null);
  const pulse = useRef(null);

  useFrame(() => {
    const pose = J.ticketPose(J.stationProgress(3, smooth.current));
    group.current.rotation.y = pose.rotationY;
    slab.current.material.color.lerpColors(COLOR.amber, COLOR.mint, pose.paid);

    pulse.current.visible = pose.pulse > 0;
    pulse.current.scale.setScalar(1 + pose.pulse * 4);
    pulse.current.material.opacity = 1 - pose.pulse;
  });

  return (
    <>
      <group ref={group} position={[STATIONS[3], 0.95, 0]}>
        <mesh ref={slab}>
          <boxGeometry args={[3.4, 1.9, 0.1]} />
          <meshStandardMaterial color={PALETTE.amber} roughness={0.4} />
        </mesh>
        {/* the tear line, its two notches and a few bars on the stub make it read as a ticket */}
        <mesh position={[TEAR_X, 0, 0]}>
          <boxGeometry args={[0.03, 1.9, 0.14]} />
          <meshBasicMaterial color="#000000" />
        </mesh>
        {[0.95, -0.95].map((y) => (
          <mesh key={y} position={[TEAR_X, y, 0]} rotation={[Math.PI / 2, 0, 0]}>
            <cylinderGeometry args={[0.16, 0.16, 0.16, 24]} />
            <meshBasicMaterial color="#000000" />
          </mesh>
        ))}
        {STUB_BARS.map((x) => (
          <mesh key={x} position={[x, 0, 0]}>
            <boxGeometry args={[0.035, 0.9, 0.12]} />
            <meshBasicMaterial color="#000000" />
          </mesh>
        ))}
      </group>
      <mesh ref={pulse} position={[STATIONS[3], 0.95, 0]} visible={false}>
        <torusGeometry args={[2, 0.03, 8, 64]} />
        <meshBasicMaterial color={PALETTE.mint} transparent />
      </mesh>
    </>
  );
};

// Fixed floating blocks and a dotted path: they give each station depth and make the fly-overs feel like travel.
const Backdrop = () => {
  const decor = useRef(null);
  const track = useRef(null);
  const tools = useTools();
  const blocks = useMemo(() => STATIONS.flatMap((_, station) => J.decorBlocks(station)), []);

  useLayoutEffect(() => {
    blocks.forEach(({ x, y, z, size }, i) => setInstance(decor.current, tools, i, [x, y, z], [size, size, size], DECOR_COLOR));
    commit(decor.current);
    for (let k = 0; k < J.TRACK_DOTS; k += 1) {
      const { x, y, z } = J.trackDot(k);
      setInstance(track.current, tools, k, [x, y, z], [0.12, 0.12, 0.12], TRACK_COLOR);
    }
    commit(track.current);
  }, [blocks, tools]);

  return (
    <>
      <instancedMesh ref={decor} args={[undefined, undefined, blocks.length]} frustumCulled={false}>
        <boxGeometry args={[1, 1, 1]} />
        <meshStandardMaterial roughness={0.7} />
      </instancedMesh>
      <instancedMesh ref={track} args={[undefined, undefined, J.TRACK_DOTS]} frustumCulled={false}>
        <boxGeometry args={[1, 1, 1]} />
        <meshBasicMaterial />
      </instancedMesh>
    </>
  );
};

export const Scene = ({ progressRef }) => {
  const smooth = useRef(progressRef.current); // start where the page already is, so there is no fly-in on load
  return (
    <>
      <Rig progressRef={progressRef} smooth={smooth} />
      <ambientLight intensity={1.1} />
      <directionalLight position={[6, 12, 8]} intensity={2.2} />
      <pointLight position={[STATIONS[2], 3, 3]} intensity={60} distance={14} decay={2} color={PALETTE.amber} />
      <Backdrop />
      <Queue smooth={smooth} />
      <SeatGrid smooth={smooth} />
      <HoldTimer smooth={smooth} />
      <Ticket smooth={smooth} />
    </>
  );
};

const JourneyScene = ({ progressRef, visible }) => (
  <Canvas
    className="journey-canvas"
    frameloop={visible ? "always" : "never"} // stop drawing while the section is off screen
    dpr={[1, 1.75]}
    camera={{ fov: 45, position: [5, 7, 9] }}
    gl={{ antialias: true, alpha: true }}
  >
    <Scene progressRef={progressRef} />
  </Canvas>
);

export default JourneyScene;