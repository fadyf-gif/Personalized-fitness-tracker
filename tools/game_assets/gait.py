"""Foot-planted locomotion and dance poses, solved with analytic two-bone IK.

Why IK: with hand-posed leg angles the feet drift across the ground ("ice skating"), because the
swing of the thigh has no relation to how fast the world moves past. Here the foot trajectory is
authored directly in character space: while a foot is in contact it travels backwards at exactly the
body speed, so it is pinned to the ground at any playback rate. The hip and knee angles are then
solved to reach it, and the pelvis is lowered automatically on any frame where a leg would otherwise
over-extend.

Character faces +Z, +X is the character's left, ground is y = 0.
"""
import math

import numpy as np

# Skeleton measurements (metres) — filled in from characters.REST by configure().
L_THIGH = 0.42
L_SHIN = 0.42
HIP_Y = 0.93          # thigh joint height at rest
HIP_X = 0.095         # thigh joint half-width
PELVIS_Y = 0.98       # hips joint height at rest
ANKLE_Y = 0.09        # foot joint height at rest (sole sits ~0.075 below)


def configure(rest):
    global L_THIGH, L_SHIN, HIP_Y, HIP_X, PELVIS_Y, ANKLE_Y
    t = np.array(rest["thigh_L"]); s = np.array(rest["shin_L"]); f = np.array(rest["foot_L"])
    L_THIGH = float(np.linalg.norm(s - t)); L_SHIN = float(np.linalg.norm(f - s))
    HIP_Y = float(t[1]); HIP_X = float(t[0]); PELVIS_Y = float(rest["hips"][1]); ANKLE_Y = float(f[1])


# ----------------------------------------------------------------- maths
def rot_euler(x, y, z):
    """Degrees, same convention as the exporter: R = Ry * Rx * Rz."""
    x, y, z = math.radians(x), math.radians(y), math.radians(z)
    cx, sx, cy, sy, cz, sz = math.cos(x), math.sin(x), math.cos(y), math.sin(y), math.cos(z), math.sin(z)
    Rx = np.array([[1, 0, 0], [0, cx, -sx], [0, sx, cx]])
    Ry = np.array([[cy, 0, sy], [0, 1, 0], [-sy, 0, cy]])
    Rz = np.array([[cz, -sz, 0], [sz, cz, 0], [0, 0, 1]])
    return Ry @ Rx @ Rz


def solve_leg(pelvis_pos, pelvis_euler, side, ankle_target, foot_pitch_world=0.0, max_reach=0.995):
    """Angles for thigh/shin/foot so the ankle lands on `ankle_target` (character space).

    Returns (angles, overflow): angles is a dict of euler triples; overflow is how far out of reach
    the target was, so the caller can drop the pelvis and solve again.
    """
    sgn = 1 if side == "L" else -1
    Rh = rot_euler(*pelvis_euler)
    hip = np.asarray(pelvis_pos, float) + Rh @ np.array([sgn * HIP_X, HIP_Y - PELVIS_Y, 0.0])
    v = np.asarray(ankle_target, float) - hip
    d = Rh.T @ v                                  # target in pelvis space
    r = float(np.linalg.norm(d))
    lim = (L_THIGH + L_SHIN) * max_reach
    overflow = max(0.0, r - lim)
    if r > lim:
        d = d * (lim / r); r = lim
    r = max(r, 1e-4)
    u = d / r
    # direction of the hip->ankle line: thigh rest axis is (0,-1,0)
    pz = math.degrees(math.asin(max(-1.0, min(1.0, u[0]))))
    px_chain = math.degrees(math.atan2(-u[2], -u[1]))
    # law of cosines: alpha lifts the thigh off the hip->ankle line, knee closes the triangle
    ca = (L_THIGH ** 2 + r ** 2 - L_SHIN ** 2) / (2 * L_THIGH * r)
    alpha = math.degrees(math.acos(max(-1.0, min(1.0, ca))))
    ck = (L_THIGH ** 2 + L_SHIN ** 2 - r ** 2) / (2 * L_THIGH * L_SHIN)
    knee = 180.0 - math.degrees(math.acos(max(-1.0, min(1.0, ck))))
    thigh_px = px_chain - alpha
    # keep the sole level with the ground unless the caller asks for a pitch
    foot_px = foot_pitch_world - (pelvis_euler[0] + thigh_px + knee)
    return {f"thigh_{side}": (thigh_px, 0.0, pz), f"shin_{side}": (knee, 0.0, 0.0), f"foot_{side}": (foot_px, 0.0, 0.0)}, overflow


