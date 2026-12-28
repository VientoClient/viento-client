"""Makes Viento's own emotes for the Emotecraft mod (src-tauri/resources/emotes: .json + .png icon).

Usage: python tools/emotes/make.py [preview-folder]      (needs numpy and Pillow)

Everything is written here by hand, so the emotes are under Viento's own licence. The format is the one every
Emotecraft from 1.16.5 on reads: no "version", so "torso" moves the whole player (blocks, up is +y) and the
other parts are the model's own (pixels, down is +y). Angles are degrees.
"""
import json
import math
import sys
import uuid
from pathlib import Path

import numpy as np
from PIL import Image, ImageDraw

OUT = Path(__file__).resolve().parents[2] / "src-tauri" / "resources" / "emotes"
REST = {
    "head": dict(pitch=0, yaw=0, roll=0),
    "torso": dict(x=0, y=0, z=0, pitch=0, yaw=0, roll=0),
    "rightArm": dict(pitch=0, yaw=0, roll=0),
    "leftArm": dict(pitch=0, yaw=0, roll=0),
    "rightLeg": dict(x=-1.9, y=12, z=0.1, pitch=0, yaw=0, roll=0),
    "leftLeg": dict(x=1.9, y=12, z=0.1, pitch=0, yaw=0, roll=0),
}


def arm(pitch=0, yaw=0, roll=0):
    return dict(pitch=pitch, yaw=yaw, roll=roll)


def both(pitch=0, yaw=0, roll=0):
    """The same movement for both arms, mirrored."""
    return dict(rightArm=arm(pitch, yaw, roll), leftArm=arm(pitch, -yaw, -roll))


def legs(pitch=0, yaw=0, roll=0):
    return dict(rightLeg=arm(pitch, yaw, roll), leftLeg=arm(pitch, -yaw, -roll))


def reach(side, x, y, z):
    """Arm whose hand points at a place (pixels, seen from the neck: y down, front is -z)."""
    d = np.array([x - (-5 if side == "right" else 5), y - 2, z], float)
    d /= np.linalg.norm(d)
    return arm(math.degrees(math.asin(d[2])), 0, math.degrees(math.atan2(-d[0], d[1])))


def emote(end, *frames, loop=None, icon=None, ease="INOUTSINE"):
    """frames: (tick, {part: {...}}). loop = tick to go back to. icon = tick shown on the picture."""
    return dict(end=end, frames=frames, loop=loop, icon=icon, ease=ease)


def cycle(first, step, times, a, b):
    """a, b, a, b ... starting at tick `first`."""
    return [(first + i * step, a if i % 2 == 0 else b) for i in range(times)]


SIT = dict(torso=dict(y=-0.58), **legs(-88, 14))
CROSS = dict(rightLeg=arm(-84, -34, 0), leftLeg=arm(-76, 34, 0))
STAR = {**both(roll=125), **legs(roll=24)}
BOW = dict(torso=dict(pitch=-38, z=-0.05), rightLeg=arm(-38), leftLeg=arm(-38), head=dict(pitch=22), **both(-20))

