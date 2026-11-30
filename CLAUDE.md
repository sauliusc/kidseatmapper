# Projekto taisyklės (VIDURYS / kidseatmapper)

## Git flow – privaloma KIEKVIENAM pakeitimui

1. **Issue.** Prieš keičiant kodą sukurk GitHub issue: kas keičiama ir kodėl, darbų sąrašas.
2. **Šaka.** Atskira šaka nuo naujausio `main`, pavadinimas `<tipas>/<issue nr>-<trumpas-aprašas>`,
   tipai: `feature`, `fix`, `chore`, `docs`, `ci`. Pvz. `fix/12-timer-reset`.
3. **Commit'ai.** Tik su tuo issue susiję pakeitimai. Vienas issue = viena šaka = vienas PR.
4. **PR.** Į `main`, pagal `.github/pull_request_template.md`, aprašyme `Closes #<nr>`.
5. **Auto-merge.** Iškart po PR sukūrimo įjunk auto-merge (squash). PR susijungia pats, kai praeina CI
   („Testai + APK“). Jei repo auto-merge neleidžia – palauk žalio CI ir sujunk PR (squash).
6. **Raudonas CI** – taisyk toje pačioje šakoje, naujo PR nekurk. Testų neišjunginėk.
7. Tiesiai į `main` necommit'inti ir nepush'inti.

## Projektas
- `core/` – gryna Kotlin eilės logika (`MiddleSeatQueue`), testai: `./gradlew :core:test`.
- `app/` – Android (Compose + Firebase). `app/google-services.json` necommit'inamas.
- `firebase/` – Firestore taisyklės ir Cloud Function webhook'as. `nextUp()` JS kopija turi atitikti Kotlin logiką.
- UI tekstai – lietuvių kalba, paaugliškas slengas (`ui/Slang.kt`).
