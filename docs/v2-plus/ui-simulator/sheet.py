import sys
from PIL import Image
ims=[Image.open(f'/tmp/claude-0/s/192139277751/scratchpad/robo/{n}.png').convert('RGB') for n in sys.argv[2:]]
w,h=ims[0].size; s=Image.new('RGB',((w+10)*len(ims),h),'white')
for i,m in enumerate(ims): s.paste(m,(i*(w+10),0))
s.resize((s.width*2//3,s.height*2//3)).save(sys.argv[1])
