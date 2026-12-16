import sys
from PIL import Image

def analyze(path, label):
    im = Image.open(path).convert('RGB')
    W, H = im.size
    px = im.load()
    bg = (30, 30, 33)
    print('==', label)

    def bbox(pred, x0, x1, y0, y1):
        minx, miny, maxx, maxy = 10**9, 10**9, -1, -1
        for y in range(y0, y1):
            for x in range(x0, x1):
                if pred(px[x, y]):
                    if x < minx: minx = x
                    if x > maxx: maxx = x
                    if y < miny: miny = y
                    if y > maxy: maxy = y
        return None if maxx < 0 else (minx, miny, maxx, maxy, maxx-minx+1, maxy-miny+1)

    blue = lambda c: c[2] > c[0] + 30 and c[2] > 60
    white = lambda c: c[0] > 170 and c[1] > 170 and c[2] > 170
    ink = lambda c: abs(c[0]-bg[0]) > 18 or abs(c[1]-bg[1]) > 18 or abs(c[2]-bg[2]) > 18

    b = bbox(blue, 0, 700, 100, 300)
    w = bbox(white, 0, 700, 100, 300)
    print('  蓝图标 bbox', b)
    print('  白文字 bbox', w)
    if b and w:
        print('  图标右→文字左 间隙 = %d (CSS %.2f)' % (w[0]-b[2]-1, (w[0]-b[2]-1)/4))

    s = bbox(ink, W//2, W, 100, 300)
    print('  搜索图标 bbox', s)
    if s:
        x0, y0, x1, y1 = s[0], s[1], s[2], s[3]
        cy = (y0 + y1) // 2
        runs = []
        run = 0
        for x in range(x0-2, x1+3):
            if ink(px[x, cy]):
                run += 1
            else:
                if run: runs.append(run)
                run = 0
        if run: runs.append(run)
        print('  中线 y=%d 笔画厚度(物理px) =' % cy, runs, '→ CSS', [round(r/4, 2) for r in runs])
        cx = (x0 + x1) // 2
        runs2 = []
        run = 0
        for y in range(y0-2, y1+3):
            if ink(px[cx, y]):
                run += 1
            else:
                if run: runs2.append(run)
                run = 0
        if run: runs2.append(run)
        print('  中列 x=%d 笔画厚度(物理px) =' % cx, runs2, '→ CSS', [round(r/4, 2) for r in runs2])
        print('  图标尺寸 CSS = %.2f x %.2f' % (s[4]/4, s[5]/4))

for i in range(1, len(sys.argv), 2):
    analyze(sys.argv[i], sys.argv[i+1])
