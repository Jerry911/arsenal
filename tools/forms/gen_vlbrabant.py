"""Field positions and mapping for the bundled vlaams-brabant.pdf (a flat PDF): writes vlaams-brabant.json.

Run: python3 tools/forms/gen_vlbrabant.py   (needs: pip install pdfplumber)
"""
import sys, json
sys.path.insert(0, str(__import__('pathlib').Path(__file__).resolve().parent))
from fieldgen import *
FORMS = __import__('pathlib').Path(__file__).resolve().parents[2] / 'backend/src/main/resources/forms/model4'
PDF = str(FORMS / 'vlaams-brabant.pdf')
for n in (1, 2, 4, 10):
    PAGES[n] = Page(PDF, n)
P1, P2, P4 = PAGES[1], PAGES[2], PAGES[4]
M = {}
def T(name, key, *a, **k):
    text(name, *a, **k); M[name] = key
def B(name, key, *a, **k):
    box(name, *a, **k); M[name] = key
def BA(name, key, *a, **k):
    box_at(name, *a, **k); M[name] = key
G = ''

# page 1: identity
for y, name, key in [(657.2, "Naam", "applicant.lastName"), (644.1, "Voornaam", "applicant.firstName"),
                     (631.1, "Geboorteplaats en -datum", "applicant.birthPlaceAndDate"), (618.1, "Rijksregisternummer", "applicant.nationalNumber"),
                     (605.1, "Burgerlijke staat", ""), (592.1, "Nationaliteit", "applicant.nationality"),
                     (579.1, "Beroep", "applicant.profession"), (566.1, "Adres", "applicant.streetAndNumber"),
                     (527.1, "E-mailadres", "applicant.email"),
                     (439.1, "Rechtsvorm", ""), (426.1, "Ondernemingsnummer", ""), (413.1, "Naam onderneming", "")]:
    l = P1.line(y)
    T(name, key, 1, colon_x(l) + 3, l.y0, l.x1)
l = P1.line(553.0)
T("Adres 2", "applicant.postalCodeAndCity", 1, l.x0, l.y0, l.x1)
l = P1.line(540.1)
# "Telefoon/GSM: ......... /........": the first "/" is part of the label
T("Telefoon", "applicant.phone", 1, colon_x(l) + 3, l.y0, colon_x(l, 1, '/') - 1)
T("GSM", "applicant.mobile", 1, colon_x(l, 1, '/') + 1, l.y0, l.x1)
# reasons (box glyphs in front of the headings)
B("Reden sportief en recreatief schieten", "reason.is.SPORT_SHOOTING|reason.is.RECREATIONAL_SHOOTING", 1, glyphs(P1.line(351.5), G)[0])
B("Reden bijzondere risico's", "reason.is.RISK_ACTIVITY", 1, glyphs(P1.line(185.4), G)[0])
B("Reden persoonlijke verdediging", "reason.is.SELF_DEFENCE", 2, glyphs(P2.line(765.8), G)[0])
B("Reden verzameling", "reason.is.COLLECTOR", 2, glyphs(P2.line(590.3), G)[0])
B("Reden historische activiteiten", "reason.is.HISTORICAL_FOLKLORE_SCIENTIFIC", 2, glyphs(P2.line(493.8), G)[0])
B("Reden jacht", "reason.is.HUNTING", 2, glyphs(P2.line(362.3), G)[0])
B("Houder jachtverlof", "huntingPermit.number", 2, glyphs(P2.line(337.0), G)[0])

# page 3: other weapons at the address (6 rows)
cols = [60, 163, 263, 363, 467, 569, 672, 776]
rows = [337, 299, 262, 224, 187, 150, 112]
keys = ["applicant.fullName", "category", "make", "model", "calibre", "serialNumber", "licenceNumber"]
names = ["Eigenaar", "Aard", "Merk", "Model en type", "Kaliber", "Serienummer", "Vergunning"]
for r in range(6):
    top, bottom = rows[r], rows[r + 1]
    for c in range(7):
        name = f"Bijlage 1 rij {r + 1} {names[c]}"
        inv = f"inventory{r + 1}."
        key = f"{inv}make ? applicant.fullName" if c == 0 else inv + keys[c]
        rect(name, 3, cols[c] + 3, bottom + 2, cols[c + 1] - 3, top - 2, fontSize=8, multiline=True)
        M[name] = key

