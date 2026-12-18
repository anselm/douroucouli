import sys,struct,datetime,collections
d=open(sys.argv[1],'rb').read()
assert d[:8]==b'btsnoop\0', d[:8]
ver,dl=struct.unpack('>II',d[8:16]); print('datalink',dl,file=sys.stderr)
off=16; recs=[]
while off+24<=len(d):
    ol,il,fl,dr,ts=struct.unpack('>IIIIq',d[off:off+24]); off+=24
    recs.append((ts,fl,d[off:off+il])); off+=il
EPOCH=0x00dcddb30f2f8000
def t(ts): return datetime.datetime.utcfromtimestamp((ts-EPOCH)/1e6)
att=[]; pend={}
for ts,fl,p in recs:
    if not p or p[0]!=2: continue
    h,ln=struct.unpack('<HH',p[1:5]); pb=(h>>12)&3; conn=h&0xfff; body=p[5:5+ln]
    key=(conn,fl&1)
    if pb in (0,2):
        if len(body)<4: continue
        l2len,cid=struct.unpack('<HH',body[:4]); pend[key]=[l2len,cid,bytearray(body[4:]),ts]
    elif pb==1 and key in pend: pend[key][2]+=body
    else: continue
    l2len,cid,buf,t0=pend[key]
    if len(buf)>=l2len:
        if cid==4: att.append((t0,fl&1,conn,bytes(buf[:l2len])))
        del pend[key]
print('records',len(recs),'att pdus',len(att),file=sys.stderr)
names={0x52:'WRITE_CMD',0x12:'WRITE_REQ',0x1b:'NOTIFY',0x1d:'INDICATE',0x0b:'READ_RSP',0x11:'GRP_RSP',0x09:'TYPE_RSP',0x05:'FIND_RSP',0x13:'WRITE_RSP',0x0a:'READ_REQ',0x02:'MTU_REQ',0x03:'MTU_RSP'}
mode=sys.argv[2] if len(sys.argv)>2 else 'all'
cnt=collections.Counter()
for ts,dirn,conn,a in att:
    op=a[0]; cnt[(names.get(op,hex(op)),'rx' if dirn else 'tx')]+=1
    if mode=='disc' and op not in (0x11,0x09,0x05): continue
    if mode=='data' and op not in (0x52,0x12,0x1b,0x1d): continue
    hd=struct.unpack('<H',a[1:3])[0] if len(a)>=3 and op in (0x52,0x12,0x1b,0x1d) else None
    print(t(ts).strftime('%H:%M:%S.%f')[:-3],'rx' if dirn else 'tx',names.get(op,hex(op)).ljust(9),('h=%04x'%hd if hd is not None else '      '),(a[3:] if hd is not None else a[1:]).hex())
print(dict(cnt),file=sys.stderr)
