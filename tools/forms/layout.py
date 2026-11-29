# Text lines with character positions; decodes fonts whose glyphs are shifted (some Word->PDF exports).
import re, pdfplumber

def decode(ch, shifted):
    if not shifted or len(ch) != 1:
        return ch
    o = ord(ch)
    if 0x3D <= o <= 0x9B or o > 0xBF:
        try:
            return chr(o - 29)
        except ValueError:
            return ch
    return ch

class Line:
    def __init__(self, chars, H):
        self.chars = sorted(chars, key=lambda c: c['x0'])
        self.text = ''.join(c['t'] for c in self.chars)
        self.y0 = H - max(c['bottom'] for c in self.chars)   # baseline-ish (bottom of glyph box)
        self.y1 = H - min(c['top'] for c in self.chars)
        self.x0 = self.chars[0]['x0']; self.x1 = self.chars[-1]['x1']
    def span(self, a, b):
        cs = self.chars[a:b]
        return min(c['x0'] for c in cs), max(c['x1'] for c in cs)
    def __repr__(self):
        return f"y={self.y0:.1f}-{self.y1:.1f} x={self.x0:.0f}-{self.x1:.0f} {self.text!r}"

def lines(pdf_path, page_no, shifted_fonts=()):
    with pdfplumber.open(pdf_path) as doc:
        p = doc.pages[page_no - 1]
        H = p.height
        rows = {}
        seen = set()
        for c in p.chars:
            sig = (round(c['x0'], 1), round(c['top'], 1), c['text'])
            if sig in seen:
                continue  # fake bold: same glyph printed several times
            seen.add(sig)
            shifted = any(s in c['fontname'] for s in shifted_fonts)
            t = decode(c['text'], shifted)
            key = round(c['bottom'] * 2) / 2
            rows.setdefault(key, []).append({**c, 't': t})
        # merge rows within 1.5pt
        out = []
        for k in sorted(rows):
            if out and abs(out[-1][0] - k) <= 1.5:
                out[-1][1].extend(rows[k])
            else:
                out.append([k, list(rows[k])])
        return [Line(cs, H) for _, cs in out], H, p.width

def fonts(pdf_path, page_no):
    with pdfplumber.open(pdf_path) as doc:
        return sorted({c['fontname'] for c in doc.pages[page_no - 1].chars})

if __name__ == '__main__':
    import sys
    pdf = sys.argv[1]; pages = [int(x) for x in sys.argv[2].split(',')]
    shifted = tuple(sys.argv[3].split(',')) if len(sys.argv) > 3 else ()
    for pn in pages:
        print('=== page', pn, fonts(pdf, pn))
        ls, H, W = lines(pdf, pn, shifted)
        for l in ls:
            if l.text.strip():
                print(l)