# pages 4-9: one weapon per page (identical layout)
for i in range(6):
    page = 4 + i
    # same layout on every weapon page, but shifted vertically: measure the shift from the "aard wapen" line
    PAGES[page] = PAGES.get(page) or Page(PDF, page)
    Pn = PAGES[page]
    off = next(l.y0 for l in Pn.lines if l.text.startswith('aard wapen')) - next(l.y0 for l in P4.lines if l.text.startswith('aard wapen'))
    class Shifted:
        def line(self, y, tol=1.6):
            return Pn.line(y + off, tol)
    P = Shifted()
    found = drawn_boxes(PDF, page)
    boxes = {b[0]: b[1:] for b in found}
    top_boxes = sorted([b for b in found if b[0] == '?' and b[2] > 700 + off - 10], key=lambda b: b[1])
    w = f"weapon{i + 1}."
    sfx = f" (wapen {i + 1})"
    when = f"{w}make ? "
    BA("Wapen" + sfx, when + "=X", page, *top_boxes[0][1:])
    BA("Onderdeel" + sfx, "", page, *top_boxes[1][1:])
    for label, name, key in [("pistool", "Aard pistool", w + "is.PISTOL"), ("revolver", "Aard revolver", w + "is.REVOLVER"),
                             ("lang", "Aard lang wapen", w + "isLong"), ("karabijn", "Aard karabijn", w + "is.CARBINE"),
                             ("geweer", "Aard geweer", f"{w}is.RIFLE|{w}is.SHOTGUN"),
                             ("1", "Werking 1 schots", w + "is.SINGLE_SHOT"),
                             ("repeteer", "Werking repeteer", f"{w}is.BOLT_ACTION|{w}is.LEVER_ACTION|{w}is.PUMP_ACTION"),
                             ("tuimelaar", "Werking tuimelaar", w + "is.BREAK_ACTION"), ("trommel", "Werking trommel", w + "is.REVOLVER"),
                             ("halfautomatisch", "Werking halfautomatisch", w + "is.SEMI_AUTOMATIC"),
                             ("loop", "Loop", ""), ("glad", "Loop glad", ""), ("getrokken", "Loop getrokken", ""),
                             ("enkelloop", "Type enkelloop", ""), ("juxtaposé", "Type juxtaposé", ""), ("superposé", "Type superposé", ""),
                             ("tweeloop", "Type tweeloop met 2 verschillende kalibers", ""), ("pompactie", "Type pompactie", w + "is.PUMP_ACTION"),
                             ("hefboom", "Type hefboom", w + "is.LEVER_ACTION"), ("grendel", "Type grendel", w + "is.BOLT_ACTION"),
                             ("drilling", "Type drilling", ""), ("vierling", "Type vierling", "")]:
        BA(name + sfx, key, page, *boxes[label])
    B("Aard andere" + sfx, f"{w}is.BLACK_POWDER|{w}is.AIR_WEAPON|{w}is.OTHER", page, glyphs(P.line(625.1), G)[0])
    l = P.line(625.1)
    T("Aard andere tekst" + sfx, w + "categoryCode[BLACK_POWDER=zwartkruitwapen;AIR_WEAPON=luchtdrukwapen]", page, colon_x(l) + 1, l.y0, 250, size=8)
    l = P.line(560.0)
    T("Lengte van de loop" + sfx, w + "barrelLengthText", page, colon_x(l) + 2, l.y0, 245)
    l = P.line(547.0)
    T("Lengte van het wapen" + sfx, w + "totalLengthText", page, colon_x(l) + 2, l.y0, 245)
    gl = glyphs(P.line(533.9), G)
    B("Plooibare kolf ja" + sfx, "", page, gl[0])
    B("Plooibare kolf nee" + sfx, "", page, gl[1])
    l = P.line(445.4)
    T("Merk" + sfx, w + "make", page, colon_x(l, 0) + 3, l.y0, colon_x(l, 1) - 68)
    T("Model en type" + sfx, w + "model", page, colon_x(l, 1) + 2, l.y0, 480)
    l = P.line(432.3)
    T("Kaliber" + sfx, w + "calibre", page, colon_x(l, 0) + 3, l.y0, colon_x(l, 1) - 58)
    T("Serienummer" + sfx, w + "serialNumber", page, colon_x(l, 1) + 2, l.y0, 480)
    l = P.line(419.3)
    T("Fabrikant en land van fabricage" + sfx, w + "make", page, colon_x(l) + 3, l.y0, 474)
    B("Nieuwe aanvraag" + sfx, when + "reason.code[PASSIVE_POSSESSION=;*=X]", page, glyphs(P.line(369.5), G)[0])
    l = P.line(343.7)
    T("Overdrager naam" + sfx, when + "seller.name", page, colon_x(l) + 3, l.y0, 492)
    l = P.line(330.8)
    T("Overdrager adres" + sfx, when + "seller.address", page, colon_x(l) + 4, l.y0, 492)
    l = P.line(317.8)
    T("Overdrager adres 2" + sfx, "", page, l.x0, l.y0, 492)
    l = P.line(304.8)
    T("Overdrager telefoon" + sfx, "", page, colon_x(l) + 3, l.y0, 492)
    l = P.line(291.9)
    T("Overdrager nationaliteit" + sfx, "", page, colon_x(l) + 3, l.y0, 492)
    T("Overdrager vergunningsnummer en datum" + sfx, "", page, 140, P.line(278.7).y0 - 13, 492)
    B("Bewaarplaats woonplaats" + sfx, when + "=X", page, glyphs(P.line(213.9), G)[0])
    B("Bewaarplaats andere locatie" + sfx, "", page, glyphs(P.line(187.8), G)[0])
    l = P.line(187.8)
    T("Bewaarplaats andere locatie adres" + sfx, "", page, colon_x(l) + 3, l.y0, 481)

# page 10: date and signature
T("Datum", "sign.date", 10, 137, 49, 300)
rect("Handtekening", 10, 395, 42, 540, 70); M["Handtekening"] = "sign.signatureImage"

d = {"format": "arsenal-form-v1", "province": "VLAAMS_BRABANT", "formType": "MODEL4", "version": "2026-11",
     "title": "Aanvraag van een vergunning tot het voorhanden hebben van een vuurwapen (Provincie Vlaams-Brabant, gouverneur)",
     "source": "Provincie Vlaams-Brabant, dienst wapens (wapens@vlaamsbrabant.be)",
     "pdf": "vlaams-brabant.pdf", "fileName": "model4-vlaams-brabant.pdf",
     "weaponsPerForm": 6, "weaponPages": "4-9", "fontSize": 9,
     "addFields": FIELDS, "mapping": M}
from fmt_form import dump
dump(d, str(FORMS / 'vlaams-brabant.json'))
print(len(FIELDS), "fields")
