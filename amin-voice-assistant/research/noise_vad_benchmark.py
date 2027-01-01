import json, numpy as np, soundfile as sf, pathlib, scipy.signal as sig, sherpa_onnx
from math import gcd
rng=np.random.default_rng(1701);SR=16000
def load(p):
 x,s=sf.read(p,dtype='float32')
 if x.ndim>1:x=x.mean(axis=1)
 if s!=SR:g=gcd(s,SR);x=sig.resample_poly(x,SR//g,s//g)
 return x.astype('float32')
def rms(x):return np.sqrt(np.mean(np.float64(x)**2)+1e-10)
def level(x,r):return np.clip(x/rms(x)*r,-.95,.95).astype('float32')
def fan(seed):
 r=np.random.default_rng(seed);t=np.arange(SR*7)/SR
 carrier=sum((1/j)*np.sin(2*np.pi*(50 if seed%2==0 else 60)*j*t+r.uniform(0,6)) for j in range(1,7))
 blower=sig.sosfilt(sig.butter(2,800,fs=SR,output='sos'),r.normal(size=len(t)))
 return level((.65*carrier+.35*blower)*(1+.08*np.sin(2*np.pi*.4*t)),.12)
def crinkle(seed):
 r=np.random.default_rng(seed);n=SR*7;y=np.zeros(n)
 for j in range(35):
  start=int(r.integers(0,n-1500));length=int(r.integers(100,1500))
  burst=sig.sosfilt(sig.butter(2,[900,6000],btype='bandpass',fs=SR,output='sos'),r.normal(size=length))*np.exp(-np.linspace(0,5,length))
  y[start:start+length]+=burst*r.uniform(.5,1.5)
 return level(y,.06)
cases=[]
for i,r in enumerate(json.load(open('research/noise-fixtures.json'))):
 p=pathlib.Path('research/noise')/r['filename'];a=load(p);cases.append((f"esc50-{r['category']}-{i}",False,i%2,level(a,.10)))
for i in range(12):
 cases.append((f'fan-{i}',False,i%2,fan(100+i)))
 cases.append((f'plastic-synthetic-{i}',False,i%2,crinkle(200+i)))
for i in range(8):
 cases.append((f'silence-or-hum-{i}',False,i%2,np.zeros(SR*5,dtype='float32') if i<4 else level(np.sin(2*np.pi*(40+i*10)*np.arange(SR*5)/SR),.06)))
rows=json.load(open('research/fleurs-samples.json'))
for i,r in enumerate(rows):
 a=load(pathlib.Path('research/fleurs')/r['file'])[:SR*5];a=level(a,.05)
 for j,snr in enumerate([None,10,0]):
  z=a.copy()
  if snr is not None:
   noise=(fan(100+i) if i%2==0 else crinkle(200+i))[:len(a)]
   z=np.clip(z+level(noise,rms(z)/10**(snr/20)),-.95,.95)
  # Real read speech excerpt, clean, plus synthetic mixtures not a claim about owner's mic.
  cases.append((f'speech-{i}-snr{snr}',True,i%2,np.concatenate([np.zeros(3200,np.float32),z,np.zeros(12800,np.float32)])))
def valid_segments(a,vad):
 vad.reset();found=[]
 for j in range(0,len(a),320):
  f=a[j:j+320].astype('float32')
  if len(f)<320:f=np.pad(f,(0,320-len(f)))
  vad.accept_waveform(f)
  while not vad.empty():
   s=vad.front;found.append(len(s.samples));vad.pop()
 # Add end silence in exactly the way physical silence frames normally close a command.
 for j in range(32):
  vad.accept_waveform(np.zeros(320,np.float32))
  while not vad.empty():
   s=vad.front;found.append(len(s.samples));vad.pop()
 return any(4800<=n<128000 for n in found),found
configs=[]
for threshold in [.5,.6,.7,.8]:
 cfg=sherpa_onnx.VadModelConfig();cfg.silero_vad.model='models/vad/silero_vad.onnx';cfg.silero_vad.threshold=threshold;cfg.silero_vad.min_speech_duration=.32;cfg.silero_vad.min_silence_duration=.60;cfg.silero_vad.max_speech_duration=8;cfg.silero_vad.window_size=512;cfg.num_threads=1
 v=sherpa_onnx.VoiceActivityDetector(cfg,buffer_size_in_seconds=12)
 results=[]
 for name,truth,split,a in cases:
  accept,segments=valid_segments(a,v)
  # Old RMS gate considers any loud noise a speech candidate.
  old=bool(np.any(np.sqrt(np.mean(a[:len(a)//320*320].reshape(-1,320)**2,axis=1))>=.012))
  results.append(dict(name=name,truth=truth,split=split,accept=accept,old_energy=old,segments=segments))
 def scores(split):
  rows=[r for r in results if r['split']==split];pos=sum(r['truth'] for r in rows);neg=len(rows)-pos
  tp=sum(r['truth'] and r['accept'] for r in rows);fp=sum(not r['truth'] and r['accept'] for r in rows);old=sum(not r['truth'] and r['old_energy'] for r in rows)
  return dict(tp=tp,pos=pos,fp=fp,neg=neg,old_energy_candidates=old)
 c=dict(threshold=threshold,calibration=scores(0),heldout=scores(1),results=results);configs.append(c);print(threshold,c['calibration'],c['heldout'],flush=True)
# Predeclared selector: fewest calibration false positives, then most speech retained, lowest threshold tie.
selected=min(configs,key=lambda c:(c['calibration']['fp'],-c['calibration']['tp'],c['threshold']))
json.dump({'selected_threshold':selected['threshold'],'selected_calibration':selected['calibration'],'selected_heldout':selected['heldout'],'all':configs},open('research/noise-vad-results.json','w'),indent=2)
print('SELECTED',selected['threshold'],selected['calibration'],selected['heldout'])
