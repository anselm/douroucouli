import sys
def crc8(b):
    c=0
    for x in b:
        c^=x
        for _ in range(8): c=((c<<1)^7)&0xff if c&0x80 else (c<<1)&0xff
    return c
buf=b''; t0=None; out=[]; ok=bad=0
for line in open(sys.argv[1]):
    p=line.split()
    if p[1]=='tx':
        raw=bytes.fromhex(p[4]) if len(p)>4 else b''
        if raw[:1]==b'\xa5': ok+= crc8(raw[:-1])==raw[-1]; bad+= crc8(raw[:-1])!=raw[-1]
        continue
    if p[2]!='NOTIFY': continue
    raw=bytes.fromhex(p[4])
    if not buf: t0=p[0]
    buf+=raw
    while buf[:1]==b'\xa5' and len(buf)>=8:
        n=buf[5]|buf[6]<<8
        if len(buf)<8+n: break
        f=buf[:8+n]; buf=buf[8+n:]
        good=crc8(f[:-1])==f[-1]; ok+=good; bad+=not good
        if f[1]==4 and n>=20:
            d=f[7:-1]
            out.append((t0,int.from_bytes(d[0:4],'little'),d[4],d[5],d[6],d[7],d[8]|d[9]<<8,d[10],d[11:22].hex(),n-24,d[24:].count(0x9c)))
        t0=p[0]
    if buf[:1]!=b'\xa5': buf=b''
print('crc ok',ok,'bad',bad,'frames',len(out))
print('time         secs a b spo2 pi pulse batt rest                   wave beats')
for o in out: print(*o)
