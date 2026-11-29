# Question banks for the practice exam

Each `*.json` file here is one question list. Extra lists can also be placed in `<data dir>/exam/`
(Docker: `/data/exam/`) without rebuilding; they are loaded at start-up.

`fros-2022-nl.json` contains the 196 questions and answers of the document
"Vragenlijst ter voorbereiding van de theoretische proef" (2022) published by the
Federatie Recreatief en Olympisch Schieten (FROS), www.fros.be, converted to JSON.
The questions are the work of FROS. Arsenal is not affiliated with FROS or any other federation.

Format:

```json
{
  "id": "unique-id",
  "federation": "FROS",
  "language": "nl",
  "year": 2022,
  "title": "Shown in the list",
  "source": "Where the questions come from",
  "exam": { "questions": 15, "minutes": 20, "passMark": 9 },
  "questions": [
    { "id": 1, "question": "…", "options": ["…", "…", "…"], "answer": 2 }
  ]
}
```

`answer` is the 0-based index of the correct option.
