import re,json
D='/home/claude/snoring-cat/dua-tracker/app/src/main/java/com/dailydua/tracker/data/'
out=[]
for f in('Dua.kt','MoreDuas.kt','LifeDuas.kt','Adhkar.kt'):
    s=open(D+f).read()
    for b in re.split(r'(?=\bDua\()',s)[1:]:
        g=lambda k:(lambda m:re.sub(r'\\u([0-9a-f]{4})',lambda x:chr(int(x[1],16)),m[1]).replace('\\n','\n').replace('\\"','"') if m else '')(re.search(r'\b'+k+r' = "((?:[^"\\]|\\.)*)"',b))
        if g('id'): out.append({k:g(k) for k in('id','title','arabic','translation','source')}|{'file':f})
json.dump(out,open('duas.json','w'),ensure_ascii=False,indent=1); print(len(out),sum(bool(x['arabic']) for x in out),sum('Saheeh' in x['source'] for x in out))
