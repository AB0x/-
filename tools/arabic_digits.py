"""Give the bundled fonts Arabic shapes for the keys 0-9, as the book's own typeface does. The stored text is not touched:
"71" stays "71" in memory, search and copy, and is drawn as Arabic digits. usage: arabic_digits.py font.ttf ..."""
import sys
from fontTools.ttLib import TTFont
for path in sys.argv[1:]:
    f = TTFont(path)
    for t in f['cmap'].tables:
        if t.isUnicode():
            for i in range(10):
                if 0x660 + i in t.cmap: t.cmap[0x30 + i] = t.cmap[0x660 + i]
    for r in f['name'].names:  # a modified font should not pass as the original
        if r.nameID in (1, 3, 4, 6, 16): r.string = r.toUnicode() + ('-AD' if r.nameID == 6 else ' AD')
    f.save(path)
