"""usage: recolor.py TITLE.png OUT.png : maps the green line onto the emerald sprite's own palette by luminance."""
import sys, numpy as np
from PIL import Image
im=np.asarray(Image.open(sys.argv[1]).convert('RGBA')).astype(float); r,g,b=im[...,0],im[...,1],im[...,2]
L=(.2126*r+.7152*g+.0722*b)/255
stops=[(0,'000000'),(.10,'001A08'),(.22,'004A12'),(.36,'007B18'),(.50,'00AA2C'),(.68,'17DD62'),(.80,'41F384'),(.90,'82F6AD'),(1,'E6FFF1')]
xs=[s for s,_ in stops]; c=np.array([[int(h[i:i+2],16) for i in (0,2,4)] for _,h in stops],float)
new=np.stack([np.interp(L,xs,c[:,k]) for k in range(3)],-1)
m=np.clip((g-r)/6,0,1)[...,None]         # stone is warm (R>=G), so only the green line matches
im[...,:3]=im[...,:3]*(1-m)+new*m
print('lum pct of green line',np.percentile(L[(g-r>20)&(im[...,3]>250)],[5,25,50,75,95]).round(2))
Image.fromarray(im.round().astype('uint8')).save(sys.argv[2])
