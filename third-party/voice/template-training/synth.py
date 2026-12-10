from ctypes import *
from pathlib import Path
import numpy as np,sys
from scipy.signal import resample_poly
import espeakng_loader
base=Path(espeakng_loader.__file__).resolve().parent
lib=CDLL(str(base/'libespeak-ng.so'))
rate=lib.espeak_Initialize(2,0,str(base).encode(),0)
class E(Structure):
 _fields_=[("type",c_int),("id",c_uint),("pos",c_int),("length",c_int),("ms",c_int),("sample",c_int),("userdata",c_void_p),("extra",c_uint64)]
events=[]
cb=CFUNCTYPE(c_int,POINTER(c_short),c_int,c_void_p); samples=[]
@cb
def sink(w,n,_):
 ev=cast(_,POINTER(E));i=0
 while ev and ev[i].type:
  if ev[i].type==1:events.append((ev[i].pos,ev[i].ms))
  i+=1
 if w and n:samples.append(np.ctypeslib.as_array(w,shape=(n,)).copy())
 return 0
lib.espeak_SetSynthCallback(sink)
def speech(s,voice='pt-br',speed=155,pitch=49):
 samples.clear();events.clear()
 assert lib.espeak_SetVoiceByName(voice.encode())==0
 lib.espeak_SetParameter(1,speed,0);lib.espeak_SetParameter(3,pitch,0)
 b=s.encode();lib.espeak_Synth(b,len(b)+1,0,1,0,1,None,None);lib.espeak_Synchronize()
 return resample_poly(np.concatenate(samples).astype(float),16000,rate).clip(-32768,32767).astype('<i2')
