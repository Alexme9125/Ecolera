"""Generated metal fittings, insulating jackets, sight glasses and conductor cross-sections."""
from PIL import Image
from art_lib import save_png
from conduit_models import CONDUITS


def tint(color, scale):
    return tuple(min(255, round(v*scale)) for v in color) + (255,)


def generate_conduits(root):
    palettes = {
        "extreme_voltage_cable": ((66,76,90),(220,152,64)),
        "superconducting_cable": ((137,160,177),(78,229,230)),
        "iridium_fluid_pipe": ((99,121,143),(215,169,92)),
        "reinforced_iridium_fluid_pipe": ((71,85,109),(97,193,218)),
    }
    for path, (_, pipe) in CONDUITS.items():
        steel, stripe = palettes[path]
        for part in ("joint","sleeve","cap"):
            im = Image.new("RGBA",(16,16))
            for y in range(16):
                j = min(y,15-y)
                for x in range(16):
                    i = min(x,15-x)
                    bevel = 1.13 if x+y<15 else .86
                    shade = [.43,.85,1.23,1.06,.92,.77,.65,.66][j]*(1.0 if y<8 else .84)
                    c = tint(steel,shade)
                    if part == "cap":
                        radius = max(abs(x-7.5),abs(y-7.5))
                        c = tint(steel,bevel*(.45 if radius>6 else 1.15))
                        if radius<5:
                            c = tint((22,32,49),1)
                        if not pipe and radius<4:
                            c = tint(stripe,1.15 if (x+y)%3 else .68)
                        if not pipe and radius<2:
                            c = tint((225,243,246),1)
                    elif part == "joint":
                        if min(i,j)<2:
                            c = tint(steel,(.46 if min(i,j)==0 else 1.25)*bevel)
                        elif i in (2,3) or j in (2,3):
                            c = tint(steel,bevel*(1.42 if i==2 or j==2 else .60))
                        elif i==4 or j==4:
                            c = tint(stripe,.96*bevel)
                        elif pipe:
                            c = (0,0,0,0)
                        else:
                            c = tint((33,49,68),1)
                            if abs(x-7.5)+abs(y-7.5)<=3:
                                c = tint(stripe,.85 if i<7 or j<7 else 1.4)
                        if (i,j)==(2,2):
                            c = tint((74,83,93),.8)
                    else:
                        if i<2:
                            c = tint(steel,shade*(.72 if i==0 else 1.36))
                        elif j==3:
                            c = tint(stripe, .98 if y<8 else .78)
                        elif pipe and j>=5:
                            c = (0,0,0,0)
                        elif not pipe and j>=6:
                            c = tint(stripe,1.1 if j==6 else .75)
                    im.putpixel((x,y),c)
            save_png(im,root/"block"/f"{path}_{part}.png")
