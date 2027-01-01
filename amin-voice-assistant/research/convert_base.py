import sys, re, json, pathlib, hashlib
import torch
from safetensors.torch import load_file
from whisper.model import Whisper,ModelDimensions
p=pathlib.Path('models/base'); conf=json.loads((p/'config.json').read_text())
dims=ModelDimensions(n_mels=conf['num_mel_bins'],n_audio_ctx=conf['max_source_positions'],n_audio_state=conf['d_model'],n_audio_head=conf['encoder_attention_heads'],n_audio_layer=conf['encoder_layers'],n_vocab=conf['vocab_size'],n_text_ctx=conf['max_target_positions'],n_text_state=conf['d_model'],n_text_head=conf['decoder_attention_heads'],n_text_layer=conf['decoder_layers'])
sd=load_file(str(p/'model.safetensors')); mapped={}
for k,v in sd.items():
 if k=='proj_out.weight':
  assert torch.equal(v,sd['model.decoder.embed_tokens.weight']); continue
 assert k.startswith('model.'),k
 x=k[6:]
 x=x.replace('encoder.embed_positions.weight','encoder.positional_embedding').replace('decoder.embed_positions.weight','decoder.positional_embedding').replace('decoder.embed_tokens.weight','decoder.token_embedding.weight').replace('encoder.layer_norm','encoder.ln_post').replace('decoder.layer_norm','decoder.ln')
 x=x.replace('.layers.','.blocks.')
 x=x.replace('.self_attn_layer_norm.','.attn_ln.').replace('.encoder_attn_layer_norm.','.cross_attn_ln.').replace('.final_layer_norm.','.mlp_ln.')
 x=x.replace('.self_attn.','.attn.').replace('.encoder_attn.','.cross_attn.')
 x=x.replace('.q_proj.','.query.').replace('.k_proj.','.key.').replace('.v_proj.','.value.').replace('.out_proj.','.out.')
 x=x.replace('.fc1.','.mlp.0.').replace('.fc2.','.mlp.2.')
 assert x not in mapped,x; mapped[x]=v
m=Whisper(dims); expected=m.state_dict()
assert set(expected)==set(mapped),(sorted(set(expected)-set(mapped)),sorted(set(mapped)-set(expected)))
for k in expected: assert expected[k].shape==mapped[k].shape,k
m.load_state_dict(mapped,strict=True)
assert all(torch.equal(m.state_dict()[k],mapped[k]) for k in mapped)
# No base-model fallback: every parameter came from the Persian checkpoint.
out=p/'fa-base.pt'; torch.save({'dims':vars(dims),'model_state_dict':m.state_dict()},out)
print('strict weight transfer',len(mapped),'tensors',sum(p.numel() for p in m.parameters()),'checkpoint',hashlib.sha256(out.read_bytes()).hexdigest())
