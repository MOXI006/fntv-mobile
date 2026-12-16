import sys
from PIL import Image

BG = (30, 30, 33)
CARD = (43, 43, 46)
DIV = (56, 56, 59)
STATUS = 96
X0, X1 = 64, 1375
BANDS = [('图标', 120, 215), ('名称', 235, 700), ('数字', 1100, 1250), ('箭头', 1255, 1340)]

def bbox(px, x0, x1, y0, y1, thr=110):
    X0 = Y0 = 10 ** 9
    X1 = Y1 = -1
    for y in range(y0, y1):
        for x in range(x0, x1):
            if max(px[x, y]) > thr:
                X0 = min(X0, x); X1 = max(X1, x)
                Y0 = min(Y0, y); Y1 = max(Y1, y)
    if X1 < 0:
        return None
    return (X0, Y0, X1, Y1)

def main(path):
    im = Image.open(path).convert('RGB')
    px = im.load()
    H = im.size[1]

    segs = []
    s = None
    for y in range(STATUS + 200, min(H, 2340)):
        on = px[700, y] != BG
        if on and s is None:
            s = y
        elif not on and s is not None:
            if y - s > 40:
                segs.append((s, y))
            s = None
    if s is not None:
        segs.append((s, min(H, 2340)))

    print('== %s' % path)
    for si, (a, b) in enumerate(segs):
        divs = []
        for y in range(a, b):
            cs = [px[300, y], px[700, y], px[1100, y]]
            if all(45 <= c[0] <= 90 for c in cs):
                divs.append(y)
        bounds = [a] + [y for i, y in enumerate(divs) if i == 0 or y - divs[i - 1] > 6] + [b]
        print('卡片%d  y %d..%d  高 %d = %s  css顶 %s' %
              (si + 1, a, b, b - a, round((b - a) / 4.0, 2), round((a - STATUS) / 4.0, 2)))
        for ri in range(len(bounds) - 1):
            ra, rb = bounds[ri], bounds[ri + 1]
            parts = []
            for name, x0, x1 in BANDS:
                bb = bbox(px, x0, x1, ra, rb)
                if bb:
                    parts.append('%s x%d..%d(w%d) y%d..%d(h%d)' %
                                 (name, bb[0], bb[2], bb[2] - bb[0] + 1, bb[1], bb[3], bb[3] - bb[1] + 1))
                else:
                    parts.append('%s 无' % name)
            print('  行%d y %d..%d  %s' % (ri + 1, ra, rb, '  '.join(parts)))

if __name__ == '__main__':
    main(sys.argv[1] if len(sys.argv) > 1 else 'shots/off_libtv2.png')
