# BOBE crystal geometry and matching inventory renders. No reference images used.
from PIL import Image,ImageDraw,ImageFilter
from pathlib import Path as P
import json,math,copy
root=P('Common/Items/Bobe'); icons=P('Common/Icons/ItemsGenerated');sheet=Image.new('RGB',(1000,240),'#172336');draw=ImageDraw.Draw(sheet)
for index,(key,color,rune) in enumerate([
('Guard','ff415c',['.........AA','........ABA','.......ABA.','......ABA..','.....ABA...','..C.ABA....','...CBA.....','....C......','...D.C.....','..D...C....','.C.........']),
('Ranger','35de89',['..C.....AAA','...CC....AA','..B..C..A.A','..B...CA...','..B..AC....','..B.A..C...','..BA...C...','..A...C....','.AB..C.....','A.BCC......','..C........']),
('Decoy','ae70ff',['....AAA....','..AABBBAA..','.ABBBBBBBA.','.ABBBBBBBA.','ABBEEB BEEBA'.replace(' ',''),'ABBEEBBEEBA','ABBBBBBBBBA','ABBBBBBBBBA','ABBBAAABBBA','ABA..A..ABA','A.........A']),
('Beacon','19d9f3',['....AAA....','....ABA....','....ABA....','....ABA....','AAAAABAAAAA','ABBBBBBBBBA','AAAAABAAAAA','....ABA....','....ABA....','....ABA....','....AAA....']),
('BuilderChest','ffa52d',['...........','..CCCCCCC..','.CDDC DCDDC.'.replace(' ',''),'.CDDDDDDDC.','.CCCCCCCCC.','.EEECACEEE.','.CDDCCCDDC.','.CDDDDDDDC.','.CCCCCCCCC.','...........','...........'])]):
 c=tuple(bytes.fromhex(color));mix=lambda a,b,t:tuple(round(x*(1-t)+y*t) for x,y in zip(a,b));white=(255,255,255);deep=(8,9,32)
 colors=[mix(deep,c,.34),mix(deep,c,.49),c,mix(c,white,.72),mix(c,white,.89),white,(255,218,101),(177,87,31),deep,c]
 if index in [0,1]:colors[5]=(255,240,173)
 if index==2:colors[5]=(80,246,255)
 if index==3:colors[5]=(180,255,240)
 nodes=[];vox={}
 def box(x,y,z,w,h,d,m):
  i=len(nodes)+1;layout={face:dict(offset=dict(x=m%5*96,y=m//5*112),mirror=dict(x=False,y=False),angle=0) for face in ('front','back','left','right','top','bottom')}
  shape=dict(type='box',offset=dict(x=0,y=0,z=0),stretch=dict(x=.25,y=.25,z=.28),settings=dict(size=dict(x=w,y=h,z=d)),textureLayout=layout,unwrapMode='custom',visible=True,doubleSided=False,shadingMode='standard')
  if m==9:
   for side in ("front","back"):layout[side]["offset"].update(x=384+24+x,y=112+64-y-h)
  nodes.append(dict(id=str(i),name=('Sigil' if m in [4,5,6,7,8] else 'Prism')+str(i),position=dict(x=(x+w/2)/4,y=15+(y+h/2)/4,z=(z+d/2)*.28),orientation=dict(x=0,y=0,z=0,w=1),shape=shape))
  for xx in range(x,x+w):
   for yy in range(y,y+h):
    for zz in range(z,z+d):vox[xx,yy,zz]=m
 # Stepped polished shoulders and a continuous translucent pane
 rows=[(0,1,12,0,2),(1,1,14,0,2),(2,2,16,9,3),(4,2,19,12,3),(6,2,22,15,4),(8,2,24,18,4),(10,2,26,20,4),(12,2,28,22,5),(14,2,29,23,5)]
 for y,h,outer,inner,dep in rows+[(16,36,30,24,5)]+[(68-y-h,h,o,i,d) for y,h,o,i,d in rows]:
  for side in [-1,1]:
   x=-outer if side==-1 else inner;w=outer-inner
   box(x,y,-dep+1,w,h,2*dep-2,1 if side==1 else 2)
   for z in [-dep,dep-1]:box(x,y,z,w,h,1,3 if (side==-1 and y>=16 or y>52) else 2 if y>4 else 1)
  if inner:box(-inner,y,-1,2*inner,h,1,9)
 for x,y,w,h,dep in [(-29,42,2,9,5),(-27,39,1,6,5),(-23,58,4,2,4),(20,8,4,2,4),(-8,66,11,1,2),(26,19,2,5,5)]:
  for z in [-dep-1,dep]:box(x,y,z,w,h,1,4)
 # Draw each emblem on a native 22-cell grid. Merge adjacent pixels into raised strokes.
 glyph=Image.new('L',(22,22)); pen=ImageDraw.Draw(glyph)
 if key=='Guard':
  colors[5]=(156,216,255)
  pen.line([(3,19),(9,13)],4,3);pen.rectangle((1,18,4,20),3)
  pen.polygon([(5,12),(16,1),(20,1),(20,5),(10,15)],1)
  pen.polygon([(8,13),(19,2),(19,5),(10,14)],2)
  pen.line([(3,9),(12,18)],3,3);pen.rectangle((2,8,4,10),3);pen.rectangle((11,17,13,19),3);pen.rectangle((6,12,9,15),4);pen.rectangle((7,12,8,13),1)
 elif key=='Ranger':
  pen.line([(3,2),(3,18),(19,18)],1,1)
  pen.line([(3,2),(10,2),(16,5),(19,11),(19,18)],4,3)
  pen.line([(3,1),(11,1),(17,5),(20,12),(20,18)],3,2)
  pen.line([(4,17),(17,4)],1,2);pen.polygon([(13,2),(20,1),(19,8)],1)
  pen.line([(1,16),(1,20),(5,20)],3,2)
 elif key=='Decoy':
  colors[6]=(173,126,255);colors[7]=(118,72,196)
  for x,y,light,shade in [(14,1,3,4),(7,5,1,2)]:
   pen.rounded_rectangle((x-5,y-1,x+5,y+8),2,fill=5)
   pen.rounded_rectangle((x-4,y,x+4,y+7),1,fill=light);pen.rectangle((x+2,y+1,x+3,y+6),shade)
   pen.polygon([(x-7,y+16),(x-7,y+10),(x-4,y+8),(x+4,y+8),(x+7,y+10),(x+7,y+16)],5)
   pen.polygon([(x-6,y+15),(x-6,y+11),(x-3,y+9),(x+3,y+9),(x+6,y+11),(x+6,y+15)],shade)
   pen.line([(x-5,y+11),(x-3,y+10),(x+2,y+10)],light,2)
 elif key=='Beacon':
  colors[6]=(10,141,170)
  for inset,tone in [(0,2),(1,1)]:
   pen.rounded_rectangle((7+inset,1+inset,14-inset,20-inset),1,tone);pen.rounded_rectangle((1+inset,7+inset,20-inset,14-inset),1,tone)
  pen.polygon([(10,7),(14,10),(11,14),(7,11)],3);pen.rectangle((10,10,11,11),1)
 else:
  for y in range(22):
   for x in range(22):
    i,j=x//2,y//2;e=rune[j][i]
    if e!='.':glyph.putpixel((x,y),1+'ABCDE'.index(e))
 tex=Image.new('RGBA',(512,256),(0,0,0,255));td=ImageDraw.Draw(tex)
 for j,col in enumerate(colors):
  u,v=j%5*96,j//5*112;td.rectangle((u,v,u+95,v+111),fill=col+(89 if j==9 else 201 if j in (1,2,3) else 255,))
  if j in (1,2,3):
   for yy in range(70):
    for xx in range(60):
     lum=.08+.24*max(0,1-abs(yy+xx*.75-7)/3)+.18*(xx==0)
     tex.putpixel((u+xx,v+yy),mix(col,white,lum)+(201,))
  if j==9:
   for x in range(80):
    for y in range(80):
     gleam=max(0,1-abs(x-.52*y-8)/2.5)
     edge=min(1,abs(x-23.5)/24)
     gleam=max(gleam,.45*max(0,1-abs(x-.52*y-14)/1.5))
     alpha=89
     shade=mix(mix(deep,col,.27+.38*edge+.055*math.cos((x+y)*.24)),white,.025+.62*gleam)
     tex.putpixel((u+x,v+y),shade+(alpha,))
 runs={}
 for y in range(22):
  line=''.join('.ABCDE'[glyph.getpixel((x,y))] for x in range(22))
  j=0
  while j<len(line):
   m=line[j];k=j+1
   while k<len(line) and line[k]==m:k+=1
   if m!='.':
    groups=runs.setdefault((j,k,m),[])
    if groups and groups[-1][1]==y:groups[-1][1]+=1
    else:groups.append([y,y+1])
   j=k
 for (j,k,m),groups in runs.items():
  for start,end in groups:
   for z in [0,-3]:box(round((j-11)*1.72),34+round((11-end)*1.72),z,round((k-11)*1.72)-round((j-11)*1.72),round((11-start)*1.72)-round((11-end)*1.72),2,4+'ABCDE'.index(m))
 name='Veil_'   +key;tex.save(root/(name+'.png'));(root/(name+'.blockymodel')).write_text(json.dumps({'nodes':nodes},separators=(',',':')))
 item=P('Server/Item/Items/Bobe_'+key+'.json');data=json.loads(item.read_text());data.update(Model='Items/Bobe/'+name+'.blockymodel',Texture='Items/Bobe/'+name+'.png',Icon='Icons/ItemsGenerated/'+name+'.png',PlayerAnimationsId='Item',Scale=1.1,UsePlayerAnimations=False);data.pop('Animation',None)
 data['TranslationProperties']={'Name':['Swordsman Crystal','Archer Crystal','Decoy Crystal','Healing Beacon','Team Chest'][index],'Description':['Right-click the ground to summon a melee ally.','Right-click the ground to summon a ranged ally.','Right-click the ground to send a copy of yourself forward.','Right-click the ground to heal nearby allies for 12 seconds.','Right-click to open your team’s shared storage.'][index]}
 item.write_text(json.dumps(data,indent=2))
 # projected voxel preview
 def render(angle):
  pic=Image.new('RGBA',(400,400));dr=ImageDraw.Draw(pic);a=math.radians(angle);cs=math.cos(a);sn=math.sin(a)
  def pt(x,y,z):return round(200+5*(x*cs-z*1.12*sn)),round(200+5*(34-y+.14*(z*1.12*cs+x*sn)))
  for (x,y,z),m in sorted(vox.items(),key=lambda v:v[0][0]*sn+v[0][2]*cs+v[0][1]*.14):
   for delta,light,pts in [((0,0,1),1,[(0,0,1),(1,0,1),(1,1,1),(0,1,1)]),((1,0,0),.63,[(1,0,0),(1,1,0),(1,1,1),(1,0,1)]),((0,1,0),1.2,[(0,1,0),(1,1,0),(1,1,1),(0,1,1)])]:
    if (x+delta[0],y+delta[1],z+delta[2]) in vox:continue
    rgb=tex.getpixel((408+x,175-y))[:3] if m==9 else colors[m]
    dr.polygon([pt(x+i,y+j,z+k) for i,j,k in pts],fill=tuple(min(255,round(v*light)) for v in rgb)+(89 if m==9 else 255,))
  return pic
 img=render(14);mask=img.getchannel('A').filter(ImageFilter.MaxFilter(13));out=Image.new('RGBA',img.size,'#0d1122');out.putalpha(mask);out.alpha_composite(img);icon=out.resize((64,64),Image.Resampling.LANCZOS);icon.save(icons/(name+'.png'));pic=render(32).resize((170,170),Image.Resampling.LANCZOS);sheet.paste(pic,(index*200+15,0),pic);sheet.paste(icon,(index*200+68,168),icon)
sheet.save("Prism-preview.png")
