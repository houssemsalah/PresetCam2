// Live photo: one WebGL canvas that applies PresetCam's own colour looks to the current scene.
{
const FS=`#version 300 es
precision highp float;precision highp sampler3D;out vec4 o;
uniform sampler2D uSrc;uniform sampler3D uLut;uniform vec2 uSize,uImg;uniform float uZoom,uCx,uEdge,uSoft;
uniform vec4 uA,uB;            // look index, strength, grain, mono
uniform vec4 uAdj;             // exposure stops, warmth, noise, blur px
const vec3 Y=vec3(.2126,.7152,.0722);
float h(vec2 p){p=fract(p*vec2(123.34,456.21));p+=dot(p,p+45.32);return fract(p.x*p.y);}
float vn(vec2 p){vec2 i=floor(p),f=fract(p);f=f*f*(3.-2.*f);return mix(mix(h(i),h(i+vec2(1,0)),f.x),mix(h(i+vec2(0,1)),h(i+1.),f.x),f.y);}
vec3 lut(float k,vec3 c){vec2 t=vec2(mod(k,4.),floor(k/4.));return texture(uLut,vec3((t.x*33.+.5+c.r*32.)/132.,(t.y*33.+.5+c.g*32.)/165.,(.5+c.b*32.)/33.)).rgb;}
vec3 look(vec3 c,vec4 L){vec3 r=c;if(L.x>-.5){float s=L.y,sk=s>1.?lut(18.,c).r:0.;r=clamp(c+mix(s,min(s,1.),sk)*(lut(L.x,c)-c),0.,1.);}
 return L.w>.5?vec3(dot(r,Y)):r;}
void main(){vec2 p=vec2(gl_FragCoord.x,uSize.y-gl_FragCoord.y);float s=max(uSize.x/uImg.x,uSize.y/uImg.y)*uZoom;
 vec2 hf=uSize*.5/(s*uImg),uv=clamp(vec2(uCx,.5),hf,1.-hf)+(p-uSize*.5)/(s*uImg);vec3 c;
 if(uAdj.w<.5)c=textureLod(uSrc,uv,max(0.,log2(1./s))).rgb;else{c=vec3(0);float w=0.,l=max(0.,log2(uAdj.w/s*.42));for(int i=0;i<16;i++){float f=float(i)+.5;vec2 d=vec2(cos(f*2.39996),sin(f*2.39996))*sqrt(f/16.)*uAdj.w;vec3 t=textureLod(uSrc,uv+d/(s*uImg),l).rgb;float k=1.+5.*pow(dot(t,Y),5.);c+=t*k;w+=k;}c/=w;}
 c*=vec3(1.+.22*uAdj.y,1.,1.-.26*uAdj.y);c*=exp2(uAdj.x*.8);c=mix(c,1.-exp(-c*1.9)*.99,smoothstep(.75,1.6,max(c.r,max(c.g,c.b))));c=clamp(c,0.,1.);
 float m=smoothstep(uEdge-uSoft,uEdge+uSoft,p.x/uSize.x);c=mix(look(c,uA),look(c,uB),m);
 float g=mix(uA.z,uB.z,m)*.2+uAdj.z,l=dot(c,Y);if(g>0.){vec2 q=p*412./uSize.x;c+=g*((vn(q*1.5)-.5)*1.4+(h(floor(q*2.))-.5)*.6)*(.25+.75*(1.-pow(abs(2.*l-1.),2.)));}
 o=vec4(c,1);}`;
const cv=document.createElement('canvas');cv.style.cssText='position:absolute;inset:0;width:100%;height:100%;display:block';
const gl=cv.getContext('webgl2',{antialias:false,alpha:false});
const loc={};let pr;const tex={};
const sh=(t,s)=>{const x=gl.createShader(t);gl.shaderSource(x,s);gl.compileShader(x);if(!gl.getShaderParameter(x,gl.COMPILE_STATUS))throw Error(gl.getShaderInfoLog(x));return x};
if(gl){pr=gl.createProgram();gl.attachShader(pr,sh(gl.VERTEX_SHADER,'#version 300 es\nvoid main(){vec2 p=vec2((gl_VertexID<<1)&2,gl_VertexID&2);gl_Position=vec4(p*2.-1.,0,1);}'));gl.attachShader(pr,sh(gl.FRAGMENT_SHADER,FS));gl.linkProgram(pr);gl.useProgram(pr)}
const u=n=>loc[n]??=gl.getUniformLocation(pr,n);
const par=(t,k,v)=>gl.texParameteri(t,k,v);
const pic=s=>new Promise((ok,no)=>{const i=new Image;i.onload=()=>ok(i);i.onerror=no;i.src=s});
const put=(id,im,w,h,cx=.5)=>{const t=gl.createTexture();gl.activeTexture(gl.TEXTURE0);gl.bindTexture(gl.TEXTURE_2D,t);gl.texImage2D(gl.TEXTURE_2D,0,gl.RGB8,gl.RGB,gl.UNSIGNED_BYTE,im);gl.generateMipmap(gl.TEXTURE_2D);par(gl.TEXTURE_2D,gl.TEXTURE_MIN_FILTER,gl.LINEAR_MIPMAP_LINEAR);par(gl.TEXTURE_2D,gl.TEXTURE_WRAP_S,gl.CLAMP_TO_EDGE);par(gl.TEXTURE_2D,gl.TEXTURE_WRAP_T,gl.CLAMP_TO_EDGE);tex[id]={t,w,h,cx}};
const luts=async()=>{const i=await pic('luts.png'),c=document.createElement('canvas');c.width=1089;c.height=627;const x=c.getContext('2d',{willReadFrequently:true});x.drawImage(i,0,0);const d=x.getImageData(0,0,1089,627).data,o=new Uint8Array(132*165*33*4);
 for(let k=0;k<19;k++)for(let b=0;b<33;b++)for(let g=0;g<33;g++)for(let r=0;r<33;r++){const s=((k*33+b)*1089+g*33+r)*4,t=((b*165+(k>>2)*33+g)*132+(k%4)*33+r)*4;o[t]=d[s];o[t+1]=d[s+1];o[t+2]=d[s+2];o[t+3]=255}
 gl.activeTexture(gl.TEXTURE1);gl.bindTexture(gl.TEXTURE_3D,gl.createTexture());gl.texImage3D(gl.TEXTURE_3D,0,gl.RGBA8,132,165,33,0,gl.RGBA,gl.UNSIGNED_BYTE,o);for(const k of[gl.TEXTURE_MIN_FILTER,gl.TEXTURE_MAG_FILTER])par(gl.TEXTURE_3D,k,gl.LINEAR);for(const k of[gl.TEXTURE_WRAP_S,gl.TEXTURE_WRAP_T,gl.TEXTURE_WRAP_R])par(gl.TEXTURE_3D,k,gl.CLAMP_TO_EDGE)};
const by=Object.fromEntries(LOOKS.map(l=>[l.id,l]));
// a look for the shader: id, strength 0..1.5, extra grain, mono
const L=(id,s=1,mono=0,grain)=>[by[id].lut,s,grain??by[id].grain,mono];
const P={scene:'sunset',a:L('NATURAL'),b:null,edge:2,soft:.0001,adj:[0,0,0,0],zoom:1};
const paint=(p,w,h)=>{const t=tex[p.scene];if(!gl||!t)return;gl.viewport(0,0,w,h);gl.activeTexture(gl.TEXTURE0);gl.bindTexture(gl.TEXTURE_2D,t.t);gl.uniform1i(u('uSrc'),0);gl.uniform1i(u('uLut'),1);gl.uniform2f(u('uSize'),w,h);gl.uniform2f(u('uImg'),t.w,t.h);gl.uniform1f(u('uCx'),t.cx);gl.uniform1f(u('uZoom'),p.zoom||1);gl.uniform4f(u('uA'),...p.a);gl.uniform4f(u('uB'),...(p.b||p.a));gl.uniform1f(u('uEdge'),p.edge??2);gl.uniform1f(u('uSoft'),p.soft||.0001);const a=p.adj||[0,0,0,0];gl.uniform4f(u('uAdj'),a[0],a[1],a[2],a[3]*w/412);gl.drawArrays(gl.TRIANGLES,0,3)};
let W=824,H=1098;
window.GFX={cv,gl,tex,P,L,by,pic,put,
 load:async(id,cx)=>{if(!tex[id]){const i=await pic(`scene/${id}.jpg`);put(id,i,i.naturalWidth,i.naturalHeight,cx)}},
 init:luts,
 mount(el,w,h){el.prepend(cv);const r=Math.min(2,Math.max(1,devicePixelRatio||1));W=Math.round(w*r);H=Math.round(h*r);if(cv.width!==W||cv.height!==H){cv.width=W;cv.height=H}paint(P,W,H)},
 draw(){paint(P,W,H)},
 // one still picture; the live picture is painted back in the same frame
 still(p,w,h,type='c',q=.86){const k=[cv.width,cv.height];cv.width=w;cv.height=h;paint({edge:2,...p},w,h);const c=document.createElement('canvas');c.width=w;c.height=h;c.getContext('2d').drawImage(cv,0,0);cv.width=k[0];cv.height=k[1];paint(P,W,H);return type==='c'?c:c.toDataURL('image/jpeg',q)},
 // the soft light around the photo, made from the photo itself
 amb(src){let c=document.createElement('canvas');c.width=6;c.height=12;let x=c.getContext('2d');x.imageSmoothingQuality='high';x.drawImage(src,0,0,6,12);for(const n of[12,24,48,96]){const d=document.createElement('canvas');d.width=n;d.height=n*2;const y=d.getContext('2d');y.imageSmoothingQuality='high';y.drawImage(c,0,0,n,n*2);c=d;x=y}x.fillStyle='#09080c4d';x.fillRect(0,0,96,192);return c.toDataURL('image/jpeg',.8)}};
}