EMOTES = {
    "salute": ("Salute", emote(44, (6, dict(rightArm=reach("right", -5.2, -6, -4), head=dict(pitch=-4), leftArm=arm(0, 0, -3))), (36, dict(rightArm=reach("right", -5.2, -6, -4), head=dict(pitch=-4), leftArm=arm(0, 0, -3))), (44, {}), icon=20)),
    "yes": ("Yes", emote(36, *cycle(4, 5, 6, dict(head=dict(pitch=24)), dict(head=dict(pitch=-10))), (36, {}), icon=4)),
    "no": ("No", emote(38, *cycle(4, 5, 6, dict(head=dict(yaw=34, pitch=4)), dict(head=dict(yaw=-34, pitch=4))), (38, {}), icon=4)),
    "shrug": ("No idea", emote(40, (8, dict(head=dict(roll=14, pitch=4), **both(-48, 34, 34))), (14, dict(head=dict(roll=14, pitch=4), **both(-54, 38, 42))), (30, dict(head=dict(roll=-12, pitch=4), **both(-50, 34, 36))), (40, {}), icon=14)),
    "bow": ("Bow", emote(48, (12, BOW), (32, BOW), (48, {}), icon=20)),
    "think": ("Thinking", emote(80, (8, dict(rightArm=reach("right", 0, 1, -6), leftArm=reach("left", -4, 8, -5), head=dict(pitch=8, yaw=12, roll=6))), (40, dict(rightArm=reach("right", 0, 0, -6), leftArm=reach("left", -4, 8, -5), head=dict(pitch=-10, yaw=-14, roll=-4))), (72, dict(rightArm=reach("right", 0, 1, -6), leftArm=reach("left", -4, 8, -5), head=dict(pitch=8, yaw=12, roll=6))), (80, dict(rightArm=reach("right", 0, 1, -6), leftArm=reach("left", -4, 8, -5), head=dict(pitch=8, yaw=12, roll=6))), loop=8, icon=8)),
    "cheer": ("Cheer", emote(50, *[f for i in range(4) for f in ((6 + i * 10, dict(torso=dict(y=0), **both(roll=172))), (11 + i * 10, dict(torso=dict(y=0.32), head=dict(pitch=-14), **both(roll=146), **legs(roll=9))))], (46, dict(torso=dict(y=0), **both(roll=172))), loop=6, icon=11)),
    "sit": ("Sit", emote(60, (10, dict(head=dict(yaw=0), **both(-24, 0, 6), **SIT)), (30, dict(head=dict(yaw=12, pitch=3), **both(-26, 0, 7), **SIT)), (60, dict(head=dict(yaw=0), **both(-24, 0, 6), **SIT)), loop=10, icon=30)),
    "sleep": ("Sleep", emote(80, (14, dict(torso=dict(y=-0.56, pitch=90), head=dict(pitch=12, yaw=14), **both(-168, 20, 0), leftLeg=arm(-4), rightLeg=arm(-4))), (47, dict(torso=dict(y=-0.54, pitch=90), head=dict(pitch=9, yaw=16), **both(-165, 22, 0), leftLeg=arm(-4), rightLeg=arm(-4))), (80, dict(torso=dict(y=-0.56, pitch=90), head=dict(pitch=12, yaw=14), **both(-168, 20, 0), leftLeg=arm(-4), rightLeg=arm(-4))), loop=14, icon=47)),
    "meditate": ("Meditate", emote(80, (12, dict(torso=dict(y=-0.36), head=dict(pitch=10), **both(-44, 0, 26), **CROSS)), (46, dict(torso=dict(y=-0.18), head=dict(pitch=6), **both(-46, 0, 28), **CROSS)), (80, dict(torso=dict(y=-0.36), head=dict(pitch=10), **both(-44, 0, 26), **CROSS)), loop=12, icon=46)),
    "jumping_jacks": ("Jumping jacks", emote(46, *cycle(6, 5, 9, dict(torso=dict(y=0), **both(roll=8), **legs()), dict(torso=dict(y=0.24), **both(roll=158), **legs(roll=24))), loop=6, icon=11)),
    "pushups": ("Push-ups", emote(52, (12, dict(torso=dict(y=-0.22, pitch=-76), head=dict(pitch=-40), **both(-82))), (22, dict(torso=dict(y=-0.52, pitch=-88), head=dict(pitch=-30), **both(-60, 0, 42))), (32, dict(torso=dict(y=-0.22, pitch=-76), head=dict(pitch=-40), **both(-82))), (42, dict(torso=dict(y=-0.52, pitch=-88), head=dict(pitch=-30), **both(-60, 0, 42))), (52, dict(torso=dict(y=-0.22, pitch=-76), head=dict(pitch=-40), **both(-82))), loop=12, icon=12)),
    "zombie": ("Zombie", emote(48, *[(8 + i * 10, dict(head=dict(roll=s * 14, pitch=6), torso=dict(roll=s * 5), rightArm=arm(-88 + s * 8), leftArm=arm(-88 - s * 8), rightLeg=arm(s * 16), leftLeg=arm(-s * 16))) for i, s in enumerate((1, -1, 1, -1, 1))], loop=8, icon=8)),
    "airplane": ("Airplane", emote(52, *[(8 + i * 11, dict(torso=dict(roll=s * 20, y=0.06), head=dict(roll=-s * 10), **both(roll=90), rightLeg=arm(s * 22), leftLeg=arm(-s * 22))) for i, s in enumerate((1, -1, 1, -1, 1))], loop=8, icon=8)),
    "cartwheel": ("Cartwheel", emote(46, *[(6 + i * 4, dict(torso=dict(roll=i * 45), **STAR)) for i in range(9)], (46, dict(torso=dict(roll=360))), icon=18, ease="LINEAR")),
    "spin": ("Spin", emote(48, (6, dict(torso=dict(yaw=0), **both(roll=80), leftLeg=arm(-34, 0, 0))), (27, dict(torso=dict(yaw=360, y=0.05), **both(roll=95), leftLeg=arm(-40, 0, 0))), (48, dict(torso=dict(yaw=720), **both(roll=80), leftLeg=arm(-34, 0, 0))), loop=6, icon=8, ease="LINEAR")),
}


