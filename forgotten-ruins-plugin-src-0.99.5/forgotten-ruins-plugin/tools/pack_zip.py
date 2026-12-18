"""Packt resourcepack/ reproduzierbar (feste Reihenfolge und Zeitstempel) zu einer Zip-Datei.
Aufruf: python tools/pack_zip.py <ziel.zip>   (der Gradle-Build macht dasselbe mit resourcePackZip)"""
import os, sys, zipfile
root = os.path.join(os.path.dirname(os.path.dirname(os.path.abspath(__file__))), "resourcepack")
with zipfile.ZipFile(sys.argv[1], "w", zipfile.ZIP_DEFLATED, compresslevel=9) as z:
    for dirpath, dirs, files in sorted(os.walk(root)):
        dirs.sort()
        for f in sorted(files):
            full = os.path.join(dirpath, f)
            info = zipfile.ZipInfo(os.path.relpath(full, root).replace(os.sep, "/"), (1980, 2, 1, 0, 0, 0))
            info.compress_type = zipfile.ZIP_DEFLATED
            z.writestr(info, open(full, "rb").read())
