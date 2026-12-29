"""Generate the ten bundled Sponge v2 arenas. Run from the repository root."""
from pathlib import Path
import gzip, struct, math, random

ROOT = Path("src/main/resources/duels/maps")
W, H, C = 73, 38, 36
# Floor, secondary, inlay, wall, shadow, trim, roof, fabric, light.
themes = {
    'briar': 'moss_block green_terracotta packed_mud stone_bricks mossy_stone_bricks polished_andesite dark_oak_planks lime_wool shroomlight',
    'sunspire': 'smooth_sandstone cut_sandstone orange_terracotta sandstone red_sandstone smooth_quartz oxidized_copper cyan_wool glowstone',
    'glacier': 'snow_block light_blue_concrete calcite packed_ice blue_ice quartz_bricks warped_planks blue_wool sea_lantern',
    'inferno': 'polished_blackstone blackstone red_nether_bricks polished_blackstone_bricks nether_bricks chiseled_polished_blackstone crimson_planks red_wool shroomlight',
    'sakura': 'pink_terracotta white_terracotta cherry_planks stripped_cherry_log dark_oak_planks smooth_quartz deepslate_tiles pink_wool ochre_froglight',
    'atlantis': 'prismarine prismarine_bricks weathered_copper prismarine_bricks dark_prismarine smooth_quartz warped_planks cyan_wool sea_lantern',
    'eclipse': 'obsidian black_concrete purple_terracotta end_stone_bricks purpur_block quartz_pillar crying_obsidian purple_wool pearlescent_froglight',
    'foundry': 'tuff polished_tuff cut_copper tuff_bricks deepslate_tiles iron_block exposed_cut_copper orange_wool shroomlight',
    'citadel': 'quartz_bricks smooth_quartz blue_terracotta calcite stone_bricks quartz_pillar lapis_block blue_wool sea_lantern',
    'badlands': 'red_sandstone terracotta brown_terracotta orange_terracotta red_terracotta cut_red_sandstone spruce_planks yellow_wool glowstone'
}