GROUNDED = ("sit", "sleep", "pushups", "cartwheel", "bow")


def full_frames(e):
    """Every part an emote uses gets all its values in every frame, so nothing is left to guess."""
    used = {p: {a for _, f in e["frames"] for a in f.get(p, ())} for p in REST}
    out = [(0, {p: {a: REST[p][a] for a in sorted(v)} for p, v in used.items() if v})]
    for tick, f in e["frames"]:
        out.append((tick, {p: {a: f.get(p, {}).get(a, REST[p][a]) for a in sorted(v)} for p, v in used.items() if v}))
    return out


def on_ground(key, e):
    """Lifts or lowers the player so the lowest corner touches the ground in each frame."""
    frames = full_frames(e)
    for _, f in frames[1:]:
        f["torso"] = {**REST["torso"], **f["torso"]}
        f["torso"]["y"] = 0
        f["torso"]["y"] = round(-lowest(f), 3)
    frames[0][1]["torso"] = dict(REST["torso"])
    return frames


def frames_of(key, e):
    return on_ground(key, e) if key in GROUNDED else full_frames(e)


def to_json(key, title, e):
    moves = []
    for tick, f in frames_of(key, e):
        moves += [{"tick": tick, "easing": e["ease"], part: values} for part, values in f.items()]
    body = {"beginTick": 0, "endTick": e["end"], "stopTick": e["end"] + 8, "degrees": True}
    if e["loop"] is not None:
        body |= {"isLoop": True, "returnTick": e["loop"]}
    return {
        "name": {"translate": f"emote.viento-hud.{key}", "fallback": title},
        "author": "Viento",
        "description": "",
        "uuid": str(uuid.uuid5(uuid.NAMESPACE_URL, f"viento-emote/{key}")),
        "emote": body | {"moves": moves},
    }


# ---------------------------------------------------------------- picture, drawn with the game's own maths

BOXES = {  # part: rest pivot, box corner, box size, colour
    "head": ((0, 0, 0), (-4, -8, -4), (8, 8, 8), (235, 196, 160)),
    "body": ((0, 0, 0), (-4, 0, -2), (8, 12, 4), (62, 197, 232)),
    "rightArm": ((-5, 2, 0), (-3, -2, -2), (4, 12, 4), (222, 180, 146)),
    "leftArm": ((5, 2, 0), (-1, -2, -2), (4, 12, 4), (222, 180, 146)),
    "rightLeg": ((-1.9, 12, 0.1), (-2, 0, -2), (4, 12, 4), (44, 62, 92)),
    "leftLeg": ((1.9, 12, 0.1), (-2, 0, -2), (4, 12, 4), (44, 62, 92)),
}
FACES = [((0, 1, 3, 2), (0, 0, -1)), ((4, 5, 7, 6), (0, 0, 1)), ((0, 1, 5, 4), (0, -1, 0)), ((2, 3, 7, 6), (0, 1, 0)), ((0, 2, 6, 4), (-1, 0, 0)), ((1, 3, 7, 5), (1, 0, 0))]


def rot(pitch, yaw, roll):
    (cx, sx), (cy, sy), (cz, sz) = [(math.cos(math.radians(a)), math.sin(math.radians(a))) for a in (pitch, yaw, roll)]
    return np.array([[cz, -sz, 0], [sz, cz, 0], [0, 0, 1]]) @ np.array([[cy, 0, sy], [0, 1, 0], [-sy, 0, cy]]) @ np.array([[1, 0, 0], [0, cx, -sx], [0, sx, cx]])


def pose_at(frames, tick):
    before = [f for f in frames if f[0] <= tick][-1]
    after = next((f for f in frames if f[0] > tick), before)
    k = 0 if after is before else (tick - before[0]) / (after[0] - before[0])
    return {p: {a: v + (after[1][p][a] - v) * k for a, v in d.items()} for p, d in before[1].items()}


