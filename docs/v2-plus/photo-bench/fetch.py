import json,random,subprocess,os,re
import concurrent.futures as cf
I='/tmp/claude-0/s/192139277751/scratchpad/iq/hdrp/'
it=[x['name'] for x in json.load(open(I+'g.json'))['items']]
names=sorted({re.search(r'\d{4}_\d{8}_\d{6}_\d+',n).group(0) for n in it if re.search(r'\d{4}_\d{8}_\d{6}_\d+',n)})
used=set(d for d in os.listdir(I) if d[0]=='0')
repo=subprocess.run("grep -rhoE '[0-9]{4}_201[0-9]{5}_[0-9]{6}_[0-9]+' /home/user/presetcam-quality --include=*.kt --include=*.md --include=*.py | sort -u",shell=True,capture_output=True,text=True).stdout.split()
print(len(names),'named in repo',len(repo))
random.seed(2026);pick=random.sample([n for n in names if n not in used and n not in repo],10)
base='https://storage.googleapis.com/'
def get(u,o): return subprocess.run(['curl','-sf','-m','150','--retry','2','-o',o,u]).returncode
jobs=[]
for b in pick:
    d='judge/src/'+b;os.makedirs(d,exist_ok=True)
    for pre in ('20171106/bursts/','20171106/results_20171023/'):
        j=json.loads(subprocess.run(['curl','-s',f'{base}storage/v1/b/hdrplusdata/o?prefix={pre}{b}/'],capture_output=True).stdout)
        for x in j.get('items',[]):
            f=x['name'].split('/')[-1]
            if f=='final.jpg' or f=='lens_shading_map_N000.tiff' or re.match(r'payload_N00[0-7]\.dng',f): jobs.append((base+'hdrplusdata/'+x['name'],d+'/'+f))
with cf.ThreadPoolExecutor(8) as ex: print(len(jobs),'failed',sum(1 for r in ex.map(lambda j:get(*j),jobs) if r))
print(pick)
