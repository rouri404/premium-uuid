"""Minecraft-style sky: blue gradient and flat block clouds seen from below.
usage: python render_sky.py OUT.png [--banner|--hero] [--night] [--pitch DEG] [--res N] [--samples N]"""
import bpy, math, argparse
from mathutils import Vector, Euler
p=argparse.ArgumentParser(); p.add_argument('out'); p.add_argument('--pitch',type=float,default=20)
p.add_argument('--night',action='store_true'); p.add_argument('--hero',action='store_true'); p.add_argument('--banner',action='store_true'); p.add_argument('--res',type=int,default=700); p.add_argument('--samples',type=int,default=64)
a=p.parse_args(); bpy.ops.wm.read_factory_settings(use_empty=True); S=bpy.context.scene
lin=lambda c:c/12.92 if c<=.04045 else ((c+.055)/1.055)**2.4
rgb=lambda h:tuple(lin(int(h[i:i+2],16)/255) for i in (0,2,4))+(1,)
def emit(name,h):
    m=bpy.data.materials.new(name); m.use_nodes=True; N=m.node_tree; N.nodes.clear(); e=N.nodes.new('ShaderNodeEmission'); e.inputs[0].default_value=rgb(h)
    o=N.nodes.new('ShaderNodeOutputMaterial'); N.links.new(e.outputs[0],o.inputs[0]); return m
M=[emit(k,h) for k,h in zip(('under','front','side'),('1C2746','2C3A63','161F3A') if a.night else ('DCE9FB','FFFFFF','C3D8F6'))]
# hand-placed clouds: (screen u, v in -1..1, distance, cell size, footprint rows near->far)
CLOUDS=[(-.80,.70,70,4.2,["..###",".####","####."]),(.86,.80,78,4.2,["###..","#####",".####"]),
        (.80,.24,120,5.2,[".####.","######","..###."]),(-.92,.20,125,5.2,["####..","######",".###.."])]
if a.banner:    # 3:1 strip; v spans about -.33..+.33
    CLOUDS=[(-.84,.20,110,4.6,["..###",".####","####."]),(-.93,-.12,190,5.2,["####..","######",".###.."]),(-.05,.27,170,4.6,["..###..","#######"]),
            (.90,.22,115,4.6,["###..","#####",".####"]),(.93,-.10,190,5.2,[".####.","######","..###."]),(.42,.29,210,4.6,["####..",".#####"]),(-.40,.30,220,4.6,["..####","#####."])]
if a.hero:      # 2:1, wide and calm behind text; v spans -.5..+.5
    CLOUDS=[(-.80,.34,120,4.6,["..###",".####","####."]),(-.95,.02,200,5.2,["####..","######",".###.."]),(-.34,.44,210,4.6,["..####","#####."]),(.30,.43,230,4.6,["####..",".#####"]),
            (.82,.30,125,4.6,["###..","#####",".####"]),(.94,-.02,200,5.2,[".####.","######","..###."]),(-.62,-.24,330,6,["#####...","########"]),(.60,-.26,330,6,["..######","######.."])]
FOV=math.tan(math.radians(26)); EYE=Vector((0,-30,0)); R=Euler((math.radians(90+a.pitch),0,0))
V=[];F=[];K=[]
def q(pts,m): b=len(V); V.extend(pts); F.append((b,b+1,b+2,b+3)); K.append(m)
for u,v,dist,U,rows in CLOUDS:
    o=Vector((u*FOV*dist,v*FOV*dist,-dist)); o.rotate(R); o+=EYE; T=U*.5
    c={(i,j) for j,r in enumerate(rows) for i,ch in enumerate(r) if ch=='#'}; w=max(map(len,rows))
    for i,j in c:
        x0=o.x+(i-w/2)*U; x1=x0+U; y0=o.y+j*U; y1=y0+U; z0=o.z; z1=z0+T
        q([(x0,y1,z0),(x1,y1,z0),(x1,y0,z0),(x0,y0,z0)],0)
        if (i,j-1) not in c: q([(x0,y0,z0),(x1,y0,z0),(x1,y0,z1),(x0,y0,z1)],1)
        if (i-1,j) not in c: q([(x0,y1,z0),(x0,y0,z0),(x0,y0,z1),(x0,y1,z1)],2)
        if (i+1,j) not in c: q([(x1,y0,z0),(x1,y1,z0),(x1,y1,z1),(x1,y0,z1)],2)
me=bpy.data.meshes.new('clouds'); me.from_pydata(V,[],F)
for m in M: me.materials.append(m)
for f,k in zip(me.polygons,K): f.material_index=k
S.collection.objects.link(bpy.data.objects.new('clouds',me))
cam=bpy.data.cameras.new('c'); co=bpy.data.objects.new('c',cam); S.collection.objects.link(co); S.camera=co
co.location=(0,-30,0); co.rotation_euler=(math.radians(90+a.pitch),0,0); cam.angle=math.radians(52); cam.clip_end=2000
w=bpy.data.worlds.new('w'); S.world=w; w.use_nodes=True; N=w.node_tree; bg=next(x for x in N.nodes if x.type=='BACKGROUND')
tc=N.nodes.new('ShaderNodeTexCoord'); sp=N.nodes.new('ShaderNodeSeparateXYZ'); cr=N.nodes.new('ShaderNodeValToRGB'); e=cr.color_ramp.elements
N.links.new(tc.outputs['Window'],sp.inputs[0]); N.links.new(sp.outputs[1],cr.inputs[0]); N.links.new(cr.outputs[0],bg.inputs[0])
e[0].position=0; e[0].color=rgb('1B2A52' if a.night else 'A9D0FF'); e[1].position=1; e[1].color=rgb('070B1C' if a.night else '3F7BEA')
cp=bpy.context.preferences.addons['cycles'].preferences; cp.compute_device_type='OPTIX'; cp.get_devices()
for d in cp.devices: d.use=d.type=='OPTIX'
assert any(d.use for d in cp.devices),'no OptiX GPU found'
S.render.engine='CYCLES'; S.cycles.device='GPU'; S.cycles.denoiser='OPTIX'; S.cycles.use_denoising=True; S.cycles.samples=a.samples
S.render.film_transparent=False; S.view_settings.view_transform='Standard'; S.render.resolution_x=a.res; S.render.resolution_y=a.res//3 if a.banner else a.res//2 if a.hero else a.res
S.render.image_settings.file_format='PNG'; S.render.image_settings.color_mode='RGBA'; S.render.filepath=a.out; bpy.ops.render.render(write_still=True)
