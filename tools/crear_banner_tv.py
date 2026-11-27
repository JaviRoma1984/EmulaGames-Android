"""Dibuja el banner de la app de la tele (el que sale en el lanzador de Android TV / Google TV).

Uso:  python tools/crear_banner_tv.py
Salida: tv/src/main/res/drawable-xhdpi/banner.png  (640x360 px = 320x180 dp, el tamano que pide Android TV)

Necesita Pillow (pip install pillow).
"""
from pathlib import Path

from PIL import Image, ImageDraw, ImageFont

W, H = 640, 360
RAIZ = Path(__file__).resolve().parent.parent
SALIDA = RAIZ / "tv" / "src" / "main" / "res" / "drawable-xhdpi" / "banner.png"

A = (0x4B, 0x2B, 0xD6)  # violeta del icono
B = (0x12, 0x14, 0x2B)  # azul casi negro del icono


def fuente(nombres, tam):
    for n in nombres:
        try:
            return ImageFont.truetype(n, tam)
        except OSError:
            continue
    return ImageFont.load_default()


def degradado():
    img = Image.new("RGB", (W, H))
    px = img.load()
    for y in range(H):
        for x in range(W):
            t = (x / W * 0.55) + (y / H * 0.45)
            px[x, y] = tuple(round(a + (b - a) * t) for a, b in zip(A, B))
    return img


def game_boy(d, x, y, alto):
    """Una Game Boy de frente (como el icono de la app), con su esquina superior izquierda en (x, y)."""
    ancho = round(alto * 0.64)
    d.rounded_rectangle([x, y, x + ancho, y + alto], radius=round(alto * 0.07), fill=(0xE4, 0xE6, 0xF2))
    m = round(ancho * 0.10)
    d.rounded_rectangle([x + m, y + m, x + ancho - m, y + round(alto * 0.50)], radius=round(alto * 0.03),
                        fill=(0x3A, 0x3F, 0x5C))
    d.rectangle([x + m * 2, y + m * 2, x + ancho - m * 2, y + round(alto * 0.46)], fill=(0x8B, 0xAC, 0x0F))
    # cruceta
    cx, cy, a = x + round(ancho * 0.28), y + round(alto * 0.70), round(alto * 0.065)
    d.rectangle([cx - a * 3 // 2, cy - a // 2, cx + a * 3 // 2, cy + a // 2], fill=(0x2B, 0x2F, 0x4A))
    d.rectangle([cx - a // 2, cy - a * 3 // 2, cx + a // 2, cy + a * 3 // 2], fill=(0x2B, 0x2F, 0x4A))
    # botones A y B
    r = round(alto * 0.045)
    for bx, by in ((x + round(ancho * 0.80), y + round(alto * 0.66)), (x + round(ancho * 0.64), y + round(alto * 0.74))):
        d.ellipse([bx - r, by - r, bx + r, by + r], fill=(0xA5, 0x1F, 0x5C))


def main():
    img = degradado()
    d = ImageDraw.Draw(img)
    game_boy(d, 58, 62, 236)

    negrita = ["segoeuib.ttf", "arialbd.ttf", "DejaVuSans-Bold.ttf"]
    normal = ["segoeui.ttf", "arial.ttf", "DejaVuSans.ttf"]
    d.text((240, 96), "Emula", font=fuente(negrita, 66), fill=(255, 255, 255))
    d.text((240, 162), "Nintendo", font=fuente(negrita, 66), fill=(255, 255, 255))
    d.text((242, 248), "TV", font=fuente(negrita, 54), fill=(0xB9, 0xAE, 0xFF))
    d.text((332, 264), "juega en la tele", font=fuente(normal, 30), fill=(0xC9, 0xCD, 0xE6))

    SALIDA.parent.mkdir(parents=True, exist_ok=True)
    img.save(SALIDA)
    print("Banner escrito en", SALIDA)


if __name__ == "__main__":
    main()
