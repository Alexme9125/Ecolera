"""Original 32 px animated thermal equipment and a native-size control panel."""
from pathlib import Path
from math import atan2, hypot, sin, cos, tau, pi
from PIL import Image, ImageDraw
from art_lib import save_mcmeta, save_png

def dim(rgb, k):
    return tuple(min(255, max(0, round(n*k))) for n in rgb[:3])+(255,)

WHITE=(218,246,255)
CYAN=(52,217,255)
AMBER=(255,155,51)
STEEL=(100,130,155)
DEEP=(7,16,31)
VIOLET=(149,110,255)

def face(name, phase, angle):
    core=name=="fusion_core"
    turbine=name.startswith("advanced_steam")
    heater=name.startswith("advanced_liquid")
    frame=name=="electromagnetic_frame"
    hub=name=="fusion_control_hub"
    im=Image.new("RGBA",(32,32))
    accent=(AMBER if heater or core else CYAN) if phase==2 else VIOLET if phase==1 else (255,85,49) if phase==3 else (54,121,151)
    for i in range(32):
        for j in range(32):
            x,y=i-15.5,j-15.5
            r,t=hypot(x,y),atan2(y,x)
            depth=min(i,j,31-i,31-j)
            if name=="fusion_casing":
                if depth==0:col=(69,138,168,185)
                elif depth==1 and max(abs(x+y),abs(x-y))>23:col=(148,220,239,160)
                elif (i-j in (-18,-16,16,21)) and depth>=3:col=(156,241,255,36)
                else:col=(35,176,220,8)
                im.putpixel((i,j),col)
                continue
            l=1-(x+y)/57
            metal=(88,106,132) if not frame else (68,91,115)
            c=dim(metal,l*(.94+.06*((i+2*j)%3)))
            if depth<3:c=dim(metal,[.28,1.62,.74][depth]*l)
            if frame:
                # Recessed copper windings, brushed steel cross rails and a bolted centre plate.
                a,b=sorted((abs(x),abs(y)))
                light=1-(x+y)/140
                c=dim((63,77,89),light)
                if depth<2:c=dim((58,69,81),light*(.85 if depth==0 else 1.29))
                if a<10:c=dim((78,92,106),light*(1.2 if a>9 else .89))
                if a<8:c=dim((51,65,76),light)
                if a<6:c=dim((117,90,71),light*(.82,1.19,1.05,.88)[int(b)%4])
                if a<3:c=dim((60,71,82),light)
                if a<2:c=dim((92,111,124),light)
                if b<8 and a+b<12:c=dim((42,56,68),light)
                if b<7 and a+b<10:c=dim((94,109,120),light*(1.14 if x+y<0 else .82))
                if b<6 and a+b<9:c=dim((70,83,95),light)
                if r<3.1:c=dim((42,57,69),1)
                if r<2:c=dim((78,145,153),1.05)
                if 11<=b<=14 and 11<=a<=14:c=dim((80,91,100),light)
                if b==a==12.5:c=dim((50,60,70),1)
            elif heater:
                if depth>3:c=dim(DEEP,1.5)
                if depth>=5 and abs(y)<10:
                    m=(i-4)%6
                    c=dim((214,139,78),l*(.24,.5,1.44,.99,.58,.27)[m])
                    if m==3 and phase in (1,2):c=dim(AMBER,1+.5*sin(y*.4+angle))
                if abs(y) in (8.5,9.5) and abs(x)<12:c=dim(STEEL,1.6 if y<0 else .72)
                if r<5:c=dim(DEEP if r<4 else STEEL,1.8)
                if r<3:c=dim(accent,1.25)
            else:
                if abs(x)<2 or abs(y)<2:c=dim(accent,1 if depth>1 else .5)
                if abs(abs(x)-abs(y))<1.5 and depth>1:c=dim(DEEP,1.5)
                if r<14:c=dim(DEEP,1.3)
                if 11.7<r<=13.3:c=dim(STEEL,l*(1.58 if r>=12.7 else .87))
                if 10<r<=11.6 and (t*8/tau+.02)%1>.17:
                    c=dim(accent,1+.48*sin(t*4-angle))
                if 7.9<r<9.6:c=dim(STEEL,l*(.93 if r>9 else .45))
                if turbine and 3.3<r<10:
                    u=(t*8/tau-r*.07-angle/tau)%1
                    c=dim(STEEL,1.9-u*1.3) if u>.13 else dim(DEEP,1.6)
                if hub and 4<r<=7.7:
                    c=dim((58,109,144),1.75 if (t*4/tau+.125)%1<.58 else .42)
                if core and r<8:
                    c=dim(accent,(.45+1.1*(sin(r*1.35-angle+t*2)+1)/2)*(1.1 if phase else .52))
                ball=3.6+(.8*sin(angle) if core else 0)
                if r<=ball:c=dim(accent,1.5-.15*r)
                if r<ball-1.5:c=dim(WHITE,1 if phase in (1,2) else .6)
            if not frame and abs(x)>=10 and abs(y)>=10 and depth in (3,4):
                c=dim(WHITE if depth==3 else STEEL,.9 if not phase else 1.24)
            im.putpixel((i,j),c)
    return im

