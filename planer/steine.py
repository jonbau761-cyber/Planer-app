"""Erzeugt die Gesteine als nahtlose Kacheln und schreibt sie in index.html (Zeile "const STEIN=").
Aufruf: python3 planer/steine.py [vorschau.png]   Braucht numpy und Pillow."""
import base64,io,json,os,sys
import numpy as np
from concurrent.futures import ProcessPoolExecutor
from PIL import Image,ImageFilter
N=832
Y,X=np.mgrid[0:N,0:N]/N
def perlin(x,y,f,seed,fy=None):
    """Nahtloses Rauschen: Gitter f mal fy über die Kachel."""
    fy=fy or f;r=np.random.default_rng(seed);a=r.random((fy,f))*2*np.pi;gx,gy=np.cos(a),np.sin(a)
    u,v=x*f,y*fy;i,j=np.floor(u).astype(int),np.floor(v).astype(int);u,v=u-i,v-j
    s=lambda t:t*t*t*(t*(t*6-15)+10)
    def g(di,dj):return gx[(j+dj)%fy,(i+di)%f]*(u-di)+gy[(j+dj)%fy,(i+di)%f]*(v-dj)
    a=g(0,0)+s(u)*(g(1,0)-g(0,0));b=g(0,1)+s(u)*(g(1,1)-g(0,1));return a+s(v)*(b-a)
def fbm(x,y,f,seed,o=5,fy=None,p=.5):
    n=0;m=1
    for k in range(o): n=n+m*perlin(x,y,f*2**k,seed+k,(fy or f)*2**k);m*=p
    return n
def warp(st,f,seed,o=4): return X+st*fbm(X,Y,f,seed,o),Y+st*fbm(X,Y,f,seed+50,o)
def adern(x,y,f,seed,w,o=4,fy=None): return np.exp(-(np.abs(fbm(x,y,f,seed,o,fy,.48))/w)**1.1)
def c(h): return np.array([int(h[i:i+2],16) for i in(1,3,5)],float)
def mix(a,b,t): return a+(b-a)*np.clip(t,0,1)[...,None]
def flach(h): return np.ones((N,N,3))*c(h)
def korn(st,seed): return (np.random.default_rng(seed).random((N,N))-.5)[...,None]*st
def norm(n): return np.clip((n-n.min())/(n.max()-n.min()),0,1)
def zellen(f,seed,x=X,y=Y):
    """Abstand zur nächsten und zweitnächsten Zelle, dazu eine Zufallszahl je Zelle."""
    r=np.random.default_rng(seed);px,py,q=r.random((f,f)),r.random((f,f)),r.random((f,f));i,j=np.floor(x*f).astype(int),np.floor(y*f).astype(int);d=[];w=[]
    for dj in(-1,0,1):
        for di in(-1,0,1):
            a,b=(i+di)%f,(j+dj)%f;d.append(np.hypot(i+di+px[b,a]-x*f,j+dj+py[b,a]-y*f));w.append(q[b,a])
    d,w=np.array(d),np.array(w);k=d.argmin(0);z=np.take_along_axis(w,k[None],0)[0];d.sort(0);return d[0],d[1],z
def carrara():
    x,y=warp(.16,3,1);b=mix(flach('#f6f4f0'),c('#dcdad7'),norm(fbm(x,y,2,7))**1.5*.9);b=mix(b,c('#a9a8a9'),adern(x,y,2,20,.045)*.62*norm(fbm(X,Y,3,31))*1.4);return mix(b,c('#bdbbb9'),adern(x,y,4,40,.03)*.45)
def calacatta():
    x,y=warp(.2,2,101);b=mix(flach('#fbf8f2'),c('#efe6d6'),norm(fbm(x,y,2,107))*.9);b=mix(b,c('#b9a27c'),adern(x,y,2,120,.05)*.55);return mix(b,c('#8f8a86'),adern(x,y,3,140,.022)*.42*norm(fbm(X,Y,2,131)))
def travertin():
    x,y=X+.02*fbm(X,Y,4,3),Y+.05*fbm(X,Y,2,201);n=norm(fbm(x,y,2,207,5,14));b=mix(flach('#efe3cd'),c('#d3bd98'),n);b=mix(b,c('#c4a67a'),adern(x,y,2,220,.05,3,12)*.4);p=norm(fbm(x,y,14,230,3,60));return mix(b,c('#a98d63'),np.clip((p-.71)*7,0,1)*.7)
def rosa():
    x,y=warp(.2,3,301);b=mix(flach('#f7e2dc'),c('#e3b7ae'),norm(fbm(x,y,3,307)));b=mix(b,c('#fdf4ef'),np.clip(norm(fbm(x,y,4,317))*2-1,0,1)*.8);return mix(b,c('#a4665f'),adern(x,y,2,320,.035)*.42)
def jade():
    x,y=warp(.26,2,401);b=mix(flach('#dfeedd'),c('#a5cfae'),norm(fbm(x,y,2,407)));b=mix(b,c('#f3f9ee'),np.clip(norm(fbm(x,y,4,417))*2-1,0,1)*.9);return mix(b,c('#6fa583'),adern(x,y,3,420,.04)*.35)
