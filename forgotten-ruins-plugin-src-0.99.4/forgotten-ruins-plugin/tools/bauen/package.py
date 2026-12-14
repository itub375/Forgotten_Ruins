import os, sys, zipfile, io
V = sys.argv[1]
ROOT = '/home/claude/src/forgotten-ruins-plugin'
B = '/home/claude/build'
os.makedirs(B + '/dist', exist_ok=True)
T = (1980, 1, 1, 0, 0, 0)

def add_tree(z, base, skip=lambda rel: False, transform=None):
    for dp, dn, fn in os.walk(base):
        dn.sort()
        rel = os.path.relpath(dp, base).replace(os.sep, '/')
        if rel != '.':
            z.writestr(zipfile.ZipInfo(rel + '/', T), b'')
        for f in sorted(fn):
            name = f if rel == '.' else rel + '/' + f
            if skip(name):
                continue
            data = open(os.path.join(dp, f), 'rb').read()
            if transform:
                data = transform(name, data)
            zi = zipfile.ZipInfo(name, T)
            zi.compress_type = zipfile.ZIP_DEFLATED
            zi.external_attr = 0o644 << 16
            z.writestr(zi, data)

pack = io.BytesIO()
if os.environ.get('PACK_ZIP'):                       # unveraendertes Ressourcenpaket byte-gleich uebernehmen
    pack.write(open(os.environ['PACK_ZIP'], 'rb').read())
else:
    with zipfile.ZipFile(pack, 'w', zipfile.ZIP_DEFLATED) as z:
        add_tree(z, ROOT + '/resourcepack')
open(B + '/dist/forgotten_ruins_resourcepack.zip', 'wb').write(pack.getvalue())

jar = B + f'/dist/forgotten_ruins-{V}.jar'
with zipfile.ZipFile(jar, 'w', zipfile.ZIP_DEFLATED) as z:
    z.writestr(zipfile.ZipInfo('META-INF/', T), b'')
    z.writestr(zipfile.ZipInfo('META-INF/MANIFEST.MF', T), b'Manifest-Version: 1.0\r\nCreated-By: Forgotten Ruins build\r\n\r\n')
    add_tree(z, B + '/classes')
    add_tree(z, ROOT + '/src/main/resources',
             transform=lambda n, d: d.replace(b'${version}', V.encode()) if n == 'paper-plugin.yml' else d)
    zi = zipfile.ZipInfo('forgotten_ruins_resourcepack.zip', T)
    z.writestr(zi, pack.getvalue())
print(jar, os.path.getsize(jar))
