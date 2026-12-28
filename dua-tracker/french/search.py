import json,re,urllib.request,urllib.parse,time
strip=lambda s:re.sub(r'[\u064b-\u065f\u0670\u06d6-\u06ed\u0640\u200f\u200e]','',s)
def get(u):
    for k in range(3):
        try:
            with urllib.request.urlopen(urllib.request.Request(u,headers={'User-Agent':'tamam-app'}),timeout=30) as r: t=r.read(); return json.loads(t) if t.strip() else []
        except urllib.error.HTTPError as e:
            if e.code in(404,204,400): return []
        except Exception: pass
        time.sleep(1)
    return []
res={}
for d in json.load(open('duas.json')):
    if not d['arabic'] or 'Saheeh' in d['source']: continue
    w=re.sub(r'[^\u0621-\u064a ]',' ',strip(d['arabic'].replace('\n',' '))).split()
    hits={}
    for n,st in((6,0),(4,0),(4,2),(3,0),(4,max(0,len(w)//2-2)),(4,max(0,len(w)-4))):
        p=' '.join(w[st:st+n])
        if len(p)<8: continue
        for h in get('https://hadeethenc.com/api/v1/hadeeths/search/?'+urllib.parse.urlencode({'phrase':p,'language':'ar'})): hits.setdefault(h['id'],0); hits[h['id']]+=1
        time.sleep(.15)
    c=[]
    for i in sorted(hits,key=lambda i:-hits[i])[:6]:
        fr=get(f'https://hadeethenc.com/api/v1/hadeeths/one/?id={i}&language=fr'); ar=get(f'https://hadeethenc.com/api/v1/hadeeths/one/?id={i}&language=ar')
        if ar:
            t=set(re.sub(r'[^\u0621-\u064a ]',' ',strip(ar['hadeeth'])).split()); c.append({'id':i,'cover':round(sum(x in t for x in w)/len(w),2),'fr':fr.get('hadeeth') if fr else None,'att':ar.get('attribution'),'grade':ar.get('grade'),'ar':ar['hadeeth']})
        time.sleep(.1)
    c.sort(key=lambda x:(-x['cover'],x['fr'] is None)); res[d['id']]=c
    b=c[0] if c else None; print(d['id'],'|',b and (b['id'],b['cover'],bool(b['fr']),b['att'],b['grade']),flush=True)
json.dump(res,open('hits.json','w'),ensure_ascii=False,indent=1)
