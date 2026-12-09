import pickle, re, collections, sys
sys.path.insert(0, '/home/claude/welt')
B = pickle.load(open('/home/claude/welt/welt2.pkl', 'rb'))
d2 = pickle.load(open('/home/claude/welt/diff3.pkl', 'rb'))
D = {}
for l in open('/home/claude/vorschau/blocks_0596.txt'):
    x, y, z, b = l.split(); D[(int(x), int(y) + 101, int(z))] = b if b.startswith('minecraft:') else 'minecraft:' + b
FL = 104
def full(b):
    return b if b.startswith('minecraft:') else 'minecraft:' + b
def base(s): return s.split('[')[0].replace('minecraft:', '')
def norm(b):
    b = full(b)
    return 'minecraft:air' if base(b) in ('air', 'cave_air', 'void_air', 'light') else b
def W(k): return norm(B.get(k, 'air'))
def Dk(k): return norm(D.get(k, 'air'))

out = []   # (name, x, dy, z, block)
def emit(name, k, b):
    out.append((name, k[0], k[1] - FL, k[2], b))

# 1-4: Diff-Zellen nach Bereich
def region(k):
    x, y, z = k
    if -12 <= x <= 12 and -68 <= z <= -57: return 'altar'
    if -9 <= x <= 9 and -37 <= z <= -26: return 'sarg'
    if -37 <= x <= -27 and -25 <= z <= -19: return 'beichtstuhl'
    if -43 <= x <= -12 and -25 <= z <= -3: return 'west'
    return None
for k, (d, a) in sorted(d2.items()):
    r = region(k)
    if r in ('altar', 'sarg', 'beichtstuhl'):
        if base(d) == 'birch_stairs': continue           # Chorgestuehl: kommt jetzt aus dem Bauplan (Schwarzeiche)
        emit(r, k, W(k))
    elif r is None and base(a).endswith('_carpet'):
        emit('teppich', k, W(k))

# 5: West-Querhaus vervollstaendigen
X0, X1, Z0, Z1, Y0, Y1 = -43, -12, -25, -3, FL, FL + 22
M = {}
for x in range(X0, X1 + 1):
    for z in range(Z0, Z1 + 1):
        for y in range(Y0, Y1 + 1):
            M[(x, y, z)] = W((x, y, z))

def mirror_z(b):
    b = full(b)
    def sw(m):
        props = dict(p.split('=') for p in m.group(1).split(','))
        if 'facing' in props:
            props['facing'] = {'north': 'south', 'south': 'north'}.get(props['facing'], props['facing'])
        if 'north' in props and 'south' in props:
            props['north'], props['south'] = props['south'], props['north']
        if 'shape' in props and base(b).endswith('stairs'):
            props['shape'] = {'inner_left': 'inner_right', 'inner_right': 'inner_left', 'outer_left': 'outer_right', 'outer_right': 'outer_left'}.get(props['shape'], props['shape'])
        return '[' + ','.join(f'{k}={v}' for k, v in props.items()) + ']'
    return re.sub(r'\[(.*)\]', sw, b)

def mirror_x(b):
    b = full(b)
    def sw(m):
        props = dict(p.split('=') for p in m.group(1).split(','))
        if 'facing' in props:
            props['facing'] = {'east': 'west', 'west': 'east'}.get(props['facing'], props['facing'])
        if 'east' in props and 'west' in props:
            props['east'], props['west'] = props['west'], props['east']
        if 'axis' in props: pass
        if 'shape' in props and base(b).endswith('stairs'):
            props['shape'] = {'inner_left': 'inner_right', 'inner_right': 'inner_left', 'outer_left': 'outer_right', 'outer_right': 'outer_left'}.get(props['shape'], props['shape'])
        if 'hinge' in props:
            props['hinge'] = {'left': 'right', 'right': 'left'}[props['hinge']]
        return '[' + ','.join(f'{k}={v}' for k, v in props.items()) + ']'
    return re.sub(r'\[(.*)\]', sw, b)

EX, EZ = -22, -10
# Saeule (3x3, dy 0..12) und Bogen zur Wand (z -8..-4, dy 10..12)
col = {(i, dy, j): M[(EX + i, FL + dy, EZ + j)] for i in (-1, 0, 1) for j in (-1, 0, 1) for dy in range(0, 13)}
arch = {(i, dy, z): M[(EX + i, FL + dy, z)] for i in (-1, 0, 1) for z in range(-8, -3) for dy in range(10, 13)}
cols = [(cx, -10) for cx in (-34, -28)] + [(cx, -18) for cx in (-40, -34, -28, -22)]
for cx, cz in cols:
    north = cz == -18
    for (i, dy, j), b in col.items():
        if north: M[(cx + i, FL + dy, cz - j)] = mirror_z(b)
        else: M[(cx + i, FL + dy, cz + j)] = b
    for (i, dy, z), b in arch.items():
        if north: M[(cx + i, FL + dy, -28 - z)] = mirror_z(b)
        else: M[(cx + i, FL + dy, z)] = b
# Nordplattform: Spiegel der Suedplattform (dy 13), nur wo noch Luft ist; Treppenloch der Wendeltreppe wird zugemacht
y = FL + 13
for x in range(-43, -18):
    for z in range(-10, -3):
        zn = -28 - z
        if base(M[(x, y, zn)]) != 'air': continue
        s = M[(x, y, z)]
        if base(s) in ('air', 'smooth_quartz_slab', 'quartz_slab'): s = 'minecraft:smooth_quartz'
        M[(x, y, zn)] = mirror_z(s)

def emit_arm(name, cells):
    n = 0
    for k, b in sorted(cells.items()):
        if b != Dk(k):
            emit(name, k, b); n += 1
    return n
nw = emit_arm('querhaus_west', M)
# Ost: Spiegel x -> -x, ohne Beichtstuhl (dort bleibt der Bauplan)
E = {}
for (x, y, z), b in M.items():
    if -37 <= x <= -27 and -24 <= z <= -20 and y <= FL + 6:   # Beichtstuhl nur links (0.59.8: Saeulenreihe z -19 nicht mehr ausgespart)
        E[(-x, y, z)] = Dk((-x, y, z)); continue
    if base(b) == 'red_carpet':                                  # roter Teppich nur links am Beichtstuhl
        b = 'minecraft:air'
    E[(-x, y, z)] = mirror_x(b)
ne = emit_arm('querhaus_ost', E)
pickle.dump((M, E), open('/home/claude/welt/gen/arms.pkl', 'wb'))
print(collections.Counter(o[0] for o in out), nw, ne)
with open('/home/claude/welt/gen/neu.txt', 'w') as f:
    f.write('# 0.59.7: Altar, Sarg, Beichtstuhl, Teppiche, Querhaus-Saeulen mit Plattformen und Wendeltreppen (aus der Testwelt, 28.11.2026, Plugin 0.59.6); querhaus_west vervollstaendigt, querhaus_ost = Spiegel ohne Beichtstuhl\n')
    for o in out: f.write(' '.join(map(str, o)) + '\n')
