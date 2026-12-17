# Schola lesson format (1.4)

The Learn Latin tab reads one file, `schola.json` (both asset folders), and,
for Spanish and French, `schola_es.json` / `schola_fr.json`: the SAME file with
every reader-facing vernacular string translated. Ids, Latin, answers and
structure are identical across the three (`scripts/schola/build_schola.py`
checks this). A language whose file is missing falls back to `schola.json`.

Source of truth: `schola/schola.json` (English), `schola/schola_es.json`,
`schola/schola_fr.json` in the repo root; `scripts/schola/build_schola.py`
validates them and copies them into both asset folders.

## Top level

```json
{
  "version": 1,
  "chapters": [Chapter],
  "lessons": [Lesson],
  "words": [Word]
}
```

**Chapter**: `{"id": "oratio", "num": 2, "latin": "Oratio", "title": "The common prayers", "blurb": "The prayers, and the grammar in them"}`.
`latin` is never translated; `title` and `blurb` are.

**Word** (the vocabulary; enters the review deck when its lesson is passed):
`{"id": "dominus", "lat": "Dóminus", "phon": "DOH-mee-noos", "eng": "Lord", "note": "2nd declension, masculine"}`.
`id` is lower-case ASCII, unique. `note` is optional. `phon` is a pronunciation
guide spelled for the file's language (English spelling in `schola.json`).

**Lesson**:

```json
{
  "id": "pater1", "chapter": "oratio", "num": 6,
  "title": "Pater Noster I", "latin": "Pater noster, qui es in cælis",
  "summary": "Third declension · the wish",
  "words": ["pater", "noster", "nomen", "regnum", "voluntas", "sanctificetur", "adveniat", "fiat"],
  "pages": [Page],
  "check": [Exercise]
}
```

`num` runs 1–16 across the whole course; lessons are listed in order. `words`
are the ids this lesson teaches. `pages` are worked through in order; `check`
is the closing test (5–8 exercises; passing needs 80%, rounded up).

## Pages

Text fields marked *md* take a small markdown: `**bold**`, `*italic*`, and a
blank line between paragraphs. Nothing else (no headings, lists or links).

- **teach**: one idea.
  ```json
  {"type": "teach", "title": "A wish, not a statement",
   "body": "*md*",
   "example": {"lat": "Sanctificétur nomen tuum.", "eng": "Hallowed be thy name.",
               "gloss": [{"lat": "Sanctificétur", "eng": "may it be hallowed", "mark": true},
                         {"lat": "nomen", "eng": "name"}, {"lat": "tuum", "eng": "your"}]},
   "table": {"caption": "Three wishes in one prayer", "rows": [["sanctificétur", "may it be hallowed"], ["advéniat", "may it come"]]},
   "note": "*md*, optional, a short closing line"}
  ```
  `example`, `table` and `note` are optional. In a table the first column is
  Latin, the others vernacular; an optional `"head": ["…", "…"]` row names the
  columns.
- **reading**: a prayer or passage line by line.
  `{"type": "reading", "title": "The prayer, line by line", "lines": [{"lat": "Pater noster,", "eng": "Our Father,", "phon": "PAH-tehr NOH-stehr"}]}`
  (`phon` optional). The Latin is the app's own text of that prayer, word for word.
- **exercise**: an Exercise (below) with `"type": "exercise"` added.

## Exercises

Every exercise has `kind`, `prompt` (*md*) and an optional `explain` (*md*),
shown after the answer whether right or wrong.

- **choose**: `{"kind": "choose", "prompt": "What does *advéniat* mean?", "options": ["may it come", "it comes", "come!"], "answer": 0}`
  3–4 options, `answer` the index of the right one. The apps shuffle options.
- **match**: `{"kind": "match", "prompt": "Match each word to its meaning.", "pairs": [["Pater", "Father"], ["nomen", "name"], ["regnum", "kingdom"], ["volúntas", "will"]]}`
  3–5 pairs, Latin first. The apps shuffle the right column.
- **build**: `{"kind": "build", "prompt": "“Thy kingdom come.”", "tiles": ["Advéniat", "regnum", "tuum."], "extra": ["venit", "nomen"]}`
  `tiles` is the Latin in order, word by word; `extra` holds 1–3 decoy tiles. All are shuffled.
- **fill**: `{"kind": "fill", "before": "Glória ", "after": ", et Fílio, et Spirítui Sancto.", "eng": "Glory be to the Father, and to the Son…", "options": ["Patri", "Pater", "Patris"], "answer": 0}`
  a blank in a Latin sentence; `eng` is the meaning shown under it. `prompt` is
  optional for fill (the apps show "Choose the missing word").

Options and pairs on the vernacular side are translated in `schola_es.json` /
`schola_fr.json`; Latin options are not. Each exercise names in its `side`
field which language its options are in when that is not obvious: `"side":
"lat"` (options are Latin, as in fill and most build) or `"side": "eng"`
(options are vernacular, as in "what does it mean?"). Default: `eng` for
choose, `lat` for fill and build.

## Progress (kept by the apps, not in the file)

- per lesson: the furthest page reached, passed or not, best check score;
- per word (after its lesson is passed): a review box 0–5 and the date it is
  next due. Intervals by box: 1, 2, 4, 8, 16, 32 days. A right answer in review
  moves a word up a box; a wrong one sends it to box 0, due again tomorrow.

Nothing of this is shown outside the Schola tab; there are no streaks.