def plant_legs(pelvis_pos, pelvis_euler, ankle_L, ankle_R, pitch_L=0.0, pitch_R=0.0):
    """Solves both legs, lowering the pelvis just enough that neither leg over-extends."""
    pos = np.asarray(pelvis_pos, float).copy()
    for _ in range(14):
        _, oL = solve_leg(pos, pelvis_euler, "L", ankle_L, pitch_L)
        _, oR = solve_leg(pos, pelvis_euler, "R", ankle_R, pitch_R)
        over = max(oL, oR)
        if over < 2e-4:
            break
        pos[1] -= over * 1.2
    a, _ = solve_leg(pos, pelvis_euler, "L", ankle_L, pitch_L)
    b, _ = solve_leg(pos, pelvis_euler, "R", ankle_R, pitch_R)
    out = {}; out.update(a); out.update(b)
    return out, pos


# ----------------------------------------------------------------- gait
V0 = 5.30  # metres/second the locomotion clips are authored for; the renderer scales playback by speed/V0


class Gait:
    """One locomotion style. `foot(phase)` gives the ankle position and foot pitch in character space."""

    def __init__(self, period, duty, contact, lateral, lift, pelvis_y, bob=0.035,
                 cross=0.0, toe_off=0.26, heel=0.03, swing_out=0.0):
        self.T = period
        self.duty = duty
        self.contact = contact          # metres the foot travels while on the ground
        self.lateral = lateral          # half the distance between the feet
        self.lift = lift                # peak ankle height during the swing
        self.pelvis_y = pelvis_y
        self.bob = bob
        self.cross = cross              # how far the foot crosses the midline (catwalk)
        self.toe_off = toe_off
        self.heel = heel
        self.swing_out = swing_out

    @property
    def speed(self):
        return self.contact / (self.duty * self.T)

    def foot(self, phase, side):
        """phase in [0,1) of the gait cycle; the right foot is half a cycle behind the left."""
        p = (phase - (0.5 if side == "R" else 0.0)) % 1.0
        sgn = 1 if side == "L" else -1
        half = self.contact / 2
        if p < self.duty:                                   # stance: pinned to the ground
            k = p / self.duty
            z = half - self.contact * k
            y = ANKLE_Y + self.heel * max(0.0, 1 - 3 * k) ** 2 + self.toe_off * max(0.0, 3 * k - 2) ** 2
            pitch = -28 * max(0.0, 1 - 3 * k) ** 2 + 52 * max(0.0, 3 * k - 2) ** 2
            x = sgn * (self.lateral - self.cross)
        else:                                               # swing: arc back to the front
            q = (p - self.duty) / (1 - self.duty)
            e = q * q * (3 - 2 * q)
            z = -half + self.contact * e
            y = ANKLE_Y + self.lift * math.sin(math.pi * q) ** 0.75
            pitch = 52 * max(0.0, 1 - 4 * q) - 20 * math.sin(math.pi * q)
            x = sgn * (self.lateral - self.cross * e + self.swing_out * math.sin(math.pi * q))
        return np.array([x, y, z]), pitch

    def pelvis(self, phase):
        """Height follows the two steps per cycle: highest in flight, lowest at mid-stance."""
        return self.pelvis_y + self.bob * math.cos(4 * math.pi * phase)


JOG = Gait(period=0.43, duty=0.24, contact=0.547, lateral=0.085, lift=0.27, pelvis_y=0.905, bob=0.040)
CATWALK = Gait(period=0.45, duty=0.26, contact=0.620, lateral=0.085, lift=0.17, pelvis_y=0.900, bob=0.034,
               cross=0.075, toe_off=0.22, heel=0.02, swing_out=-0.02)
CATWALK_POWER = Gait(period=0.45, duty=0.26, contact=0.620, lateral=0.085, lift=0.28, pelvis_y=0.895, bob=0.042,
                     cross=0.045, toe_off=0.26, heel=0.03)


def S(t, f=1.0, ph=0.0):
    return math.sin(2 * math.pi * (f * t + ph))


