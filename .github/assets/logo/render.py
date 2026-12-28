"""Emerald and block-wall layers of the PremiumUUID logo, rendered with Blender Cycles.
needs: pip install bpy==5.3.1 (Python 3.13), an OptiX GPU
  python render.py gem.png ../../../docs/public/emerald.png --res 1024 --samples 128 --transparent
  python render.py wall.png ../../../docs/public/emerald.png --res 1024 --samples 256 --wall
title.png (lettering) was made at mctitlegenerator.com: Minecraft Ten, Cracked / Bevelled Gold (hue 76).
then: python recolor.py title.png title_em.png && bash compose.sh title_em.png gem.png wall.png ."""
import bpy, sys, math, random, argparse
from mathutils import Vector
p=argparse.ArgumentParser(); p.add_argument('out'); p.add_argument('emerald')
p.add_argument('--res',type=int,default=512); p.add_argument('--samples',type=int,default=32)
p.add_argument('--threads',type=int,default=5); p.add_argument('--wall',action='store_true'); p.add_argument('--transparent',action='store_true')
a=p.parse_args()
bpy.ops.wm.read_factory_settings(use_empty=True)
S=bpy.context.scene
lin=lambda c:c/12.92 if c<=.04045 else ((c+.055)/1.055)**2.4
def rgb(h): return tuple(lin(int(h[i:i+2],16)/255) for i in (0,2,4))+(1,)
def mat(name,rough,emit=0,metal=0,coat=0):
    m=bpy.data.materials.new(name); m.use_nodes=True; n=m.node_tree
    b=next(x for x in n.nodes if x.type=='BSDF_PRINCIPLED')
    at=n.nodes.new('ShaderNodeVertexColor'); at.layer_name='Col'
    n.links.new(at.outputs[0],b.inputs['Base Color']); n.links.new(at.outputs[0],b.inputs['Emission Color'])
    b.inputs['Emission Strength'].default_value=emit; b.inputs['Roughness'].default_value=rough
    b.inputs['Metallic'].default_value=metal; b.inputs['Coat Weight'].default_value=coat
    return m
def voxels(name,cells,y0,y1,m,side,s=1):
    """cells {(x,z):hex}; one shell, hidden faces culled; side(hex,dir)->hex"""
    V=[];F=[];C=[]
    def q(pts,c): i=len(V); V.extend(pts); F.append((i,i+1,i+2,i+3)); C.append(rgb(c))
    for (x,z),c in cells.items():
        l,r,b,t=x*s,(x+1)*s,z*s,(z+1)*s
        q([(l,y0,b),(r,y0,b),(r,y0,t),(l,y0,t)],c)
        q([(r,y1,b),(l,y1,b),(l,y1,t),(r,y1,t)],side(c,'k'))
        if (x,z-1) not in cells: q([(l,y1,b),(r,y1,b),(r,y0,b),(l,y0,b)],side(c,'b'))
        if (x,z+1) not in cells: q([(l,y0,t),(r,y0,t),(r,y1,t),(l,y1,t)],side(c,'t'))
        if (x-1,z) not in cells: q([(l,y1,b),(l,y0,b),(l,y0,t),(l,y1,t)],side(c,'l'))
        if (x+1,z) not in cells: q([(r,y0,b),(r,y1,b),(r,y1,t),(r,y0,t)],side(c,'r'))
    me=bpy.data.meshes.new(name); me.from_pydata(V,[],F)
    ca=me.color_attributes.new('Col','FLOAT_COLOR','CORNER')
    for i,c in enumerate(C):
        for k in range(4): ca.data[i*4+k].color=c
    me.materials.append(m); o=bpy.data.objects.new(name,me); S.collection.objects.link(o); return o
def rect(x0,z0,x1,z1): return {(x,z) for x in range(x0,x1) for z in range(z0,z1)}
# ---- PREMIUM, 9 high, 2-cell strokes
SM={'P':["######","######","##..##","##..##","######","######","##....","##....","##...."],
'R':["######","######","##..##","##..##","#####.","#####.","##..##","##..##","##..##"],
'E':["#####","#####","##...","####.","####.","##...","##...","#####","#####"],
'M':["##....##","###..###","########","########","##.##.##","##....##","##....##","##....##","##....##"],
'I':["##"]*9,
'U':["##..##"]*7+["######","######"]}
def word():
    x=0
    for ch in "PREMIUM":
        g=SM[ch]; yield {(x+i,8-j) for j,row in enumerate(g) for i,c in enumerate(row) if c=='#'}; x+=len(g[0])+1
# ---- UUID, 13 high, 4-cell strokes
U=rect(0,0,12,13)-rect(4,4,8,13)
D=(rect(0,0,12,13)-rect(4,4,8,9))-{(11,0),(11,12),(10,0),(11,1),(10,12),(11,11)}
I=rect(0,0,5,13)
big=[(U,0),(U,14),(I,28),(D,35)]
rnd=random.Random(7)
def shade(cells,h,ramp):
    out={}
    for x,z in cells:
        t=(h-1-z)/(h-1)*(len(ramp)-1)+rnd.choice([-.45,-.2,0,0,.2,.45])
        i=max(0,min(len(ramp)-1,round(t)))
        if (x,z+1) not in cells: i=0
        out[(x,z)]=ramp[i]
    return out
