import sys
from PIL import Image

BG = (30, 30, 33)
CARD = (43, 43, 46)
STATUS = 96

def main(path):
    im = Image.open(path).convert('RGB')
    W, H = im.size
    px = im.load()

    def css(v):
        return round(v / 4.0, 2)

    x0 = y0 = 10 ** 9
    x1 = y1 = -1
    for y in range(STATUS, STATUS + 208):
        for x in range(0, W):
            if max(px[x, y]) > 120:
                x0 = min(x0, x); x1 = max(x1, x)
                y0 = min(y0, y); y1 = max(y1, y)
    if x1 >= 0:
        print('顶栏标题  x %d..%d (w %d = %s)  y %d..%d (h %d = %s)  中心x %s'
              % (x0, x1, x1 - x0 + 1, css(x1 - x0 + 1), y0, y1, y1 - y0 + 1, css(y1 - y0 + 1),
                 css((x0 + x1) / 2.0)))

    for y in range(STATUS + 204, STATUS + 214):
        c = px[700, y]
        if c != BG:
            print('顶栏下沿线 y=%d %s  alpha=%s' % (y, c, round((c[0] - BG[0]) / 225.0, 3)))

    print('--- 中轴色带 ---')
    prev = None
    for y in range(STATUS + 210, H):
        c = px[700, y]
        if c != prev:
            tag = ''
            if c == BG:
                tag = '页面底'
            elif c == CARD:
                tag = '卡片'
            elif c[0] > CARD[0]:
                tag = '分隔线/文字'
            print('  y %4d  css %6.2f  %s %s' % (y, css(y - STATUS), c, tag))
            prev = c

    for y in range(STATUS + 210, H):
        if px[700, y] == CARD:
            row = y + 6
            break
    else:
        return
    xs = [x for x in range(W) if px[x, row] == CARD]
    print('卡片横向 %d..%d  w %d = %s 左 %s 右 %s'
          % (min(xs), max(xs), max(xs) - min(xs) + 1, css(max(xs) - min(xs) + 1),
             css(min(xs)), css(W - 1 - max(xs))))

if __name__ == '__main__':
    main(sys.argv[1] if len(sys.argv) > 1 else 'shots/off_libtv2.png')