def locomotion(gait, phase, style="jog", power=0.0):
    """Full-body pose for one gait phase. style: jog | catwalk."""
    c = S(phase)                     # +1 when the left leg is forward
    catwalk = style == "catwalk"
    # ---- pelvis: forward lean, sway toward the stance leg, runway roll, counter-rotation
    lean = 11 - 4 * (1 if catwalk else 0) + 5 * power
    sway = (0.030 if catwalk else 0.016) * (1 - 0.35 * power)
    roll = (13 if catwalk else 4) * (1 - 0.45 * power)      # hip drops on the swing side
    yaw = 7 if catwalk else 9
    pelvis_e = (lean * 0.35, -yaw * c, roll * c)
    pelvis_p = np.array([sway * c, gait.pelvis(phase), 0.0])
    aL, pL = gait.foot(phase, "L")
    aR, pR = gait.foot(phase, "R")
    legs, pelvis_p = plant_legs(pelvis_p, pelvis_e, aL, aR, pL, pR)

    # ---- spine, chest, head: counter-rotate the shoulders against the hips
    pose = dict(legs)
    pose["hips"] = pelvis_e
    pose["spine"] = (lean * 0.33, yaw * 0.7 * c, -roll * 0.45 * c)
    pose["chest"] = (lean * 0.32, yaw * 0.8 * c, -roll * 0.35 * c)
    pose["neck"] = (-lean * 0.35, -yaw * 0.3 * c, 0)
    pose["head"] = (-lean * 0.55 + 2 * S(phase, 2), -yaw * 0.35 * c, roll * 0.1 * c)

    # ---- arms: counter-swing, bent elbows; the catwalk keeps them looser and further out
    swing = (46 if catwalk else 62) + 16 * power
    elbow = (-34 - 46 * power) if catwalk else -78
    flare = (17 if catwalk else 9) - 6 * power
    pose["upperarm_L"] = (swing * c, 0, flare)
    pose["upperarm_R"] = (-swing * c, 0, -flare)
    pose["forearm_L"] = (elbow - 16 * c, 0, 0)
    pose["forearm_R"] = (elbow + 16 * c, 0, 0)
    pose["hand_L"] = (0, 0, 10 if catwalk else 4)
    pose["hand_R"] = (0, 0, -10 if catwalk else -4)
    return pose, tuple(pelvis_p - np.array([0.0, PELVIS_Y, 0.0]))


# ----------------------------------------------------------------- dances
def twerk(phase, male=False):
    """Cartoon twerk, built the way the move actually works: feet planted wide, deep squat, torso
    hinged forward with a flat back, and the pelvis rocking between anterior and posterior tilt at
    four beats per cycle while the knees pulse in time. Feet never leave their marks (IK)."""
    pop = S(phase, 4)                       # the pelvic tilt, four pops per cycle
    pulse = (1 - math.cos(2 * math.pi * 4 * phase)) / 2   # 0..1 knee pulse in time with the pop
    sway = S(phase, 1) * 0.5 + S(phase, 2) * 0.5          # slow weight shift across the feet
    stance = 0.185
    lift = 0.0
    # pelvis: low squat, shifts back on the pop, rolls a little with the weight shift
    pelvis_p = np.array([0.018 * sway, 0.655 - 0.030 * pulse, -0.105 - 0.030 * pop])
    tilt = -26 - 17 * pop                   # negative = anterior tilt (seat back, back arched)
    pelvis_e = (tilt, 5 * sway, 7 * sway)
    aL = np.array([stance, ANKLE_Y, 0.0]); aR = np.array([-stance, ANKLE_Y, 0.0])
    legs, pelvis_p = plant_legs(pelvis_p, pelvis_e, aL, aR)
    pose = dict(legs)
    # knees track outward over the toes in a squat
    for side, sg in (("L", 1), ("R", -1)):
        x, y, z = pose[f"thigh_{side}"]
        pose[f"thigh_{side}"] = (x, 0, z + sg * 16)
    pose["hips"] = pelvis_e
    # torso hinges the other way so the chest stays level while the hips work
    pose["spine"] = (58 + 9 * pop, -3 * sway, -4 * sway)
    pose["chest"] = (14 + 5 * pop, -4 * sway, -3 * sway)
    pose["neck"] = (-26, 6 * sway, 0)
    pose["head"] = (-34, 10 * sway, 4 * pop)
    if male:                                 # comedy version: elbows flap, head bobs harder
        flap = abs(S(phase, 2))
        pose["upperarm_L"] = (-52 - 20 * flap, 0, 26 + 46 * flap)
        pose["upperarm_R"] = (-52 - 20 * flap, 0, -26 - 46 * flap)
        pose["forearm_L"] = (-26 - 55 * flap, 0, 0)
        pose["forearm_R"] = (-26 - 55 * flap, 0, 0)
        pose["head"] = (-34 + 10 * pop, 10 * sway, 6 * pop)
    else:                                    # hands resting on the thighs, dancer style
        pose["upperarm_L"] = (-34 + 6 * pop, 0, 30)
        pose["upperarm_R"] = (-34 + 6 * pop, 0, -30)
        pose["forearm_L"] = (-62 - 8 * pop, 0, 10)
        pose["forearm_R"] = (-62 - 8 * pop, 0, -10)
    pose["hand_L"] = (0, 0, 14); pose["hand_R"] = (0, 0, -14)
    return pose, tuple(pelvis_p - np.array([0.0, PELVIS_Y, 0.0]))