def corners(pose, part):
    """The 8 corners of a part (and its middle) in the world: blocks, y up, front is -z."""
    b = {**REST["torso"], **pose.get("torso", {})}
    pivot, corner, dims, _ = BOXES[part]
    v = pose.get(part, {})
    at = np.array([v.get("x", pivot[0]), v.get("y", pivot[1]), v.get("z", pivot[2])], float)
    r, whole = rot(v.get("pitch", 0), v.get("yaw", 0), v.get("roll", 0)), rot(b["pitch"], b["yaw"], b["roll"])
    def place(q):  # model (y down) -> world
        m = (at + r @ q) / 16
        return whole @ np.array([-m[0], 0.801 - m[1], m[2]]) + [b["x"], b["y"] + 0.7, b["z"]]
    c = [place(np.array(corner, float) + np.array(dims) * [i & 1, i >> 1 & 1, i >> 2 & 1]) for i in range(8)]
    return c, np.mean(c, axis=0)


def lowest(pose):
    return float(min(q[1] for part in BOXES for q in corners(pose, part)[0]))


def draw(pose, size=128, turn=28, zoom=0.42):
    s = size * 4
    img = Image.new("RGBA", (s, s))
    d = ImageDraw.Draw(img)
    cam = rot(14, 0, 0) @ rot(0, 180 + turn, 0)
    view = lambda w: cam @ (w - [0, 0.95, 0])
    quads = []
    for part, (_, _, _, colour) in BOXES.items():
        c, mid = corners(pose, part)
        c, mid = [view(q) for q in c], view(mid)
        for n, (idx, _) in enumerate(FACES):
            p = [c[i] for i in idx]
            normal = np.mean(p, axis=0) - mid
            if normal[2] <= 0:
                continue
            normal /= np.linalg.norm(normal)
            light = 0.55 + 0.45 * max(0, float(normal @ np.array([-0.35, 0.75, 0.56])))
            quads.append((np.mean(p, axis=0)[2], p, tuple(int(x * light) for x in colour), part == "head" and n == 0))
    f = lambda q: (s / 2 + q[0] * s * zoom, s / 2 - q[1] * s * zoom)
    for _, p, colour, face in sorted(quads, key=lambda q: q[0]):
        d.polygon([f(q) for q in p], fill=colour + (255,), outline=(10, 14, 19, 255))
        if face:  # eyes, so front and back can be told apart
            tl, tr_, br, bl = p
            for u0 in (0.18, 0.62):
                e = [tl + (tr_ - tl) * u + (bl - tl) * w for u, w in ((u0, 0.5), (u0 + 0.2, 0.5), (u0 + 0.2, 0.64), (u0, 0.64))]
                d.polygon([f(q) for q in e], fill=(20, 26, 36, 255))
    return img.resize((size, size), Image.LANCZOS)


def icon(pose, size=128):
    big = draw(pose, size * 3, zoom=0.28)
    big = big.crop(big.getbbox())
    side = max(big.size) * 1.08
    out = Image.new("RGBA", (round(side), round(side)))
    out.paste(big, (round((side - big.width) / 2), round((side - big.height) / 2)))
    return out.resize((size, size), Image.LANCZOS)


def main():
    OUT.mkdir(parents=True, exist_ok=True)
    for old in OUT.glob("viento-*"):
        old.unlink()
    sheet = []
    for key, (title, e) in EMOTES.items():
        frames = frames_of(key, e)
        (OUT / f"viento-{key}.json").write_text(json.dumps(to_json(key, title, e), separators=(",", ":")), encoding="ascii")
        icon(pose_at(frames, e["icon"])).quantize(48).save(OUT / f"viento-{key}.png", optimize=True)
        depth = min(lowest(pose_at(frames, t)) for t in range(e["end"] + 1))
        if depth < -0.07:
            print(f"{key}: goes {-depth:.2f} blocks into the ground")
        sheet.append((key, [draw(pose_at(frames, e["end"] * i / 7)) for i in range(8)]))
    if len(sys.argv) > 1:
        half = (len(sheet) + 1) // 2
        img = Image.new("RGB", (2 * 8 * 96 + 20, half * 110), (24, 32, 42))
        d = ImageDraw.Draw(img)
        for n, (key, pics) in enumerate(sheet):
            x, y = (n // half) * (8 * 96 + 20), (n % half) * 110
            d.text((x + 4, y), key, fill="white")
            for i, p in enumerate(pics):
                p = p.resize((96, 96))
                img.paste(p, (x + i * 96, y + 12), p)
        img.save(Path(sys.argv[1]) / "emotes.png")
    print(len(sheet), "emotes,", sum(f.stat().st_size for f in OUT.iterdir()) // 1024, "KB")


main()
