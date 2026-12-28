"""Dựng app/src/main/res/raw/basemap.bin. Không cần chạy khi build app.

Cách dùng: pip install shapely; đặt các tệp GeoJSON của Natural Earth (github.com/nvkelso/natural-earth-vector,
thư mục geojson) cạnh tệp này, xuất gói npm all-the-cities ra npm/cities.json với các cột
[tên, nước, mã tỉnh, loại, dân số, kinh độ, vĩ độ], tạo thư mục out rồi chạy python3 build_basemap.py.
"""
import json,math,struct,gzip,re,sys
from shapely.geometry import shape,box,LineString,MultiLineString,Polygon,mapping
from shapely.ops import unary_union,linemerge
from shapely import make_valid,set_precision
import shapely
Q=1<<22; G=64            # lượng tử toạ độ; lưới ô zoom 6
R1=None
W=box(-180,-60,180,83)
def load(n): return json.load(open(n+'.geojson'))['features']
def merc(x,y):
    s=math.sin(math.radians(y)); return (x+180)/360, .5-math.log((1+s)/(1-s))/(4*math.pi)
def q(p):
    x,y=merc(p[0],p[1]); return min(Q,max(0,round(x*Q))),min(Q,max(0,round(y*Q)))
def lat(yt): return math.degrees(math.atan(math.sinh(math.pi*(1-2*yt))))
R1=box(84.375,lat(35/G),129.375,lat(25/G))  # vùng chi tiết, mép trùng lưới ô
class B:
    def __init__(s): s.b=bytearray()
    def u8(s,v): s.b.append(v)
    def v(s,n):
        while n>127: s.b.append(n&127|128); n>>=7
        s.b.append(n)
    def z(s,n): s.v((n<<1)^(n>>63) if n<0 else n<<1)
    def i32(s,v): s.b+=struct.pack('>i',v)
def pts(b,ps):
    b.v(len(ps)); px=py=0
    for i,(x,y) in enumerate(ps):
        b.z(x-px); b.z(y-py); px,py=x,y
def dedupe(ps):
    o=[]
    for p in ps:
        if not o or o[-1]!=p: o.append(p)
    return o
cells={}
def cell(i,j): return cells.setdefault((i,j),{'land':[],'lake':[],'line':[]})
def cbox(i,j): return box(i/G*360-180,lat((j+1)/G),(i+1)/G*360-180,lat(j/G))
def rng(bounds):
    x0,y0=merc(bounds[0],min(84,bounds[3])); x1,y1=merc(bounds[2],max(-84,bounds[1]))
    e=1e-9
    return range(max(0,int((x0-e)*G)),min(G-1,int((x1+e)*G))+1),range(max(0,int((y0-e)*G)),min(G-1,int((y1+e)*G))+1)
def simp(g,fine,coarse):
    """Chi tiết ở Đông Nam Á, thô hơn ở nơi khác."""
    return g.simplify(fine if g.intersects(R1) else coarse,preserve_topology=True)
stat={}
def put_poly(g,kind,rank=0):
    g=make_valid(g)
    for i in rng(g.bounds)[0]:
        for j in rng(g.bounds)[1]:
            c=g.intersection(cbox(i,j))
            if c.is_empty: continue
            for p in getattr(c,'geoms',[c]):
                if p.geom_type!='Polygon': continue
                for r in [p.exterior,*p.interiors]:
                    ps=dedupe([q(a) for a in r.coords][:-1])
                    if len(ps)>=3: cell(i,j)[kind].append((rank,ps)); stat[kind]=stat.get(kind,0)+len(ps)
def put_line(g,typ,rank):
    if g.is_empty: return
    for i in rng(g.bounds)[0]:
        for j in rng(g.bounds)[1]:
            c=g.intersection(cbox(i,j))
            if c.is_empty: continue
            for l in getattr(c,'geoms',[c]):
                if l.geom_type!='LineString': continue
                ps=dedupe([q(a) for a in l.coords])
                if len(ps)>=2: cell(i,j)['line'].append((typ,rank,ps)); stat[typ]=stat.get(typ,0)+len(ps)
FINE,COARSE=.0012,.012
# đất liền: cắt theo ô trước rồi mới đơn giản hoá từng khối thì mép ô bị lệch, nên đơn giản hoá cả khối trước
for n in ('ne_10m_land','ne_10m_minor_islands'):
    for f in load(n):
        g=shape(f['geometry']); 
        for p in getattr(g,'geoms',[g]):
            p=p.intersection(W) if not W.contains(p) else p
            if p.is_empty: continue
            big=p.area>100
            if big and p.intersects(R1):
                inn=make_valid(p.intersection(R1)).simplify(FINE); out=make_valid(p.difference(R1)).simplify(COARSE)
                put_poly(inn,'land'); put_poly(out,'land')
            else: put_poly(simp(p,FINE,COARSE),'land')
print('land',stat)
for f in load('ne_10m_lakes'):
    pr=f['properties']; g=shape(f['geometry']); r=pr.get('scalerank') or 0
    if not g.intersects(R1) and r>4: continue
    put_poly(simp(g,.0012,.012),'lake')
