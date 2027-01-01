import json, pathlib, hashlib, sys, time, re, unicodedata, numpy as np
import scipy.signal as sig
import soundfile as sf
import sherpa_onnx
from math import gcd
name=sys.argv[1]; model=pathlib.Path('models')/name
r=sherpa_onnx.OfflineRecognizer.from_whisper(encoder=str(model/'base-encoder.int8.onnx'),decoder=str(model/'base-decoder.int8.onnx'),tokens=str(model/'base-tokens.txt'),language="fa",task="transcribe",num_threads=2,provider="cpu",debug=False)
rows=json.load(open('research/fleurs-samples.json'))[::3]
def norm(s):
 s=unicodedata.normalize('NFKC',s).replace('ي','ی').replace('ى','ی').replace('ك','ک').replace('\u200c',' ').replace('\u200d',' ')
 s=''.join(c for c in s if unicodedata.category(c) not in ('Mn','Mc','Me'))
 return re.sub(r'\s+',' ',''.join(c if c.isalnum() else ' ' for c in s)).strip().lower()
def dist(a,b):
 last=list(range(len(b)+1))
 for i,x in enumerate(a,1):
  row=[i]
  for j,y in enumerate(b,1):row.append(min(last[j]+1,row[-1]+1,last[j-1]+(x!=y)))
  last=row
 return last[-1]
out=[]
for x in rows:
 p=pathlib.Path('research/fleurs')/x['file'];assert hashlib.sha256(p.read_bytes()).hexdigest()==x['sha256']
 a,sr=sf.read(p,dtype='float32');a=a.mean(axis=1) if a.ndim>1 else a
 if sr!=16000:g=gcd(sr,16000);a=sig.resample_poly(a,16000//g,sr//g).astype(np.float32)
 # No trimming or cherry-picking; full corpus samples. App has separate 8s voice-window cap.
 assert len(a)>0 and len(a)<=480000,(p,len(a))
 st=r.create_stream();st.set_option('max_tokens_per_second','16');st.accept_waveform(16000,a);
 start=time.monotonic();r.decode_stream(st);elapsed=time.monotonic()-start;t=st.result.text
 ref=norm(x['ref']);hyp=norm(t);ra=ref.split();ha=hyp.split()
 out.append({'file':x['file'],'ref':ref,'hyp':hyp,'seconds':len(a)/16000,'runtime_s':elapsed,'word_errors':dist(ra,ha),'words':len(ra),'char_errors':dist(ref.replace(' ',''),hyp.replace(' ','')),'chars':len(ref.replace(' ',''))})
 print(name,len(out),len(a)/16000,elapsed,flush=True)
p=pathlib.Path('research')/('asr-'+name+'-results.json');json.dump(out,p.open('w'),ensure_ascii=False,indent=2)
print('TOTAL',name,'NER',len(out),'WER',sum(x['word_errors'] for x in out)/sum(x['words'] for x in out),'CER',sum(x['char_errors'] for x in out)/sum(x['chars'] for x in out),'time',sum(x['runtime_s'] for x in out))
