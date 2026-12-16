import sys
from PIL import Image

def load(p):
    return Image.open(p).convert('RGB')

def bbox(im, x0, x1, y0, y1, bg, tol=18):
    px = im.load()
    minx, miny, maxx, maxy = 10**9, 10**9, -1, -1
    for y in range(y0, y1):
        for x in range(x0, x1):
            r, g, b = px[x, y]
            if abs(r-bg[0]) > tol or abs(g-bg[1]) > tol or abs(b-bg[2]) > tol:
                if x < minx: minx = x
                if x > maxx: maxx = x
                if y < miny: miny = y
                if y > maxy: maxy = y
    if maxx < 0: return None
    return (minx, miny, maxx, maxy)

def report(path, label):
    im = load(path)
    W, H = im.size
    print('==', label, W, 'x', H)
    bg = im.getpixel((W-40, 300))
    print('  bg@ (W-40,300) =', bg)
    px = im.load()
    col = W // 2
    run = 0
    for y in range(0, 400):
        r, g, b = px[col, y]
        same = abs(r-bg[0]) <= 6 and abs(g-bg[1]) <= 6 and abs(b-bg[2]) <= 6
        if same:
            run += 1
            if run == 30:
                print('  顶栏底色从 y=%d 开始（中间列连续 30px 同色）' % (y-29))
                break
        else:
            run = 0
    sb = bbox(im, 0, W, 0, 170, bg, 30)
    print('  状态栏内容 bbox =', sb)
    logo = bbox(im, 0, W//2, 90, 260, bg, 18)
    print('  左侧标志 bbox =', logo, 'w=%d h=%d' % (logo[2]-logo[0]+1, logo[3]-logo[1]+1) if logo else '')
    sr = bbox(im, W//2, W, 90, 260, bg, 18)
    print('  右侧图标 bbox =', sr, 'w=%d h=%d' % (sr[2]-sr[0]+1, sr[3]-sr[1]+1) if sr else '')
    if logo:
        print('  logo 左边界 = %d  (CSS %.2f)' % (logo[0], logo[0]/4))
        print('  logo 上/下 = %d / %d  竖直中心 %.1f (CSS %.2f)' % (logo[1], logo[3], (logo[1]+logo[3])/2, (logo[1]+logo[3])/8))
    if sr:
        print('  图标 右边界 = %d 距右 %d (CSS %.2f)' % (sr[2], W-1-sr[2], (W-1-sr[2])/4))
        print('  图标 上/下 = %d / %d  竖直中心 %.1f (CSS %.2f)' % (sr[1], sr[3], (sr[1]+sr[3])/2, (sr[1]+sr[3])/8))

for i in range(1, len(sys.argv), 2):
    report(sys.argv[i], sys.argv[i+1])
