"""Field positions and mapping for the bundled oost-vlaanderen.pdf (a flat PDF): writes oost-vlaanderen.json.

Run: python3 tools/forms/gen_oostvl.py   (needs: pip install pdfplumber)
"""
import sys, json
sys.path.insert(0, str(__import__('pathlib').Path(__file__).resolve().parent))
from fieldgen import *
FORMS = __import__('pathlib').Path(__file__).resolve().parents[2] / 'backend/src/main/resources/forms/model4'
PDF = str(FORMS / 'oost-vlaanderen.pdf')
for n in (1, 2, 3, 4, 5, 6, 7):
    PAGES[n] = Page(PDF, n)
P1, P2, P3 = PAGES[1], PAGES[2], PAGES[3]
M = {}
def T(name, key, *a, **k):
    text(name, *a, **k); M[name] = key
def B(name, key, *a, **k):
    box(name, *a, **k); M[name] = key
def R(page, y, n=0, tol=1.6):
    l = PAGES[page].line(y, tol)
    return l, dot_runs(l)[n]
SQ, CIRCLE = '', ''

# page 1: VAK I identity (label, then dot leaders)
for y, name, key in [(672.6, "Naam en voornamen", "applicant.fullName"), (652.3, "Rijksregisternummer", "applicant.nationalNumber"),
                     (631.9, "Nationaliteit", "applicant.nationality"), (550.2, "Land", "applicant.country"),
                     (519.5, "Telefoon / GSM", "applicant.mobile|applicant.phone"), (499.1, "E-mail adres", "applicant.email"),
                     (468.4, "Beroep", "applicant.profession"), (448.1, "Geboorteplaats", "applicant.birthPlace"),
                     (427.7, "Geboortedatum", "applicant.birthDate"), (407.4, "Burgerlijke stand", "")]:
    l, (a, b) = R(1, y)
    T(name, key, 1, a, l.y0, b)
l = P1.line(590.9)
runs = dot_runs(l)
T("Straat", "applicant.street", 1, runs[0][0], l.y0, runs[0][1])
T("Nummer", "applicant.houseNumber", 1, runs[1][0], l.y0, runs[1][1])
T("Bus", "applicant.box", 1, runs[2][0], l.y0, runs[2][1])
l = P1.line(570.5)
runs = dot_runs(l)
T("Postcode", "applicant.postalCode", 1, runs[0][0], l.y0, runs[0][1])
T("Gemeente", "applicant.city", 1, runs[1][0], l.y0, runs[1][1])
l, (a, b) = R(1, 344.3); T("Rechtsvorm", "", 1, a, l.y0, b)
l, (a, b) = R(1, 333.9); T("Naam rechtspersoon", "", 1, a, l.y0, b)
# VAK II: number of weapons
l, (a, b) = R(1, 253.5); T("Aantal wapens", "weapons.count", 1, a, l.y0, b)

# page 2: one sheet per weapon
l = P2.line(754.2)
runs = dot_runs(l)
T("Naam en voornaam aanvrager", "applicant.fullName", 2, runs[0][0], l.y0, runs[0][1], size=8)
T("Datum aanvraag", "sign.date", 2, runs[1][0], l.y0, runs[1][1], size=8)
w = "weapon1."
def g(y, n=0, ch=SQ, page=2, tol=1.0):
    return glyphs(PAGES[page].line(y, tol), ch)[n]