def victory(phase):
    """Energetic male victory dance: bounce on planted feet, fist pumps, shoulder shimmy."""
    beat = S(phase, 2)
    bounce = (1 - math.cos(2 * math.pi * 2 * phase)) / 2
    turn = S(phase, 1)
    pump = max(0.0, S(phase, 2))
    pelvis_e = (4 - 6 * bounce, 13 * turn, 5 * turn)
    pelvis_p = np.array([0.04 * turn, 0.925 - 0.085 * bounce, 0.0])
    aL = np.array([0.135, ANKLE_Y + 0.09 * max(0.0, beat), 0.03])
    aR = np.array([-0.135, ANKLE_Y + 0.09 * max(0.0, -beat), -0.03])
    legs, pelvis_p = plant_legs(pelvis_p, pelvis_e, aL, aR)
    pose = dict(legs)
    pose["hips"] = pelvis_e
    pose["spine"] = (-6 + 4 * bounce, -9 * turn, -4 * turn)
    pose["chest"] = (-8, -10 * turn, -5 * turn)
    pose["neck"] = (4, 5 * turn, 0)
    pose["head"] = (-6 - 8 * bounce, 9 * turn, 0)
    pose["upperarm_L"] = (-172 * pump - 40 * (1 - pump), 0, 16 + 54 * (1 - pump))
    pose["upperarm_R"] = (-172 * (1 - pump) - 40 * pump, 0, -16 - 54 * pump)
    pose["forearm_L"] = (-24 - 104 * (1 - pump), 0, 0)
    pose["forearm_R"] = (-24 - 104 * pump, 0, 0)
    pose["hand_L"] = (0, 0, 12); pose["hand_R"] = (0, 0, -12)
    return pose, tuple(pelvis_p - np.array([0.0, PELVIS_Y, 0.0]))


def style_dance(phase):
    """Confident female finish dance: weight shifts on planted feet, hip figure-eight, poses."""
    sway = S(phase, 1)
    pop = S(phase, 2)
    step = max(0.0, S(phase, 2))
    pelvis_e = (-2, 16 * sway, 17 * sway)
    pelvis_p = np.array([0.055 * sway, 0.905 - 0.030 * abs(pop), -0.02])
    aL = np.array([0.105, ANKLE_Y + 0.07 * max(0.0, -sway), 0.06 * step])
    aR = np.array([-0.105, ANKLE_Y + 0.07 * max(0.0, sway), -0.04])
    legs, pelvis_p = plant_legs(pelvis_p, pelvis_e, aL, aR)
    pose = dict(legs)
    pose["hips"] = pelvis_e
    pose["spine"] = (-4, -12 * sway, -11 * sway)
    pose["chest"] = (-6, -10 * sway, -7 * sway)
    pose["neck"] = (2, 6 * sway, 2 * sway)
    pose["head"] = (-2, 14 * sway, 7 * sway)
    up = max(0.0, sway)
    pose["upperarm_L"] = (-150 * up - 30 * (1 - up), 0, 34 + 26 * up)
    pose["upperarm_R"] = (-36, 0, -30 - 24 * max(0.0, -sway))
    pose["forearm_L"] = (-40 - 30 * (1 - up), 0, 0)
    pose["forearm_R"] = (-86, 0, 0)
    pose["hand_L"] = (0, 0, 20 * sway); pose["hand_R"] = (0, 0, -20 * sway)
    return pose, tuple(pelvis_p - np.array([0.0, PELVIS_Y, 0.0]))


