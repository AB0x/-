How `app/src/main/assets/search.bin` was made. The app build does not need any of this.

1. `words.py` counts words in the hadith collections of fawazahmed0/hadith-api (Unlicense) and the Qur'an.
2. `Learn.java` learns the word-reading likelihoods used by `Roots.java` (expectation-maximisation; `seed.txt` lists common roots).
   Checked against the roots in the Quranic Arabic Corpus: 87% right first time, 94% within three. That corpus is only used for checking.
3. `docs.py`, `Tok.java`, `vec.py`: 48-number vectors for roots and stems from the company words keep in those collections.
4. `export.py` packs both into `search.bin`.

`topics.txt` in the assets is written by hand. `Bench.java` compares searches: `queries.tsv` was used while tuning, `held.tsv` was not
(first try on `held.tsv`: right page first 79%, in the top three 90%; plain substring search: 11% and 12%).
No text of the adhkar book is stored here or in the model.
