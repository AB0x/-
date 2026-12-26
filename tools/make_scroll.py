"""Old-scroll background: scroll_sheet.webp (stains and worn edges, stretched over the screen) and scroll_grain.webp (seamless fibres, tiled)."""
import os
import numpy as np
from PIL import Image
from scipy.ndimage import gaussian_filter
OUT = os.path.join(os.path.dirname(os.path.abspath(__file__)), '../app/src/main/res/drawable-nodpi'); os.makedirs(OUT, exist_ok=True)
r = np.random.default_rng(1447)
def noise(h, w, s, wrap=False):
    n = gaussian_filter(r.standard_normal((h, w)), s, mode='wrap' if wrap else 'reflect'); n -= n.mean(); return n / n.std()

# ---- sheet: 270 x 600, calm in the middle, darker and uneven towards the edges ----
H, W = 600, 270; y, x = np.mgrid[0:H, 0:W].astype(float)
edge = np.minimum(np.minimum(x, W - 1 - x) / 1.0, np.minimum(y, H - 1 - y) / 1.25)      # distance to the nearest edge
edge = np.logaddexp(0, (edge + noise(H, W, 9) * 3.6 + noise(H, W, 3) * 1.1) / 3) * 3
worn = np.exp(-edge / 9) * .62 + np.exp(-edge / 40) * .36
cloud = noise(H, W, 42) * .55 + noise(H, W, 16) * .3 + noise(H, W, 6) * .15
base = np.array([240, 224, 189.]); dark = np.array([188, 147, 88.]); pale = np.array([249, 238, 212.])
t = np.clip(worn, 0, 1)[..., None] * .8
img = base + (pale - base) * np.clip(cloud, 0, 2.2)[..., None] * .3 + (dark - base) * np.clip(-cloud, 0, 2.2)[..., None] * .075
def ring(cx, cy, rad, a, soft):                                                         # an old damp mark: faint fill, slightly darker rim
    d = np.hypot(x - cx, (y - cy) * .92) + noise(H, W, 12) * 4
    return a * (np.exp(-((d - rad) / soft) ** 2) + .35 * (d < rad))
for k in ((38, 505, 52, .10, 2.6), (232, 118, 40, .08, 2.2), (150, 640, 95, .08, 3)): img += (dark - img) * gaussian_filter(ring(*k), .8)[..., None]
img += (dark - img) * t
Image.fromarray(np.clip(img, 0, 255).astype('uint8')).save(f'{OUT}/scroll_sheet.webp', quality=92, method=6)

# ---- grain: 512 x 512, seamless, only ever darkens a little (drawn with MULTIPLY) ----
N = 512; g = noise(N, N, 1.1, True) * .5 + noise(N, N, 3.2, True) * .5
laid = gaussian_filter(r.standard_normal((N, N)), (1.0, 26), mode='wrap'); laid /= laid.std()   # long fibres across
down = gaussian_filter(r.standard_normal((N, N)), (26, 1.0), mode='wrap'); down /= down.std()   # and down
f = g * .55 + laid * .5 + down * .3
hair = np.zeros((N, N))
for _ in range(90):                                                                     # a few short curved hairs
    a, px, py, c = r.uniform(0, 2 * np.pi), r.uniform(0, N), r.uniform(0, N), r.uniform(-.05, .05)
    for _ in range(int(r.uniform(14, 44))):
        hair[int(py) % N, int(px) % N] = 1; px += np.cos(a); py += np.sin(a); a += c
hair = gaussian_filter(hair, .7, mode='wrap') * 2
v = 246 + np.clip(f, -3, 3) * 3.4 - hair * 9
tint = np.stack([np.clip(v + 3, 0, 255), np.clip(v, 0, 255), np.clip(v - 5 + np.clip(f, -2, 2), 0, 255)], -1)
Image.fromarray(tint.astype('uint8')).save(f'{OUT}/scroll_grain.webp', quality=80, method=6)
for n in ('sheet', 'grain'): print(n, os.path.getsize(f'{OUT}/scroll_{n}.webp'))
