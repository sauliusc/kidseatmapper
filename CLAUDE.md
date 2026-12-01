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
8. **Dependabot** PR'ai (priklausomybių atnaujinimai) – išimtis: issue nereikia, jie susijungia patys
   (`.github/workflows/dependabot-auto-merge.yml`). Jei Dependabot PR CI raudonas – sukurk issue ir taisyk atskiru PR.

## Projektas
- `core/` – gryna Kotlin eilės logika (`MiddleSeatQueue`), testai: `./gradlew :core:test`.
- `app/` – Android (Compose + Firebase). `app/google-services.json` necommit'inamas.
- `firebase/` – Firestore taisyklės ir Cloud Function webhook'as. `nextUp()` JS kopija turi atitikti Kotlin logiką.
- Firestore taisyklės turi testus: `cd firebase/rules-tests && npm ci && npm test` (reikia Java 21). Keičiant taisykles – papildyk testus.
- UI tekstai – lietuvių kalba, paaugliškas slengas (`ui/Slang.kt`).
