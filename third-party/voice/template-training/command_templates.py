from pt_features import feats, speech, Path,struct
from synth import events
for name,variants in [('whatsapp', ['abre o WhatsApp','abre o uátizápi','abrir o uátizápi','abre o uótsáp','abre o zap','abrir WhatsApp']),('youtube',['abre o YouTube','abrir o YouTube','abre o iutube'])]:
 templates=[feats(speech(w,v,s,p)) for w in variants for v,s,p in [('pt-br',160,47),('pt-br+f2',172,54)]]
 with (Path(__file__).resolve().parents[3]/'assets/jarvis-voice'/(name+'.bin')).open('wb') as f:
  f.write(struct.pack('>i',len(templates)))
  for x in templates:f.write(struct.pack('>i',len(x)));f.write(x.astype('>f4').tobytes())