def build(name, index):
    rng = random.Random(917 + index)
    floor, alt, ink, wall, dark, trim, roof, flag, light = themes[name].split()
    grid = ['air'] * (W * W * H)

    def put(x, y, z, material):
        if max(abs(x), abs(z)) <= C and 0 <= y < H:
            grid[(y * W + z + C) * W + x + C] = material

    def column(x, z, bottom, top, material):
        for y in range(bottom, top + 1):
            put(x, y, z, material)

    def disk(x, y, z, radius, material, square=False):
        for dx in range(-radius, radius + 1):
            for dz in range(-radius, radius + 1):
                if square or dx*dx + dz*dz <= radius*radius + 1:
                    put(x+dx, y, z+dz, material)

    def leaves(x, y, z, radius, species):
        for dx in range(-radius, radius+1):
            for dz in range(-radius, radius+1):
                for h in range(-1, 2):
                    if dx*dx + dz*dz + h*h*2 <= radius*radius + rng.random()*2:
                        put(x+dx, y+h, z+dz, species + '_leaves[persistent=true]')

    n = [16,12,12,8,8,16,8,12,16,10][index]
    for x in range(-C, C+1):
        for z in range(-C, C+1):
            r, a = math.hypot(x,z), math.atan2(z,x)
            # Fold each wall bay around its central arch.
            angle = (a + math.pi/n) % (2*math.pi/n) - math.pi/n
            d = r * math.cos(angle) if index in (1,3,4,6,9) else r
            u = abs(r * math.sin(angle))
            if d > 35: continue
            column(x,z,0,2,dark)
            v = (math.cos(x*.38) + math.cos(z*.44) + math.cos(r*.62+math.cos(6*a)) + rng.random()*.55)
            tile = floor if v < 1 else alt
            rays = abs(math.sin(a*(3 + index%4)))
            if index in (0,9):
                if v < -1 or abs(z + math.sin(x*.3)*2) < 1.6: tile = ink
            elif index in (1,6,8):
                if abs(r - 9 - 5*math.cos(a*8)) < .9 or int(r) in (16,25) or r*rays < .65: tile = ink
            elif index in (2,5):
                if abs(math.cos(r*.55 + 2*math.sin(a*6))) < .22: tile = ink
            elif index in (3,7):
                if (abs(x)+abs(z))%12 == 0 or min(abs(x),abs(z)) == 4: tile = ink
            elif abs(r - 9 - 3*math.cos(6*a)) < 1: tile = ink
            if r < 3: tile = trim if r < 1.5 else ink
            if abs(abs(x)-23) <= 1 and abs(z) <= 1: tile = light if z == 0 and abs(x)==23 else trim
            if int(d) in (27,29): tile = trim if int(d)==27 else dark
            if 26 <= d < 27 and u < .65: tile = light
            put(x,3,z,tile)
            if d < 30: continue
            width = 31*math.sin(math.pi/n)
            arch = 14 + int(5*math.sqrt(max(0,1-(u/(width*.82))**2)))
            height = [22,19,21,19,18,20,23,19,21,15][index]
            if d >= 32:
                for y in range(4,height+1):
                    m = wall if rng.random()>.13 else dark
                    if y in (5,9,height-1): m = trim
                    if d < 34 and 10 <= y < arch: m = dark
                    if name == 'badlands': m = [wall,dark,ink,trim,wall][(y//3)%5]
                    if name == 'foundry' and y in (11,15): m = roof
                    put(x,y,z,m)
                if int(u)%4 < 2: column(x,z,height+1,height+2,trim)
            if 31 <= d < 32:
                column(x,z,4,8,wall)
                put(x,9,z,trim)
                if u > width*.79: column(x,z,10,height,trim)
                if arch <= height: column(x,z,arch, min(height,arch+1),trim)
                if u < 1.65:
                    column(x,z,11+int(u),min(arch-1,17),flag)
                    if u < .6: put(x,14,z,light)
                if name in ('briar','sakura') and u > width*.55:
                    column(x,z,height-rng.randrange(5),height,'oak_leaves[persistent=true]')
            if 30 <= d < 31 and u > width*.84:
                column(x,z,4,height+2,dark)
                for y in (5,9,16,height): put(x,y,z,trim)
                put(x,10,z,light)
            if name == 'sakura' and d >= 30:
                for h in range(4):
                    if d >= 29+h: put(x,19+h,z,roof)
    for i in range(n):
        a = (i+.5)*2*math.pi/n
        x,z = round(32*math.cos(a)),round(32*math.sin(a))
        top = [24,21,22,21,22,23,24,24,24,17][index] + (i%2)*2
        square = index in (0,3,4,7,9)
        for y in range(4,top+1):
            band = y in (5,9,top-3,top)
            disk(x,y,z,3 if band else 2,trim if band else wall,square)
            if not band:
                for dx,dz in [(2,0),(-2,0),(0,2),(0,-2)]:
                    put(x+dx,y,z+dz,light if y in (11,top-2) else dark)
        if name in ('briar','citadel'):
            for dx in (-2,2):
                for dz in (-2,2): column(x+dx,z+dz,top+1,top+2,trim)
            column(x,z,top+1,top+7,roof)
            for k in range(1,5):
                column(x+k,z,top+5-k//3,top+7-k//3,flag)
            if name=='briar': leaves(x,top-5,z,3,'oak')
        elif name in ('sunspire','atlantis'):
            for h,r in enumerate([3,3,2,2,1,0]):
                disk(x,top+h+1,z,r,roof if h<5 else 'gold_block')
            put(x,top+7,z,light)
        elif name in ('glacier','eclipse'):
            for h in range(9):
                disk(x,top+h+1,z,min(h+1,(9-h)//2,3),light if h in (0,5) else dark if h<4 else roof)
        elif name=='sakura':
            for dy in (1,5):
                for h in range(4): disk(x,top+dy+h,z,4-h,roof if h!=1 else flag,True)
            leaves(x,top-6,z,4,'cherry')
        elif name=='inferno':
            for h in range(8):
                disk(x,top+1+h,z,2-h//3,roof if h<4 else light)
                for side in (-1,1): put(x+side*(3-h//3),top+h,z,trim)
        elif name=='foundry':
            for h in range(7): disk(x,top+h+1,z,2 if h%3 else 3,roof if h%3 else dark)
            disk(x,top+7,z,1,'shroomlight')
        else:
            for h in range(6): disk(x,top+h+1,z,3-h//2,wall if h%2 else trim)
            for off in (-2,2): column(x+off,z,top+4,top+9,'green_terracotta')
            column(x,z,top+4,top+11,'green_concrete')
    # Seal the base and curved perimeter, below the upper walls.
    for x in range(-C,C+1):
        for z in range(-C,C+1):
            column(x,z,0,1,'bedrock')

            if x*x+z*z >= 32*32:
                for y in range(4,H):
                    if grid[(y*W+z+C)*W+x+C] == 'air':
                        put(x,y,z,'barrier')
    wall = ["barrier" if 32**2 <= x*x+z*z < 34**2 else "air" for z in range(-C,C+1) for x in range(-C,C+1)]
    roof = ["barrier" if x*x+z*z < 34**2 else "air" for z in range(-C,C+1) for x in range(-C,C+1)]
    return grid + wall * (354-H) + roof * 2


def encode(grid):
    palette = {m:i for i,m in enumerate(dict.fromkeys(grid))}
    assert len(palette) < 128
    def text(s): return struct.pack('>H', len(s)) + s.encode()
    def tag(t,k): return bytes([t]) + text(k)
    def number(k,val): return tag(3,k)+struct.pack('>i',val)
    raw = tag(10,'Schematic')+number('Version',2)+number('DataVersion',3953)
    for name,size in [('Width',W),('Height',356),('Length',W)]:
        raw += tag(2,name)+struct.pack('>h',size)
    raw += tag(11,'Offset')+struct.pack('>iiii',3,-C,-4,-C)
    raw += number('PaletteMax',len(palette))+tag(10,'Palette')
    for key,value in palette.items(): raw += number('minecraft:'+key,value)
    raw += b'\0'+tag(7,'BlockData')+struct.pack('>i',len(grid))+bytes(palette[m] for m in grid)
    raw += tag(9,'BlockEntities')+bytes([10,0,0,0,0,0])
    return gzip.compress(raw,mtime=0)


if __name__ == '__main__':
    ROOT.mkdir(parents=True,exist_ok=True)
    for i,name in enumerate(themes):
        grid = build(name,i)
        for x in range(-25,26):
            for z in range(-25,26):
                if x*x+z*z <= 25**2:
                    assert grid[(3*W+z+C)*W+x+C] != 'air'
                    assert all(grid[(y*W+z+C)*W+x+C]=='air' for y in range(4,10))
        (ROOT / (name+'.schem')).write_bytes(encode(grid))
