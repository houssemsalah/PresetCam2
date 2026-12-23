{
// tiny spec language, rendered to HTML here and to Figma later
const T={ink:'#09080C',ink60:'#09080C99',ink80:'#09080CD9',glass:'#1B181F8C',glassHi:'#FFFFFF24',glassLo:'#FFFFFF14',card:'#1A181E',card2:'#26232B',line:'#FFFFFF2E',lineLo:'#FFFFFF14',
 text:'#FFFFFF',text2:'#FFFFFFB8',text3:'#FFFFFFA6',on:'#17120A',white:'#FFFFFF',rec:'#FF4A3D',
 gold:'#FFC24B',coral:'#FF7D5C',violet:'#A594FF',aqua:'#57D6EA',rose:'#FF92B4',mint:'#7FE3A8',sand:'#EBCFA2',mono:'#EDEDF2'};
for(const k of['gold','coral','violet','aqua','rose','mint','sand','mono'])T[k+'Soft']=T[k]+'33';
const S={display:[34,40,700,-.6],title:[24,30,700,-.3],head:[20,26,650,-.2],label:[15,20,600,0],body:[15,21,500,0],small:[13,17,500,.05],smallB:[13,17,600,.05],micro:[12,15,600,.1],value:[44,48,600,-1],huge:[60,60,700,-1.6]};
const F=(o,...kids)=>({t:'f',...o,k:kids.flat().filter(Boolean)});
const H=(o,...k)=>F({d:'H',a:'C',...o},...k),Vv=(o,...k)=>F({d:'V',...o},...k);
const X=(s,st='body',c='text',o={})=>({t:'x',s,st,c,...o});
const I=(i,z=24,c='text',tc,o={})=>({t:'i',i,z,c,tc:tc||c,...o});
const PLAIN=new Set(['x','check','plus','caret-right','caret-down','arrow-left','arrow-u-up-left','arrow-u-up-right','dots-nine','dots-three-vertical','crop','wifi-high','cell-signal-full','battery-full']);
const G=(o,...k)=>F({fill:'glass',blur:28,st:'line',r:999,...o},...k);
const SV=(n,w,h,s,o={})=>({t:'s',n,w,h,s:`<svg xmlns="http://www.w3.org/2000/svg" width="${w}" height="${h}" viewBox="0 0 ${w} ${h}">${s}</svg>`,...o});
const IM=(img,w,h,o={},...k)=>F({n:'photo '+img,img,w,h,...o},...k);
window.LIB_={T,S,F,H,Vv,X,I,G,SV,IM,PLAIN};

}
