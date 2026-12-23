"""Editable parametric model. Run python artwork/cathedral.py from the project root."""
import json
from pathlib import Path

materials = {key: [] for key in ("basalt", "stone", "copper", "glass", "embers")}

def block(material, x, y, z, w, h, d):
    def units(values):
        return [round(value*16, 3) for value in values]
    materials[material].append({"origin": units((x-w/2, y, z-d/2)), "size": units((w,h,d)), "uv": [0,0]})

def lancet(x, y, z, height):
    block("glass", x,y,z,0.72,height,0.14)
    block("embers", x,y+height,z,0.36,0.55,0.14)
    block("copper", x,y,z+0.1,0.08,height,0.1)
    block("copper", x,y+height*0.72,z+0.1,0.85,0.1,0.1)

def spire(x, z, h, width):
    block("basalt", x,0,z,width,h,width)
    block("stone", x,0,z,width+0.5,1.3,width+0.5)
    for side in (-1,1):
        block("stone", x+side*(width/2-0.1),0,z+width/2,0.33,h+1,0.45)
    for y in (h*0.44,h-0.3):
        block("copper",x,y,z,width+0.4,0.26,width+0.4)
    for y in (h*0.12,h*0.54):
        lancet(x,y,z+width/2+0.04,h*0.25)
    for i in range(6):
        edge = width*(1-i/6)
        block("stone" if i%2 else "basalt",x,h+i*0.85,z,edge,0.85,edge)
    block("embers",x,h+4.8,z,0.13,1.85,0.13)

block("basalt",0,-1,0,19,1.5,6)
block("basalt",0,0,0,10,10,3)
for side in (-1,1):
    spire(side*8,0,8,2.5)
    spire(side*5,0,14,3)
    for i in range(5):
        block("stone",side*(3.4-i*0.7),10+i*0.72,0,1,0.9,3)
    for i in range(3):
        lancet(side*(1.0+i*0.92),1,1.6,4.8)
    for i in range(5):
        block("copper",side*(1.8-i*0.36),7.4+i*0.45,1.72,0.48,0.47,0.3)
        block("copper",side*(1.8-i*0.36),7.4-i*0.35,1.72,0.48,0.4,0.3)
spire(0,-1,16,2)
block("glass",0,6.8,1.75,1.5,1.6,0.2)
block("embers",0,6.05,1.9,0.26,3,0.18)
block("embers",0,7.38,1.9,2.5,0.24,0.18)
model = {"format_version":"1.12.0","minecraft:geometry":[{
    "description":{"identifier":"geometry.cathedral","texture_width":1024,"texture_height":1024,
                   "visible_bounds_width":24,"visible_bounds_height":28,"visible_bounds_offset":[0,10,0]},
    "bones":[{"name":name,"pivot":[0,0,0],"cubes":boxes} for name,boxes in materials.items()]}]}
Path("src/main/resources/assets/justpowers/geo/cathedral.geo.json").write_text(json.dumps(model,indent=2)+"\n")
