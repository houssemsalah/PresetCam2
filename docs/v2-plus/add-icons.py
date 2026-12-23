import json,re
d=json.load(open('/tmp/claude-0/s/192139277751/scratchpad/icons.json'))
f='/home/user/houssemsalah/presetcam2/app/src/main/java/com/presetcam/ui/halo/DuoIcons.kt'
s=open(f).read()
have=set(re.findall(r'^    ([A-Z]\w*)\(',s,re.M))
want='clipboard-text info arrow-square-out images scan note-pencil clock-counter-clockwise eraser eyedropper wind cloud faders user smiley arrows-clockwise flip-horizontal flip-vertical frame-corners perspective swatches paint-brush gradient scissors copy speaker-high lock lock-open qr-code upload-simple download-simple pause caret-up star person-simple-run hand gauge snowflake lightbulb arrows-out arrows-in music-notes text-align-left cube-focus intersect sliders circles-four polygon hourglass-medium user-circle bandaids arrow-line-down pause-circle star-half'.split()
def lit(k,v):
    p=[v[i:i+118] for i in range(0,len(v),118)]
    o=f'        {k} = "{p[0]}"'
    for x in p[1:]: o+=f' +\n            "{x}"'
    return o+',\n'
new=[]
for w in want:
    n=''.join(x.capitalize() for x in w.split('-'))
    if n in have: continue
    fill,line=d[w]
    new.append((n,f'    {n}(\n'+lit('line',line)+(lit('fill',fill) if fill else '')+'    ),\n'))
# merge in alphabetical order
i=s.index('{\n',s.index('enum class Duo'))+2;j=s.rindex('}')
ents=re.findall(r'    [A-Z]\w*\(\n.*?\n    \),\n',s[i:j],re.S)
al=[(re.match(r'    (\w+)',e).group(1),e) for e in ents]+new
al.sort();open(f,'w').write(s[:i]+''.join(e for _,e in al)+'}\n');print(len(ents),len(new))
