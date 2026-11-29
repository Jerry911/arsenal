# Helpers to place form fields on a flat PDF from its text layout.
import sys, json
sys.path.insert(0, str(__import__('pathlib').Path(__file__).resolve().parent))
from layout import lines as _lines

class Page:
    def __init__(self, pdf, n, shifted=()):
        self.n = n
        self.lines, self.H, self.W = _lines(pdf, n, shifted)
    def line(self, y, tol=1.6, x=None):
        c = [l for l in self.lines if abs(l.y0 - y) <= tol and (x is None or l.x0 - 2 <= x <= l.x1)]
        if not c:
            raise ValueError(f"page {self.n}: no line at y={y}")
        return min(c, key=lambda l: abs(l.y0 - y))

def colon_x(line, nth=0, ch=':'):
    idx = [i for i, c in enumerate(line.chars) if c['t'] == ch]
    return line.chars[idx[nth]]['x1']

def glyphs(line, ch):
    return [c for c in line.chars if c['t'] == ch]

FIELDS = []
def text(name, page, x1, y0, x2, h=11, dy=1.5, size=None, multiline=None):
    FIELDS.append({"name": name, "type": "text", "page": page, "rect": [round(x1, 1), round(y0 + dy, 1), round(x2, 1), round(y0 + dy + h, 1)],
                   **({"fontSize": size} if size else {}), **({"multiline": True} if multiline else {})})
def box(name, page, c, pad=0.5):
    # checkbox over a glyph; c is a pdfplumber char (top/bottom from the page top)
    H = PAGES[page].H
    x0, x1 = c['x0'], c['x1']; y0, y1 = H - c['bottom'], H - c['top']
    s = min(x1 - x0, y1 - y0)
    cx, cy = (x0 + x1) / 2, (y0 + y1) / 2
    FIELDS.append({"name": name, "type": "checkbox", "page": page,
                   "rect": [round(cx - s / 2 - pad, 1), round(cy - s / 2 - pad, 1), round(cx + s / 2 + pad, 1), round(cy + s / 2 + pad, 1)]})
def rect(name, page, x1, y1, x2, y2, kind="text", **kw):
    FIELDS.append({"name": name, "type": kind, "page": page, "rect": [x1, y1, x2, y2], **kw})
PAGES = {}

def drawn_boxes(pdf, n, maxw=7, maxh=7.5, minw=2.5):
    """Small drawn rectangles (empty check boxes) with the text to their right: [(label, x0, y0, x1, y1)]."""
    import pdfplumber
    out = []
    with pdfplumber.open(pdf) as doc:
        p = doc.pages[n - 1]; H = p.height
        seen = []
        for r in p.rects:
            if minw <= r['width'] <= maxw and 4 <= r['height'] <= maxh:
                x0, y0, x1, y1 = r['x0'], H - r['bottom'], r['x1'], H - r['top']
                if any(abs(x0 - a) < 1.5 and abs(y0 - b) < 1.5 for a, b, *_ in seen):
                    continue
                seen.append((x0, y0, x1, y1))
        words = p.extract_words(keep_blank_chars=False)
        for x0, y0, x1, y1 in seen:
            cy = (y0 + y1) / 2
            right = [w for w in words if w['x0'] > x1 - 1 and w['x0'] < x1 + 25 and abs((H - (w['top'] + w['bottom']) / 2) - cy) < 4]
            label = min(right, key=lambda w: w['x0'])['text'] if right else '?'
            out.append((label, round(x0, 1), round(y0, 1), round(x1, 1), round(y1, 1)))
    return sorted(out, key=lambda b: (-b[2], b[1]))

def box_at(name, page, x0, y0, x1, y1, size=7):
    cx, cy = (x0 + x1) / 2, (y0 + y1) / 2
    FIELDS.append({"name": name, "type": "checkbox", "page": page,
                   "rect": [round(cx - size / 2, 1), round(cy - size / 2, 1), round(cx + size / 2, 1), round(cy + size / 2, 1)]})

def dot_runs(line, minlen=4):
    """Runs of dot leaders on a line: [(x_start, x_end)]."""
    runs, start = [], None
    cs = line.chars
    for i, c in enumerate(cs + [{'t': 'END'}]):
        if c['t'] in ('.', '…'):
            if start is None:
                start = i
        else:
            if start is not None and i - start >= minlen:
                runs.append((cs[start]['x0'], cs[i - 1]['x1']))
            start = None
    return runs
