"""SH11: Vorschau des neuen Satan-Modells (Grundhaltung) aus mehreren Richtungen, zu einem Bild zusammengesetzt.
Aufruf (nach python tools/gen_pack.py):  python tools/vorschau_satan/render.py"""
import os, sys
sys.path.insert(0, os.path.join(os.path.dirname(__file__), ".."))
import gen_pack as gp
from PIL import Image

def strip(views, out, lim=3.2, top=8.9, dpi=170, bg="#7d6a66", **kw):
    files = []
    for az in views:
        name = f"_satan_{az}.png"
        gp.render_satan("satan", gp.SATAN_POSE_NAMES, name, bg, views=(az,), lim=lim, top=top, dpi=dpi, only=["bereit"], **kw)
        files.append(os.path.join(gp.ROOT, "docs", name))
    ims = [Image.open(f) for f in files]
    W = sum(i.width for i in ims); H = max(i.height for i in ims)
    sheet = Image.new("RGB", (W, H), bg)
    x = 0
    for i in ims:
        sheet.paste(i, (x, 0)); x += i.width
    sheet.save(os.path.join(gp.ROOT, "docs", out))
    for f in files: os.remove(f)

if __name__ == "__main__":
    strip([-90, -45, 0, 90], "satan_riese_vorschau.png")
    # Nahaufnahme Kopf/Schultern (Mitte des Kopfes etwa bei z -0,9, Hoehe 5,0 bis 7,2 Bloecke)
    strip([-90, -50], "satan_riese_kopf.png", lim=1.6, top=7.3, zlo=4.2, center=(0.0, -0.4), elev=5)
    strip([-20, 0], "satan_riese_profil.png", lim=1.2, top=7.0, zlo=5.0, center=(0.0, -0.6), elev=4)
    # Keule
    strip([-90, -30], "satan_riese_keule.png", lim=1.3, top=2.7, zlo=0.0, center=(1.5, -1.5), elev=15)
