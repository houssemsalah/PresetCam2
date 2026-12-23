import sys,glob,os,cv2,numpy as np
from skimage import color
O='/tmp/claude-0/s/192139277751/scratchpad/iq/hdrp/'
tot=[]
for p in sorted(glob.glob(sys.argv[1]+'/*.png')):
    b=os.path.basename(p)[:-4];a=cv2.imread(p);f=cv2.imread(O+b+'/final.jpg');h=460
    A=cv2.resize(a,(int(a.shape[1]*h/a.shape[0]),h),interpolation=3);F=cv2.resize(f,(A.shape[1],h),interpolation=3)
    la=color.rgb2lab(A[...,::-1]);lf=color.rgb2lab(F[...,::-1])
    d=color.deltaE_ciede2000(cv2.GaussianBlur(la,(0,0),3),cv2.GaussianBlur(lf,(0,0),3)).mean()
    g=cv2.cvtColor(a,cv2.COLOR_BGR2GRAY).astype(np.float32);hp=g-cv2.GaussianBlur(g,(0,0),1.2)
    k=16;H,W=g.shape;t=hp[:H//k*k,:W//k*k].reshape(H//k,k,W//k,k).std((1,3));gm=g[:H//k*k,:W//k*k].reshape(H//k,k,W//k,k).mean((1,3))
    v=t[(gm>15)&(gm<235)]
    flat=np.percentile(v,10);det=np.percentile(v,90)
    clip=(a.max(2)>=254).mean()*100
    print(f"{b[:19]} dE {d:4.1f} L {np.median(la[...,0]):4.0f}/{np.median(lf[...,0]):.0f} C {np.hypot(la[...,1],la[...,2]).mean():4.1f}/{np.hypot(lf[...,1],lf[...,2]).mean():.1f} flat {flat:.2f} detail {det:.2f} clip {clip:.2f}/{(f.max(2)>=254).mean()*100:.2f}");tot.append((d,flat,det))
print('MEAN dE %.2f flat %.2f detail %.2f'%tuple(np.mean(tot,0)))
