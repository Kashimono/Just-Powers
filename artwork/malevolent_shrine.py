"""Generate a Bedrock/Blockbench project and GeckoLib 4 geometry. No raster reference is embedded."""
from pathlib import Path
from math import sin, cos, pi, sqrt
from uuid import uuid5, NAMESPACE_URL
import base64, json, random

rng = random.Random(245)
root = Path('src/main/resources/assets/justpowers')
name = 'malevolent_shrine'
atlas = root / 'textures/entity' / (name+'.png')
bones, elements, groups = {}, [], {}

def key(s):
    return str(uuid5(NAMESPACE_URL, 'justpowers/'+str(s)))

def unit(v):
    return [round(x*4,3) for x in v]

def box(group, mat, x,y,z, w,h,d):
    """Dimensions in blocks. Position is center of the base, positive Z toward the caster."""
    if group not in groups:
        groups[group] = {'name':group,'origin':[0,0,0],'uuid':key(group),'children':[], 'export':True}
        bones[group] = {'name':group,'pivot':[0,0,0],'cubes':[]}
    size=unit([w,h,d])
    uv=[256*(mat%4)+2,256*(mat//4)+2]
    assert (w+d)*8<254 and (h+d)*4<254
    origin=unit([x-w/2,y,z-d/2])
    bones[group]['cubes'].append({'origin':origin,'size':size,'uv':uv})
    uid=key(len(elements))
    groups[group]['children'].append(uid)
    elements.append({'type':'cube','name':group+'_'+str(len(elements)),
                     'from':unit([-x-w/2,y,z-d/2]),'to':unit([-x+w/2,y+h,z+d/2]),
                     'origin':unit([-x,y,z]),'autouv':0,'box_uv':True,'uv_offset':uv,
                     'faces':{f:{'uv':[0,0,1,1],'texture':0} for f in ['up','down','north','south','east','west']},
                     'color':mat%8,'uuid':uid})

def branch(group,mat,points,width):
    for i,(x,y,z) in enumerate(points):
        q=width*(1-0.78*i/len(points))
        a,b,c=points[max(0,i-1)]
        box(group,mat,(x+a)/2,min(y,b),(z+c)/2,q+abs(x-a),q+abs(y-b),q+abs(z-c))

# Layered masonry platform and a cracked, stepped approach.
for j in range(3):
    for side in (-1,1):
        width=13-j*0.65
        box('foundation',12,side*width/2,j*0.65+0.1,0,width,0.68,16-j)
for j in range(4):
    box('steps',13,0,0.17+j*0.36,11-j*0.95,10-j*0.65,0.42,1.35)
for j in range(74):
    x=rng.uniform(-18,18)
    z=rng.uniform(-10.4,10.4)
    if abs(x)>11 or (z>8 and abs(x)>4.8):
        box('rubble',rng.choice([11,12,13]),x,0,z,rng.uniform(0.5,2),rng.uniform(0.45,2.5),rng.uniform(0.7,2))
for s in (-1,1):
    for z in (-6,-1,6):
        x=s*9.2
        box('columns',1,x,1.8,z,2.65,14.2,2.65)
        box('columns',2,x,1.8,z,2.12,14.3,3.05)
        box('columns',2,x,1.8,z,3.08,14.3,2.06)
        for y,w in [(1.8,3.6),(2.35,3.2),(3,3.3),(13.7,3.3),(14.5,3.6),(15.2,4.0)]:
            box('brackets',3 if y!=1.8 else 12,x,y,z,w,0.42,w)
        for j in (-1,1):
            for level in (3.4,12.2):
                box('flame',9,x+0.64*j,level,z+1.57,0.23,1.5,0.16)
                box('lantern_core',10,x+0.64*j,level+0.12,z+1.67,0.095,0.86,0.065)
        for j in (-1,1):
            for k in range(4):
                box('brackets',1,x+j*(1.4+k*0.56),13.6+k*0.62,z,1.25,0.65,1.68)
    for i in range(13):
        box('ribs',3 if i%3 else 14,11.2*s,4.2,-6+i*0.92,0.43,8,0.36)
    for j in range(3):
        box('ribs',1,11.16*s,3+j*4.3,0,0.81,0.61,14)
# Deep recess with gums, irregular paired rows of teeth and tapered canines.
box('void',7,0,2,0,16.5,13,10.7)
box('jaw',5,0,1.85,5.35,15.2,1.1,2.3)
box('lintel',1,0,13.8,4.5,16,2.0,3.7)
for i in range(-9,10):
    q=abs(i)/9
    x=i*0.82
    z=7.73-q*q*1.78
    upper=13.2-2.2*q*q
    lower=2.6+1.65*q*q
    box('lintel',5,x,upper,z-0.5,0.85,15.45-upper,1.6)
    box('jaw',2,x,1.83,z-0.28,0.85,lower-1.35,1.53)
    for top in (True,False):
        height=(1.62 if top else 1.1)+rng.random()*0.54+(0.78 if abs(i) in (6,7) else 0)
        group='teeth' if top else 'jaw'
        for part in range(3):
            yy=upper-(part+1)*height/3 if top else lower+part*height/3
            box(group,6,x,yy,z+part*0.08,0.78-0.13*part,height/3+0.03,1.02-part*0.18)
        box(group,14,x+0.24,upper-height*0.74 if top else lower,z-1.1,0.6,height*0.77,0.65)
for x in range(-9,10,2):
    box('back',1,x,2,-6.85,1.8,13,0.7)
    box('back',3,x,2,-7.35,0.27,13,0.35)
for j in range(4):
    box('back',2,0,3.2+j*3.5,-7.53,21,0.5,0.34)
# Three curved eave courses and exposed rafters, repeated on both faces.
for layer in range(3):
    width=14+layer*2.35
    depth=7.7+layer*1.3
    for i in range(-18,19):
        x=i*width/18
        y=15.5+layer*1.95+2.35*(abs(i)/18)**4
        z=depth-1.5*(abs(i)/18)**3
        box('roof',0,x,y,0,1.15,1.4,z*2)
        for side in (-1,1):
            box('rafters',2,x,y-0.3,side*(z-0.6),0.52,0.53,2.2)
            box('roof_trim',3,x,y+0.27,side*(z+0.1),1.13,0.37,0.74)
            box('tiles',4,x,y+1.05,side*z,0.76,0.68,1.06)
            if abs(i)<9 and layer==1:
                box('lattice',8,x,y-0.79,side*(z-0.9),0.2,0.65,0.23)
for i in range(-13,14):
    q=abs(i)/13
    x=i*1.22
    y=21+2.1*q**4
    box('roof',1,x,20.6,0,1.3,max(0.4,y-20.1),15.4)
    for j in range(5):
        z=(4-j)*1.84
        for side in (-1,1):
            box('tiles',4,x,y+0.6*j,side*z,1.29,0.85,2.1)
for side in (-1,1):
    for i in range(-10,11):
        x=i*0.65
        y=22.55+5.75*(1-abs(i)/10)**1.4
        box('gable',2,x,21.1,side*6.65,0.72,y-21,3.7)
        box('gable',0,x,y,side*7.1,0.8,0.92,4.5)
        box('crest',14,x,y+0.4,side*9.4,0.68,0.34,0.28)
        if abs(i)<6:
            box('gable',7,x,21,side*8.67,0.7,0.74+3.4*(1-(i/6)**2),0.35)
    for k in range(3):
        x0=6+3.1*k
        for back in (-1,1):
            pts=[]
            for q in range(13):
                f=q/12
                a=f*1.9
                pts.append((side*(x0+1.75*sin(a)-2.4*f*f),22.35+2*k/3+4.8*(1-cos(a))/1.33,back*5.4))
            branch('horns',11,pts,1.56)
            box('horns',14,*pts[-1],0.28,0.45,0.26)
    # Gnarled branching black trees with bone spurs and exposed roots.
    for k in range(3):
        x0=side*(16.1 if k==0 else 14.8+k)
        z0=(6,-3,-8)[k]
        height=(12,10,8)[k]
        pts=[(x0+side*0.73*sin(a*0.37+k),a*0.58,z0+sin(a*0.21)) for a in range(height*2)]
        branch('trees',11,pts,1.3)
        for j in range(7):
            x,y,z=pts[6+j]
            sign=side*(1 if j%2 else -1)
            limb=[(x+sign*n*0.27,y+n*0.36+0.28*sin(n*0.62),z+0.47*cos(n*0.5)) for n in range(10)]
            branch('trees',11,limb,0.63)
            x,y,z=limb[5]
            branch('trees',11,[(x-sign*n*0.13,y+0.35*n,z+0.17*n) for n in range(6)],0.46)
        for j in range(3):
            branch('roots',1,[(x0+side*n*0.32*cos(j*2),2.6-n*0.3,z0+n*0.32*sin(j*2)) for n in range(9)],0.84)
    for i in range(9):
        branch('bone_spurs',14,[(side*(6.8+i*1.1+n*0.15),0.5+n*0.33,9.5+cos(i)*1.1) for n in range(4+i%4)],0.61)
box('crest',14,0,28.7,0,0.85,1.28,14)
for s in (-1,1):
    for i in range(6):
        box('crest',3,s*(16.4+i*0.53),22.3+i*0.48,0,1.03,0.89,2.5)

geo={'format_version':'1.12.0','minecraft:geometry':[{'description':{
    'identifier':'geometry.malevolent_shrine','texture_width':1024,'texture_height':1024,
    'visible_bounds_width':12,'visible_bounds_height':10,'visible_bounds_offset':[0,3.5,0]},
    'bones':list(bones.values())}]}
project={'meta':{'format_version':'4.10','model_format':'bedrock','box_uv':True},
         'name':name,'model_identifier':name,'visible_box':[12,10,3.5],
         'resolution':{'width':1024,'height':1024},'elements':elements,'outliner':list(groups.values()),
         'textures':[{'name':atlas.name,'id':'0','uuid':key('atlas'),'width':1024,'height':1024,
                      'mode':'bitmap','source':'data:image/png;base64,'+base64.b64encode(atlas.read_bytes()).decode()}]}
(root/'geo'/f'{name}.geo.json').write_text(json.dumps(geo,separators=(',',':'))+'\n')
Path('artwork',name+'.bbmodel').write_text(json.dumps(project,separators=(',',':'))+'\n')
print(len(elements),'editable cubes in',len(groups),'groups')
