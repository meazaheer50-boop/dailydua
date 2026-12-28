import numpy as np,soundfile as sf,subprocess
SR=48000;P=0.0;N=0.0;DUR=69.2+N+.5+P
v,_=sf.read('audio/voice.wav',dtype='float32')
off=lambda x:.6 if x<1.55 else 1.5 if x<3.3 else 1.5+N if x<16.5 else 1.5+N+P if x<32.5 else 1.75+N+P if x<41.65 else 3.25+N+P if x<43.7 else 3.55+N+P if x<58.4 else 4.15+N+P
f=lambda x:x+off(x)
out=np.zeros(int(DUR*SR),np.float32);b=[0,1.55,3.3,16.5,32.5,41.65,43.7,58.4,len(v)/SR]
new,_=sf.read('audio/n1.wav',dtype='float32')
def put(a,c,at):
    x=new[int(a*SR):int(c*SR)]*.89;n=int(.02*SR);x[:n]*=np.linspace(0,1,n);x[-n:]*=np.linspace(1,0,n);p=int(at*SR);out[p:p+len(x)]+=x
for a,c in zip(b,b[1:]):
    if a in (1.55,58.4): continue  # the lines with the old name
    x=v[int(a*SR):int(c*SR)].copy();n=int(.012*SR);x[:n]*=np.linspace(0,1,n);x[-n:]*=np.linspace(1,0,n);p=int(round((a+off(a))*SR));out[p:p+len(x)]+=x[:len(out)-p]
put(0,1.62,f(1.57));put(9.12,13.2,f(58.56))
if P: put(5.05,8.5,f(16.35)+.55)
sf.write('audio/v_t.wav',out,SR)
subprocess.run('ffmpeg -v error -y -i audio/v_t.wav -af "highpass=f=70,loudnorm=I=-16:TP=-2:LRA=7" -ar 48000 -ac 1 audio/v_n.wav',shell=True,check=True)
V,_=sf.read('audio/v_n.wav',dtype='float32');V=np.pad(V,(0,max(0,len(out)-len(V))))[:len(out)]
s,_=sf.read('/home/claude/4thweb/video/intro/sfx_n.wav',dtype='float32');s=s.mean(1)
def grab(t,pre,post):
    x=s[int((t-pre)*SR):int((t+post)*SR)].copy();n=int(.01*SR);m=int(min(.08,post/2)*SR);x[:n]*=np.linspace(0,1,n);x[-m:]*=np.linspace(1,0,m);return x/np.abs(x).max(),int(np.argmax(np.abs(x)))
B={'tap':grab(21.45,.08,.3),'pop':grab(15.05,.25,.55),'glide':grab(8.65,.4,.7),'cloth':grab(3.62,.3,.5),'tick':grab(18.8,.03,.1),'swell':grab(35.7,1.0,.5)}
C=[('glide',f(7.25),-24),('tap',f(13.17),-20),('pop',f(13.35),-25),('tap',f(16.45),-21),('tap',f(16.68)+.32,-21),('tap',f(18.02),-18),('tap',f(34.45)+.42,-21)]
C+=[('cloth',f(22.75),-23),('cloth',f(23.65),-23),('tap',f(25.28),-21),('tap',f(25.78),-21)]
C+=[('tap',f(27.85)+i*.27,-22) for i in range(5)]+[('tick',f(27.85)+i*.27,-26) for i in range(5,9)]+[('tick',f(x),-22) for x in (30.95,31.3,31.65)]
C+=[('swell',f(32.62),-20),('pop',f(33.6),-20)]
C+=[('tap',f(x),-22) for x in (35.65,36.0,36.35,36.7,37.55,37.95,38.3)]
C+=[('pop',f(38.62),-20),('glide',f(40.6),-20)]+[('tick',f(41.0)+i*(f(41.7)-f(41.0))/4,-24) for i in (1,2,3)]
C+=[('tap',f(41.93),-21),('glide',f(42.1),-22),('tap',f(42.95),-21),('glide',f(43.15),-22),('tap',f(44.12),-21),('pop',f(44.3),-24),('tap',f(45.5),-22),('tap',f(46.05),-22),('tap',f(47.1),-22),('tap',f(47.95),-21),('pop',f(48.1),-23)]
C+=[('tap',f(x),-21) for x in (49.5,50.6,51.75)]+[('glide',f(x),-25) for x in (54.15,55.05,56.2)]+[('swell',f(58.45),-21),('pop',f(58.6),-21)]
pr=f(16.68)-P
if P: C+=[('cloth',pr+.62,-23),('pop',pr+.85,-23)]+[('tick',f(16.35)+1.2+i*.2,-25) for i in range(5)]
S=np.zeros_like(V)
for n,t,g in C:
    x,pk=B[n];p=int(t*SR)-pk;a=max(0,p);e=min(len(S),p+len(x));S[a:e]+=x[a-p:e-p]*10**(g/20)
M=V+S;pk=np.abs(M).max();print('peak',pk,'sfx',np.abs(S).max());M*=min(1,.89/pk)
sf.write('audio/mix.wav',np.stack([M,M],1),SR)
