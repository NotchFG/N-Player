"""Genera los iconos legacy (API 24-25) del lanzador a juego con el icono adaptativo.

Diseño: fondo negro con brillo rojo profundo y una "N" geométrica de trazos
redondeados, con la diagonal más luminosa (mismo dibujo que
ic_launcher_foreground.xml).
"""
import numpy as np
from PIL import Image

SS = 8  # supersampling

# Trazos de la N (mismas coordenadas que el vector).
STROKE = 9.0
STEM_L = (37.0, 74.0, 37.0, 34.0)
STEM_R = (71.0, 74.0, 71.0, 34.0)
DIAG = (37.0, 34.0, 71.0, 74.0)
GRAD = (33.0, 29.0, 75.0, 80.0)  # gradiente lineal compartido


def hex_rgba(h):
    """Acepta #RRGGBB o #AARRGGBB (formato de Android)."""
    h = h.lstrip("#")
    if len(h) == 8:
        return (int(h[2:4], 16), int(h[4:6], 16), int(h[6:8], 16), int(h[0:2], 16))
    return (int(h[0:2], 16), int(h[2:4], 16), int(h[4:6], 16), 255)


def make_lut(stops):
    """Tabla de 256 colores RGBA interpolando paradas (pos, rgba)."""
    lut = np.zeros((256, 4), dtype=np.float64)
    for i in range(255):
        t = i / 255.0
        for j in range(len(stops) - 1):
            p0, c0 = stops[j]
            p1, c1 = stops[j + 1]
            if p0 <= t <= p1:
                f = 0.0 if p1 == p0 else (t - p0) / (p1 - p0)
                lut[i] = [c0[k] + (c1[k] - c0[k]) * f for k in range(4)]
                break
        else:
            lut[i] = stops[-1][1]
    lut[255] = stops[-1][1]
    return lut


def sample(lut, t):
    """Devuelve un array (...,4) muestreando la LUT con t en 0..1."""
    idx = np.clip((np.clip(t, 0, 1) * 255).astype(np.int32), 0, 255)
    return lut[idx]


def seg_dist(u, v, ax, ay, bx, by):
    """Distancia de cada píxel al segmento (incluye tapas redondas)."""
    dx, dy = bx - ax, by - ay
    t = ((u - ax) * dx + (v - ay) * dy) / (dx * dx + dy * dy)
    t = np.clip(t, 0.0, 1.0)
    return np.hypot(u - (ax + t * dx), v - (ay + t * dy))


def grad_t(u, v):
    """Parámetro 0..1 del gradiente lineal compartido."""
    x0, y0, x1, y1 = GRAD
    dx, dy = x1 - x0, y1 - y0
    return ((u - x0) * dx + (v - y0) * dy) / (dx * dx + dy * dy)


def render(size):
    S = size * SS
    u, v = np.meshgrid(np.arange(S) / S * 108, np.arange(S) / S * 108)

    def dist(cx, cy):
        return np.hypot(u - cx, v - cy)

    out = np.zeros((S, S, 4), dtype=np.float64)
    out[..., 3] = 255.0

    # Fondo: negro con brillo rojo radial.
    bg_lut = make_lut([
        (0.0, hex_rgba("#E06B1226")),
        (0.5, hex_rgba("#902A0712")),
        (0.82, hex_rgba("#2A000000")),
        (1.0, hex_rgba("#00000000")),
    ])
    bg = sample(bg_lut, dist(54, 48) / 78)
    a = bg[..., 3:4] / 255.0
    out[..., :3] = bg[..., :3] * a  # sobre negro

    # Halo tipo vinilo.
    d = dist(54, 54)
    ring_a = np.clip(1.0 - np.abs(d - 34) / 0.55, 0, 1) * 0.35
    out[..., :3] = out[..., :3] * (1 - ring_a[..., None]) + np.array([255, 74, 107]) * ring_a[..., None]

    t = grad_t(u, v)
    half = STROKE / 2.0

    # Fustes.
    stems_mask = (np.minimum(seg_dist(u, v, *STEM_L), seg_dist(u, v, *STEM_R)) <= half)[..., None]
    stem_lut = make_lut([
        (0.0, hex_rgba("#FFE23F5C")),
        (0.55, hex_rgba("#FFB0142F")),
        (1.0, hex_rgba("#FF7A0A1E")),
    ])
    stems = sample(stem_lut, t)

    # Diagonal (más luminosa).
    diag_mask = (seg_dist(u, v, *DIAG) <= half)[..., None]
    diag_lut = make_lut([
        (0.0, hex_rgba("#FFFF7E92")),
        (0.5, hex_rgba("#FFFF3F60")),
        (1.0, hex_rgba("#FFCF1836")),
    ])
    diag = sample(diag_lut, t)

    out[..., :3] = stems[..., :3] * stems_mask + out[..., :3] * (1 - stems_mask)
    out[..., :3] = diag[..., :3] * diag_mask + out[..., :3] * (1 - diag_mask)

    img = Image.fromarray(np.clip(out, 0, 255).astype(np.uint8), "RGBA")
    return img.resize((size, size), Image.LANCZOS)


def mask(img, radius_ratio):
    size = img.size[0]
    S = size * 4
    yy, xx = np.mgrid[0:S, 0:S] / 4.0
    r = radius_ratio * size
    if radius_ratio >= 0.5:
        dd = np.hypot(xx - size / 2, yy - size / 2)
    else:
        dx = np.clip(np.abs(xx - size / 2) - (size / 2 - r), 0, None)
        dy = np.clip(np.abs(yy - size / 2) - (size / 2 - r), 0, None)
        dd = np.hypot(dx, dy)
    alpha = np.clip(r - dd + 0.5, 0, 1)
    m = Image.fromarray((alpha * 255).astype(np.uint8), "L").resize((size, size), Image.LANCZOS)
    out = img.copy()
    out.putalpha(m)
    return out


sizes = {"mdpi": 48, "hdpi": 72, "xhdpi": 96, "xxhdpi": 144, "xxxhdpi": 192}
for dens, px in sizes.items():
    art = render(px)
    mask(art, 0.22).save(f"app/src/main/res/mipmap-{dens}/ic_launcher.webp", "WEBP", lossless=True)
    mask(art, 0.5).save(f"app/src/main/res/mipmap-{dens}/ic_launcher_round.webp", "WEBP", lossless=True)
    print(dens, px, "ok")

# Vista previa grande para revisar el diseño.
render(432).save("app/build/icon-preview.png")
