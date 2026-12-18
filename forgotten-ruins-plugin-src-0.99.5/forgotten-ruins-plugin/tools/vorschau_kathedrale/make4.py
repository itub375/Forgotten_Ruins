from render import *
from PIL import Image, ImageDraw
F = 3
names_v = {'a': 'a  Kanzel: Quarzmauer, Goldpfosten', 'b': 'b  Podest: Goldmauer, Engel eine Stufe hoeher',
           'c': 'c  Pfeilernische: Goldmauer, Engel teils im Pfeiler', 'd': 'd  klein (2 Engel) + 2 Wandbalkone im Langhaus',
           'e': 'e  offen ohne Mauer (0.59.2)'}
tiles = []
for v in 'abcde':
    rows, names = load(f'blocks_{v}.txt')
    rows, names = add(rows, names, figures(f'spots_{v}.txt'))
    img = render(rows, names, keep=lambda x, y, z: (x >= 2) & (x <= 13) & (z >= -11) & (z <= 0) & (y >= F + 3) & (y <= F + 13),
                 view='NW', k=18, title=names_v[v].split(':')[0])
    img.save(f'J_balkon_{v}.png')
    tiles.append(img)
    if v == 'd':
        img2 = render(rows, names, keep=lambda x, y, z: (x >= 3) & (x <= 13) & (z >= 11) & (z <= 21) & (y >= F + 3) & (y <= F + 13),
                      view='NW', k=18, title='d  Wandbalkon Langhaus')
        img2.save('J_balkon_d2.png')
        tiles.append(img2)
W = max(t.width for t in tiles); H = max(t.height for t in tiles)
sheet = Image.new('RGB', (W * 3, H * 2), (18, 22, 34))
for i, t in enumerate(tiles):
    sheet.paste(t, ((i % 3) * W, (i // 3) * H))
sheet.save('J_balkone_alle.png')
print(sheet.size)
