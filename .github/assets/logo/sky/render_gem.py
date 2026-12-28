"""The Minecraft emerald item given real volume: every sprite pixel keeps its place and colour, depth grows from the rim inwards.
needs: pip install bpy==5.3.1 (Python 3.13), an OptiX GPU
usage: python render_gem.py OUT.png EMERALD.png [--style step|slope] [--depths RIM,BODY,...] [--yaw DEG] [--res N] [--samples N]"""
import bpy, math, argparse
from mathutils import Vector, Euler
p=argparse.ArgumentParser(); p.add_argument('out'); p.add_argument('emerald'); p.add_argument('--style',default='step')
p.add_argument('--depths',default='1.1,1.7'); p.add_argument('--yaw',type=float,default=-22)
p.add_argument('--res',type=int,default=700); p.add_argument('--samples',type=int,default=64)
a=p.parse_args(); bpy.ops.wm.read_factory_settings(use_empty=True); S=bpy.context.scene
DEP=[float(x) for x in a.depths.split(',')]
lin=lambda c:c/12.92 if c<=.04045 else ((c+.055)/1.055)**2.4
im=bpy.data.images.load(a.emerald); w,h=im.size; px=im.pixels[:]; n=12; em={}
for i in range(n):
    for j in range(n):
        k=(int((j+.5)*h/n)*w+int((i+.5)*w/n))*4
        if px[k+3]>.5: em[(i,j)]=tuple(lin(c) for c in px[k:k+3])
out=[(i,j) for i in range(-1,n+1) for j in range(-1,n+1) if (i,j) not in em]
rot=Euler((math.radians(4),0,math.radians(a.yaw))); KEY=Vector((-.45,-.72,.53)).normalized()
V=[];F=[];C=[]
def quad(pts,col,flat=None):
    nrm=(pts[1]-pts[0]).cross(pts[2]-pts[0]).normalized(); nrm.rotate(rot); d=max(0,nrm.dot(KEY))
    s=flat if flat is not None else min(1.08,.42+.78*d)
    b=len(V); V.extend(pts); F.append(tuple(range(b,b+4))); C.append(tuple(min(1,c*s) for c in col)+(1,))
P=lambda x,y,z:Vector((x-n/2,y,z-n/2))
if a.style=='step':
    def depth(c):
        r=min(math.hypot(c[0]-o[0],c[1]-o[1]) for o in out)
        return DEP[min(len(DEP)-1,int(r)-1)]
    dp={c:depth(c) for c in em}
    for (i,j),col in em.items():
        d=dp[i,j]
        quad([P(i,-d,j),P(i+1,-d,j),P(i+1,-d,j+1),P(i,-d,j+1)],col,1)
        quad([P(i+1,d,j),P(i,d,j),P(i,d,j+1),P(i+1,d,j+1)],col)
        for di,dj,e in((-1,0,((0,1),(0,0))),(1,0,((1,0),(1,1))),(0,-1,((0,0),(1,0))),(0,1,((1,1),(0,1)))):
            q=dp.get((i+di,j+dj),0)
            if q>=d: continue
            if di: x=i+(di>0); f=lambda y0,y1:[P(x,y0,j),P(x,y1,j),P(x,y1,j+1),P(x,y0,j+1)]
            else: z=j+(dj>0); f=lambda y0,y1:[P(i,y0,z),P(i+1,y0,z),P(i+1,y1,z),P(i,y1,z)]
            s={(-1,0):.8,(1,0):.55,(0,-1):.42,(0,1):1.05}[di,dj]     # the game's own fixed per-direction block shading
            for y0,y1 in([(-d,-q),(q,d)] if q else [(-d,d)]): quad(f(y0,y1),col,s)
else:
    def ch(x,z):
        r=min(math.hypot(max(o[0]-x,0,x-o[0]-1),max(o[1]-z,0,z-o[1]-1)) for o in out)
        f=min(r,len(DEP)-1); i=min(int(f),len(DEP)-2); return DEP[i]+(DEP[i+1]-DEP[i])*(f-i)
    H={(x,z):ch(x,z) for x in range(n+1) for z in range(n+1)}
    for (i,j),col in em.items():
        A,B,D,E=[(i,j),(i+1,j),(i+1,j+1),(i,j+1)]
        quad([P(q[0],-H[q],q[1]) for q in(A,B,D,E)],col); quad([P(q[0],H[q],q[1]) for q in(B,A,E,D)],col)
        for di,dj,(u,v) in((-1,0,(E,A)),(1,0,(B,D)),(0,-1,(A,B)),(0,1,(D,E))):
            if (i+di,j+dj) not in em:
                quad([P(u[0],H[u],u[1]),P(v[0],H[v],v[1]),P(v[0],-H[v],v[1]),P(u[0],-H[u],u[1])][::-1],col,{(-1,0):.8,(1,0):.55,(0,-1):.42,(0,1):1.05}[di,dj])
me=bpy.data.meshes.new('g'); me.from_pydata(V,[],F); me.update(); ca=me.color_attributes.new('Col','FLOAT_COLOR','CORNER')
for f,c in zip(me.polygons,C):
    for l in f.loop_indices: ca.data[l].color=c
o=bpy.data.objects.new('g',me); S.collection.objects.link(o); o.rotation_euler=rot
m=bpy.data.materials.new('m'); m.use_nodes=True; N=m.node_tree; N.nodes.clear(); me.materials.append(m)
at=N.nodes.new('ShaderNodeVertexColor'); at.layer_name='Col'
e=N.nodes.new('ShaderNodeEmission'); N.links.new(at.outputs[0],e.inputs[0]); q=N.nodes.new('ShaderNodeOutputMaterial'); N.links.new(e.outputs[0],q.inputs[0])
cam=bpy.data.cameras.new('c'); co=bpy.data.objects.new('c',cam); S.collection.objects.link(co); S.camera=co
co.location=(0,-34,-11); co.rotation_euler=(-co.location).to_track_quat('-Z','Y').to_euler(); cam.angle=math.radians(26)
cp=bpy.context.preferences.addons['cycles'].preferences; cp.compute_device_type='OPTIX'; cp.get_devices()
for d in cp.devices: d.use=d.type=='OPTIX'
assert any(d.use for d in cp.devices),'no OptiX GPU found'
S.render.engine='CYCLES'; S.cycles.device='GPU'; S.cycles.denoiser='OPTIX'; S.cycles.use_denoising=True; S.cycles.samples=a.samples
S.render.film_transparent=True; S.view_settings.view_transform='Standard'; S.render.resolution_x=S.render.resolution_y=a.res
S.render.image_settings.file_format='PNG'; S.render.image_settings.color_mode='RGBA'; S.render.filepath=a.out; bpy.ops.render.render(write_still=True)
