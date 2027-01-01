import json,re,unicodedata,pathlib,math,numpy as np
from tokenizers import Tokenizer
import onnxruntime as ort
root=pathlib.Path('.')
md=root/'models/semantic'; assets=root/'src/app/src/main/assets/semantic';assets.mkdir(parents=True,exist_ok=True)
data=json.load(open(root/'research/intent_examples.json'))
j=json.load(open(md/'tokenizer.json'));vocab=j['model']['vocab']
# Preserve exact original IDs and scores, pruning only tokens containing characters outside the supported alphabet.
allowed=lambda p: all((32<=ord(c)<127 or 0x600<=ord(c)<=0x6ff or 0x750<=ord(c)<=0x77f or 0x8a0<=ord(c)<=0x8ff or c in '▁«»،؛؟–—…') for c in p)
with (assets/'vocab.tsv').open('w',encoding='utf-8') as w:
 for i,(piece,score) in enumerate(vocab):
  if i>=4 and allowed(piece) and not any(c in piece for c in '\r\n\t'):
   w.write(f'{piece}\t{i}\t{score:.9g}\n')
tok=Tokenizer.from_file(str(md/'tokenizer.json'))
sopt=ort.SessionOptions();sopt.intra_op_num_threads=2;sopt.inter_op_num_threads=1
sess=ort.InferenceSession(str(md/'model_qint8_arm64.onnx'),sess_options=sopt,providers=['CPUExecutionProvider'])
def norm(t):
 t=unicodedata.normalize('NFKC',t).replace('ي','ی').replace('ى','ی').replace('ك','ک').replace('\u200c',' ').replace('\u200d',' ')
 t=''.join(str(unicodedata.digit(c)) if c.isdecimal() else c for c in t)
 return re.sub(r'[؟?!،.]+$','',re.sub(r'\s+',' ',t.strip()).lower()).strip()
def encode(texts):
 xs=[tok.encode(norm(t)).ids for t in texts];m=max(len(a) for a in xs)
 ids=np.array([a+[1]*(m-len(a)) for a in xs],dtype=np.int64);mask=np.array([[1]*len(a)+[0]*(m-len(a)) for a in xs],dtype=np.int64)
 hidden=sess.run(None,{'input_ids':ids,'attention_mask':mask,'token_type_ids':np.zeros_like(ids)})[0]
 em=(hidden*mask[:,:,None]).sum(axis=1)/mask.sum(axis=1)[:,None];em/=np.linalg.norm(em,axis=1)[:,None];return em
rows=[];labels=[]
for d in data:
 em=encode(d['examples'])
 for v in em: rows.append(v);labels.append((d['id'],d['canonical']))
bank=np.array(rows)
with (assets/'bank.tsv').open('w',encoding='utf-8') as f:
 for (id,canonical),v in zip(labels,bank):
  f.write(id+'\t'+canonical+'\t'+','.join(f'{x:.8f}' for x in v)+'\n')
def ranking(v):
 scores=bank@v;best={}
 for (id,_),score in zip(labels,scores):best[id]=max(best.get(id,-1),float(score))
 return sorted(best.items(),key=lambda t:-t[1])
results=[]
for d in data:
 for t,v in zip(d['test'],encode(d['test'])):
  rank=ranking(v);results.append({'text':t,'truth':d['id'],'rank':rank[:3],'top1':rank[0][0]==d['id'],'top3':any(r[0]==d['id'] for r in rank[:3])})
negatives=['امروز هوا چطوره','این گوشی مدل سامسونگ است','میخوام پول انتقال بدم','امین گوشی را باز کن','چراغ قوه را روشن نکن','من گفتم صدا کم نیست','سلام خوبی','برای خرید طلا چه قیمتی مناسبه','من نمیدونم شماره کارت چی بود','پیام برای علی بنویس','گوشی رو خاموش کن','چرا این برنامه صدا نداره','به حرف من گوش بده','کل فایلهای گوشی رو پاک کن']
negative_rows=[{'text':t,'rank':ranking(v)[:3]} for t,v in zip(negatives,encode(negatives))]
print('Semantic test',sum(r['top1'] for r in results),'/',len(results),'top3',sum(r['top3'] for r in results),'/',len(results))
print('Negatives (never execute semantic suggestion directly)',[(r['text'],r['rank'][0]) for r in negative_rows])
json.dump({'results':results,'negative_rows':negative_rows,'model':'paraphrase-multilingual-MiniLM-L12-v2 qint8 arm64','prototype_count':len(bank),'heldout':len(results)},open(root/'research/semantic-results.json','w'),ensure_ascii=False,indent=2)
# Export reference tokenizer vectors for Java equivalence.
tests=[s for d in data for s in d['examples']+d['test']]+negatives+['لطفاً ChatGPT رو باز کن','گوشی‌ام ۸۰٪ شارژ دارد','شارژ گوشی چند درصده؟','  برقِ   گوشی  ','كیفیت صدا']
with open(root/'research/semantic-tokenizer-fixtures.tsv','w',encoding='utf-8') as f:
 for t in tests:
  t=norm(t);f.write(t+'\t'+','.join(map(str,tok.encode(t).ids))+'\n')
with open(root/'research/semantic-rank-fixtures.tsv','w',encoding='utf-8') as f:
 for d in data:
  for t,v in zip(d['test'],encode(d['test'])):
   f.write(norm(t)+'\t'+d['id']+'\t'+','.join(f'{x:.8f}' for x in v)+'\n')
 for t,v in zip(negatives,encode(negatives)):
  f.write(norm(t)+'\tNEGATIVE\t'+','.join(f'{x:.8f}' for x in v)+'\n')