def granit():
    b=flach('#dedbd7');d,_,z=zellen(104,501);b=mix(b,c('#f6f4f1'),(z>.55)*.8);b=mix(b,c('#c3bdb8'),(z<.22)*.75);d,_,z=zellen(150,502);b=mix(b,c('#8f8a87'),(z<.07)*np.clip(1.6-d*2.2,0,1)*.75);return mix(b,c('#d3b8a8'),(z>.94)*.5)+korn(8,5)
def schiefer():
    x,y=X+.05*fbm(X,Y,3,601),Y+.09*fbm(X,Y,2,603,4);n=fbm(x,y,2,607,6,9,.6);l=np.gradient(n,axis=0)*N;b=mix(flach('#2b3138'),c('#3a424b'),norm(n));b=b+np.clip(l*2.1,-13,15)[...,None];return mix(b,c('#5a4a3c'),np.clip(norm(fbm(x,y,3,630,4,5))*3-2.15,0,1)*.45)+korn(4,6)
def basalt():
    n=fbm(X,Y,5,701,6,None,.62);l=(np.gradient(n,axis=0)+np.gradient(n,axis=1))*N;b=mix(flach('#232323'),c('#323130'),norm(n))+np.clip(l*.85,-13,15)[...,None];d,_,z=zellen(46,702);p=(z<.3)*np.clip(1.15-d*3.2,0,1);return mix(b,c('#0f0f0f'),p*.8)+korn(7,7)
def obsidian():
    x,y=warp(.3,2,801,3);n=fbm(x,y,2,807,4,5);g=np.exp(-(np.abs(n-.06)/.10)**2);b=mix(flach('#0c0d10'),c('#2a2c36'),g*.95);b=mix(b,c('#3a3346'),np.exp(-(np.abs(fbm(x,y,2,817,3,4))/.05)**2)*.4);return b
def nero():
    x,y=warp(.18,3,901);b=mix(flach('#141414'),c('#232222'),norm(fbm(x,y,3,907)));v=adern(x,y,2,920,.018)*norm(fbm(X,Y,3,931))**1.2;return mix(mix(b,c('#d9d4cb'),v*.75),c('#8b867e'),adern(x,y,4,940,.012)*.3)
def lapis():
    x,y=warp(.18,3,1001);b=mix(flach('#14255c'),c('#1f3f8f'),norm(fbm(x,y,4,1007)));b=mix(b,c('#0c1740'),norm(fbm(x,y,3,1017))**2*.9);b=mix(b,c('#9fb1da'),adern(x,y,3,1020,.02)*.28);d,_,z=zellen(90,1002);m=np.clip(norm(fbm(X,Y,4,1030))*2.4-1.1,0,1);return mix(b,c('#e2b653'),(z<.11)*np.clip(1.15-d*2.6,0,1)*m)+korn(7,8)
def malachit():
    x,y=warp(.13,2,1101,3);n=fbm(x,y,2,1107,3)*16;w=.5+.5*np.sin(n*2*np.pi/2.1);w2=.5+.5*np.sin(n*2*np.pi/.75);b=mix(flach('#07382c'),c('#0f6149'),w);return mix(b,c('#1c8262'),w2*w*.4)+korn(4,9)
L=[('carrara','Carrara',0),('calacatta','Calacatta',0),('rosa','Rosa Marmor',0),('travertin','Travertin',0),('granit','Granit',0),('jade','Jade',0),
('schiefer','Schiefer',1),('nero','Nero',1),('basalt','Basalt',1),('obsidian','Obsidian',1),('lapis','Lapislazuli',1),('malachit','Malachit',1)]
def bild(e):
    k,n,d=e;a=np.clip(globals()[k](),0,255).astype('uint8');im=Image.fromarray(a);o=io.BytesIO();im.save(o,'WEBP',quality=46 if k in('granit','basalt','schiefer','lapis') else 84,method=6);return k,n,d,o.getvalue()
if __name__=='__main__':
    with ProcessPoolExecutor() as ex: r=list(ex.map(bild,L))
    aus={}
    for k,n,d,b in r:
        a=np.asarray(Image.open(io.BytesIO(b)).convert('RGB'),float)/255;m=a.reshape(-1,3).mean(0);h='#'+''.join('%02x'%round(v*255) for v in m);aus[k]=[n,d,h,'data:image/webp;base64,'+base64.b64encode(b).decode()];print(k,len(b)//1024,'KB',h)
    print('gesamt',sum(len(x[3]) for x in r)//1024,'KB')
    if len(sys.argv)>1:
        s=Image.new('RGB',(6*330,2*330))
        for i,(k,n,d,b) in enumerate(r): s.paste(Image.open(io.BytesIO(b)).convert('RGB').resize((560,560)).crop((0,0,326,326)),((i%6)*330,(i//6)*330))
        s.save(sys.argv[1])
    p=os.path.join(os.path.dirname(os.path.abspath(__file__)),'index.html');s=open(p,encoding='utf8').read();z='const STEIN='
    if s.count(z)==1:
        i=s.index(z);s=s[:i]+z+json.dumps(aus,ensure_ascii=False,separators=(',',':'))+s[s.index('\n',i):];open(p,'w',encoding='utf8').write(s);print('in index.html geschrieben')
