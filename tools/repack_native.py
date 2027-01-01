"""Rebuild alpha19 from the alpha18 resources and dependency DEX, using newly compiled application DEX."""
import sys, struct, zipfile, pathlib
base, app_dex, out = sys.argv[1:4]
assets=pathlib.Path(__file__).resolve().parents[1]/'app/src/main/assets'
u16=lambda b,i:struct.unpack_from('<H',b,i)[0]
u32=lambda b,i:struct.unpack_from('<I',b,i)[0]
def replace_utf16(b,a,c):
    a,c=a.encode('utf-16le'),c.encode('utf-16le')
    assert len(a)==len(c) and b.count(a)==1,(a,b.count(a))
    return b.replace(a,c)
def manifest(b):
    for a,c in [('com.ruremont.planner.alpha18','com.ruremont.planner.alpha19'),('0.18-alpha','0.19-alpha'),('RU REMONT 3D 0.18','RU REMONT 3D 0.19')]:
        b=replace_utf16(b,a,c)
    b=bytearray(b); pos=8; names=[]; changed=0
    while pos<len(b):
        typ,hs,size=struct.unpack_from('<HHI',b,pos);assert size>=hs>=8
        if typ==1:
            count=u32(b,pos+8);flags=u32(b,pos+16);start=u32(b,pos+20);assert not flags&256
            for i in range(count):
                off=pos+start+u32(b,pos+hs+4*i);n=u16(b,off);assert n<32768
                names.append(b[off+2:off+2+n*2].decode('utf-16le'))
        if typ==0x102:
            el=names[u32(b,pos+20)];offset,step,count=struct.unpack_from('<HHH',b,pos+24)
            if el=='manifest':
                for i in range(count):
                    off=pos+16+offset+i*step
                    if names[u32(b,off+4)]=='versionCode':
                        assert u32(b,off+16)==18
                        struct.pack_into('<I',b,off+16,19);changed+=1
        pos+=size
    assert changed==1;return bytes(b)
with zipfile.ZipFile(base) as src,zipfile.ZipFile(out,'w') as dst:
    for old in src.infolist():
        name=old.filename
        if name.startswith(('assets/','META-INF/')):continue
        data=pathlib.Path(app_dex).read_bytes() if name=='classes3.dex' else src.read(name)
        if name=='AndroidManifest.xml':data=manifest(data)
        if name=='resources.arsc':data=replace_utf16(data,'com.ruremont.planner.alpha18','com.ruremont.planner.alpha19')
        new=zipfile.ZipInfo(name,old.date_time);new.compress_type=old.compress_type;new.external_attr=old.external_attr
        if new.compress_type==zipfile.ZIP_STORED:
            align=16384 if name.endswith('.so') else 4
            padding=(-(dst.fp.tell()+30+len(name.encode())+4))%align
            new.extra=struct.pack('<HH',0xd935,padding)+bytes(padding)
        dst.writestr(new,data)
    for p in sorted(assets.iterdir()):
        if p.is_file():dst.write(p,'assets/'+p.name,compress_type=zipfile.ZIP_DEFLATED)
