from synth import *
import struct
from scipy.fft import rfft
def feats(a):
 # 20 ms windows; spectral bands pooled over 512-point FFT and normalized per frame.
 a=np.pad(a.astype(float),(0,320))
 frames=np.lib.stride_tricks.sliding_window_view(a,320)[::160]
 spec=abs(rfft(frames*np.hanning(320),512))**2
 bins=[2,4,6,8,11,14,18,23,29,36,45,56,69,85,104,127,154,188,230]
 bands=np.stack([np.log1p(spec[:,l:r].mean(1)) for l,r in zip(bins,bins[1:])],axis=1)
 bands-=bands.mean(1)[:,None];bands/=np.maximum(1,np.linalg.norm(bands,axis=1))[:,None]
 energy=np.mean(frames**2,axis=1); active=np.where(energy>160**2)[0]
 return bands[active[0]:active[-1]+1:2]
out=Path(__file__).resolve().parents[3]/'assets/jarvis-voice/chamada-pt.bin'
with out.open('wb') as f:
 variants=[('pt-br',150,43),('pt-br+f2',175,53),('pt-br+m3',165,46),('pt-br+f4',155,60),('pt-br',185,53),('pt-br+m2',147,56)]
 templates=[feats(speech(w,v,s,p)) for w in ('E aí Járvis','E aí Djárvis') for v,s,p in variants]
 for w in ('E aí Járvis', 'E aí Djárvis', 'E aí Jarvis'):
  for v,s,p in variants[::2]+[variants[1]]:
   a=speech(w+' me diga as horas',v,s,p)
   boundary=next(ms for pos,ms in events if pos>len(w))
   templates.append(feats(a[:int(boundary*16)]))
 f.write(struct.pack('>i',len(templates)))
 for x in templates:
  f.write(struct.pack('>i',len(x)));f.write(x.astype('>f4').tobytes())
print('templates',[(len(t)) for t in templates])
