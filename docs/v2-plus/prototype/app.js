// PresetCam V2 Plus: navigation, gestures and live state.
{
const {build,ST,PR,PV,EK,LK,lks,RING,CAMS,SCN,MK,box,shot}=SPEC,T=LIB_.T,G=GFX;
const $=id=>document.getElementById(id),phone=$('phone'),clamp=(v,a,b)=>Math.min(b,Math.max(a,v));
const calm=matchMedia('(prefers-reduced-motion:reduce)').matches;
const KEY=Object.fromEntries(Object.entries(CAMS).map(([k,v])=>[v[0],k]));
let cur='welcome',scale=1,timers=[],cam='daily',pos=2,adj=[0,0,0,0],zoom=1;
const later=(f,ms)=>timers.push(setTimeout(f,ms)),every=(f,ms)=>timers.push(setInterval(f,ms));
const stop=()=>{timers.forEach(t=>{clearTimeout(t);clearInterval(t)});timers=[];$('cd').textContent=''};
const all=()=>[...phone.children].filter(e=>e.dataset.screen),stage=()=>all().at(-1);
const find=n=>stage().querySelector(`[data-n="${CSS.escape(n)}"]`);
const live=()=>!!KEY[cur];
const accent=()=>({viewer:PR[shot()?.preset||'golden'][2],make:ST.acc,night:PR.night[2],pro:'violet',video:'aqua',settings:'aqua',portrait:'rose'})[cur]||(live()?PR[KEY[cur]][2]:'gold');
const edFilter=()=>{const e=ST.ed,g=k=>e[k]||0;return `brightness(${(1+g('Exposure')/50+g('Shadows')/400+g('Whites')/300+g('Highlights')/500).toFixed(3)}) contrast(${(1+g('Contrast')/90+g('Clarity')/200-g('Fade')/160).toFixed(3)}) saturate(${(1+g('Saturation')/45+g('Vibrance')/70).toFixed(3)}) sepia(${Math.max(0,g('Warmth')/110).toFixed(3)}) hue-rotate(${(g('Tint')*.8-(g('Warmth')<0?-g('Warmth')*.4:0)).toFixed(1)}deg)`};


const hasEd=()=>Object.values(ST.ed).some(Boolean);
const ROWS='[data-n="categories"],[data-n="knobs"],[data-n="filmstrip"]',OFF={};
// ---- colour: what the live photo shows
const lookOf=k=>G.L(...PR[k][5]);
const evOf=k=>PR[k][6]?.ev||0,warmOf=k=>PR[k][6]?.warm||0;
const mod=(a,n)=>((a%n)+n)%n;
const proAdj=()=>{const p=ST.pi;return[(p.EV-6)/3+(5-p.Shutter)*.7+(p.ISO-4)*.65,(p.WB-3)*.3,Math.max(0,p.ISO-4)*.025,[0,16,10,7,4,1.5,0][p.Focus]]};
function tone(){const P=G.P;P.scene=ST.scene;P.zoom=zoom;P.b=null;P.edge=2;P.soft=.0001;P.a=lookOf(cam);P.adj=[ST.ev+evOf(cam)+adj[0],warmOf(cam),adj[2],0];
  if(live()){const k=Math.floor(pos),f=pos-k,a=RING[mod(k,RING.length)],b=RING[mod(k+1,RING.length)];P.a=lookOf(a);if(f>.0005){P.b=lookOf(b);P.edge=1.14-f*1.28;P.soft=.13;P.adj=[ST.ev+evOf(a)*(1-f)+evOf(b)*f,warmOf(a)*(1-f)+warmOf(b)*f,0,0]}if(ST.orig){P.a=G.L('NONE');P.b=null}}
  else if(cur==='pro'){const q=proAdj();P.adj=q}
  else if(cur==='looks'){P.scene=shot().scene;P.zoom=1;P.adj=shot().adj||[0,0,0,0];P.a=G.L('NONE');P.b=G.L(ST.look,ST.str);P.edge=ST.split/412}
  else if(cur==='make'){const m=ST.ms;P.scene='flower';P.zoom=1;P.a=G.L(MK[ST.mk],m.Strength*1.5,0,m.Grain*.6);P.adj=[(m.Light-.5)*2.4,(m.Warmth-.5)*2,0,0]}
  G.draw()}
// ambient light behind the camera screens, cross-fading with the photo
const AC={};const ambOf=k=>G.tex[ST.scene]?AC[ST.scene+k]??=G.amb(G.still({scene:ST.scene,a:lookOf(k)},48,104)):'';
const ambs=[...document.querySelectorAll('#amb div')];
const ambSet=(e,k)=>{const u=ambOf(k);if(u&&e.dataset.k!==ST.scene+k){e.dataset.k=ST.scene+k;e.style.backgroundImage=`url(${u})`}};
// ---- the Halo: every preset has a place that follows `pos` without steps
const IX=[0,1,2,3,3.5],lerp=(a,t)=>{t=Math.min(t,3.5);let i=0;while(i<3&&t>IX[i+1])i++;return a[i]+(a[i+1]-a[i])*(t-IX[i])/(IX[i+1]-IX[i])};
function layout(){if(!live())return;const n=RING.length,k=Math.floor(pos),f=pos-k;
  RING.forEach((key,i)=>{const e=find('orb/'+key);if(!e)return;const d=mod(i-pos+n/2,n)-n/2,a=Math.abs(d),x=lerp([0,92,150,194,226],a)*Math.sign(d),y=lerp([0,6,19,36,48],a),s=lerp([76,58,46,36,26],a)/56;
    e.style.transform=`translate(${x}px,${y}px) scale(${s})`;e.style.opacity=a>=3.5?0:Math.min(clamp(a*2.4,0,1),lerp([1,1,.88,.6,0],a));e.style.pointerEvents=a>3.4||a<.4?'none':'auto'});
  const o=pos-Math.round(pos),nm=find('preset name');if(nm){nm.style.transform=`translateX(${-o*150}px)`;nm.style.opacity=clamp(1.05-Math.abs(o)*2.1,0,1)}
  ambSet(ambs[0],RING[mod(k,n)]);if(f>.0005)ambSet(ambs[1],RING[mod(k+1,n)]);ambs[1].style.opacity=f>.0005?f:0;tone()}
function setPos(v){pos=v;const k=RING[mod(Math.round(pos),RING.length)];if(k!==cam){cam=k;cur=CAMS[k][0];buzz(6);redraw()}else layout()}
let raf=0;const halt=()=>{cancelAnimationFrame(raf);raf=0};
function spring(to,v=0,done){halt();if(calm){setPos(to);calmed();return done?.()}phone.classList.add('turning');let t0=performance.now();const w=15;const step=t=>{const dt=Math.min(.032,(t-t0)/1000);t0=t;for(let i=0;i<4;i++){const h=dt/4;v+=(-w*w*(pos-to)-1.75*w*v)*h;pos+=v*h}
    if(Math.abs(pos-to)<.002&&Math.abs(v)<.03){setPos(to);raf=0;calmed();return done?.()}setPos(pos);raf=requestAnimationFrame(step)};raf=requestAnimationFrame(step)}
const calmed=()=>{phone.classList.remove('turning')};
const to=(k,done)=>{const n=RING.length,i=RING.indexOf(k),r=Math.round(pos);spring(r+mod(i-r+Math.floor(n/2),n)-Math.floor(n/2),0,done)};
const turn=d=>{ST.sug=0;spring(Math.round(pos)+d)};
// put a preset in the Halo (beside the current one) and turn to it
const choose=k=>{if(!RING.includes(k)){const i=mod(Math.round(pos),RING.length);RING.splice(i+1,0,k);pos=i}ST.sug=0;if(!live())home('down');setTimeout(()=>to(k),calm?0:260)};
// ---- drawing
const GLS=/^(cam\d+|camx|controls|looks|night|video|pro|make)$/;
function make(id){const h=document.createElement('div');h.innerHTML=R({...build(id),x:0,y:0},false);const e=h.firstChild;e.dataset.screen=id;
  const HIT=/^(zoom|mode|toggle|ratio|segment|look|orb|preset|pin|chip|action|nav|knob|tab|value|style|pick|button|row|tile|colour|thumb)\/|^(flash|quick controls|gallery|flip|shutter|halo progress|snapshot|back|close|search|new preset|cancel|apply look|try|scene suggestion|hold to compare|auto|undo|redo|more|close editor|close preset editor|all settings|presets tile|preset name|hero preset|look \d)$/;
  e.querySelectorAll('[data-n]').forEach(n=>{if(HIT.test(n.dataset.n))n.classList.add('hit')});
  const v=e.querySelector('[data-n="viewfinder"]');
  if(id==='editor'||id==='compare'){const lay=document.createElement('div');lay.className='edit';lay.style.cssText=`position:absolute;inset:0;background:${v.style.background};filter:${edFilter()}`;v.prepend(lay)}
  if(GLS.test(id)&&v){const o=G.cv.parentElement;if(o&&o!==v&&o.closest('[data-screen]')?.dataset.screen!==id&&G.tex[G.P.scene]){o.style.background=`center/cover url(${G.still({...G.P},206,Math.round(206*parseFloat(o.style.height)/parseFloat(o.style.width)),'u',.7)})`}G.mount(v,parseFloat(v.style.width),parseFloat(v.style.height))}
  e.querySelectorAll(ROWS).forEach(r=>{r.style.transform=`translateX(${OFF[id+r.dataset.n]||0}px)`});
  const lib=e.querySelector('[data-n="lib"]');if(lib)lib.style.transform=`translateY(${ST.libY||0}px)`;
  return e}
// keep the chosen look in view
const centre=()=>{const a=lks(),i=a.findIndex(l=>l.id===ST.look),w=a.length*68+4;OFF.looksfilmstrip=clamp(170-i*68,Math.min(0,380-w),0)};
function redraw(){const o=stage(),n=make(cur);o.replaceWith(n);after()}
function show(id,how='smart'){
  stop();halt();calmed();focusOff();pos=Math.round(pos);$('q').hidden=true;if(id!=='presets'){ST.sq=0;ST.q=''}
  if(id==='presets'&&cur!=='presets'){ST.libY=0;const fit=SCN[ST.scene]?.[1]||'daily';ST.hero=G.tex[ST.scene]?G.still({scene:ST.scene,a:lookOf(fit)},760,392,'u'):null}
  if(id==='looks'){const s=shot();if(!G.tex[s.scene])return toast('This photo is still loading');ST.lt={};for(const l of LK)ST.lt[l.id]=G.still({scene:s.scene,a:G.L(l.id)},120,160,'u',.8)}
  if(id==='make'&&!ST.mt&&G.tex.flower){ST.mt={};for(const k of MK)ST.mt[k]=G.still({scene:'flower',a:G.L(k)},128,160,'u',.8)}
  if(id==='viewer'&&!ST.shots.length)return toast('No photos yet');
  const old=stage();adj=[0,0,0,0];if(id==='night')adj=[-2.6,0,.5,0];
  const FL=/^(viewfinder|shutter|gallery|dock|modes|flip|flash|quick controls|zoom|editor nav|values|halo dial)$/;
  const prev=old&&how==='smart'&&!calm?new Map([...old.querySelectorAll('[data-n]')].filter(e=>FL.test(e.dataset.n)).map(e=>[e.dataset.n,e.getBoundingClientRect()])):new Map();
  cur=id;if(KEY[id]&&KEY[id]!==cam){cam=KEY[id];if(!RING.includes(cam))RING.push(cam);pos=RING.indexOf(cam)}
  if(id==='looks')centre();const n=make(id);phone.insertBefore(n,$('fl'));
  if(old){const E='cubic-bezier(.22,1,.36,1)';
    if(!calm){if(how==='up')n.animate([{transform:'translateY(100%)'},{transform:'none'}],{duration:420,easing:E});
      else if(how==='push'||how==='pop'){const s=how==='push'?1:-1;n.animate([{transform:`translateX(${s*100}%)`},{transform:'none'}],{duration:420,easing:E});old.animate([{transform:'none'},{transform:`translateX(${-s*28}%)`}],{duration:420,easing:E,fill:'forwards'})}
      else if(how==='down'){phone.insertBefore(n,old);old.animate([{transform:'none'},{transform:'translateY(100%)'}],{duration:340,easing:'ease-in',fill:'forwards'})}
      else n.animate([{opacity:0},{opacity:1}],{duration:320,easing:'ease'});
      for(const e of n.querySelectorAll('[data-n]')){const a=prev.get(e.dataset.n);if(!a)continue;const b=e.getBoundingClientRect();if(!b.width)continue;
        e.animate([{transform:`translate(${(a.left-b.left)/scale}px,${(a.top-b.top)/scale}px) scale(${a.width/b.width},${a.height/b.height})`,transformOrigin:'0 0'},{transform:'none',transformOrigin:'0 0'}],{duration:460,easing:E})}}
    old.style.pointerEvents='none';delete old.dataset.screen;old.dataset.old=1;calm?old.remove():setTimeout(()=>old.remove(),430)}
  after();run()}
function after(){document.documentElement.style.setProperty('--a',T[accent()]);if(live())layout();else if(GLS.test(cur))tone();if(cur==='pro'||(live()&&ST.t.Histogram))hist();
  if(G.tex[ST.scene])ST.amb=ambOf(cam);const s=cur==='viewer'||cur==='editor'||cur==='compare'||cur==='looks'?shot()?.amb:ST.amb;$('glow').style.backgroundImage=`url(${/^data/.test(s)?s:`img/${s}.jpg`})`;
  document.querySelectorAll('#scenes button').forEach(b=>b.setAttribute('aria-pressed',b.dataset.scene===ST.scene));
  document.querySelectorAll('#jump button').forEach(b=>b.setAttribute('aria-current',b.dataset.go===cur||(b.dataset.go==='cam'&&live())))}
function hist(){const e=find('bars')?.querySelector('svg');if(!e||!G.tex[G.P.scene])return;const d=G.still({...G.P},42,56).getContext('2d').getImageData(0,0,42,56).data,b=Array(21).fill(0);for(let i=0;i<d.length;i+=4)b[Math.min(20,Math.floor((d[i]*.2126+d[i+1]*.7152+d[i+2]*.0722)/12.2))]++;const m=Math.max(...b);e.innerHTML=b.map((v,i)=>{const h=3+42*Math.sqrt(v/m);return`<rect x="${i*5}" y="${46-h}" width="4" height="${h}" rx="1.5" fill="${i>18?T.coral:'#fff'}" fill-opacity="${.6+.018*i}"/>`}).join('')}
const anim=(ms,f,done)=>{const id=cur;let t0;const s=t=>{t0??=t;if(cur!==id)return;const k=Math.min(1,(t-t0)/ms);f(k);k<1?requestAnimationFrame(s):done?.()};requestAnimationFrame(s)};
function run(){
  if(cur==='video'&&ST.rec){ST.sec=0;every(()=>{ST.sec++;const e=find('recording');if(e)e.lastChild.textContent='00:'+String(ST.sec%60).padStart(2,'0')},1000);
    if(!calm)every(()=>{find('waveform')?.querySelectorAll('rect').forEach(r=>{const h=5+Math.random()*28;r.setAttribute('height',h);r.setAttribute('y',18-h/2)})},140)}
  if(cur==='night'){const p=find('progress').querySelectorAll('path')[1],full=2*Math.PI*56.5;p.setAttribute('d','M60 3.5A56.5 56.5 0 1 1 59.9 3.5');p.style.strokeDasharray=full;const t=find('hold').lastChild;
    // the photo gathers light: dark and noisy at first, clean at the end
    anim(3000,k=>{p.style.strokeDashoffset=full*(1-k);adj=[-2.6*(1-k)**1.6,0,.5*(1-k)**1.4,0];tone();const s=Math.ceil(3-k*3)||1;t.textContent=`Gathering light, ${s} second${s>1?'s':''} left`},()=>{adj=[0,0,0,0];snap()})}}
function toast(t,undo){const e=$('toast');e.textContent=t;if(undo){const b=document.createElement('button');b.textContent='Undo';b.onclick=()=>{undo();e.classList.remove('on')};e.append(b)}e.classList.toggle('act',!!undo);e.classList.add('on');clearTimeout(toast.t);toast.t=setTimeout(()=>e.classList.remove('on'),undo?4500:1500)}
const buzz=ms=>{try{navigator.vibrate&&navigator.vibrate(ms)}catch{}};
// ---- taking photos
const small=(c,n=128)=>{const d=document.createElement('canvas');d.width=d.height=n;const s=Math.min(c.width,c.height);d.getContext('2d').drawImage(c,(c.width-s)/2,(c.height-s)/2,s,s,0,0,n,n);return d.toDataURL('image/jpeg',.85)};
const shotOf=(P,preset,o={})=>{const c=G.still(P,618,o.h||824);return{img:c.toDataURL('image/jpeg',.88),orb:small(c),amb:G.amb(c),scene:P.scene,preset,look:PR[preset][5][0],adj:P.adj?[...P.adj]:null,day:'Just now',ed:{},...o}};
function snap(){const night=cur==='night',b=night?[0,64,412,549,36]:cur==='video'?[0,0,412,892,0]:box();tone();const s=shotOf({...G.P,b:null,a:G.P.a},cam,{h:Math.round(618*b[3]/b[2]),video:cur==='video'?'0:'+String(ST.sec||1).padStart(2,'0'):0});land(s,b);if(night)home()}
function land(s,b){ST.shots.unshift(s);ST.si=0;buzz(18);$('fl').animate([{opacity:.4},{opacity:0}],{duration:calm?1:220});
  if(calm)return setTimeout(redraw);const f=$('fly');f.src=s.img;f.hidden=false;f.style.cssText=`left:${b[0]}px!important;top:${b[1]}px!important;width:${b[2]}px;height:${b[3]}px`;const S=48/b[2],cx=40-(b[0]+b[2]/2),cy=830-(b[1]+b[3]/2),c=(b[3]-b[2])/2;
  f.animate([{transform:'none',clipPath:`inset(0 round ${b[4]}px)`},{transform:'scale(.9)',clipPath:`inset(0 round 44px)`,offset:.28,easing:'cubic-bezier(.5,0,.15,1)'},{transform:`translate(${cx}px,${cy}px) scale(${S})`,clipPath:`inset(${Math.max(0,c)}px ${Math.max(0,-c)}px round ${b[2]/2}px)`}],{duration:560,easing:'ease-out'}).onfinish=()=>{f.hidden=true;const g=find('gallery');if(g){g.style.backgroundImage=`url(${s.orb})`;g.animate([{scale:1},{scale:1.18},{scale:1}],{duration:260})}}}
function shoot(){const go=()=>{const c=find('core');c?.animate([{transform:'scale(1)'},{transform:'scale(.78)'},{transform:'scale(1)'}],{duration:260});if(cam==='night'||cam==='cinight')return show('night');snap()};focusOff();
  if($('cd').textContent)return stop();
  if(ST.timer!=='Off'){let n=+ST.timer;const c=$('cd');c.textContent=n;every(()=>{n--;if(n<=0){stop();go()}else c.textContent=n},1000)}else go()}
const home=(how='smart')=>show(CAMS[cam][0],how);
// ---- tap to focus, then slide for light
let ft;const focusOff=()=>{$('fx').hidden=true;clearTimeout(ft)};
function focusAt(x,y){const e=$('fx');e.hidden=false;e.style.cssText=`left:${clamp(x,44,330)}px!important;top:${clamp(y,120,440)}px!important`;e.firstElementChild.animate(calm?[]:[{transform:'scale(1.5)',opacity:0},{transform:'none',opacity:1}],{duration:260,easing:'cubic-bezier(.2,1.4,.4,1)'});lightKnob();rest()}
const rest=()=>{clearTimeout(ft);ft=setTimeout(focusOff,2600)};
const lightKnob=()=>{$('fx').lastElementChild.style.setProperty('--y',-ST.ev*26+'px')};
const light=v=>{ST.ev=Math.abs(v)<.08?0:clamp(v,-2,2);lightKnob();tone();const i=find('capture info');if(i){const h=document.createElement('div');h.innerHTML=R({...build(cur),x:0,y:0},false);i.replaceWith(h.querySelector('[data-n="capture info"]'))}rest()};
// ---- the scene in front of the camera
async function scene(id){if(!G.tex[id])await G.load(id,SCN[id]?.[3]);ST.scene=id;ST.sug=1;ST.ev=0;const go=()=>{if(live())redraw();else home()};go();if(!calm)G.cv.animate([{filter:'blur(16px) brightness(.6)'},{filter:'none'}],{duration:420,easing:'ease-out'})}
// ---- editor history
const mark=()=>{(ST.undo??=[]).push({...ST.ed});ST.redo=[]};
// ---- taps
function tap(names){
  for(const n of names){const [g,v]=n.includes('/')?[n.slice(0,n.indexOf('/')),n.slice(n.indexOf('/')+1)]:[n,''];
    switch(g){
    case'pick':ST.picks[v]=ST.picks[v]?0:1;return redraw();
    case'button':if(v==='Start shooting'){const m={Sunsets:'golden',Pets:'pets',Night:'night',Food:'food',Travel:'land',Street:'mono'},p=Object.keys(m).filter(k=>ST.picks[k]).map(k=>m[k]);
        const rest=['teal','golden','mono','night','food','pets'].filter(k=>!p.includes(k)),r=['daily',...p,...rest].slice(0,Math.max(7,p.length+1));RING.splice(0,RING.length,...r);cam='daily';pos=0;return home()}
      if(v==='Use'){return choose(SCN[ST.scene]?.[1]||'daily')}if(v==='Use again')return choose(shot().preset);
      if(v==='Save'){const s=shot();s.ed={...ST.ed};s.flt=hasEd()?edFilter():'';toast('Saved');return show('viewer')}
      if(v==='Save preset'){const l=MK[ST.mk],m=ST.ms;PR.mine=['My look',ST.mt?.[l]||'s_fsq',ST.acc,'Made by you','flower-lotus',[l,m.Strength*1.5,0,m.Grain*.6],{ev:(m.Light-.5)*2.4,warm:(m.Warmth-.5)*2}];CAMS.mine=['camx'];KEY.camx='mine';for(const k in AC)if(k.endsWith('mine'))delete AC[k];SPEC.reg('mine');const i=RING.indexOf('mine');if(i>=0){RING.splice(i,1);pos=0;cam=RING[0]}toast('Added to your Halo');return choose('mine')}return;
    case'try':case'scene suggestion':return choose(SCN[ST.scene][1]);
    case'orb':if(live()){ST.sug=0;return to(v)}continue;
    case'shutter':if(cur==='video'){if(ST.rec){ST.rec=0;const s=ST.sec;stop();ST.sec=s;snap();return redraw()}ST.rec=1;redraw();return run()}
      if(cur==='portrait'){const P={scene:'astro',a:G.L('NATURAL')};return G.load('astro').then(()=>land(shotOf(P,'daily'),[0,64,412,549,36]))}return cur==='pro'?snap():shoot();
    case'halo progress':cur='x';adj=[0,0,0,0];cur='night';return snap();
    case'preset name':return show('presets','up');
    case'gallery':ST.si=0;return show('viewer');
    case'flip':return toast('Front camera is not part of this demo');
    case'flash':ST.flash={Auto:'On',On:'Off',Off:'Auto'}[ST.flash];toast('Flash '+ST.flash.toLowerCase());return redraw();
    case'quick controls':return show('controls','up');
    case'zoom':if(v){ST.zoom=v;const f=zoom,t={'1x':1,'2':2,'3':3,'5':5}[v]||1;redraw();calm?(zoom=t,tone()):anim(420,k=>{zoom=f*(t/f)**(1-(1-k)**3);tone()});return}continue;
    case'mode':ST.rec=0;if(v==='Photo')return live()?0:home();if(v==='Video')return show('video');if(v==='Pro')return cur==='pro'?0:show('pro');return cur==='portrait'?0:show('portrait');
    case'snapshot':buzz(12);$('fl').animate([{opacity:.4},{opacity:0}],{duration:220});tone();ST.shots.unshift(shotOf({...G.P},cam));return toast('Photo saved');
    case'segment':if(['On','Auto'].includes(v))ST.flash=v;else if(v==='Off')return'off';else ST.timer=v;return redraw();
    case'ratio':ST.ratio=v;return redraw();
    case'toggle':ST.t[v]=ST.t[v]?0:1;buzz(6);return redraw();
    case'all settings':return show('settings','push');
    case'close':case'scrim':return home('down');
    case'back':if(cur==='settings')return show('controls','pop');return cur==='presets'?home('down'):home();
    case'presets tile':return show('presets','push');
    case'new preset':return show('make','up');
    case'hero preset':return choose(SCN[ST.scene]?.[1]||'daily');
    case'pin':{const i=RING.indexOf(v);if(i>=0){if(RING.length<6)return toast('Keep at least five in the Halo');if(v===cam)return toast('You are using this preset');RING.splice(i,1);toast(PR[v][0]+' removed from the Halo')}else{RING.push(v);toast(PR[v][0]+' added to the Halo')}pos=RING.indexOf(cam);buzz(8);return redraw()}
    case'preset':return choose(v);
    case'chip':if(cur==='presets'){ST.cat=v;ST.libY=0;return redraw()}ST.lcat=v;OFF['looksfilmstrip']=0;return redraw();
    case'search':ST.sq=1;ST.q='';ST.libY=0;redraw();$('q').hidden=false;$('q').firstElementChild.value='';return $('q').firstElementChild.focus();
    case'look':ST.look=v;buzz(6);return redraw();
    case'cancel':return show('viewer');
    case'apply look':{const s=shot(),l=LK.find(l=>l.id===ST.look),c=G.still({scene:s.scene,a:G.L(l.id,ST.str),adj:s.adj},618,s.h||824);Object.assign(s,{img:c.toDataURL('image/jpeg',.88),orb:small(c),amb:G.amb(c),look:l.id,lookName:l.label,str:ST.str});toast(l.label+' applied');return show('viewer')}
    case'action':{const s=shot();if(v==='Edit'){ST.ed={...s.ed};ST.undo=[];ST.redo=[];return show('editor')}if(v==='Looks'){ST.look=LK.some(l=>l.id===s.look)?s.look:'GOLDEN';ST.str=s.str||1;ST.lcat='All';OFF.looksfilmstrip=0;return show('looks')}if(v==='Favourite'){s.fav=!s.fav;buzz(8);return redraw()}
      if(v==='Delete'){const i=ST.si;ST.shots.splice(i,1);const back=()=>{ST.shots.splice(i,0,s);ST.si=i;show('viewer')};if(!ST.shots.length)home();else{ST.si=Math.min(i,ST.shots.length-1);redraw()}return toast('Deleted',back)}return toast('The Android share sheet opens here')}
    case'thumb':return page(+v);
    case'close editor':return show('viewer');
    case'tab':ST.etab=v;ST.tool=EK[v][0][1];OFF.editorknobs=0;return redraw();
    case'knob':if(cur==='editor'){ST.tool=v;buzz(6);return redraw()}return;
    case'auto':mark();Object.assign(ST.ed,{Exposure:5,Contrast:12,Highlights:-18,Shadows:20,Saturation:8});toast('Auto adjusted');return redraw();
    case'undo':if(ST.undo?.length){(ST.redo??=[]).push({...ST.ed});ST.ed=ST.undo.pop();redraw()}return;
    case'redo':if(ST.redo?.length){ST.undo.push({...ST.ed});ST.ed=ST.redo.pop();redraw()}return;
    case'nav':if(v==='Looks'){ST.look=shot().look==='NATURAL'?'GOLDEN':shot().look;return show('looks')}if(v==='Adjust')return cur==='compare'?show('editor'):0;if(v==='Compare')return cur==='editor'?show('compare'):0;return toast('Crop is not part of this demo');
    case'value':ST.pv=v;buzz(6);return redraw();
    case'style':ST.style=v;return redraw();
    case'close preset editor':return show('presets','down');
    case'colour':ST.acc=v;return redraw();
    case'row':case'tile':return toast(v+' is not part of this demo');
    case'more':return toast('Details, copy, set as wallpaper');
    }
    if(/^look \d$/.test(n)){ST.mk=+n.slice(5);return redraw()}}
}
function page(i){if(i<0||i>=ST.shots.length||i===ST.si)return;const s=i>ST.si?1:-1;ST.si=i;buzz(6);redraw();if(!calm)find('viewfinder').animate([{transform:`translateX(${s*400}px)`},{transform:'none'}],{duration:340,easing:'cubic-bezier(.22,1,.36,1)'})}
// ---- pointers
const path=e=>{const o=[];for(let n=e;n&&n!==phone;n=n.parentElement)if(n.dataset?.n)o.push(n);return o};
let d=null;
phone.addEventListener('pointerdown',e=>{if(!e.isPrimary||e.target.closest('#toast,#q'))return;const p=path(e.target),names=p.map(n=>n.dataset.n),bx=phone.getBoundingClientRect();d={x:e.clientX,y:e.clientY,px:(e.clientX-bx.left)/scale,py:(e.clientY-bx.top)/scale,p,names,dx:0,dy:0,step:0,moved:0,lx:e.clientX,lt:e.timeStamp,v:0};
  try{phone.setPointerCapture(e.pointerId)}catch{}
  if(raf&&live()){halt();d.held=1}d.pos0=pos;
  d.slider=p.find(n=>n.dataset.key);d.row=p.find(n=>n.matches(ROWS));if(d.row)d.off=OFF[cur+d.row.dataset.n]||0;
  if(d.slider)return slide(e);
  if(cur==='presets'){d.lib=find('lib');d.ly=ST.libY||0}
  if(names.includes('hold to compare')||(cur==='editor'&&names.includes('viewfinder')&&!names.includes('auto'))){d.hold=1;const l=stage().querySelector('.edit');if(l)l.style.filter='none';toast('Before')}
  if(!$('fx').hidden&&live()&&names.includes('viewfinder')){d.ev=ST.ev;d.light=Math.abs(d.px-parseFloat($('fx').style.left))<110}
  if(live()&&names[0]!=='try'&&names.includes('viewfinder'))d.lp=setTimeout(()=>{if(d&&!d.moved){d.peek=1;ST.orig=1;tone();buzz(10);toast('Original')}},340);
  const b=p.find(n=>n.classList.contains('hit'));if(b&&!calm&&!/^orb\//.test(b.dataset.n))b.animate([{scale:1},{scale:.94}],{duration:90,fill:'forwards'});d.b=b;
  if(cur==='compare'&&(names.includes('split')||names.includes('handle')||names.includes('viewfinder'))||cur==='looks'&&(names.includes('split')||names.includes('handle')))d.split=1;
  const y=d.py,zone={pro:[625,790],editor:[690,790]}[cur];
  if(zone&&y>zone[0]&&y<zone[1]&&!names.some(n=>/^(value|knob|nav|mode|shutter)/.test(n))){d.dial=1;if(cur==='editor')mark()}});
function slide(e){const r=d.slider.getBoundingClientRect(),v=clamp((e.clientX-r.left)/r.width,0,1),k=d.slider.dataset.key;
  const[,f,t]=d.slider.children;f.style.width=v*100+'%';t.style.left=`calc(${v*100}% - 12px)`;
  if(k==='str'){ST.str=v*1.5;find('str text').textContent=Math.round(v*150)+'%'}
  else{const n=k.slice(3);ST.ms[n]=v;find('ms text '+n).textContent=n==='Warmth'||n==='Light'?SPEC.sg(v):Math.round(v*100)}tone()}
phone.addEventListener('pointermove',e=>{if(!d)return;const dx=(e.clientX-d.x)/scale,dy=(e.clientY-d.y)/scale;d.dx=dx;d.dy=dy;const dt=e.timeStamp-d.lt;if(dt>0){d.v=d.v*.5+.5*(e.clientX-d.lx)/scale/dt;d.lx=e.clientX;d.lt=e.timeStamp}
  if(!d.moved&&Math.hypot(dx,dy)>8){d.moved=1;clearTimeout(d.lp);d.axis=Math.abs(dx)>Math.abs(dy)?'x':'y'}
  if(d.slider)return slide(e);if(!d.moved)return;
  if(d.peek)return;
  if(d.row&&d.axis==='x'){const last=[...d.row.children].at(-1),right=(last.offsetLeft+last.offsetWidth),min=Math.min(0,412-16-d.row.offsetLeft-right),v=clamp(d.off+dx,min,0);OFF[cur+d.row.dataset.n]=v;d.row.style.transform=`translateX(${v}px)`;return}
  if(d.split){const el=find('viewfinder').getBoundingClientRect(),w=el.width/scale,x=clamp((e.clientX-el.left)/scale,0,w);if(cur==='looks'){ST.split=x;tone()}else find('before').style.width=x+'px';find('split').style.left=x-1+'px';find('handle').style.left=x-22+'px';return}
  if(d.dial){const pro=cur==='pro',st=Math.round(-dx/(pro?22:9)),g=stage().querySelector('.tk'),[cy,md]=pro?[216,20]:[300,10];g.setAttribute('transform',`rotate(${(dx/(pro?3.4:5))%md} 206 ${cy})`);
    if(st!==d.step){const k=st-d.step;d.step=st;buzz(4);
      if(pro){const a=PV[ST.pv];ST.pi[ST.pv]=clamp(ST.pi[ST.pv]+k,0,a.length-1);const t=a[ST.pi[ST.pv]];find('dial value').firstChild.textContent=t;find('value/'+ST.pv).lastChild.textContent=t;tone();hist()}
      else{const lim=ST.tool==='Exposure'?40:50;ST.ed[ST.tool]=clamp((ST.ed[ST.tool]||0)+k,-lim,lim);const v=ST.ed[ST.tool],s=v<0?'−':v>0?'+':'';find('dial value').firstChild.textContent=ST.tool==='Exposure'?s+Math.abs(v/20).toFixed(2):s+Math.abs(v);stage().querySelector('.edit').style.filter=edFilter()}}
    return}
  if(d.lib&&d.axis==='y'){const min=Math.min(0,760-ST.libH);d.over=d.ly+dy;ST.libY=clamp(d.over,min,0);d.lib.style.transform=`translateY(${ST.libY+Math.max(0,d.over)*.35}px)`;return}
  if(cur==='viewer'&&d.axis==='x'){const end=(dx>0&&!ST.si)||(dx<0&&ST.si>=ST.shots.length-1);find('viewfinder').style.transform=`translateX(${dx*(end?.25:1)}px)`;return}
  if(live()){if(d.axis==='y'&&d.light)return light(d.ev-dy/110);
    if(d.axis==='x'){if(!d.turn){d.turn=1;focusOff();phone.classList.add('turning');if(ST.sug){ST.sug=0;find('suggestion row')?.remove()}}setPos(d.pos0-dx/92)}}});
const end=()=>{if(!d)return;const q=d;d=null;clearTimeout(q.lp);if(q.b)q.b.getAnimations().forEach(a=>a.cancel());
  if(q.peek){ST.orig=0;tone();$('toast').classList.remove('on');return}
  if(q.turn){const r=Math.round(q.pos0),still=performance.now()-q.lt>90,v=still?0:-q.v/92*1000;let t=Math.round(pos+v*.16);if(t===r&&Math.abs(q.dx)>30)t=r-Math.sign(q.dx);return spring(clamp(t,r-4,r+4),clamp(v,-14,14))}
  if(q.held&&live()&&!q.moved){return spring(Math.round(pos))}
  if(q.hold){const l=stage().querySelector('.edit');if(l)l.style.filter=edFilter();$('toast').classList.remove('on')}
  if(q.slider||q.split&&q.moved||(q.row&&q.moved&&q.axis==='x'))return;if(q.dial){if(!q.moved&&cur==='editor')ST.undo.pop();return q.moved?redraw():0}
  if(q.moved){if(cur==='viewer'&&q.axis==='x'){const i=ST.si+(q.dx<0?1:-1);if(Math.abs(q.dx)>60&&i>=0&&i<ST.shots.length)return page(i);const v=find('viewfinder');v.animate(calm?[]:[{transform:v.style.transform},{transform:'none'}],{duration:220,easing:'ease-out'});v.style.transform='';return}
    if(cur==='looks'&&q.axis==='x'&&Math.abs(q.dx)>36&&q.py<620){const a=lks(),i=a.findIndex(l=>l.id===ST.look);ST.look=a[mod(i+(q.dx<0?1:-1),a.length)].id;centre();buzz(6);return redraw()}
    if(q.lib&&q.axis==='y'){if(q.over>110)return home('down');q.lib.style.transform=`translateY(${ST.libY}px)`;return}
    if(q.light)return;
    if(q.axis==='y'){if(q.dy>70&&['controls','make'].includes(cur))return tap([{controls:'close',make:'close preset editor'}[cur]]);if(q.dy<-60&&live())return show('presets','up')}
    return}
  if(q.hold)return;
  if(live()&&q.names.includes('viewfinder'))return focusAt(q.px,q.py);
  if(tap(q.names)==='off'){if(q.p.some(n=>n.dataset.n==='tile'&&n.textContent.startsWith('Timer')))ST.timer='Off';else ST.flash='Off';redraw()}};
phone.addEventListener('pointerup',end);phone.addEventListener('pointercancel',()=>{if(d){d.moved=1;d.dx=0;d.axis='';end()}});
phone.addEventListener('contextmenu',e=>e.preventDefault());
let wl=0;phone.addEventListener('wheel',e=>{if(live()&&Math.abs(e.deltaX)>12){e.preventDefault();halt();ST.sug=0;setPos(pos+e.deltaX/260);clearTimeout(wl);wl=setTimeout(()=>live()&&spring(Math.round(pos)),110)}else if(cur==='presets'){e.preventDefault();ST.libY=clamp((ST.libY||0)-e.deltaY,Math.min(0,760-ST.libH),0);find('lib').style.transform=`translateY(${ST.libY}px)`}},{passive:false});
phone.addEventListener('keydown',e=>{if(e.target!==phone)return;const k=e.key,s=k==='ArrowRight'?1:-1;if(k==='ArrowRight'||k==='ArrowLeft'){e.preventDefault();if(live())turn(s);else if(cur==='viewer')page(ST.si+s);else if(cur==='looks'){const a=lks(),i=a.findIndex(l=>l.id===ST.look);ST.look=a[mod(i+s,a.length)].id;centre();redraw()}}else if(live()&&(k==='ArrowUp'||k==='ArrowDown')){e.preventDefault();if($('fx').hidden)focusAt(206,300);light(ST.ev+(k==='ArrowUp'?.25:-.25))}else if(k==='Enter'){if(live())shoot();else if(cur==='welcome')tap(['button/Start shooting'])}else if(k==='Escape')home()});
$('q').firstElementChild.oninput=e=>{ST.q=e.target.value;ST.libY=0;redraw()};
$('q').lastElementChild.onclick=()=>{ST.sq=0;ST.q='';$('q').hidden=true;redraw()};
// ---- page around the phone
const DEMO={turn(){home();setTimeout(()=>turn(2),400)},focus(){home();setTimeout(()=>{focusAt(200,300);if(!calm)anim(1100,k=>light(Math.sin(k*Math.PI)*1.3));},450)},shoot(){home();setTimeout(shoot,450)},night(){(G.tex.city?scene('city'):G.load('city',.62).then(()=>scene('city'))).then(()=>{if(!RING.includes('night'))RING.push('night');setTimeout(()=>to('night',()=>setTimeout(shoot,250)),350)})},looks(){ST.si=0;const s=shot();ST.look=LK.some(l=>l.id===s.look)?s.look:'GOLDEN';show('looks')},make(){show('make')}};
$('try').innerHTML=[['turn','Turn the Halo','It now follows your finger and spins on'],['focus','Tap to focus, slide for light','Hold the photo to see the original'],['shoot','Take a photo','It flies to the gallery, ready for the next'],['night','Watch a night shot','The photo gathers light for 3 seconds'],['looks','Change the look later','All the app’s looks, on your own shot'],['make','Make a preset','Save it and it joins your Halo']].map(([g,a,b])=>`<li><button data-demo="${g}">${a}<span>${b}</span></button></li>`).join('');
const thumbs=()=>{$('scenes').innerHTML=Object.entries(SCN).map(([k,s])=>`<button data-scene="${k}" aria-label="${s[0]}${k==='lake'?' lake':''}" style="background-image:url(${s[4]||`scene/${k}_s.jpg`})"></button>`).join('')+'<button class="add" id="own">Your photo</button>'};thumbs();
$('jump').innerHTML=[['welcome','Welcome'],['cam','Camera'],['controls','Controls'],['presets','Presets'],['video','Video'],['pro','Pro'],['portrait','Portrait'],['viewer','Gallery'],['editor','Editor'],['settings','Settings']].map(([g,a])=>`<button data-go="${g}">${a}</button>`).join('');
document.addEventListener('click',e=>{const b=e.target.closest('main button');if(!b||phone.contains(b))return;const x=b.dataset;ST.rec=0;if(b.id==='own')return $('file').click();if(x.demo)DEMO[x.demo]();else if(x.scene)scene(x.scene);else if(x.go==='cam')home();else if(x.go==='editor'){ST.ed={...shot().ed};show('editor')}else show(x.go);if(innerWidth<761)$('holder').scrollIntoView({behavior:calm?'auto':'smooth',block:'start'})});
$('file').onchange=async e=>{const f=e.target.files[0];e.target.value='';if(!f)return;try{const b=await createImageBitmap(f,{imageOrientation:'from-image'}),k=Math.min(1,2000/Math.max(b.width,b.height)),c=document.createElement('canvas');c.width=b.width*k;c.height=b.height*k;c.getContext('2d').drawImage(b,0,0,c.width,c.height);const id='own'+Date.now();G.put(id,c,c.width,c.height);SCN[id]=['Your photo','','',.5,small(c,144)];thumbs();await scene(id);toast('Your photo, only in this browser')}catch{toast('This image could not be opened')}};
const fit=()=>{const vw=document.documentElement.clientWidth,m=vw<761;scale=clamp(Math.min(m?(vw-20)/412:1,(innerHeight-(m?20:48))/892),.5,1);phone.style.transform=`scale(${scale})`;const h=$('holder');h.style.width=412*scale+'px';h.style.height=892*scale+'px'};
addEventListener('resize',fit);addEventListener('load',fit);new ResizeObserver(fit).observe(document.documentElement);fit();
if(!G.gl){$('phone').innerHTML='<p style="padding:80px 30px">This prototype needs WebGL 2. Please open it in an up-to-date Chrome, Safari or Firefox.</p>';throw Error('WebGL 2 missing')}
phone.insertBefore(make(cur),$('fl'));after();
(async()=>{await Promise.all([G.init(),G.load('sunset',.44)]);ST.amb=ambOf(cam);if(GLS.test(cur))redraw();
  await Promise.all(Object.entries(SCN).map(([k,s])=>G.load(k,s[3])));
  const first=[['sunset','golden','Today'],['city','night','Yesterday'],['dog','pets','Yesterday'],['food','food','Monday'],['jelly','teal','Sunday'],['flower','daily','Sunday'],['lake','film','Last week']];
  for(const[s,k,day]of first){ST.shots.push(shotOf({scene:s,a:lookOf(k)},k,{day}));await new Promise(r=>setTimeout(r))}
  if(live()||['video','pro','portrait'].includes(cur))redraw();window.PROTO.ready=1})().catch(e=>{console.error(e);toast('Could not load. Please reload.')});
window.PROTO={show,ST,RING,scene,to,get cur(){return cur},get cam(){return cam},get pos(){return pos}};
}