RIVER,BORDER,PROV,ROAD=0,1,2,3
for f in load('ne_10m_rivers_lake_centerlines'):
    g=shape(f['geometry']) if f['geometry'] else None
    if g is None: continue
    r=int(f['properties']['scalerank']); 
    if not g.intersects(R1) and r>6: continue
    put_line(simp(g,.002,.015),RIVER,r)
for f in load('ne_10m_admin_0_boundary_lines_land'):
    g=shape(f['geometry']); put_line(simp(g,.0015,.012),BORDER,0)
adm=load('ne_10m_admin_1_states_provinces')
merge={'Tuyên Quang':['03','07'],'Lào Cai':['06','02'],'Thái Nguyên':['53','69'],'Phú Thọ':['70','14','68'],'Bắc Ninh':['54','56'],'Hưng Yên':['20','66'],'Hải Phòng':['61','HP'],'Ninh Bình':['63','67','18'],'Quảng Trị':['24','25'],'Đà Nẵng':['27','DN'],'Quảng Ngãi':['28','29'],'Gia Lai':['31','30'],'Khánh Hòa':['36','34'],'Lâm Đồng':['72','40','35'],'Đắk Lắk':['32','33'],'TP. Hồ Chí Minh':['43','57','SG'],'Đồng Nai':['58','39'],'Tây Ninh':['41','37'],'Cần Thơ':['52','73','CT'],'Vĩnh Long':['50','51','49'],'Đồng Tháp':['46','45'],'Cà Mau':['55','59'],'An Giang':['47','44']}
vn={f['properties']['iso_3166_2'][3:]:make_valid(shape(f['geometry'])) for f in adm if f['properties'].get('adm0_a3')=='VNM'}
used={c for v in merge.values() for c in v}; assert used<=set(vn),used-set(vn)
prov=[unary_union([vn[c] for c in v]) for v in merge.values()]+[g for c,g in vn.items() if c not in used]
print('tỉnh thành',len(prov)); assert len(prov)==34
for a in range(34):
    for b in range(a+1,34):
        if prov[a].intersects(prov[b]):
            l=prov[a].boundary.intersection(prov[b].boundary)
            ls=[x for x in getattr(l,'geoms',[l]) if x.geom_type=='LineString']
            if ls: 
                m=linemerge(MultiLineString(ls)) if len(ls)>1 else ls[0]
                put_line(m.simplify(.0015),PROV,0)
for f in load('ne_10m_admin_1_states_provinces_lines'):
    p=f['properties']
    if p.get('ADM0_A3',p.get('adm0_a3'))=='VNM' or not f['geometry']: continue
    r=int(p.get('SCALERANK',p.get('scalerank',5)) or 5); g=shape(f['geometry'])
    if g.intersects(R1): put_line(g.simplify(.003),PROV,1)
    elif r<=4: put_line(g.simplify(.02),PROV,1)
VNB=box(100,7,111,24.5)
for f in load('ne_10m_roads'):
    if not f['geometry']: continue
    g=shape(f['geometry']); r=int(f['properties']['scalerank'])
    if g.intersects(VNB) and r<=9: put_line(g.simplify(.0015),ROAD,r)
    elif g.intersects(R1) and r<=6: put_line(g.simplify(.004),ROAD,r+1)
