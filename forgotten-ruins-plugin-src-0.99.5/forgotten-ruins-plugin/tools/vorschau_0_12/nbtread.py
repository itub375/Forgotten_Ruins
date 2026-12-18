import gzip, struct, sys, collections
def rd(f):
    data=gzip.open(f).read(); p=[0]
    def take(n):
        v=data[p[0]:p[0]+n]; p[0]+=n; return v
    def tag(t):
        if t==1: return struct.unpack('>b',take(1))[0]
        if t==2: return struct.unpack('>h',take(2))[0]
        if t==3: return struct.unpack('>i',take(4))[0]
        if t==4: return struct.unpack('>q',take(8))[0]
        if t==5: return struct.unpack('>f',take(4))[0]
        if t==6: return struct.unpack('>d',take(8))[0]
        if t==7: n=struct.unpack('>i',take(4))[0]; return take(n)
        if t==8: n=struct.unpack('>H',take(2))[0]; return take(n).decode()
        if t==9:
            et=take(1)[0]; n=struct.unpack('>i',take(4))[0]; return [tag(et) for _ in range(n)]
        if t==10:
            d={}
            while True:
                et=take(1)[0]
                if et==0: return d
                nl=struct.unpack('>H',take(2))[0]; name=take(nl).decode(); d[name]=tag(et)
        if t==11: n=struct.unpack('>i',take(4))[0]; return [struct.unpack('>i',take(4))[0] for _ in range(n)]
        if t==12: n=struct.unpack('>i',take(4))[0]; return [struct.unpack('>q',take(8))[0] for _ in range(n)]
    t=take(1)[0]; nl=struct.unpack('>H',take(2))[0]; take(nl); return tag(t)
if __name__=='__main__':
    for f in sys.argv[1:]:
        d=rd(f); pal=d['palette']; blocks=d['blocks']
        c=collections.Counter(pal[b['state']]['Name'] for b in blocks)
        print(f.split('/')[-1], 'size', d['size'], 'blocks', len(blocks), 'cells', d['size'][0]*d['size'][1]*d['size'][2], 'air', c.get('minecraft:air',0), 'void', c.get('minecraft:structure_void',0), 'entities', len(d.get('entities',[])))