def panel():
    im=Image.new("RGBA",(256,256))
    d=ImageDraw.Draw(im)
    def box(x,y,w,h,k,edge,bg):
        r=x+w-1
        b=y+h-1
        d.polygon([(x+k,y),(r-k,y),(r,y+k),(r,b-k),(r-k,b),(x+k,b),(x,b-k),(x,y+k)],fill=bg,outline=edge)
    box(0,0,250,246,8,"#09121e","#51758b")
    box(2,2,246,242,7,"#90b7c4","#0a1726")
    box(4,4,242,238,7,"#172e43","#081323")
    d.line((10,19,239,19),fill="#284864")
    d.line((12,19,51,19),fill="#65e1ef")
    for i in range(3):d.line((155+i*4,14,158+i*4,8),fill="#54c9e1")
    for x in (9,173):
        for y in (24,64):
            box(x,y,68,36,4,"#305670","#102136")
            d.line((x+4,y,x+18,y),fill="#f5bd72" if (x,y)==(9,24) else "#91e3ef")
            for i in range(3):
                d.point((x+62-i*2,y+3),"#5891a9")
    for i in range(9):
        for j in range(7):
            d.point((85+i*10,30+j*10),"#264660")
    for r in (15,26,32,35):
        for i in range(4):
            d.arc((125-r,60-r,125+r,60+r),i*90+7,i*90+83,"#224666" if r%2 else "#16314c")
    for i in range(48):
        t=i*tau/48
        r=33 if i%3==0 else 35
        d.line((125+r*cos(t),60+r*sin(t),125+36*cos(t),60+36*sin(t)),fill="#5788a7" if i%3==0 else "#335874")
    for x in (79,164):
        d.rectangle((x,57,x+6,63),fill="#1d3449")
        d.line((x,60,x+6,60),fill="#61cee3")
    box(9,102,232,23,3,"#29465f","#0d1d31")
    for x in range(14,236,11):d.point((x,116),"#3c768f")
    box(9,128,232,22,3,"#29465f","#0d1d31")
    d.line((9,154,240,154),fill="#254560")
    for left in (8,211):
        for row in range(4):
            y=164+row*18
            d.line((left,y,left+28,y),fill="#234156")
            d.line((left,y+2,left+11,y+2),fill="#33617b")
        for row in range(7):
            x=left+row*4
            d.line((x,235,x+3,230),fill="#3e6986")
    for row in range(4):
        for col in range(9):
            x=44+col*18
            y=159+row*18+(4 if row==3 else 0)
            d.rectangle((x,y,x+17,y+17),fill="#041020",outline="#3a5d78" if row<3 else "#509cab")
            d.rectangle((x+1,y+1,x+16,y+16),fill="#233951" if row<3 else "#243e51")
            d.line((x+1,y+1,x+16,y+1),fill="#10253b")
    return im

def generate_fusion(root:Path):
    from generate_data import FUSION
    for name in FUSION:
        for phase,suffix in enumerate(("", "_ignition", "_active", "_paused")):
            if phase and name in ("electromagnetic_frame","fusion_casing"):continue
            count=16 if phase in (1,2) else 1
            frames=Image.new("RGBA",(32,32*count))
            for f in range(count):
                frames.paste(face(name,phase,tau*f/count),(0,f*32))
            path=root/"block"/f"{name}{suffix}.png"
            save_png(frames,path)
            if count>1:save_mcmeta(path,frametime=2,interpolate=True)
    # The renderer places this transverse falloff along the full length of each ribbon.
    bloom=Image.new("RGBA",(8,64))
    for j in range(64):
        alpha=round(255*(1-abs(j-31.5)/32)**2.1)
        for i in range(8):bloom.putpixel((i,j),(255,255,255,alpha))
    save_png(bloom,root/"effect/fusion_beam.png")
    save_png(panel(),root/"gui/fusion_plant.png")
    return {"fusion_plant":{"texture":"ecera:textures/gui/fusion_plant.png","panel":[0,0,250,246],
        "inventory":[45,160],"hotbar_y":218,"tanks":[[9,24,68,36],[9,64,68,36],[173,24,68,36]],
        "burn":[[211,169+14*i,30,12] for i in range(5)],"power":[14,118,222,4],"buttons":[[9,128,74,22],[88,128,74,22],[167,128,74,22]]}}