print(stat)
# --- nhãn ---
places=[]  # (x,y,minzoom*10,kind,name) kind 0 thủ đô 1 thành phố 2 thị trấn 3 nước 4 biển 5 đảo
FIX={'Ho Chi Minh City':'TP. Hồ Chí Minh','Hanoi':'Hà Nội','Haiphong':'Hải Phòng','Da Nang':'Đà Nẵng','Qui Nhon':'Quy Nhơn','Cẩm Phả Mines':'Cẩm Phả','Cho Dok':'Châu Đốc','Dien Bien Phu':'Điện Biên Phủ','Kwang Binh':'Đồng Hới','Don Luan':'Đồng Xoài','Đưc Trọng':'Đức Trọng','Sa Dec':'Sa Đéc','Cai Doi Vam':'Cái Đôi Vàm','Gia Ray':'Gia Ray','Trai Ngau':None,'Oui Dat':None,'Lien De':None,'Ngoc Hon Doc':None,'Doug An':None,'Pho Duc':'Đức Phổ','Tram de Dak Mil':'Đắk Mil','Anh Son':'Anh Sơn','Quang Nam':None,'Giemdiem':'Diêm Điền','Phuoc Tho':None,'Uyen Hung':'Tân Uyên','Thanh Ba':'Thanh Ba','Neo':None,'Bo':None,'Me':None,'Yên Vinh':None,'Cung Kiệm':None,'Lao Chải':None,'Phú Khương':None,'Khe Tre':None,'Si Ma Cai':'Si Ma Cai','Phan Rang-Tháp Chàm':'Phan Rang','Tĩnh Gia':'Nghi Sơn','Khe Sanh':'Khe Sanh','A Yun Pa':'Ayun Pa','Ia Kha':'Ia Grai','Ea Kar':'Ea Kar','La Hai':'La Hai','Côn Sơn':None,'Dương Đông':'Phú Quốc'}
five={'Đà Nẵng':5,'Hải Phòng':5.4,'Cần Thơ':5.2,'Huế':5.6,'Nha Trang':5.8,'Vinh':5.8}
seven={'Sa Pa','Phú Quốc','Hội An','Móng Cái','Cam Ranh','Vũng Tàu','Bảo Lộc','Cẩm Phả','Uông Bí','Hà Tiên','Châu Đốc','Mộc Châu','Khe Sanh','Nghi Sơn','Tân Uyên','Sơn Tây','Cát Bà'}
cs=json.load(open('npm/cities.json')); seen=set()
for n,c,ac,fc,pop,x,y in cs:
    if c!='VN' or fc=='PPLX': continue
    n=n.replace('Ð','Đ')
    if n in FIX: n=FIX[n]
    if not n or n.startswith('Quận '): continue
    if n=='TP. Hồ Chí Minh': x,y=106.70,10.776
    if n=='Hà Nội': x,y=105.854,21.028
    n=re.sub(r'^(Thị Trấn|Thị Xã|Thành Phố|Ấp) ','',n)
    if (n,round(x,1),round(y,1)) in seen: continue
    seen.add((n,round(x,1),round(y,1)))
    z=0 if n in('Hà Nội','TP. Hồ Chí Minh') else five.get(n) or (6.3 if fc=='PPLA' and pop>=90000 else 6.7 if fc=='PPLA' else 7.2 if n in seven or pop>=60000 else 8.2 if fc=='PPLA2' else 8.6)
    places.append((x,y,z,0 if n=='Hà Nội' else 1 if z<7 else 2,n))
for f in load('ne_10m_populated_places'):
    p=f['properties']; x,y=f['geometry']['coordinates'][:2]
    if p['ADM0_A3']=='VNM' or not -60<y<83: continue
    z=float(p.get('MIN_ZOOM') or 7); 
    if z>7.1 and not R1.contains(shape(f['geometry'])): continue
    n=(p.get('NAME_VI') or p['NAME']).strip(); n=re.sub(r'^(Thành phố|thành phố) ','',n)
    if len(n)>24: n=p['NAME']
    cap=p['FEATURECLA']=='Admin-0 capital'
    places.append((x,y,min(z,9.5)+.4,0 if cap else 1 if z<6 else 2,n))
for f in load('ne_50m_admin_0_countries'):
    p=f['properties']; n=p.get('NAME_VI') or p['NAME']
    n={'Cộng hòa Nhân dân Trung Hoa':'Trung Quốc','Hoa Kỳ':'Hoa Kỳ'}.get(n,n)
    if p['ADM0_A3']=='ATA': continue
    places.append((p['LABEL_X'],p['LABEL_Y'],max(0,float(p['MIN_LABEL'])-1),3,n))
for x,y,z,n in [(112.3,13.6,3.5,'Biển Đông'),(107.6,19.75,6,'Vịnh Bắc Bộ'),(101.6,9.6,5,'Vịnh Thái Lan')]: places.append((x,y,z,4,n))
for x,y,z,n in [(111.9,16.45,5,'QĐ. Hoàng Sa'),(114.2,9.6,5,'QĐ. Trường Sa'),(106.6,8.69,6.8,'Côn Đảo'),(109.12,15.38,7.4,'Lý Sơn'),(108.94,10.53,7,'Phú Quý'),(107.73,20.13,7,'Bạch Long Vĩ'),(107.34,17.16,7.4,'Cồn Cỏ'),(107.42,20.98,7.8,'Vân Đồn')]: places.append((x,y,z,5,n))
places.sort(key=lambda t:(t[2],t[4]))
json.dump(places,open('out/places.json','w'),ensure_ascii=False)
# --- ghi tệp ---
h=B(); h.b+=b'SMAP'; h.u8(1); h.i32(Q)
bodies=[]
for k in sorted(cells):
    c=cells[k]; b=B()
    for kind in('land','lake'):
        b.v(len(c[kind])); [pts(b,ps) for _,ps in c[kind]]
    b.v(len(c['line']))
    for t,r,ps in c['line']: b.u8(t<<4|min(15,r)); pts(b,ps)
    bodies.append((k,bytes(b.b)))
h.i32(len(bodies))
for (i,j),b in bodies: h.u8(i); h.u8(j); h.i32(len(b))
for _,b in bodies: h.b+=b
h.i32(len(places))
for x,y,z,k,n in places:
    a,b=q((x,y)); h.i32(a); h.i32(b); h.u8(round(z*10)); h.u8(k); e=n.encode(); h.v(len(e)); h.b+=e
raw=bytes(h.b); gz=gzip.compress(raw,9,mtime=0); open('out/basemap.bin','wb').write(gz)
print(stat,'cells',len(cells),'places',len(places),'raw',len(raw)//1024,'KB gz',len(gz)//1024,'KB')
