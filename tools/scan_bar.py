import sys
from PIL import Image
path = sys.argv[1]
im = Image.open(path).convert('RGB')
px = im.load()
W, H = im.size
bg = (30, 30, 33)
ink = lambda c: abs(c[0]-bg[0]) > 18 or abs(c[1]-bg[1]) > 18 or abs(c[2]-bg[2]) > 18

def bbox(x0, x1, y0, y1):
    minx, miny, maxx, maxy = 10**9, 10**9, -1, -1
    for y in range(y0, y1):
        for x in range(x0, x1):
            if ink(px[x, y]):
                minx=min(minx,x); maxx=max(maxx,x); miny=min(miny,y); maxy=max(maxy,y)
    if maxx < 0: return None
    return (minx, miny, maxx, maxy, maxx-minx+1, maxy-miny+1)

segs = []
cur = None
for x in range(0, W):
    has = any(ink(px[x, y]) for y in range(110, 270))
    if has and cur is None: cur = x
    if not has and cur is not None:
        segs.append((cur, x-1, x-cur)); cur = None
if cur is not None: segs.append((cur, W-1, W-cur))
print('顶栏 y110..270 横向连通段（x0,x1,w）:')
for s in segs:
    if s[2] > 2:
        bb = bbox(s[0], s[1]+1, 110, 270)
        print('   ', s, 'bbox', bb, 'CSS w=%.2f h=%.2f' % (bb[4]/4, bb[5]/4), '中心y=%.1f' % ((bb[1]+bb[3])/2))
