{
const {T,S}=typeof require!=='undefined'?require('./lib'):LIB_;const ICONS_=typeof require!=='undefined'?JSON.parse(require('fs').readFileSync(__dirname+'/icons.json')):ICONS;const DIR=typeof require!=='undefined'?__dirname+'/img/':'img/';
const SRC=i=>/^(data|blob):/.test(i)?i:DIR+i+'.jpg';
const col=c=>!c?'transparent':T[c]||c;
const fillCss=f=>!f?'':typeof f==='string'?`background:${col(f)};`:`background:linear-gradient(${f.g}deg,${f.s.map(([p,c])=>`${col(c)} ${p*100}%`)});`;
function R(o,inFlex){const st=[];let inner='';
 if(!inFlex||o.abs)st.push(`position:absolute;left:${o.x||0}px;top:${o.y||0}px`);else st.push('position:relative;flex:none');
 if(o.op!=null)st.push('opacity:'+o.op);if(o.rot)st.push(`transform:rotate(${o.rot}deg)`);
 if(o.t==='c'){const s=SPEC.build(o.id);return`<div style="${st.join(';')};width:${o.w}px;height:${o.h}px;border-radius:${o.r||0}px;overflow:hidden;${o.sh?'box-shadow:0 24px 70px #000a':''}"><div style="zoom:${o.sc}">${R({...s,x:0,y:0,r:0},false)}</div></div>`}
 if(o.t==='x'){const[a,b,w,l]=S[o.st];st.push(`font:${w} ${a}px/${b}px Fig;letter-spacing:${l}px;color:${col(o.c)};white-space:${o.w?'normal':'nowrap'}`);if(o.w)st.push(`width:${o.w}px`);if(o.al)st.push('text-align:'+({C:'center',R:'right'})[o.al]);return`<div${o.n?` data-n="${o.n}"`:''} style="${st.join(';')}">${o.s}</div>`}
 if(o.t==='i'){const[tn,ln]=ICONS_[o.i];return`<div data-n="icon" style="${st.join(';')};width:${o.z}px;height:${o.z}px"><svg width="${o.z}" height="${o.z}" viewBox="0 0 256 256" style="display:block">${tn?`<path d="${tn}" fill="${col(o.tc)}" opacity="${o.tc===o.c?.24:.62}"/>`:''}<path d="${ln}" fill="${col(o.c)}"/></svg></div>`}
 if(o.t==='s')return`<div data-n="${o.n}" style="${st.join(';')};width:${o.w}px;height:${o.h}px">${o.s}</div>`;
 if(o.w)st.push(`width:${o.w}px`);if(o.h)st.push(`height:${o.h}px`);
 if(o.d){st.push(`display:flex;flex-direction:${o.d==='H'?'row':'column'};gap:${o.gap||0}px;align-items:${{C:'center',E:'flex-end'}[o.a]||'flex-start'};justify-content:${{C:'center',B:'space-between',E:'flex-end'}[o.m]||'flex-start'}`)}
 if(o.p){const p=o.p;st.push(`padding:${p.length===2?`${p[0]}px ${p[1]}px`:p.map(v=>v+'px').join(' ')}`)}
 st.push(fillCss(o.fill));if(o.img)st.push(`background:url(${SRC(o.img)}) ${o.cropW?'left top/'+o.cropW+'px auto':(o.pos||'center')+'/'+(o.zm&&o.zm!==1?o.zm*100+'%':'cover')}`);
 if(o.flt)st.push('filter:'+o.flt);if(o.r!=null)st.push('border-radius:'+(Array.isArray(o.r)?o.r.map(v=>v+'px').join(' '):o.r+'px'));if(o.clip||o.img)st.push('overflow:hidden');
 const sh=[];if(o.st)sh.push(`inset 0 0 0 ${o.sw||1}px ${col(o.st)}`);if(o.sh)sh.push('0 12px 32px #00000066');if(o.glow)sh.push(`0 0 ${o.glow[1]}px ${col(o.glow[0])}`);if(sh.length&&!o.img)st.push('box-shadow:'+sh.join(','));
 if(o.blur)st.push(`backdrop-filter:blur(${o.blur}px) saturate(1.5)`);
 inner=o.k.map(c=>R(c,!!o.d)).join('');
 if(o.img&&o.st)inner+=`<div style="position:absolute;inset:0;border-radius:${o.r}px;box-shadow:inset 0 0 0 ${o.sw||1}px ${col(o.st)}"></div>`;
 if(o.img&&o.sh)st.push('box-shadow:0 16px 40px #00000073');
 return`<div data-n="${o.n||''}"${o.key?` data-key="${o.key}"`:''} style="${st.join(';')}">${inner}</div>`}
const page=(screens,yy=0)=>`<!doctype html><style>@font-face{font-family:Fig;src:url(${__dirname}/npm/x_fontsource-variable-figtree-5.3.1.tgz/package/files/figtree-latin-wght-normal.woff2);font-weight:300 900}*{box-sizing:border-box;margin:0}body{background:#e9e8ec;width:${Math.min(screens.length,6)*432}px;height:${Math.ceil(screens.length/6)*912}px}</style>`+screens.map((s,i)=>R(s.w>1000?{...s,x:10,y:(yy+=s.h+20)-s.h-10}:{...s,x:(i%6)*432+10,y:Math.floor(i/6)*912+10},false)).join('');
window.R=R;

}
