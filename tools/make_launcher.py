"""Shape the word ذكر with Reem Kufi and write it as the launcher icon foreground. usage: make_launcher.py font.ttf out.xml"""
import sys, uharfbuzz as hb
from fontTools.ttLib import TTFont
from fontTools.varLib.instancer import instantiateVariableFont
from fontTools.pens.svgPathPen import SVGPathPen
from fontTools.pens.transformPen import TransformPen
from fontTools.pens.boundsPen import BoundsPen
import io
f = instantiateVariableFont(TTFont(sys.argv[1]), {'wght': 600}); b = io.BytesIO(); f.save(b)
font = hb.Font(hb.Face(b.getvalue())); buf = hb.Buffer(); buf.add_str('ذكر'); buf.guess_segment_properties(); hb.shape(font, buf)
gs = f.getGlyphSet(); names = f.getGlyphOrder()
def draw(pen):
    x = 0
    for i, p in zip(buf.glyph_infos, buf.glyph_positions):
        gs[names[i.codepoint]].draw(TransformPen(pen, (1, 0, 0, 1, x + p.x_offset, p.y_offset))); x += p.x_advance
bp = BoundsPen(gs); draw(bp); x0, y0, x1, y1 = bp.bounds
s = min(56 / (x1 - x0), 44 / (y1 - y0))
sp = SVGPathPen(gs, ntos=lambda v: f'{v:.2f}'.rstrip('0').rstrip('.'))
draw(TransformPen(sp, (s, 0, 0, -s, 54 - s * (x0 + x1) / 2, 54 + s * (y0 + y1) / 2)))
open(sys.argv[2], 'w').write(f'''<vector xmlns:android="http://schemas.android.com/apk/res/android" android:width="108dp" android:height="108dp" android:viewportWidth="108" android:viewportHeight="108">
    <path android:fillColor="#FFFFFFFF" android:pathData="{sp.getCommands()}"/>
</vector>
''')
