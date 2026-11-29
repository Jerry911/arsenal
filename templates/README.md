# Province form mappings

Every province (and Brussels) publishes its own Model 4 application form. Arsenal can fill
the **official fillable PDF** directly, once an administrator has linked ("mapped") the PDF's
form fields to Arsenal's data.

The official forms of **Antwerpen, Limburg, Oost-Vlaanderen, Vlaams-Brabant and West-Vlaanderen** are
already included with Arsenal, with their mapping (see [`tools/forms/`](../tools/forms/README.md)). This folder is
the place to **share mappings** for the other provinces, or for a newer version of a form, so not every club has to
do the work again.

## Using a mapping

1. Download the official, *fillable* PDF from your province's website.
2. In Arsenal: **Administration → Province forms → (your province) → Upload PDF**.
3. Click **Import mapping** and pick the `*.mapping.json` file from this folder.
4. Click **Test with sample data** and check the result. Save.

Only fields that exist in your PDF are imported, so a mapping made for an older version of the
form is still partly useful.

## Contributing a mapping

1. Map the fields in Arsenal, test the result, then click **Export mapping**.
2. Save the file here as `<province>.mapping.json` (for example `oost_vlaanderen.mapping.json`).
3. Mention the PDF's file name, version or date, and where you downloaded it, in your pull request.

Do **not** commit the official PDF itself (it is the province's document and changes often), and
never commit a filled-in PDF.

## Mapping format

```json
{
  "format": "arsenal-mapping-v1",
  "province": "OOST_VLAANDEREN",
  "pdfFileName": "aanvraag-model4.pdf",
  "authorityAddress": "Address of the weapons service\n9000 Gent",
  "mapping": {
    "Naam": "applicant.lastName",
    "Voornaam": "applicant.firstName",
    "Vakje sport": "reason.is.SPORT_SHOOTING",
    "Land": "=België"
  }
}
```

A value starting with `=` is written as fixed text. Check boxes are ticked when the data key has a
value (the `*.is.*` keys). The full list of data keys is shown in the mapping editor.
