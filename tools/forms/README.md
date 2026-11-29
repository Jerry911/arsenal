# Bundled province forms: tools

Arsenal ships the official Model 4 forms of the Flemish provinces in
`backend/src/main/resources/forms/model4/`. Each form is a PDF plus a JSON file:

| Key | Meaning |
|---|---|
| `province`, `formType`, `version` | Which form this is. Change `version` when you replace the PDF. |
| `pdf`, `fileName` | The official PDF next to the JSON, and the file name shown to administrators. |
| `weaponsPerForm`, `weaponPages` | How many weapons fit on one copy, and which pages are repeated for every further weapon. |
| `fontSize` | Text size for fields that would otherwise shrink their text to fit. |
| `addFields` | Only for flat PDFs: the form fields Arsenal adds (name, `text`/`checkbox`, page, `rect` = x1, y1, x2, y2 in points from the bottom left). |
| `mapping` | PDF field → data key or expression, exactly like the mapping an administrator edits in the app. |

When Arsenal starts, every bundled form is installed as that province's template, unless an administrator uploaded
their own PDF or changed the mapping. Administrators can always reset to the bundled form.

## The forms

| Province | Source file | Fillable? |
|---|---|---|
| Antwerpen | `antwerpen.pdf` (FOD Binnenlandse Zaken, 7 pages) | yes, its own fields (`Text1`, `CheckBox3`, ...) |
| West-Vlaanderen | `west-vlaanderen.pdf` (2 pages) | yes, its own named fields |
| Limburg | `limburg.pdf` (4 pages) | no: fields added from `addFields` |
| Vlaams-Brabant | `vlaams-brabant.pdf` (10 pages, 6 weapon sheets) | no: fields added from `addFields` |
| Oost-Vlaanderen | `oost-vlaanderen.pdf`, converted from the province's Word form with LibreOffice | no: fields added from `addFields` |

The Oost-Vlaanderen form is published as a Word file; it was converted with
`soffice --headless --convert-to pdf`. LibreOffice lays it out on 8 pages instead of Word's 7 (the signature block
moves to its own page); the content is unchanged.

## When a province publishes a new form

1. Put the new PDF in `backend/src/main/resources/forms/model4/` (same file name) and raise `version` in the JSON.
2. Fillable PDF: check the field names (the admin page lists them) and update `mapping`.
   Flat PDF: adjust and run the generator, which finds labels, dot leaders and check boxes in the PDF:
   ```bash
   pip install pdfplumber
   python3 tools/forms/gen_limburg.py      # or gen_vlbrabant.py, gen_oostvl.py
   ```
3. Check the result: every mapped field must exist and every data key must be known, and you get the filled
   pages as PNG files to look at:
   ```bash
   mvn -f backend/pom.xml -DskipFrontend test -Dtest=BundledFormsTest -Dforms.preview=/tmp/forms
   ```
4. Installations that did not customise the form get the new version on their next start.

`layout.py` prints the text lines of a page with their positions (`python3 tools/forms/layout.py form.pdf 1,2`),
which is the starting point for placing fields on a new flat form.
