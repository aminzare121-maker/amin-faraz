"""Actual CPU model inference using upstream example speech, not owner/phone acceptance."""
import sys, wave, numpy as np, sherpa_onnx, pathlib, json, time
d=pathlib.Path(sys.argv[1]); w=d/'sherpa-onnx-whisper-tiny'
with wave.open(str(w/'test_wavs/0.wav'),'rb') as f:
 assert f.getsampwidth()==2 and f.getnchannels()==1
 sr=f.getframerate();x=np.frombuffer(f.readframes(f.getnframes()),dtype='<i2').astype('float32')/32768
assert sr==16000 and len(x)>sr
t=time.time(); c=sherpa_onnx.SpeakerEmbeddingExtractorConfig(model=str(d/'speaker.onnx'),num_threads=2,debug=False,provider='cpu')
e=sherpa_onnx.SpeakerEmbeddingExtractor(c); s=e.create_stream();s.accept_waveform(sr,x);s.input_finished();assert e.is_ready(s)
v=np.array(e.compute(s));assert len(v)>10 and np.isfinite(v).all() and np.linalg.norm(v)>0
st=time.time()-t;t=time.time()
r=sherpa_onnx.OfflineRecognizer.from_whisper(encoder=str(w/'tiny-encoder.int8.onnx'),decoder=str(w/'tiny-decoder.int8.onnx'),tokens=str(w/'tiny-tokens.txt'),language='fa',task='transcribe',num_threads=2,provider='cpu',tail_paddings=1000)
s=r.create_stream();s.accept_waveform(sr,x);r.decode_stream(s);res=s.result.text
assert isinstance(res,str)
print(json.dumps({'speaker_dim':len(v),'speaker_finite':True,'speaker_seconds':round(st,3),'asr_inference':True,'asr_text_length':len(res),'asr_seconds':round(time.time()-t,3),'sample':'upstream example speech; not Persian/owner/device accuracy proof'}))
