import struct, zlib, io, math, os
def read_nbt(buf):
    f = io.BytesIO(buf)
    def rd(n): return f.read(n)
    def payload(t):
        if t==1: return struct.unpack('>b',rd(1))[0]
        if t==2: return struct.unpack('>h',rd(2))[0]
        if t==3: return struct.unpack('>i',rd(4))[0]
        if t==4: return struct.unpack('>q',rd(8))[0]
        if t==5: return struct.unpack('>f',rd(4))[0]
        if t==6: return struct.unpack('>d',rd(8))[0]
        if t==7: n=struct.unpack('>i',rd(4))[0]; return rd(n)
        if t==8: n=struct.unpack('>H',rd(2))[0]; return rd(n).decode('utf-8','replace')
        if t==9:
            et=rd(1)[0]; n=struct.unpack('>i',rd(4))[0]; return [payload(et) for _ in range(n)]
        if t==10:
            d={}
            while True:
                et=rd(1)[0]
                if et==0: return d
                nl=struct.unpack('>H',rd(2))[0]; name=rd(nl).decode('utf-8','replace'); d[name]=payload(et)
        if t==11: n=struct.unpack('>i',rd(4))[0]; return list(struct.unpack('>%di'%n, rd(4*n)))
        if t==12: n=struct.unpack('>i',rd(4))[0]; return list(struct.unpack('>%dq'%n, rd(8*n)))
        raise ValueError(t)
    t=rd(1)[0]; nl=struct.unpack('>H',rd(2))[0]; rd(nl)
    return payload(t)
def chunks(path):
    data=open(path,'rb').read()
    for i in range(1024):
        off=int.from_bytes(data[i*4:i*4+3],'big'); cnt=data[i*4+3]
        if off==0: continue
        p=off*4096; ln=struct.unpack('>i',data[p:p+4])[0]; ct=data[p+4]
        raw=data[p+5:p+4+ln]
        if ct==2: raw=zlib.decompress(raw)
        elif ct==1:
            import gzip; raw=gzip.decompress(raw)
        elif ct==3: pass
        else: continue
        yield read_nbt(raw)
def bstr(e):
    if isinstance(e,str): return e
    if '' in e and len(e)==1: return e['']
    n=e.get('Name') or e.get('name') or e.get('id')
    if n is None: raise ValueError(repr(e)[:200])
    pr=e.get('Properties') or e.get('properties')
    if pr: n+='['+','.join(f'{k}={v}' for k,v in sorted(pr.items()))+']'
    return n
def blocks(path, xr, zr, yr):
    out={}
    for c in chunks(path):
        cx,cz=c['xPos'],c['zPos']
        if cx*16+15<xr[0] or cx*16>xr[1] or cz*16+15<zr[0] or cz*16>zr[1]: continue
        for s in c.get('sections',[]):
            Y=s['Y']
            if Y*16+15<yr[0] or Y*16>yr[1]: continue
            bs=s.get('block_states'); 
            if not bs: continue
            pal=[bstr(e) for e in bs['palette']]
            data=bs.get('data')
            if not data:
                idx=[0]*4096
            else:
                bits=max(4, math.ceil(math.log2(len(pal))))
                per=64//bits; mask=(1<<bits)-1; idx=[]
                for v in data:
                    v&=(1<<64)-1
                    for k in range(per):
                        idx.append((v>>(k*bits))&mask)
                idx=idx[:4096]
            for i,pi in enumerate(idx):
                lx=i&15; lz=(i>>4)&15; ly=i>>8
                x=cx*16+lx; z=cz*16+lz; y=Y*16+ly
                if xr[0]<=x<=xr[1] and zr[0]<=z<=zr[1] and yr[0]<=y<=yr[1]:
                    b=pal[pi]
                    if b!='minecraft:air': out[(x,y,z)]=b
    return out
