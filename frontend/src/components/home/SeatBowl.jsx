import { useLayoutEffect, useMemo, useRef } from "react";
import { Canvas, useFrame, useThree } from "@react-three/fiber";
import { Color, MathUtils, Object3D, Vector3 } from "three";
import { arenaFraming } from "../../utils/arenaFraming";
import { createArena, seatLook, stepArena } from "../../utils/arenaSim";
import { PALETTE } from "../../utils/palette";
import { buildSeatLayout } from "../../utils/seatLayout";

// The same meanings as the real seat map: open (mint), being held (amber), sold (grey)
const COLORS = {
  off: new Color(PALETTE.off),
  available: new Color(PALETTE.mint),
  sold: new Color(PALETTE.sold),
  held: new Color(PALETTE.amber),
};
const CURSOR_IDLE_SECONDS = 2.5;

// Places the camera so the whole arena fits this screen, and slides the picture clear of the headline
const CameraRig = () => {
  const camera = useThree((state) => state.camera);
  const size = useThree((state) => state.size);

  useLayoutEffect(() => {
    const { position, target, shiftX } = arenaFraming(size.width / size.height);
    camera.position.set(...position);
    camera.lookAt(...target);
    camera.setViewOffset(size.width, size.height, -shiftX * size.width, 0, size.width, size.height);
    camera.updateProjectionMatrix();
  }, [camera, size]);
  return null;
};

export const Arena = ({ reducedMotion }) => {
  const seats = useMemo(buildSeatLayout, []);
  const arena = useMemo(() => createArena(seats, { reducedMotion }), [seats, reducedMotion]);
  const distances = useMemo(() => new Float32Array(seats.length), [seats]);
  const tools = useMemo(() => ({ dummy: new Object3D(), point: new Vector3(), color: new Color() }), []);
  const group = useRef(null);
  const mesh = useRef(null);
  const stageGlow = useRef(null);
  const lastPointer = useRef({ x: 0, y: 0, movedAt: -99 });
  const elapsed = useRef(0); // our own clock: frame deltas added up, so a hidden tab cannot skip the opening ripple

  useFrame((state, rawDelta) => {
    const delta = Math.min(rawDelta, 0.05); // a hidden tab must not make seats jump
    elapsed.current += delta;
    const t = elapsed.current;
    const { camera, pointer, size } = state;
    const aspect = size.width / size.height;

    // Follow the real pointer. When nobody is touching it, wander on its own so phones still show the idea.
    const last = lastPointer.current;
    if (Math.abs(pointer.x - last.x) + Math.abs(pointer.y - last.y) > 0.002) {
      last.x = pointer.x;
      last.y = pointer.y;
      last.movedAt = t;
    }
    const wandering = !reducedMotion && t - last.movedAt > CURSOR_IDLE_SECONDS;
    const px = wandering ? Math.sin(t * 0.6) * 0.55 : pointer.x;
    const py = wandering ? Math.sin(t * 0.9 + 1) * 0.2 : pointer.y;

    if (!reducedMotion) {
      group.current.rotation.y = MathUtils.damp(group.current.rotation.y, px * 0.25, 3, delta);
      group.current.rotation.x = MathUtils.damp(group.current.rotation.x, -py * 0.06, 3, delta);
    }
    group.current.updateMatrixWorld();

    // How far each seat is from the pointer, as seen on screen
    const { dummy, point, color } = tools;
    for (let i = 0; i < seats.length; i += 1) {
      point.set(seats[i].x, seats[i].y, seats[i].z).applyMatrix4(group.current.matrixWorld).project(camera);
      distances[i] = Math.hypot((point.x - px) * aspect, point.y - py);
    }
    stepArena(arena, { t, delta, cursorDistance: (i) => distances[i] });

    for (let i = 0; i < seats.length; i += 1) {
      const { state: seatState, glow } = seatLook(arena, i, t);
      color.copy(COLORS[seatState]).lerp(COLORS.held, glow);
      mesh.current.setColorAt(i, color);

      dummy.position.set(seats[i].x, seats[i].y + glow * 0.2, seats[i].z);
      dummy.rotation.set(0, -seats[i].angle, 0); // every seat faces the stage
      dummy.scale.set(1, 1 + glow * 1.2, 1);
      dummy.updateMatrix();
      mesh.current.setMatrixAt(i, dummy.matrix);
    }
    mesh.current.instanceMatrix.needsUpdate = true;
    mesh.current.instanceColor.needsUpdate = true;

    stageGlow.current.material.opacity = 0.2 + Math.sin(t * 1.6) * 0.05;
  });

  return (
    <group ref={group}>
      <instancedMesh ref={mesh} args={[undefined, undefined, seats.length]} frustumCulled={false}>
        <boxGeometry args={[0.5, 0.32, 0.4]} />
        <meshStandardMaterial roughness={0.55} metalness={0.05} />
      </instancedMesh>

      <mesh rotation={[-Math.PI / 2, 0, 0]} position={[0, 0.02, 0]}>
        <circleGeometry args={[3.4, 64]} />
        <meshBasicMaterial color={PALETTE.amber} />
      </mesh>
      <mesh ref={stageGlow} rotation={[-Math.PI / 2, 0, 0]} position={[0, 0.01, 0]}>
        <ringGeometry args={[3.4, 6.4, 64]} />
        <meshBasicMaterial color={PALETTE.amber} transparent opacity={0.2} depthWrite={false} />
      </mesh>
      <pointLight position={[0, 3, 0]} intensity={90} distance={28} decay={2} color={PALETTE.amber} />
    </group>
  );
};

const SeatBowl = ({ sourceRef, visible, reducedMotion }) => (
  <Canvas
    className="arena-canvas"
    frameloop={visible ? "always" : "never"} // stop drawing while scrolled out of view
    dpr={[1, 1.75]}
    camera={{ fov: 40 }}
    gl={{ antialias: true, alpha: true }}
    eventSource={sourceRef} // listen on the whole hero, not just the canvas, so text never blocks the pointer
    eventPrefix="client"
  >
    <CameraRig />
    <ambientLight intensity={1.1} />
    <directionalLight position={[6, 12, 8]} intensity={2.2} />
    <Arena reducedMotion={reducedMotion} />
  </Canvas>
);

export default SeatBowl;