B("Type revolver", w + "is.REVOLVER", 2, g(715.7, 0))
B("Type pistool", w + "is.PISTOL", 2, g(694.9, 0))
B("Type geweer gladde loop", w + "isSmoothBore", 2, g(674.2, 0))
B("Type geweer getrokken loop (karabijn)", w + "isRifled", 2, g(653.4, 0))
B("Type niet-vuurwapen", w + "is.AIR_WEAPON", 2, g(632.6, 0))
B("Schietwijze enkelschots", f"{w}is.SINGLE_SHOT|{w}is.BREAK_ACTION", 2, g(705.3, 0))
B("Schietwijze superposé", "", 2, g(715.7, 1))
B("Schietwijze juxtaposé", "", 2, g(705.3, 1))
B("Schietwijze enkelschot", "", 2, g(694.9, 1))
l, (a, b) = R(2, 705.3, 0, tol=1.0)
T("Schietwijze enkelschots andere", "", 2, a, l.y0, b, size=8)
B("Schietwijze repeteer", f"{w}is.BOLT_ACTION|{w}is.LEVER_ACTION|{w}is.PUMP_ACTION|{w}is.REVOLVER", 2, g(674.2, 1))
B("Schietwijze grendel", w + "is.BOLT_ACTION", 2, g(663.8, 0))
B("Schietwijze hefboom", w + "is.LEVER_ACTION", 2, g(653.4, 1))
B("Schietwijze pomp", w + "is.PUMP_ACTION", 2, g(643.0, 0))
B("Schietwijze repeteer andere", "", 2, g(632.6, 1))
B("Schietwijze semiautomatisch", w + "is.SEMI_AUTOMATIC", 2, g(611.8, 0))
B("Schietwijze zwartkruit", w + "is.BLACK_POWDER", 2, g(591.1, 0))
l, (a, b) = R(2, 570.7); T("Model en/of benaming", w + "model", 2, a, l.y0, b)
l = P2.line(560.4); runs = dot_runs(l)
T("Merk en/of fabrikant", w + "make", 2, runs[0][0], l.y0, runs[0][1])
T("Kaliber", w + "calibre", 2, runs[1][0], l.y0, runs[1][1])
l, (a, b) = R(2, 550.0); T("Serienummer", w + "serialNumber", 2, a, l.y0, b)
l, (a, b) = R(2, 539.7); T("Plaats serienummer", "", 2, a, l.y0, b)
l = P2.line(529.3); runs = dot_runs(l)
T("Lengte van de loop (cm)", w + "barrelLengthCm", 2, runs[0][0], l.y0, runs[0][1])
T("Lengte van het wapen (cm)", w + "totalLengthCm", 2, runs[1][0], l.y0, runs[1][1])
# AARD AANVRAAG
B("Wapen reeds in bezit", "seller.is.INHERITANCE|reason.is.PASSIVE_POSSESSION", 2, g(478.4, 0))
for y, name in [(395.9, "Nummer vergunning"), (375.2, "Uitgereikt door")]:
    l, (a, b) = R(2, y); T(name, "", 2, a, l.y0, b)
B("Nieuwe aanvraag aankoop", "!seller.is.INHERITANCE & !reason.is.PASSIVE_POSSESSION ? =X", 2, g(305.7, 0))
B("Aankoop in het buitenland", "", 2, g(278.4, 0))
l, (a, b) = R(2, 278.4, 0, tol=1.0); T("Land aankoop", "", 2, a, l.y0, b)
B("Aankoop bij erkend wapenhandelaar", "seller.is.DEALER", 2, g(262.0, 0))
l, (a, b) = R(2, 246.5); T("Gegevens handelaar", "seller.is.DEALER ? seller.summary", 2, a, l.y0, b, size=8)
B("Aankoop bij erkend wapenverzamelaar", "", 2, g(229.3, 0))
l, (a, b) = R(2, 213.8); T("Gegevens verzamelaar", "", 2, a, l.y0, b, size=8)
B("Aankoop bij particulier", "seller.is.PRIVATE", 2, g(196.5, 0))
l, (a, b) = R(2, 196.5, 0, tol=1.0); T("Naam overdrager", "seller.is.PRIVATE ? seller.name", 2, a, l.y0, b, size=8)
B("Particulier heeft vergunning", "", 2, g(180.1, 0))
l, (a, b) = R(2, 164.6); T("Nummer vergunning particulier", "", 2, a, l.y0, b)
B("Particulier heeft wapen geregistreerd", "", 2, g(147.4, 0))

# page 3: reasons
for y, name, key in [(696.3, "Reden jacht", "reason.is.HUNTING"),
                     (682.9, "Reden sportief en recreatief schieten", "reason.is.SPORT_SHOOTING|reason.is.RECREATIONAL_SHOOTING"),
                     (669.5, "Reden bijzondere risico's", "reason.is.RISK_ACTIVITY"), (645.8, "Reden persoonlijke verdediging", "reason.is.SELF_DEFENCE"),
                     (622.0, "Reden verzameling", "reason.is.COLLECTOR"),
                     (608.6, "Reden historische activiteiten", "reason.is.HISTORICAL_FOLKLORE_SCIENTIFIC"),
                     (541.2, "Zonder munitie erfenis", "reason.is.PASSIVE_POSSESSION & seller.is.INHERITANCE ? =X"),
                     (517.5, "Zonder munitie vervallen jachtverlof of licentie", ""),
                     (483.4, "Zonder munitie vergunning oude wapenwet", "")]:
    B(name, key, 3, g(y, 0, CIRCLE, 3))
