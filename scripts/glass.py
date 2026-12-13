"""Cycles studio for VoxaGlass, Blender 4.4. Pass output directory after --."""
import math
import sys
import os
from pathlib import Path
import bpy
from mathutils import Vector

out = Path(sys.argv[-1])
out.mkdir(parents=True, exist_ok=True)
bpy.ops.wm.read_factory_settings(use_empty=True)
sc = bpy.context.scene
sc.render.engine = 'CYCLES'
sc.cycles.samples = int(os.getenv("SAMPLES", 8))
sc.cycles.max_bounces = 10
sc.cycles.transmission_bounces = 8
sc.cycles.use_denoising = True
sc.render.resolution_x = sc.render.resolution_y = int(os.getenv("SIZE", 480))
sc.render.resolution_percentage = 100
sc.render.film_transparent = True
sc.render.image_settings.file_format = 'PNG'
sc.render.image_settings.color_mode = 'RGBA'
sc.view_settings.view_transform = 'AgX'
sc.view_settings.look = 'AgX - Medium High Contrast'
sc.world = bpy.data.worlds.new('Night studio')
sc.world.color = (.015, .034, .09)
bpy.ops.object.camera_add(location=(0,-8,0))
cam = bpy.context.object
cam.rotation_euler = (math.pi/2,0,0)
cam.data.type = 'ORTHO'
cam.data.ortho_scale = 3.38
sc.camera = cam


def light(p, color, watts, w, h):
    bpy.ops.object.light_add(type='AREA', location=p)
    ob = bpy.context.object
    ob.rotation_euler = Vector(p).to_track_quat('Z','Y').to_euler()
    ob.data.shape = 'RECTANGLE'
    ob.data.size = w
    ob.data.size_y = h
    ob.data.energy = watts
    ob.data.color = color


light((-3,-4,4),(.77,.94,1),700,1.4,5)
light((1,1,4),(.22,.6,1),540,4,.28)
light((3,1,.8),(.2,.44,1),740,.25,5)
light((-3,2,-1),(.1,.84,1),510,.4,3.8)
light((1,-1,-4),(.38,.48,1),450,4,.16)
light((4,-2,-1),(1,.57,.28),190,.2,2)


def optical(name, color, transparency=1, metal=0, emit=0):
    m = bpy.data.materials.new(name)
    m.use_nodes = True
    b = m.node_tree.nodes.get('Principled BSDF')
    for key, value in {'Base Color': (*color,1), 'Transmission Weight': transparency,
                       'IOR': 1.48,'Metallic': metal,'Roughness':.065,'Coat Weight':.44,
                       'Coat Roughness':.04,'Emission Color': (*color,1),
                       'Emission Strength':emit}.items():
        b.inputs[key].default_value = value
    return m


ice = optical('Glacier',(.46,.86,1))
blue = optical('Sapphire',(.035,.36,.95),.89,.09)
silver = optical('Rhodium',(.42,.73,1),0,.92)
wave = optical('Signal',(.52,.97,1),.2,.3,2.1)
amber = optical('Honey',(1,.34,.06),.5,0,.8)
teal = optical('Mint',(.06,1,.62),.89,.05)


def finish(ob, m, scale=(1,1,1), angle=(0,0,0), bevel=0):
    ob.scale = scale
    bpy.ops.object.transform_apply(location=False, rotation=False, scale=True)
    ob.rotation_euler = angle
    ob.data.materials.append(m)
    if bevel:
        mod = ob.modifiers.new('Polish','BEVEL')
        mod.width = bevel
        mod.segments = 6
        ob.modifiers.new('Optical normals','WEIGHTED_NORMAL')
    else:
        for poly in ob.data.polygons:
            poly.use_smooth = True


def ball(radius,m,scale=(1,1,1)):
    bpy.ops.mesh.primitive_uv_sphere_add(segments=96,ring_count=48,radius=radius)
    finish(bpy.context.object,m,scale)


def orbit(r,t,m,a):
    bpy.ops.mesh.primitive_torus_add(major_radius=r,minor_radius=t,major_segments=144,minor_segments=32)
    finish(bpy.context.object,m,angle=a)


def signal():
    for k,h in enumerate((.17,.39,.69,.34,.52,.26,.12)):
        bpy.ops.mesh.primitive_cube_add(size=2,location=((k-3)*.204,-.67,0))
        finish(bpy.context.object,wave,(.071,.085,h),(0,0,0),.071)


def shot(name):
    if name in os.getenv("SHOTS","globe icon prism cinema pearl pages mint").split():
        sc.render.filepath = str(out/(name+'.png'))
        bpy.ops.wm.save_as_mainfile(filepath=str(out/(name+'.blend')))
        bpy.ops.render.render(write_still=True)
    for ob in list(sc.objects):
        if ob.type == 'MESH':
            bpy.data.objects.remove(ob, do_unlink=True)


ball(1,blue,(1,.57,1))
orbit(1.05,.098,ice,(1.57,0,0))
orbit(1.1,.035,silver,(1.57,0,0))
signal()
shot("icon")
ball(1.05,blue,(1,.56,1))
orbit(1.07,.08,ice,(1.57,0,0))
orbit(1.34,.073,ice,(.34,-.53,.1))
orbit(1.47,.014,silver,(.34,-.53,.1))
orbit(1.16,.038,blue,(1.21,.2,-.53))
signal()
shot("globe")
for name,m,edges in [('prism',ice,6),('cinema',blue,5),('mint',teal,4)]:
    bpy.ops.mesh.primitive_cone_add(vertices=edges,radius1=.9,radius2=.62,depth=2.15)
    finish(bpy.context.object,m,angle=(.32,.42,.24),bevel=.12)
    ball(.48,amber if name=='cinema' else blue)
    orbit(1.12,.038,silver,(.32,-.32,.2))
    shot(name)
ball(1.04,silver)
orbit(1.36,.1,ice,(.43,.57,.13))
shot("pearl")
for i in range(3):
    bpy.ops.mesh.primitive_cube_add(size=2,location=((i-1)*.18,-i*.17,(i-1)*.1))
    finish(bpy.context.object,[blue,ice,ice][i],(.72,.068,.95),(.18,.28*(i-1),-.34),.064)
shot("pages")
