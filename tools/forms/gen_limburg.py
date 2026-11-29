"""Field positions and mapping for the bundled limburg.pdf (a flat PDF): writes limburg.json.

Run: python3 tools/forms/gen_limburg.py   (needs: pip install pdfplumber)
"""
import sys, json
sys.path.insert(0, str(__import__('pathlib').Path(__file__).resolve().parent))
from fieldgen import *
FORMS = __import__('pathlib').Path(__file__).resolve().parents[2] / 'backend/src/main/resources/forms/model4'
PDF = str(FORMS / 'limburg.pdf')
for n in (1, 2, 3):
    PAGES[n] = Page(PDF, n, ('Helvetica55', 'Flora'))
P1, P2, P3 = PAGES[1], PAGES[2], PAGES[3]
M = {}
def T(name, key, *a, **k):
    text(name, *a, **k); M[name] = key
def B(name, key, *a, **k):
    box(name, *a, **k); M[name] = key

# A. identity: label ":" then dots up to x=484
for y, name, key in [(562.9, "Naam", "applicant.lastName"), (541.9, "Voornaam", "applicant.firstName"),
                     (520.9, "Geboorteplaats en -datum", "applicant.birthPlaceAndDate"),
                     (499.9, "Rijksregisternummer", "applicant.nationalNumber"), (478.9, "Burgerlijke staat", ""),
                     (457.9, "Beroep", "applicant.profession"), (436.9, "Adres", "applicant.address"),
                     (415.9, "Telefoonnr", "applicant.phone"), (394.9, "GSM", "applicant.mobile"), (374.0, "E-mail", "applicant.email")]:
    l = P1.line(y)
    T(name, key, 1, colon_x(l) + 4, l.y0, 484)
# B. number of weapons
l = P1.line(320.6)
T("Aantal wapens", "weapons.count", 1, colon_x(l) + 3, l.y0, 445)

# page 2 (one per weapon): header
l = P2.line(759.1)
T("Naam en voornaam aanvrager", "applicant.fullName", 2, colon_x(l, 0) + 2, l.y0, colon_x(l, 1) - 72, size=8)
T("Datum aanvraag", "sign.date", 2, colon_x(l, 1) + 2, l.y0, 556, size=8)
# C. weapon type and action
for y, name, key in [(684.3, "Aard pistool", "weapon1.is.PISTOL"), (673.9, "Aard revolver", "weapon1.is.REVOLVER"),
                     (663.4, "Aard lang wapen gladde loop", "weapon1.isSmoothBore"),
                     (652.9, "Aard lang wapen getrokken loop", "weapon1.isRifled"),
                     (642.4, "Aard andere", "weapon1.is.BLACK_POWDER|weapon1.is.AIR_WEAPON|weapon1.is.OTHER"),
                     (610.9, "Werking 1 schot", "weapon1.is.SINGLE_SHOT|weapon1.is.BREAK_ACTION"),
                     (600.4, "Werking repeteer", "weapon1.is.BOLT_ACTION|weapon1.is.LEVER_ACTION|weapon1.is.PUMP_ACTION|weapon1.is.REVOLVER"),
                     (589.9, "Werking grendel", "weapon1.is.BOLT_ACTION"), (579.4, "Werking hefboom", "weapon1.is.LEVER_ACTION"),
                     (568.9, "Werking pomp", "weapon1.is.PUMP_ACTION"), (558.4, "Werking halfautomatisch", "weapon1.is.SEMI_AUTOMATIC"),
                     (548.0, "Werking andere", "weapon1.is.OTHER")]:
    B(name, key, 2, glyphs(P2.line(y, tol=1.0), '')[0])
l = P2.line(640.6, tol=0.8)
T("Aard andere tekst", "weapon1.categoryCode[BLACK_POWDER=zwartkruitwapen;AIR_WEAPON=luchtdrukwapen]", 2, colon_x(l) + 18, l.y0, 276, size=8)
l = P2.line(546.1, tol=0.8)
T("Werking andere tekst", "", 2, colon_x(l) + 18, l.y0, 276, size=8)
l = P2.line(514.6)
T("Merk", "weapon1.make", 2, colon_x(l, 0) + 3, l.y0, colon_x(l, 1) - 80)
T("Model en type", "weapon1.model", 2, colon_x(l, 1) + 2, l.y0, 487)
l = P2.line(493.6)
T("Kaliber", "weapon1.calibre", 2, colon_x(l, 0) + 3, l.y0, colon_x(l, 1) - 58)
T("Serienummer", "weapon1.serialNumber", 2, colon_x(l, 1) + 2, l.y0, 487)
# D. request
B("Nieuwe aanvraag", "reason.code[PASSIVE_POSSESSION=;*=X]", 2, glyphs(P2.line(440.4, tol=1.0), '')[0])
for y, name, key in [(407.0, "Overdrager naam", "seller.name"), (391.3, "Overdrager adres", "seller.address"),
                     (375.6, "Overdrager nationaliteit of land", "")]:
    l = P2.line(y)
    T(name, key, 2, colon_x(l) + 4, l.y0, 484)
B("Vervallen jachtverlof", "", 2, glyphs(P2.line(359.8), '')[0])
B("Vervallen sportschutterslicentie", "", 2, glyphs(P2.line(349.3), '')[0])
# E. reason
for y, name, key in [(296.1, "Reden jacht", "reason.is.HUNTING"),
                     (280.4, "Reden sportief of recreatief schieten", "reason.is.SPORT_SHOOTING|reason.is.RECREATIONAL_SHOOTING"),
                     (264.6, "Reden bijzondere risico's", "reason.is.RISK_ACTIVITY"), (248.8, "Reden persoonlijke verdediging", "reason.is.SELF_DEFENCE"),
                     (233.1, "Reden verzameling", "reason.is.COLLECTOR"), (217.4, "Reden historische activiteiten", "reason.is.HISTORICAL_FOLKLORE_SCIENTIFIC"),
                     (196.4, "Reden bezit zonder munitie", "reason.is.PASSIVE_POSSESSION")]:
    B(name, key, 2, glyphs(P2.line(y, tol=1.0), '')[0])

# page 3: household (name, first name, relationship on the left; signatures on the right)
for i, y in enumerate([696.8, 675.8, 654.8, 633.8]):
    T(f"Gezinslid {i + 1}", f"cohabitant{i + 1}.summary", 3, 90, P3.line(y).y0, 330)
T("Naam aanvrager", "applicant.fullName", 3, 90, P3.line(581.4).y0, 484)
for i, y in enumerate([508.0, 487.0, 466.0]):
    T(f"Opmerkingen {i + 1}", "", 3, 90, P3.line(y).y0, 484)
l = P3.line(137.5)
T("Datum", "sign.date", 3, colon_x(l) + 3, l.y0, 285)
rect("Handtekening aanvrager", 3, 85, 66, 300, 112); M["Handtekening aanvrager"] = "sign.signatureImage"

d = {"format": "arsenal-form-v1", "province": "LIMBURG", "formType": "MODEL4", "version": "2026-11",
     "title": "Aanvraag van een vergunning tot het voorhanden hebben van een vuurwapen (Provincie Limburg)",
     "source": "Provincie Limburg, Federale taken - Wapens",
     "pdf": "limburg.pdf", "fileName": "model4-limburg.pdf",
     "weaponsPerForm": 1, "weaponPages": "2", "fontSize": 9,
     "addFields": FIELDS, "mapping": M}
from fmt_form import dump
dump(d, str(FORMS / 'limburg.json'))
print(len(FIELDS), "fields")
