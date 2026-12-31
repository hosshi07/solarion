"""Audit audio prompt files and prepare a WAV batch. Never runs a generator or overwrites sounds."""
from pathlib import Path
import json

root = Path(__file__).resolve().parents[1]
assets = root / 'src/main/resources/assets/solarion'
events = json.loads((assets / 'sounds.json').read_text(encoding='utf-8-sig'))
aliases = {'83421':'level_up','83422':'level_up','83423':'level_up',
           '74921':'portal_bloom','74922':'portal_warp','switch_raw':'switch'}
work = root / 'build/sfx_queue'
work.mkdir(parents=True, exist_ok=True)
batch, audit = [], []
for source in sorted((root / 'tools').glob('*_audio.json')):
    for row in json.loads(source.read_text(encoding='utf-8-sig')):
        stem = Path(row['out']).stem
        key = aliases.get(stem,stem)
        output = assets / 'sounds' / (key+'.ogg')
        registered = any((s if isinstance(s,str) else s.get('name')) == 'solarion:'+key
                         for s in events.get(key,{}).get('sounds',[]))
        exists = output.is_file()
        status = 'ready' if exists and registered else 'wire' if exists else 'generate'
        audit.append(dict(source=source.name, event=key, status=status, original=row,
                          target=output.relative_to(root).as_posix()))
        if not exists and not any(Path(s['out']).stem==key for s in batch):
            batch.append(dict(row,out='build/sfx_queue/'+key+'.wav'))
for name, rows in [('audit',audit),('batch',batch)]:
    (work / (name+'.json')).write_text(json.dumps(rows,ensure_ascii=False,indent=2)+'\n',encoding='utf8')
print('Prompt rows:',len(audit),'Unique events:',len({s['event'] for s in audit}))
for status in ('generate','wire'):
    print(status,sorted({s['event'] for s in audit if s['status']==status}))