def idle(phase):
    breathe = S(phase, 1)
    pelvis_e = (1, 0, 0)
    pelvis_p = np.array([0.0, 0.962 + 0.006 * breathe, 0.0])
    aL = np.array([0.1, ANKLE_Y, 0.02]); aR = np.array([-0.1, ANKLE_Y, -0.02])
    legs, pelvis_p = plant_legs(pelvis_p, pelvis_e, aL, aR)
    pose = dict(legs)
    pose["hips"] = pelvis_e
    pose["spine"] = (1.5 * breathe, 0, 0)
    pose["chest"] = (2 * breathe, 0, 0)
    pose["head"] = (-2 * breathe, 3 * S(phase, 0.5), 0)
    pose["upperarm_L"] = (4, 0, 7); pose["upperarm_R"] = (4, 0, -7)
    pose["forearm_L"] = (-12 - 3 * breathe, 0, 0); pose["forearm_R"] = (-12 - 3 * breathe, 0, 0)
    return pose, tuple(pelvis_p - np.array([0.0, PELVIS_Y, 0.0]))


def jump(u):
    """u in [0,1]: crouch, drive, tuck, reach for the landing."""
    up = math.sin(math.pi * u) ** 0.7
    crouch = max(0.0, 1 - 4 * u) + max(0.0, 4 * u - 3)
    pelvis_e = (12 * up + 16 * crouch, 0, 0)
    pelvis_p = np.array([0.0, 0.95 + 0.30 * up - 0.16 * crouch, 0.0])
    tuck = up
    aL = np.array([0.1, ANKLE_Y + 0.42 * tuck + 0.02, 0.16 * tuck])
    aR = np.array([-0.1, ANKLE_Y + 0.34 * tuck + 0.02, 0.10 * tuck])
    legs, pelvis_p = plant_legs(pelvis_p, pelvis_e, aL, aR, 30 * tuck, 24 * tuck)
    pose = dict(legs)
    pose["hips"] = pelvis_e
    pose["spine"] = (6 * up, 0, 0); pose["chest"] = (4 * up, 0, 0)
    pose["head"] = (-14 * up, 0, 0)
    pose["upperarm_L"] = (-150 * up + 30 * crouch, 0, 18)
    pose["upperarm_R"] = (-150 * up + 30 * crouch, 0, -18)
    pose["forearm_L"] = (-22 - 40 * crouch, 0, 0); pose["forearm_R"] = (-22 - 40 * crouch, 0, 0)
    return pose, tuple(pelvis_p - np.array([0.0, PELVIS_Y, 0.0]))


def slide(u):
    """Baseball slide: one leg tucked under, the other extended, torso laid back."""
    k = math.sin(math.pi * u) ** 0.4
    pelvis_e = (-38 * k, 0, 0)
    pelvis_p = np.array([0.0, 0.98 - 0.52 * k, 0.0])
    aL = np.array([0.11, ANKLE_Y + 0.02 * k, 0.52 * k])
    aR = np.array([-0.12, ANKLE_Y + 0.16 * k, -0.10 * k])
    legs, pelvis_p = plant_legs(pelvis_p, pelvis_e, aL, aR, -22 * k, 10 * k)
    pose = dict(legs)
    pose["hips"] = pelvis_e
    pose["spine"] = (-16 * k, 0, 0); pose["chest"] = (-6 * k, 0, 0)
    pose["head"] = (30 * k, 0, 0)
    pose["upperarm_L"] = (-26 * k, 0, 42 * k); pose["upperarm_R"] = (-26 * k, 0, -42 * k)
    pose["forearm_L"] = (-30 * k, 0, 0); pose["forearm_R"] = (-30 * k, 0, 0)
    return pose, tuple(pelvis_p - np.array([0.0, PELVIS_Y, 0.0]))
