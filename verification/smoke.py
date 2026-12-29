"""Run from a directory containing the unpacked packs. No network."""
from pathlib import Path
from time import monotonic as clock
import sherpa_onnx as sh, numpy as np, vosk, json
vosk.SetLogLevel(-1)
for lang in ['en','hi']:
    m=vosk.Model(str(next(Path('.').glob('vosk-model-small-'+lang+'*'))))
    r=vosk.KaldiRecognizer(m,16000)
    r.AcceptWaveform(bytes(32000))
    print(lang,'silence:',r.FinalResult())
for speaker in ('pratham','priyamvada'):
    root=next(Path('.').glob('vits-piper-*'+speaker+'*'))
    v=sh.OfflineTtsVitsModelConfig(model=str(next(root.glob('*.onnx'))),tokens=str(root/'tokens.txt'),data_dir=str(root/'espeak-ng-data'))
    cfg=sh.OfflineTtsConfig(model=sh.OfflineTtsModelConfig(vits=v,num_threads=2))
    t=clock()
    syn=sh.OfflineTts(cfg)
    print(speaker,'init ms',round(1000*(clock()-t)))
    for line in ['\u0935 \u0905\u0932\u0948\u0915\u0941\u092e \u0938\u0932\u093e\u092e, \u0905\u0926\u0940\u0932\u0964','\u0935\u0949\u091f\u094d\u0938\u0910\u092a \u0916\u094b\u0932\u094b','\u092c\u0948\u091f\u0930\u0940 \u0915\u093f\u0924\u0928\u0940 \u0939\u0948','\u0905\u0920\u093e\u0930\u0939 \u0917\u0941\u0923\u093e \u091a\u093e\u0930','\u092c\u0938']:
        t=clock()
        a=syn.generate(line,sid=0,speed=1)
        ms=round((clock()-t)*1000)
        x=np.asarray(a.samples)
        assert len(x)>100 and np.abs(x).max()>.001
        y=np.interp(np.arange(0,len(x),a.sample_rate/16000),np.arange(len(x)),x)
        r=vosk.KaldiRecognizer(m,16000)
        r.AcceptWaveform((y*32000).astype('<i2').tobytes())
        print(speaker,line,ms,'ms for',round(len(x)/a.sample_rate,2),'s',json.loads(r.FinalResult())['text'])