stone=['FFFFFF','EEF3F0','DCE4DF','C6D1CB','AEBBB4']
green=['AFFDCD','41F384','17DD62','00C246','00AA2C']
mS=mat('stone',.55,.12); mG=mat('green',.45,.16); mE=mat('emerald',1,1); mK=mat('dark',1)
for m_,v in((mK,.05),(mE,0),(mG,.2)):
  for n in m_.node_tree.nodes:
    if n.type=='BSDF_PRINCIPLED': n.inputs['Specular IOR Level'].default_value=v
def put(parts,h,z0,ramp,m,sd,name,y0,y1):
    allc=set()
    for k,c in enumerate(parts):
        o=voxels(name+str(k),shade(c,h,ramp),y0,y1,m,sd); o.location=(-23.5,0,z0); allc|=c
    ol={(x+i,z+j) for x,z in allc for i in(-1,0,1) for j in(-1,0,1)}
    # solid backplate: fill each row between its ends, so no background shows between letters
    for z in {z for _,z in ol}:
        xs=[x for x,q_ in ol if q_==z]; ol|={(x,z) for x in range(min(xs),max(xs)+1)}
    o=voxels(name+'_outline',{c:'03200D' for c in ol},y0+3.5,y1+1,mK,lambda c,d:'021508'); o.location=(-23.5,0,z0)
for n in mE.node_tree.nodes:
    if n.type=='BSDF_PRINCIPLED':
        for l in list(n.inputs['Base Color'].links): mE.node_tree.links.remove(l)
        n.inputs['Base Color'].default_value=(0,0,0,1)
# ---- emerald from the project's own pixel art
im=bpy.data.images.load(a.emerald); w,h=im.size; px=im.pixels[:]; n=12; em={}
for i in range(n):
    for j in range(n):
        k=(int((j+.5)*h/n)*w+int((i+.5)*w/n))*4
        if px[k+3]>.5: em[(i-6,j-6)]=''.join('%02X'%round(v*255) for v in px[k:k+3])
if not a.wall:
  g=voxels('emerald',em,-1,1,mE,lambda c,d:{'b':'001B00','k':c,'r':'002000'}.get(d,'005300' if c in('005300','002D00') else c),s=1)
  g.scale=(4,4,4); g.location=(0,0,25); g.rotation_euler=(0,0,math.radians(-20))
# ---- backdrop
if not a.transparent:
    pal=['0B2A17','0D301A','0A2414','10381F']; r=random.Random(3)
    for i in range(-9,9):
        for j in range(-6,13):
            d=r.choice([0,0,1,2.2]); o=voxels('bg',{(0,0):r.choice(pal)},14-d,20,mK,lambda c,d:'06180D',s=8); o.location=(i*8,0,j*8)
# ---- camera, below centre looking up: undersides show, like the game's title
T=Vector((0,0,25.2)); cam=bpy.data.cameras.new('c'); co=bpy.data.objects.new('c',cam); S.collection.objects.link(co); S.camera=co
co.location=(0,-88,-14); co.rotation_euler=(T-co.location).to_track_quat('-Z','Y').to_euler(); cam.angle=math.radians(37)
def area(loc,size,e,col):
    l=bpy.data.lights.new('l','AREA'); l.size=size; l.energy=e; l.color=col
    o=bpy.data.objects.new('l',l); S.collection.objects.link(o); o.location=loc; o.rotation_euler=(T-o.location).to_track_quat('-Z','Y').to_euler()
area((-38,-60,70),22,62000,(1,.97,.9)); area((60,-40,-5),45,9000,(.75,1,.88)); area((0,4,75),30,7000,(.3,1,.55))
W=bpy.data.worlds.new('w'); S.world=W; W.use_nodes=True
bg=next(x for x in W.node_tree.nodes if x.type=='BACKGROUND'); bg.inputs[0].default_value=(.55,.7,.62,1); bg.inputs[1].default_value=.45
cp=bpy.context.preferences.addons['cycles'].preferences
cp.compute_device_type='OPTIX'; cp.get_devices()
for d in cp.devices: d.use=d.type=='OPTIX'
assert any(d.use for d in cp.devices),'no OptiX GPU found'
S.render.engine='CYCLES'; S.cycles.device='GPU'; S.cycles.denoiser='OPTIX'
print('GPU:',[d.name for d in cp.devices if d.use]); S.cycles.samples=a.samples; S.cycles.use_denoising=True; S.cycles.max_bounces=4
S.render.threads_mode='FIXED'; S.render.threads=a.threads; S.render.resolution_x=S.render.resolution_y=a.res
S.view_settings.view_transform='Standard'; S.render.film_transparent=a.transparent
S.render.image_settings.file_format='PNG'; S.render.image_settings.color_mode='RGBA'
S.render.filepath=a.out; bpy.ops.render.render(write_still=True)
