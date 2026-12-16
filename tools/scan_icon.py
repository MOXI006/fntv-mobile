import sys
from PIL import Image
path, label = sys.argv[1], sys.argv[2]
im = Image.open(path).convert('RGB')
px = im.load()
W, H = im.size
bg = (30, 30, 33)
ink = lambda c: abs(c[0]-bg[0]) > 18 or abs(c[1]-bg[1]) > 18 or abs(c[2]-bg[2]) > 18
minx, miny, maxx, maxy = 10**9, 10**9, -1, -1
for y in range(100, 300):
    for x in range(W//2, W):
        if ink(px[x, y]):
            minx=min(minx,x); maxx=max(maxx,x); miny=min(miny,y); maxy=max(maxy,y)
print('==', label, 'bbox', (minx, miny, maxx, maxy), 'size', maxx-minx+1, maxy-miny+1)
def runs(seq):
    out = []
    s = None
    for i, v in seq:
        if v and s is None: s = i
        if not v and s is not None:
            out.append((s, i-1)); s = None
    if s is not None: out.append((s, seq[-1][0]))
    return out
cy = (miny+maxy)//2
print(' row y=%d runs:' % cy, runs([(x, ink(px[x, cy])) for x in range(minx-3, maxx+4)]))
for yy in (miny+2, miny+10, miny+20, cy-6, maxy-10, maxy-2):
    print('  row y=%d:' % yy, runs([(x, ink(px[x, yy])) for x in range(minx-3, maxx+4)]))
cx = (minx+maxx)//2
print(' col x=%d runs:' % cx, runs([(y, ink(px[cx, y])) for y in range(miny-3, maxy+4)]))
sub_minx, sub_miny, sub_maxx, sub_maxy = 10**9, 10**9, -1, -1
for y in range(miny, miny+int((maxy-miny)*0.72)):
    for x in range(minx, maxx+1):
        if ink(px[x, y]):
            sub_minx=min(sub_minx,x); sub_maxx=max(sub_maxx,x); sub_miny=min(sub_miny,y); sub_maxy=max(sub_maxy,y)
print(' 圆（上部区域）bbox', (sub_minx, sub_miny, sub_maxx, sub_maxy), 'size', sub_maxx-sub_minx+1, sub_maxy-sub_miny+1)
