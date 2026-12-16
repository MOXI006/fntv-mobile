import sys
from PIL import Image

path, label = sys.argv[1], sys.argv[2]
ys = [int(v) for v in sys.argv[3].split(',')]
im = Image.open(path).convert('RGB')
px = im.load()
W, H = im.size
bg = (30, 30, 33)

def flat(c):
    return max(c) - min(c) < 7 and abs(c[0] - bg[0]) < 12

for y in ys:
    runs = []
    prev = None
    for x in range(0, W):
        k = 'flat' if flat(px[x, y]) else 'IMG'
        if k != prev:
            runs.append([x, k])
            prev = k
    runs.append([W, 'end'])
    segs = [(runs[i][0], runs[i + 1][0] - 1, runs[i][1]) for i in range(len(runs) - 1)]
    img = [s for s in segs if s[2] == 'IMG' and s[1] - s[0] > 3]
    print('== %s y=%d' % (label, y))
    for s in img:
        print('   块 %d..%d  宽 %d (CSS %.2f)' % (s[0], s[1], s[1] - s[0] + 1, (s[1] - s[0] + 1) / 4))
    if len(img) > 1:
        gaps = [img[i + 1][0] - img[i][1] - 1 for i in range(len(img) - 1)]
        print('   间距(物理):', gaps, '→ CSS', [round(g / 4, 2) for g in gaps])
