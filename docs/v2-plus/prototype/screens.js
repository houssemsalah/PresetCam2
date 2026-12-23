{
const {T,S,F,H,Vv,X,I,G,SV,IM}=LIB_;
const W=412,HH=892;
const scr=(id,name,...k)=>({t:'f',id,n:name,w:W,h:HH,r:44,clip:1,fill:'ink',k:k.flat().filter(Boolean)});
const bar=()=>F({n:'Status bar',w:W,h:36,c:'StatusBar'},X('9:41','smallB','text',{x:28,y:11}),H({x:322,y:11,gap:5},I('cell-signal-full',16),I('wifi-high',16),I('battery-full',18)));
const nav=()=>F({n:'Nav handle',x:146,y:878,w:120,h:4,r:2,fill:'text',op:.9});
const amb=i=>IM(i,W,HH);
const shade=(y,h,a='00',b='CC')=>F({n:'shade',x:0,y,w:W,h,fill:{g:180,s:[[0,'#09080C'+a],[1,'#09080C'+b]]}});
const gbtn=(i,n,A,o={})=>G({n,w:48,h:48,d:'H',a:'C',m:'C',...o},I(i,o.z||24,o.on?A:'text',A));
const chip=(s,on,A,o={})=>H({n:'chip/'+s,h:36,p:[0,14],gap:6,m:'C',r:999,fill:on?A:'glassLo',...o},o.ic&&I(o.ic,18,on?'on':'text',on?'on':A),X(s,'smallB',on?'on':'text'));
// ---- the Halo: presets orbit the shutter
// name, orb, colour, line, icon, [look, strength, mono, grain], extra {ev, warm}
const PR={daily:['Daily','look_natural','mono','Balanced for every day','sun',['NATURAL']],golden:['Golden hour','look_golden','gold','Warm light, soft highlights','sun-horizon',['GOLDEN']],teal:['Cinematic film','look_teal','aqua','Teal shadows, warm light','film-slate',['TEAL_ORANGE']],mono:['Mono street','look_mono','mono','Deep blacks, visible grain','film-strip',['RICH',1,1,.18]],night:['Night city','s_zsq','violet','Cool shadows, city glow','moon-stars',['NIGHT_TUNGSTEN']],food:['Food','s_pizza','coral','Fresh colour, close focus','fork-knife',['FRESH_FOOD']],pets:['Kids & pets','s_dog','mint','Fast shutter, sharp eyes','paw-print',['NATURAL']],
 land:['Landscape','s_peak','sand','Sharp to the horizon','mountains',['NATURAL']],cinight:['Cinematic night','s_times','violet','Deep blues, held lights','buildings',['NIGHT_TUNGSTEN']],film:['Film 400','s_moto','sand','Soft grain, warm','film-strip',['WARM_FILM']]};
const RING=['pets','food','daily','golden','teal','mono','night'];
const halo=(sel,cy=722)=>{const A=PR[sel][2];return[...RING.map(k=>IM(PR[k][1],56,56,{n:'orb/'+k,x:178,y:cy-28,r:28,st:'line',sw:1.5})),
 F({n:'shutter',x:162,y:cy-44,w:88,h:88,r:44,fill:'#09080C66',st:A,sw:4,glow:[A+'Soft',34]},F({n:'core',x:9,y:9,w:70,h:70,r:35,fill:'white'}),I(PR[sel][4],30,'on',A==='mono'?'on':A,{x:29,y:29}))]};
const presetName=(k,y=634)=>Vv({n:'preset name',x:56,y,w:300,a:'C',gap:2},X(PR[k][0],'head',PR[k][2]==='mono'?'text':PR[k][2]),X(PR[k][3],'small','text'));
const dock=(mode,A,thumb,modes=['Video','Photo','Portrait','Pro'])=>H({n:'dock',x:16,y:800,w:380,h:60,m:'B'},IM(ST.shots[0]?.orb||thumb,48,48,{n:'gallery',r:24,st:'white',sw:2}),
 G({n:'modes',d:'H',a:'C',h:48,p:[4,4],gap:2},...modes.map(m=>H({n:'mode/'+m,h:40,p:[0,10],m:'C',r:999,fill:m===mode?'glassHi':null},X(m,'label',m===mode?A:'text')))),
 gbtn('camera-rotate','flip',A));
const zoom=(A,sel='1x',x=116)=>G({n:'zoom',d:'H',a:'C',m:'C',h:40,p:[3,3],gap:0,x,y:0},...['1x','2','3','5'].map(z=>H({n:'zoom/'+z,w:z===sel?44:40,h:34,m:'C',r:999,fill:z===sel?'glassHi':null},X(z,'smallB',z===sel?A:'text'))));
const REG={};
const ST={flash:'Auto',timer:'Off',ratio:'3:4',zoom:'1x',t:{HDR:1},look:'GOLDEN',str:1,split:150,pv:'Shutter',pi:{ISO:4,Shutter:5,EV:6,Focus:0,WB:3},tool:'Exposure',ed:{},etab:'Light',style:'Natural',pk:'Skin',acc:'coral',mk:4,ms:{Strength:.67,Light:.5,Warmth:.5,Grain:.1},shots:[],si:0,scene:'sunset',sug:1,amb:'amb_tent_natural',lcat:'All',q:'',ev:0,rec:0,picks:{Sunsets:1,Night:1},cat:'For you',shot:'golden',fav:0,last:null,sec:24};
const CAMS={daily:['cam0'],golden:['cam1'],teal:['cam2'],mono:['cam3'],night:['cam4'],food:['cam5'],pets:['cam6'],land:['cam7'],cinight:['cam8'],film:['cam9']};
const SCN={sunset:['Sunset','golden','sun-horizon',.44],city:['Night city','night','moon-stars',.62],food:['Food','food','fork-knife',.5],dog:['Pet','pets','paw-print',.37],lake:['Sunset','golden','sun-horizon',.5],flower:['Flower','','flower',.47],jelly:['Aquarium','','drop',.5]};
const box=()=>({'3:4':[0,64,412,549,36],'1:1':[0,132,412,412,36],'9:16':[51,64,309,549,36],Full:[0,0,412,892,0]})[ST.ratio];
const VF=(b=box(),...k)=>F({n:'viewfinder',x:b[0],y:b[1],w:b[2],h:b[3],r:b[4],clip:1,fill:'ink'},...k);
const HISTO=()=>G({n:'histogram',x:16,y:20,w:122,h:64,r:20},SV('bars',105,46,'',{x:9,y:10}));
const guides=()=>{const[,,w,h]=box(),full=ST.ratio==='Full';return[ST.t.Grid?SV('grid',w,h,`<path d="M${w/3} 0V${h}M${w*2/3} 0V${h}M0 ${h/3}H${w}M0 ${h*2/3}H${w}" stroke="#fff" stroke-opacity=".45" stroke-width="1"/>`):null,ST.t.Level?F({n:'level',x:w/2-50,y:h/2,w:100,h:2,r:1,fill:'mint'}):null,ST.t.Histogram?{...HISTO(),y:full?70:20}:null,full?F({n:'shade',x:0,y:0,w:W,h:120,fill:{g:180,s:[[0,'#09080C99'],[1,'#09080C00']]}}):null,full?F({n:'shade',x:0,y:452,w:W,h:440,fill:{g:180,s:[[0,'#09080C00'],[1,'#09080CE6']]}}):null]};
const info=(...a)=>H({n:'capture info',x:56,y:36,w:300,h:26,m:'C',gap:12},...a);
const camera=(key)=>{const A=PR[key][2],id=CAMS[key][0],[sn,fit]=SCN[ST.scene]||[];return{...scr(id,'Camera, '+PR[key][0],VF(box(),...guides()),bar(),
 info(ST.ev?X('Light '+(ST.ev>0?'+':'−')+Math.abs(ST.ev).toFixed(1),'micro',A):null,X(ST.ratio,'micro','text2'),ST.t.RAW?X('RAW','micro',A):ST.t.HDR?X('HDR','micro','text2'):null,ST.timer!=='Off'?X(ST.timer+' s timer','micro',A):null),
 ST.sug&&fit&&fit!==key?H({n:'suggestion row',x:0,y:484,w:W,m:'C'},G({n:'scene suggestion',h:48,d:'H',a:'C',gap:10,p:[0,8,0,14],sh:1},I(SCN[ST.scene][2],22,'text',PR[fit][2]),X(sn+' found','label'),H({n:'try',h:34,p:[0,14],r:999,fill:PR[fit][2],m:'C'},X('Try '+PR[fit][0],'smallB','on')))):null,
 gbtn(ST.flash==='Off'?'lightning-slash':'lightning','flash',A,{x:16,y:549}),{...zoom(A,ST.zoom),x:120,y:553},gbtn('sliders-horizontal','quick controls',A,{x:348,y:549}),presetName(key),...halo(key),dock('Photo',A),nav()),fill:null}};
for(const k in CAMS)REG[CAMS[k][0]]=()=>camera(k);
const AMB=()=>amb(ST.amb),shot=()=>ST.shots[ST.si]||ST.shots[0];
const pt=(cx,cy,r,a)=>[(cx+r*Math.sin(a*Math.PI/180)).toFixed(1),(cy-r*Math.cos(a*Math.PI/180)).toFixed(1)];
const arc=(cx,cy,r,a,b)=>{const[p,q]=[pt(cx,cy,r,a),pt(cx,cy,r,b)];return`M${p} A${r} ${r} 0 ${b-a>180?1:0} 1 ${q}`};
const ringSvg=(n,sz,v,A,sw=4)=>{const c=sz/2,r=c-sw/2;return SV(n,sz,sz,`<path d="${arc(c,c,r,0,359.9)}" stroke="#ffffff" stroke-opacity=".18" stroke-width="${sw}" fill="none"/><path d="${arc(c,c,r,0,Math.max(1,v*359.9))}" stroke="${T[A]}" stroke-width="${sw}" stroke-linecap="round" fill="none"/>`)};
const knob=(i,l,v,val,A,on)=>Vv({n:'knob/'+l,w:68,a:'C',gap:6},F({n:'ring',w:56,h:56,r:28,fill:on?A:'glassHi'},on?null:ringSvg('value ring',56,v,A,3),I(i,24,on?'on':'text',on?'on':A,{x:16,y:16})),X(l,'micro',on?A:'text2'),);
const dial=(cx,cy,r,A,o={})=>{let s='<g class="tk">';const span=o.span||64,step=o.step||4;for(let a=-span;a<=span;a+=step){const maj=Math.round(a/step)%5===0;const[x1,y1]=pt(cx,cy,r,a),[x2,y2]=pt(cx,cy,r-(maj?18:10),a);s+=`<path d="M${x1} ${y1}L${x2} ${y2}" stroke="#ffffff" stroke-opacity="${(maj?.95:.5)*(1-Math.abs(a)/span*.75)}" stroke-width="${maj?2:1.5}" stroke-linecap="round"/>`}
 s+='</g>';if(o.from!=null)s+=`<path d="${arc(cx,cy,r+8,Math.min(o.from,0),Math.max(o.from,0))}" stroke="${T[A]}" stroke-width="3" stroke-linecap="round" fill="none"/>`;
 const[x1,y1]=pt(cx,cy,r+10,0),[x2,y2]=pt(cx,cy,r-26,0);s+=`<path d="M${x1} ${y1}L${x2} ${y2}" stroke="${T[A]}" stroke-width="4" stroke-linecap="round"/>`;return SV('halo dial',W,o.h||120,s)};
const slider=(w,v,A)=>F({n:'slider',w,h:24},F({n:'track',x:0,y:9,w,h:6,r:3,fill:'glassHi'}),F({n:'fill',x:0,y:9,w:Math.round(w*v),h:6,r:3,fill:A}),F({n:'thumb',x:Math.round(w*v)-12,y:0,w:24,h:24,r:12,fill:'white',sh:1}));
const btn=(s,A,o={})=>H({n:'button/'+s,h:o.h||48,p:[0,o.px||22],gap:8,m:'C',r:999,fill:A||'glassHi',...o},o.ic&&I(o.ic,20,A?'on':'text',A?'on':'text'),X(s,'label',A?'on':'text'));
const V=(id,name,k)=>{REG[id]=()=>scr(id,name,...k())};
// 06 controls
const seg=(items,on,A,w,h=40)=>H({n:'segments',w,h,p:[3,3],r:999,fill:'glassLo',m:'B'},...items.map(s=>H({n:'segment/'+s,w:Math.floor((w-6)/items.length),h:h-6,m:'C',r:999,fill:s===on?A:null},X(s,'smallB',s===on?'on':'text'))));
const ratio=(w,h,l,on)=>Vv({n:'ratio/'+l,w:42,h:66,a:'C',m:'E',gap:6},F({w,h,r:5,st:on?'gold':'text3',sw:2,fill:on?'goldSoft':null}),X(l,'micro',on?'gold':'text2'));
const tog=(i,l,v,on)=>Vv({n:'toggle/'+l,w:84,a:'C',gap:6},H({n:'disc',w:60,h:60,r:30,m:'C',fill:on?'gold':'glassHi'},I(i,26,on?'on':'text',on?'on':'gold')),X(l,'smallB'),X(v,'micro',on?'gold':'text3'));
const TG=([i,l,a,b])=>tog(i,l,ST.t[l]?a:b||'Off',ST.t[l]);
const tile=(w,h,o,...k)=>Vv({n:'tile',w,h,r:28,fill:'glassLo',st:'lineLo',p:[16,16],m:'B',...o},...k);
V('controls','06 Controls',()=>[AMB(),VF(),F({n:'scrim',w:W,h:HH,fill:'ink60'}),bar(),
 G({n:'sheet',x:0,y:268,w:W,h:624,r:[40,40,0,0],blur:40,fill:'ink60'}),
 F({n:'handle',x:188,y:280,w:36,h:4,r:2,fill:'text3'}),
 H({n:'header',x:20,y:298,w:372,h:44,m:'B'},X('Controls','title'),gbtn('x','close','gold',{w:44,h:44})),
 tile(380,96,{x:16,y:354,d:'V'},H({w:348,m:'B'},H({gap:8},I('lightning',22,'text','gold'),X('Flash','label')),X({Off:'Never fires',Auto:'Fires only when needed',On:'Fires every time'}[ST.flash],'small','text2')),seg(['Off','Auto','On'],ST.flash,'gold',348,36)),
 tile(184,124,{x:16,y:462},H({gap:8},I('timer',22,'text','gold'),X('Timer','label')),seg(['Off','3','5','10'],ST.timer,'gold',152,38)),
 tile(184,124,{x:212,y:462,p:[14,8]},H({w:168,m:'B',a:'E'},...[[24,32,'3:4'],[20,36,'9:16'],[28,28,'1:1'],[18,40,'Full']].map(([w,h,l])=>ratio(w,h,l,l===ST.ratio))),H({w:168,m:'C'},X('Frame','smallB','text2'))),
 H({n:'toggles',x:16,y:606,w:380,m:'B',a:'S'},...[['star-four','HDR','Auto'],['aperture','RAW','On'],['play','Motion','On'],['grid-four','Grid','Thirds']].map(TG)),
 H({n:'toggles',x:16,y:716,w:380,m:'B',a:'S'},...[['ruler','Level','On'],['chart-bar','Histogram','On'],['speaker-slash','Mute','On'],['scan','Size','50 MP','12 MP']].map(TG)),
 H({n:'all settings',x:16,y:822,w:380,h:44,m:'C',gap:8,r:999},I('gear-six',20,'text','gold'),X('All camera settings','label'),I('caret-right',16,'text2')),nav()]);
// 07 presets
const pc=(img,n,d,ic,A,w,h,x,y,fav)=>IM(img,w,h,{n:'preset/'+n,x,y,r:28},F({n:'shade',ct:['SCALE','MAX'],x:0,y:h-96,w,h:96,fill:{g:180,s:[[0,'#09080C00'],[1,'#09080CE0']]}}),H({n:'badge',x:12,y:12,w:36,h:36,m:'C',r:18,fill:A},I(ic,20,'on')),fav?I('heart',22,'white',A,{x:w-34,y:19,ct:['MAX','MIN']}):null,Vv({x:14,y:h-52,gap:1,ct:['MIN','MAX']},X(n,'label'),X(d,'small','text2')));
const PL=[['night','Night',228],['food','Food',176],['pets','People',176],['teal','Film',228],['mono','Film',176],['land','Travel',176],['cinight','Night',176],['golden','Travel',176],['film','Film',176],['daily','Travel',176]];
const card=(k,h,x,y)=>{const p=PR[k],on=RING.includes(k);return pc2(p[1],k,p[0],p[3],p[4],p[2],184,h,x,y,on)};
const pc2=(img,k,n,d,ic,A,w,h,x,y,on)=>IM(img,w,h,{n:'preset/'+k,x,y,r:28},F({n:'shade',x:0,y:h-96,w,h:96,fill:{g:180,s:[[0,'#09080C00'],[1,'#09080CE0']]}}),H({n:'badge',x:12,y:12,w:36,h:36,m:'C',r:18,fill:A},I(ic,20,'on')),H({n:'pin/'+k,x:w-50,y:4,w:48,h:48,m:'C'},H({w:34,h:34,m:'C',r:17,fill:'#09080C80'},I('heart',20,on?A:'white',on?A:'#00000000'))),Vv({x:14,y:h-54,gap:1},X(n,'label'),X(d,'small','text2')));
const listed=()=>{const q=ST.q.trim().toLowerCase();const a=[...(PR.mine?[['mine','',176]]:[]),...PL];return q?a.filter(([k])=>(PR[k][0]+' '+PR[k][3]).toLowerCase().includes(q)):ST.cat==='For you'?a:a.filter(c=>c[1]===ST.cat)};
const LIB=y0=>{const y=[y0,y0],o=[];for(const[k,,h]of listed()){const c=y[0]<=y[1]?0:1;o.push(card(k,h,16+c*196,y[c]));y[c]+=h+12}return[o,Math.max(...y)]};
V('presets','07 Presets',()=>{const fit=SCN[ST.scene]?.[1]||'daily',P=PR[fit],find=ST.sq,y0=find?10:274,[cards,end]=LIB(y0);ST.libH=end+40;return[AMB(),F({n:'scrim',w:W,h:HH,fill:'ink60'}),bar(),
 F({n:'clip',x:0,y:96,w:W,h:796,clip:1},F({n:'lib',x:0,y:0,w:W,h:end},
 ...(find?[]:[IM(ST.hero||P[1],380,196,{n:'hero preset',x:16,y:10,r:36,pos:'50% 30%'},F({n:'shade',x:0,y:60,w:380,h:136,fill:{g:180,s:[[0,'#09080C00'],[1,'#09080CD9']]}}),H({n:'reason',x:16,y:16,h:30,p:[0,12],gap:6,r:999,fill:P[2]},I('sparkle',16,'on'),X('Fits this scene','smallB','on')),Vv({x:20,y:128,gap:0},X(P[0],'title'),X(P[3],'small','text2')),btn('Use',P[2],{x:290,y:134,h:44})),
 H({n:'categories',x:16,y:222,gap:8},...[['For you','gold','heart'],['Night','violet','moon-stars'],['Food','coral','fork-knife'],['People','rose','user-focus'],['Film','sand','film-strip'],['Travel','aqua','map-pin']].map(([l,c,i])=>chip(l,l===ST.cat,c,{ic:i})))]),
 ...cards,cards.length?null:X('Nothing found. Try “film” or “night”.','body','text2',{x:22,y:30}))),
 find?null:H({n:'top',x:8,y:44,w:392,h:48,m:'B'},H({gap:4},H({n:'back',w:48,h:48,m:'C'},I('arrow-left')),X('Presets','title')),H({gap:8},gbtn('magnifying-glass','search','gold',{w:44,h:44}),gbtn('plus','new preset','gold',{w:44,h:44}))),
 F({n:'shade',x:0,y:800,w:W,h:92,fill:{g:180,s:[[0,'#09080C00'],[1,'#09080CE6']]}}),nav()]});
// 08 looks
const LK=LOOKS.filter(l=>l.id!=='NATURAL'),LC=['All','Warm','Vivid','Soft','Cinematic','B&W'];
const lks=()=>LK.filter(l=>ST.lcat==='All'||l.group===(ST.lcat==='B&W'?'Black & white':ST.lcat)||l.id==='NONE');
V('looks','08 Looks',()=>[amb(shot().amb),VF([0,64,412,549,36],F({n:'split',x:ST.split-1,y:0,w:2,h:549,fill:'white'}),G({n:'handle',x:ST.split-22,y:250,w:44,h:44,d:'H',a:'C',m:'C',sh:1},I('split-horizontal',22)),G({n:'tag',x:16,y:20,h:28,p:[0,12],d:'H',a:'C'},X('Before','smallB')),G({n:'tag',x:332,y:20,h:28,p:[0,12],d:'H',a:'C'},X('After','smallB','gold')),F({n:'shade',x:0,y:400,w:W,h:149,fill:{g:180,s:[[0,'#09080C00'],[1,'#09080C99']]}}),
  Vv({n:'look title',x:24,y:478,w:364,a:'E'},X(LK.find(l=>l.id===ST.look).label,'display'))),bar(),
 H({n:'categories',x:16,y:626,gap:8},...LC.map(c=>chip(c,c===ST.lcat,'gold'))),
 H({n:'filmstrip',x:16,y:676,gap:8,a:'E',h:96},...lks().map(l=>{const on=l.id===ST.look;return IM(ST.lt?.[l.id]||'look_natural',on?72:60,on?96:80,{n:'look/'+l.id,r:on?22:18,st:on?'gold':null,sw:3})})),
 H({n:'bottom',x:16,y:796,w:380,h:60,m:'B'},gbtn('x','cancel','gold'),H({n:'strength',gap:12},I('drop-half',22,'text','gold'),{...slider(158,ST.str/1.5,'gold'),key:'str'},H({w:44,m:'E'},X(Math.round(ST.str*100)+'%','label','gold',{n:'str text'}))),H({n:'apply look',w:48,h:48,m:'C',r:24,fill:'gold'},I('check',24,'on'))),nav()]);
// 09 night
V('night','09 Night, hold still',()=>[AMB(),VF([0,64,412,549,36],shade(300,249,'00','A6'),Vv({n:'hold',x:56,y:414,w:300,a:'C',gap:4},X('Hold still','display'),X('Gathering light, 2 seconds left','body','text2'))),bar(),
 H({n:'capture info',x:56,y:36,w:300,h:26,m:'C',gap:6},X('Night city','micro','violet'),X('·','micro','text3'),X('9 frames','micro','text2')),
 F({n:'steady',x:176,y:436,w:60,h:28},F({x:0,y:13,w:18,h:2,r:1,fill:'white'}),F({x:42,y:13,w:18,h:2,r:1,fill:'white'}),F({x:24,y:8,w:12,h:12,r:6,fill:'violet'})),
 F({n:'halo progress',x:146,y:654,w:120,h:120,r:60,glow:['violetSoft',60]},ringSvg('progress',120,.62,'violet',7),F({n:'core',x:18,y:18,w:84,h:84,r:42,fill:'white'}),I('moon-stars',36,'on','violet',{x:42,y:42})),
 X('Tap to stop early','small','text2',{x:158,y:796}),nav()]);
// 10 video
const wave=[6,10,16,9,20,28,18,12,24,34,22,14,30,20,10,16,26,36,24,14,8,18,28,16,10,6,12,20,12,6];
V('video','10 Video',()=>[VF([0,0,412,892,0]),shade(0,160,'99','00'),shade(560,332,'00','D9'),bar(),
 H({n:'recording',x:126,y:48,w:160,h:48,m:'C',gap:10,r:999,fill:ST.rec?'rec':'glass',blur:28},F({w:10,h:10,r:5,fill:ST.rec?'white':'rec'}),X('00:00','head')),
 G({n:'format',x:116,y:106,w:180,h:32,d:'H',a:'C',m:'C',gap:6},X('4K 30','smallB'),X('·','small','text2'),X('HLG','smallB','aqua'),X('·','small','text2'),X('Steady','smallB')),
 ST.rec?G({n:'audio',x:96,y:612,w:220,h:52,d:'H',a:'C',m:'C',gap:10},I('microphone',20,'text','aqua'),SV('waveform',150,36,wave.map((h,i)=>`<rect x="${i*5}" y="${18-h/2}" width="3" height="${h}" rx="1.5" fill="${i<19?T.aqua:'#ffffff'}" fill-opacity="${i<19?1:.35}"/>`).join(''))):null,
 {...zoom('aqua'),x:120,y:556},
 F({n:'shutter',x:158,y:674,w:96,h:96,r:48,st:'white',sw:4},ST.rec?F({n:'core',x:30,y:30,w:36,h:36,r:11,fill:'rec'}):F({n:'core',x:11,y:11,w:74,h:74,r:37,fill:'rec'})),
 ...(ST.rec?[gbtn('camera','snapshot','aqua',{x:304,y:694,w:56,h:56,z:26}),X('Snapshot','micro','text2',{x:304,y:756})]:[dock('Video','aqua')]),nav()]);
// 11 pro
const hist=[4,7,12,20,30,38,44,40,34,28,24,20,18,16,20,26,22,14,9,6,4];
const PV={ISO:['50','64','100','125','200','400','800','1600','3200'],Shutter:['1/2','1/4','1/8','1/15','1/30','1/60','1/125','1/250','1/500','1/1000'],EV:['−2.0','−1.7','−1.3','−1.0','−0.7','−0.3','0.0','+0.3','+0.7','+1.0','+1.3','+1.7','+2.0'],Focus:['Auto','0.1 m','0.3 m','0.5 m','1 m','3 m','∞'],WB:['2800','3200','3800','4300','5000','5600','6500','7500']};
const pv=(l,v,on)=>Vv({n:'value/'+l,w:70,h:56,a:'C',m:'C',gap:1,r:20,fill:on?'violet':null},X(l,'micro',on?'on':'text2'),X(v,'label',on?'on':'text'));
V('pro','11 Pro',()=>[AMB(),VF([0,64,412,549,36],0&&G({n:'histogram',x:16,y:20,w:122,h:64,r:20},SV('bars',105,46,hist.map((h,i)=>`<rect x="${i*5}" y="${46-h}" width="4" height="${h}" rx="1.5" fill="${i>17?T.coral:'#fff'}" fill-opacity="${.55+.02*i}"/>`).join(''),{x:9,y:10})),
  F({n:'level',x:146,y:274,w:120,h:2,r:1,fill:'violet'}),HISTO(),chip('RAW',ST.t.RAW,'violet',{x:334,y:14,h:40,...(ST.t.RAW?{}:{fill:'glass'})})),bar(),
 H({n:'capture info',x:56,y:36,w:300,h:26,m:'C',gap:6},X('C1','micro','violet'),X('·','micro','text3'),X('24 mm','micro','text2'),X('·','micro','text3'),X('f/1.8','micro','text2')),
 G({n:'values',x:16,y:540,w:380,h:64,r:24,d:'H',a:'C',m:'B',p:[4,5]},...Object.keys(PV).map(k=>pv(k,PV[k][ST.pi[k]],k===ST.pv))),
 {...dial(206,216,200,'violet',{from:-28,h:216}),x:0,y:624},
 H({n:'dial value',x:106,y:667,w:200,m:'C'},X(PV[ST.pv][ST.pi[ST.pv]],'title','violet')),
 F({n:'shutter',x:166,y:706,w:80,h:80,r:40,st:'violet',sw:4,glow:['violetSoft',34]},F({n:'core',x:9,y:9,w:62,h:62,r:31,fill:'white'}),I('aperture',30,'on','violet',{x:21,y:21})),
 dock('Pro','violet'),nav()]);
// 12 portrait
const pk=(i,l,v,val,on)=>Vv({n:'knob/'+l,w:84,a:'C',gap:5},F({n:'ring',w:64,h:64},ringSvg('value',64,v,'rose',4),F({x:7,y:7,w:50,h:50,r:25,fill:on?'rose':'glassHi'}),I(i,24,on?'on':'text',on?'on':'rose',{x:20,y:20})),X(l,'smallB',on?'rose':'text'),X(val,'micro','text2'));
V('portrait','12 Portrait',()=>[amb('amb_astro'),IM('astro',412,549,{n:'viewfinder',y:64,r:36},SV('face frame',150,170,`<path d="M4 34V20A16 16 0 0 1 20 4H34M116 4H130A16 16 0 0 1 146 20V34M146 136V150A16 16 0 0 1 130 166H116M34 166H20A16 16 0 0 1 4 150V136" stroke="#fff" stroke-width="3" stroke-linecap="round" fill="none"/>`,{x:122,y:40})),bar(),
 H({n:'capture info',x:56,y:36,w:300,h:26,m:'C',gap:6},X('Portrait','micro','rose'),X('·','micro','text3'),X('Real skin texture kept','micro','text2')),
 G({n:'styles',x:92,y:552,d:'H',a:'C',h:44,p:[4,4]},...['Natural','Soft','Glam'].map(m=>H({n:'style/'+m,h:36,w:74,m:'C',r:999,fill:m===ST.style?'rose':null},X(m,'smallB',m===ST.style?'on':'text')))),
 H({n:'left knobs',x:8,y:660,a:'S'},pk('sparkle','Skin',{Natural:.35,Soft:.55,Glam:.75}[ST.style],{Natural:'35',Soft:'55',Glam:'75'}[ST.style],1)),
 pkAt(pk('aperture','Blur',.6,'f/2.0'),320,660),
 F({n:'shutter',x:162,y:662,w:88,h:88,r:44,st:'rose',sw:4,glow:['roseSoft',34]},F({n:'core',x:9,y:9,w:70,h:70,r:35,fill:'white'}),I('user-focus',30,'on','rose',{x:29,y:29})),
 dock('Portrait','rose'),nav()]);
function pkAt(o,x,y){return{...o,x,y}}
// 13 viewer
const act=(i,l,A,on)=>Vv({n:'action/'+l,w:70,a:'C',gap:5},I(i,26,on?A:'text',A),X(l,'micro',on?A:'text2'));
const VA=()=>PR[shot().preset][2];
V('viewer','13 Viewer',()=>{const s=shot(),i0=Math.max(0,Math.min(ST.si-3,ST.shots.length-7));return[amb(s.amb),bar(),
 H({n:'top',x:12,y:42,w:388,h:48,m:'B'},gbtn('arrow-left','back',VA(),{w:44,h:44}),Vv({a:'C'},X(s.day,'label'),X((ST.si+1)+' of '+ST.shots.length,'small','text2')),gbtn('dots-three-vertical','more',VA(),{w:44,h:44})),
 IM(s.img,388,517,{n:'viewfinder',x:12,y:102,r:36,sh:1,flt:s.flt}),
 G({n:'recipe',x:24,y:540,w:364,h:68,r:28,d:'H',a:'C',m:'B',p:[0,12]},H({gap:12},IM(PR[s.preset][1],44,44,{r:22,st:VA(),sw:2}),Vv({gap:1},X(s.lookName||PR[s.preset][0],'label'),X((s.video?'Video, '+s.video:s.flt?'Edited':'Photo'),'small','text2'))),btn('Use again',VA(),{h:40,px:16})),
 H({n:'filmstrip',x:12,y:640,w:388,m:'C',gap:6},...ST.shots.slice(i0,i0+7).map((q,j)=>{const on=i0+j===ST.si;return IM(q.orb,on?64:48,on?64:48,{n:'thumb/'+(i0+j),r:on?20:16,st:on?VA():null,sw:3,flt:q.flt})})),
 G({n:'actions',x:16,y:764,w:380,h:80,r:36,d:'H',a:'C',m:'B',p:[0,10]},act('heart','Favourite',VA(),s.fav),act('sliders-horizontal','Edit',VA()),act('magic-wand','Looks',VA()),act('export','Share',VA()),act('trash','Delete',VA())),nav()]});
// 14 editor
const EK={Light:[['sun','Exposure'],['circle-half','Contrast'],['sun-dim','Highlights'],['moon','Shadows'],['star-four','Whites'],['drop','Blacks']],Colour:[['thermometer-simple','Warmth'],['drop-half','Saturation'],['palette','Tint'],['flower-lotus','Vibrance']],Effects:[['circles-three-plus','Grain'],['selection-background','Vignette'],['sparkle','Glow'],['waveform','Fade']],Detail:[['triangle','Sharpness'],['mountains','Clarity'],['magic-wand','Noise'],['eye','Texture']]};
const EF=l=>{const v=ST.ed[l]||0;const s=v<0?'−':v>0?'+':'';return l==='Exposure'?s+Math.abs(v/20).toFixed(2):s+Math.abs(v)};
const edTop=()=>H({n:'top',x:12,y:42,w:388,h:48,m:'B'},H({gap:8},gbtn('x','close editor','gold',{w:44,h:44}),gbtn('arrow-u-up-left','undo','gold',{w:44,h:44,op:ST.undo?.length?1:.45}),gbtn('arrow-u-up-right','redo','gold',{w:44,h:44,op:ST.redo?.length?1:.45})),btn('Save','gold',{h:44}));
const edNav=(on)=>G({n:'editor nav',x:16,y:800,w:380,h:64,r:32,d:'H',a:'C',m:'B',p:[0,8]},...[['magic-wand','Looks'],['sliders-horizontal','Adjust'],['split-horizontal','Compare'],['crop','Crop']].map(([i,l])=>Vv({n:'nav/'+l,w:86,h:52,a:'C',m:'C',gap:3,r:26,fill:l===on?'glassHi':null},I(i,22,l===on?'gold':'text','gold'),X(l,'micro',l===on?'gold':'text2'))));
const edBase=(ph)=>[amb(shot().amb),F({n:'scrim',w:W,h:HH,fill:'ink60'}),bar(),edTop(),ph];
V('editor','14 Editor',()=>[...edBase(IM(shot().img,340,453,{n:'viewfinder',x:36,y:102,r:32,sh:1},G({n:'hold to compare',x:280,y:393,w:48,h:48,d:'H',a:'C',m:'C'},I('split-horizontal',24,'text','gold')),G({n:'auto',x:12,y:397,h:40,p:[0,14],d:'H',a:'C',gap:6},I('sparkle',20,'text','gold'),X('Auto','smallB')))),
 H({n:'tabs',x:16,y:570,w:380,m:'C',gap:22},...['Light','Colour','Effects','Detail'].map(l=>Vv({n:'tab/'+l,a:'C',gap:5},X(l,'label',l!==ST.etab?'text3':'text'),F({w:18,h:3,r:2,fill:l!==ST.etab?null:'gold'})))),
 H({n:'knobs',x:16,y:612,gap:8},...EK[ST.etab].map(([i,l])=>knob(i,l,Math.abs(ST.ed[l]||0)/50,'','gold',l===ST.tool))),
 H({n:'dial value',x:106,y:698,w:200,m:'C'},X(EF(ST.tool),'title','gold')),{...dial(206,300,286,'gold',{from:-Math.max(-36,Math.min(36,(ST.ed[ST.tool]||0)*1.4)),span:40,step:2,h:64}),x:0,y:730},
 edNav('Adjust'),nav()]);
V('compare','15 Editor, before and after',()=>[...edBase(IM(shot().img,340,453,{n:'viewfinder',x:36,y:102,r:32,sh:1},F({n:'before',x:0,y:0,w:170,h:453,clip:1},IM(shot().img,340,453,{x:0,y:0})),F({n:'split',x:169,y:0,w:2,h:453,fill:'white'}),G({n:'handle',x:150,y:206,w:40,h:40,d:'H',a:'C',m:'C'},I('split-horizontal',22)),G({n:'tag',x:14,y:16,h:28,p:[0,12],d:'H',a:'C'},X('Before','smallB')),G({n:'tag',x:266,y:16,h:28,p:[0,12],d:'H',a:'C'},X('After','smallB','gold')))),
 Vv({n:'summary',x:16,y:584,w:380,r:32,fill:'glassLo',st:'lineLo',p:[18,20],gap:14},X(Object.values(ST.ed).filter(Boolean).length+' changes','head'),...Object.values(EK).flat().filter(([,l])=>ST.ed[l]).slice(0,4).map(([i,l])=>H({n:'change/'+l,w:340,m:'B'},H({gap:10},I(i,20,'text','gold'),X(l,'body')),X(EF(l),'label','gold')))),
 edNav('Compare'),nav()]);
// 16 preset editor
const MK=['NATURAL','RICH','GOLDEN','MATTE','VIVID_POP','MONO_RED'];
const sw=(c,on)=>F({n:'colour/'+c,w:36,h:36,r:18,st:on?c:null,sw:2},F({x:on?5:2,y:on?5:2,w:on?26:32,h:on?26:32,r:16,fill:c}));
V('make','16 Make a preset',()=>[amb('amb_flower'),F({n:'scrim',w:W,h:HH,fill:'ink60'}),bar(),
 H({n:'top',x:12,y:42,w:388,h:48,m:'B'},gbtn('x','close preset editor',ST.acc,{w:44,h:44}),X('New preset','label'),H({w:44,h:44})),
 VF([16,102,380,300,36],G({n:'live',x:16,y:16,h:30,p:[0,12],gap:6,d:'H',a:'C'},F({w:7,h:7,r:4,fill:'mint'}),X('Live','smallB')),shade(170,130,'00','CC'),H({n:'identity',x:18,y:226,w:344,m:'B'},H({gap:12},H({w:52,h:52,m:'C',r:26,fill:ST.acc},I('flower-lotus',28,'on')),Vv({},X('My look','title'),X('Starts from '+SPEC.LK.concat(LOOKS[1]).find(l=>l.id===MK[ST.mk]).label,'small','text2'))))),
 H({n:'colours',x:16,y:418,w:380,m:'B'},...['gold','coral','rose','violet','aqua','mint','sand','mono'].map(c=>sw(c,c===ST.acc))),
 H({n:'filmstrip',x:16,y:474,gap:8},...MK.map((k,i)=>IM(ST.mt?.[k]||'fl_'+i,64,80,{n:'look '+i,r:20,st:i===ST.mk?ST.acc:null,sw:3}))),
 Vv({n:'sliders',x:16,y:574,w:380,r:32,fill:'glassLo',st:'lineLo',p:[18,20],gap:10},...Object.entries(ST.ms).map(([l,v])=>[l,v,l==='Warmth'||l==='Light'?SPEC.sg(v):''+Math.round(v*100)]).map(([l,v,t])=>H({n:'row/'+l,w:340,m:'B'},H({w:76},X(l,'body')),{...slider(206,v,ST.acc),key:'ms.'+l},H({w:34,m:'E'},X(t,'label',ST.acc,{n:'ms text '+l}))))),
 btn('Save preset',ST.acc,{x:16,y:794,w:380,h:56}),nav()]);
// 17 settings
const row=(i,l,d,A,last)=>H({n:'row/'+l,w:380,h:64,p:[0,16],m:'B'},H({gap:14},H({w:40,h:40,m:'C',r:20,fill:A+'Soft'},I(i,22,'text',A)),Vv({gap:1},X(l,'label'),X(d,'small','text2'))),I('caret-right',18,'text3'));
const bt=(x,y,i,l,d,A)=>tile(184,124,{n:'tile/'+l,x,y},H({w:44,h:44,m:'C',r:22,fill:A},I(i,24,'on')),Vv({gap:1},X(l,'label'),X(d,'small','text2')));
V('settings','17 Settings',()=>[AMB(),F({n:'scrim',w:W,h:HH,fill:'ink80'}),bar(),
 H({n:'top',x:12,y:42,w:388,h:48,m:'B'},gbtn('arrow-left','back','aqua',{w:44,h:44}),gbtn('magnifying-glass','search','aqua',{w:44,h:44})),
 X('Your camera','display','text',{x:20,y:102}),
 tile(380,108,{n:'presets tile',x:16,y:158,d:'H',a:'C',p:[0,18]},Vv({gap:2},X('51 presets','title'),X('20 looks, import your own','small','text2')),F({w:140,h:56},...['s_dog','s_pizza','s_zsq','look_golden'].map((k,i)=>IM(k,50,50,{n:'orb '+i,x:i*30,y:3,r:25,st:'ink',sw:3})))),
 bt(16,278,'camera','Photo','12 MP, HDR auto','gold'),bt(212,278,'video-camera','Video','4K 30, steady','aqua'),bt(16,414,'hand-tap','Gestures','Hold, volume, palm','rose'),bt(212,414,'cloud-arrow-up','Backup','Files or Drive','mint'),
 Vv({n:'list',x:16,y:550,w:380,r:28,fill:'glassLo',st:'lineLo',p:[4,0]},row('scan','Focus enhancer','Close-ups, automatic','violet'),row('map-pin','Location tags','Off','coral'),row('flask','Camera Lab','Sensor report','sand'),row('prohibit','Not on this phone','See what and why','mono')),nav()]);
// 18 welcome
const wl=(k,l,x,y,w,h,A,on)=>IM(k,w,h,{n:'pick/'+l,x,y,r:32,st:on?A:null,sw:4},F({n:'shade',x:0,y:h-70,w,h:70,fill:{g:180,s:[[0,'#09080C00'],[1,'#09080CCC']]}}),X(l,'head','text',{x:16,y:h-38}),on?H({n:'check',x:w-46,y:12,w:34,h:34,m:'C',r:17,fill:A},I('check',20,'on')):null);
V('welcome','00 Welcome',()=>[amb('amb_jelly1'),F({n:'scrim',w:W,h:HH,fill:'ink60'}),bar(),
 X('What do you love<br>to shoot?','display','text',{x:20,y:60}),X('We set up your Halo with presets to match.','body','text2',{x:20,y:148}),
 wl('s_tsq','Sunsets',16,186,184,220,'gold',ST.picks.Sunsets),wl('s_dog','Pets',212,186,184,160,'mint',ST.picks.Pets),wl('s_zsq','Night',212,358,184,220,'violet',ST.picks.Night),wl('s_pizza','Food',16,418,184,160,'coral',ST.picks.Food),wl('s_jelsq','Travel',16,590,184,172,'aqua',ST.picks.Travel),wl('s_arches','Street',212,590,184,172,'mono',ST.picks.Street),
 btn('Start shooting','white',{x:16,y:794,w:380,h:56}),nav()]);

const build=id=>REG[id]();
window.SPEC={build,sg:v=>{const n=Math.round((v-.5)*100);return n?(n>0?'+':'−')+Math.abs(n):'0'},reg:k=>{REG[CAMS[k][0]]=()=>camera(k)},ST,PR,PV,EK,LK,lks,RING,CAMS,SCN,MK,box,shot};
}
