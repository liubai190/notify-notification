import re
from fontTools.ttLib import TTFont
from fontTools.pens.svgPathPen import SVGPathPen
from fontTools.pens.transformPen import TransformPen
from fontTools.misc.transform import Transform
from PIL import Image, ImageDraw

FONT = 'C:/Windows/Fonts/seguisym.ttf'
TARGET_H = 15.5        # 在 24x24 viewBox 里的目标高度
VIEW = 24.0

f = TTFont(FONT)
cmap = f.getBestCmap()
gs = f.getGlyphSet()
g = gs[cmap[0x2717]]

from fontTools.pens.boundsPen import BoundsPen
bp = BoundsPen(gs)
g.draw(bp)
x0, y0, x1, y1 = bp.bounds
w, h = x1 - x0, y1 - y0
s = TARGET_H / h
left = (VIEW - w * s) / 2.0
top = (VIEW - h * s) / 2.0
tx = left - x0 * s
ty = top + y1 * s

spen = SVGPathPen(gs)
tpen = TransformPen(spen, Transform(s, 0, 0, -s, tx, ty))
g.draw(tpen)
raw = spen.getCommands()

# 数字保留两位
def fmt(m):
    v = float(m.group(0))
    r = round(v, 2)
    return str(int(r)) if r == int(r) else ('%.2f' % r).rstrip('0')
path = re.sub(r'-?\d+\.?\d*(?:[eE][-+]?\d+)?', fmt, raw)

print('bounds', bp.bounds, 'w/h', round(w / h, 3))
print('subpaths(M 计数)', path.count('M'), 'commands', path.count('Q'), path.count('C'), path.count('L'))
print('total chars', len(path))

xml = '''<?xml version="1.0" encoding="utf-8"?>
<vector xmlns:android="http://schemas.android.com/apk/res/android"
    android:width="28dp"
    android:height="28dp"
    android:viewportWidth="24"
    android:viewportHeight="24">
    <path
        android:fillColor="@color/btnFontColor"
        android:pathData="%s" />
</vector>
''' % path
open('res/drawable/ic_close.xml', 'w', encoding='utf-8').write(xml)
print('written res/drawable/ic_close.xml')

# ---------- 预览栅格化 ----------
from fontTools.pens.basePen import BasePen

class PolyPen(BasePen):
    def __init__(self, glyphSet):
        BasePen.__init__(self, glyphSet)
        self.polys = []
        self.cur = None

    def _moveTo(self, p):
        if self.cur:
            self.polys.append(self.cur)
        self.cur = [p]

    def _lineTo(self, p):
        self.cur.append(p)

    def _curveToOne(self, p1, p2, p3):
        px, py = self.cur[-1]
        for k in range(1, 25):
            u = k / 24.0; m = 1 - u
            a = m ** 3; b = 3 * m * m * u; c = 3 * m * u * u; dd = u ** 3
            self.cur.append((a * px + b * p1[0] + c * p2[0] + dd * p3[0],
                             a * py + b * p1[1] + c * p2[1] + dd * p3[1]))

    def _qCurveToOne(self, p1, p2):
        px, py = self.cur[-1]
        for k in range(1, 25):
            u = k / 24.0; m = 1 - u
            a = m * m; b = 2 * m * u; c = u * u
            self.cur.append((a * px + b * p1[0] + c * p2[0],
                             a * py + b * p1[1] + c * p2[1]))

    def _closePath(self):
        if self.cur:
            self.polys.append(self.cur)
            self.cur = None

    def _endPath(self):
        self._closePath()

pp = PolyPen(gs)
g.draw(TransformPen(pp, Transform(s, 0, 0, -s, tx, ty)))
polys = pp.polys if not pp.cur else pp.polys + [pp.cur]
print('栅格化轮廓数', len(polys), '点数', [len(p) for p in polys])

SC = 14
img = Image.new('RGB', (1000, 460), 'white')
d = ImageDraw.Draw(img)

# 左：U+2717 字形矢量
ox, oy = 70, 60
for p in polys:
    d.polygon([(ox + x * SC, oy + y * SC) for x, y in p], fill=(136, 136, 136))

# 右：现有勾（同 v2 几何：贝塞尔 + round cap + 2.3 宽）
def bez(p0, p1, p2, p3, n=60):
    out = []
    for k in range(n + 1):
        u = k / n; m = 1 - u
        out.append((m ** 3 * p0[0] + 3 * m * m * u * p1[0] + 3 * m * u * u * p2[0] + u ** 3 * p3[0],
                    m ** 3 * p0[1] + 3 * m * m * u * p1[1] + 3 * m * u * u * p2[1] + u ** 3 * p3[1]))
    return out
ck = bez((4.9, 12.5), (6.0, 13.8), (7.2, 15.2), (8.4, 16.6)) + bez((8.4, 16.6), (10.9, 12.2), (14.4, 8.1), (19.1, 4.6))
bx, by = 480, 60
wpx = int(round(2.3 * SC))
d.line([(bx + x * SC, by + y * SC) for x, y in ck], fill=(0, 190, 168), width=wpx, joint='curve')
r = wpx // 2
for x, y in (ck[0], ck[-1]):
    d.ellipse([bx + x * SC - r, by + y * SC - r, bx + x * SC + r, by + y * SC + r], fill=(0, 190, 168))

img.save('icon_preview.png')
print('preview saved')