# VAK III: where the weapons are kept
B("Bewaard op verblijfplaats", "=X", 3, g(415.6, 0, SQ, 3))
B("Bewaard op ander adres", "", 3, g(394.8, 0, SQ, 3))
for name, x1, x2, y in [("Bewaarplaats straat", 80, 345, 357), ("Bewaarplaats nummer", 349, 430, 357), ("Bewaarplaats bus", 468, 548, 357),
                        ("Bewaarplaats postcode", 80, 133, 314), ("Bewaarplaats gemeente", 137, 345, 314),
                        ("Totaal aantal vuurwapens op deze plaats", 349, 548, 314)]:
    rect(name, 3, x1, y, x2, y + 14); M[name] = ""
# VAK IV: household members (6 rows)
rows = [215, 194, 173, 152, 131, 109, 88]
for i in range(6):
    top, bottom = rows[i], rows[i + 1]
    rect(f"Gezinslid {i + 1} naam en voornaam", 3, 81, bottom + 3, 259, top - 3); M[f"Gezinslid {i + 1} naam en voornaam"] = f"cohabitant{i + 1}.fullName"
    rect(f"Gezinslid {i + 1} verwantschap", 3, 265, bottom + 3, 429, top - 3); M[f"Gezinslid {i + 1} verwantschap"] = f"cohabitant{i + 1}.relationship"

# pages 4-6: VAK V, checking the legal reason
for page, y, name, key in [(4, 692.9, "Toetsing jacht", "reason.is.HUNTING"), (4, 665.6, "Toetsing houder jachtverlof", "reason.is.HUNTING & huntingPermit.number ? =X"),
                           (4, 534.2, "Toetsing sportief en recreatief schieten", "reason.is.SPORT_SHOOTING|reason.is.RECREATIONAL_SHOOTING"),
                           (4, 506.9, "Toetsing houder sportschutterslicentie", "reason.is.SPORT_SHOOTING"),
                           (4, 389.0, "Toetsing geen houder sportschutterslicentie", "reason.is.RECREATIONAL_SHOOTING"),
                           (4, 225.2, "Toetsing bijzondere risico's", "reason.is.RISK_ACTIVITY"),
                           (5, 748.9, "Toetsing persoonlijke verdediging", "reason.is.SELF_DEFENCE"),
                           (5, 586.4, "Toetsing verzameling", "reason.is.COLLECTOR"),
                           (5, 455.0, "Toetsing historische activiteiten", "reason.is.HISTORICAL_FOLKLORE_SCIENTIFIC"),
                           (5, 296.9, "Toetsing zonder munitie erfenis", "reason.is.PASSIVE_POSSESSION & seller.is.INHERITANCE ? =X"),
                           (5, 159.5, "Toetsing zonder munitie vervallen jachtverlof of licentie", ""),
                           (6, 711.3, "Toetsing zonder munitie oude wapenwet", "")]:
    B(name, key, page, g(y, 0, SQ, page))

# page 7: signature and date
l = PAGES[7].line(656.7)
runs = dot_runs(l)
rect("Handtekening aanvrager", 7, 71, 650, 300, 676); M["Handtekening aanvrager"] = "sign.signatureImage"
T("Datum", "sign.date", 7, runs[1][0], l.y0, runs[1][1])

d = {"format": "arsenal-form-v1", "province": "OOST_VLAANDEREN", "formType": "MODEL4", "version": "2026-11",
     "title": "Model 4 - Aanvraag van een vergunning tot het voorhanden hebben van een vuurwapen (Gouverneur Oost-Vlaanderen)",
     "source": "Gouverneur Oost-Vlaanderen, dienst wapens (Word-formulier, omgezet naar PDF)",
     "pdf": "oost-vlaanderen.pdf", "fileName": "model4-oost-vlaanderen.pdf",
     "weaponsPerForm": 1, "weaponPages": "2", "fontSize": 9,
     "addFields": FIELDS, "mapping": M}
from fmt_form import dump
dump(d, str(FORMS / 'oost-vlaanderen.json'))
print(len(FIELDS), "fields")
