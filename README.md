# 🚗💺 VIDURYS

> *„Kas šiandien sėdi per vidurį?“* – amžinas galinės sėdynės klausimas, išspręstas visam laikui. No cap.

Android app 3 paaugliams (ir 1 adminui 🛡️), kuris:

1. **Fiksuoja**, kas sėdi viduryje ir **kiek laiko** (vienas mygtukas, NFC lipdukas arba automatiškai).
2. **Visada rodo, kieno eilė** sėstis per vidurį.
3. **2 režimai**:
   - 🔁 **Paeiliui** (1 etapas) – A → B → C → A…
   - ⏱️ **Pagal suminį laiką** (2 etapas) – sėdasi tas, kurio suma mažiausia. Išsėdėjai 3 h? Chill –
     kol kiti per kelias 1,5 h keliones nepasivys iki ~3 h, tu sėdi prie lango.
4. **👑 Priekio karalius** – atskiras langas priekinei sėdynei: ta pati logika (kas sėdi, kieno eilė, laikas), visiškai atskira statistika.
5. Paaugliškas dizainas (neoninės spalvos, emoji avatarai, slengas: *„Bro, tavo eilė į vidurį 💀“*).
6. Kiekvienas vaikas prisijungia su savo paskyra; **admin** (tėvai) valdo režimą, seką, korekcijas.

---

## 🧠 Technologinis sprendimas (paprastas, bet efektyvus)

| Sluoksnis | Pasirinkimas | Kodėl |
|---|---|---|
| App | **Kotlin + Jetpack Compose** (native Android) | Moderni, greita, pilna prieiga prie NFC / Activity Recognition (reikia automatikai) |
| Backend | **Firebase** (Auth + Firestore) | Jokio serverio. Realaus laiko sinchronizacija tarp 4 telefonų. Nemokamas Spark planas daugiau nei pakankamas |
| Prisijungimas | Firebase Auth (el. paštas + slaptažodis) | Paprasčiausia; vėliau galima pridėti Google Sign-In |
| Eilės logika | Grynas Kotlin modulis `core/` su unit testais | Lengva testuoti, nepriklauso nuo Android/Firebase |
| Automatika | Activity Recognition API + NFC + (pasirinktinai) Cloud Function webhook | Žr. [docs/AUTO_FIKSAVIMAS.md](docs/AUTO_FIKSAVIMAS.md) |

```
┌──────────── Telefonai (3 vaikai + admin) ────────────┐
│  Compose UI ─ AppViewModel ─ core/MiddleSeatQueue    │
│        │                                             │
│  ViduryRepository ──── realtime listeners ───────────┼──► Firestore
│        ▲                                             │       ▲
│  NFC lipdukas / IN_VEHICLE aptikimas / notifikacija  │       │
└──────────────────────────────────────────────────────┘       │
                Home Assistant / Life360 / Tasker ── POST ─► Cloud Function `trip`
```

### Kodėl ne kitaip?
- **Flutter / React Native** – tinka, bet automatika (Activity Recognition, NFC fone) vis tiek reikalautų native kodo. Android-only šeimai Kotlin paprasčiau.
- **Savas serveris** – nereikalingas; Firestore duoda realtime + offline cache „iš dėžės“.
- **PWA** – neturi patikimo fono aptikimo „įlipo / išlipo iš mašinos“.

---

## 📐 Eilės algoritmas (`core/…/MiddleSeatQueue.kt`)

**Paeiliui:** eilė prasideda nuo vaiko, einančio sekoje po paskutinio sėdėjusio.

**Pagal laiką:**
1. Randam mažiausią sumą `m`.
2. Kandidatai – visi, kurių suma `≤ m + tolerancija` (default 10 min, admin keičia 0–60 min).
3. Iš kandidatų – tas, kuris **seniausiai** sėdėjo (niekada nesėdėjęs – pirmas), toliau pagal admino seką.

Tolerancija apsaugo nuo absurdų: be jos dėl 2 min skirtumo tas pats vaikas galėtų sėsti du kartus iš eilės.
Kol sėdėjimas vyksta, jo „gyvas“ laikas įskaičiuojamas į statistiką ir eilę.

Tavo pavyzdys yra unit teste: Ema išsėdi 3 h → toliau kelionės po 1,5 h →
sėdi `Jonas, Luka, Jonas, Luka`, ir **tik tada** vėl `Ema`.

---

## 🗂️ Struktūra

```
vidurys/
├── core/                      # Gryna Kotlin eilės logika + testai
├── app/                       # Android app (Compose)
│   └── src/main/java/lt/vidurys/app/
│       ├── MainActivity.kt     # navigacija, NFC/deep link, leidimai
│       ├── data/               # Firestore modeliai ir repository
│       ├── ui/                 # ViewModel, slengas, tema, ekranai (Vidurys / Stats / Admin)
│       └── auto/               # Automatinis važiavimo aptikimas + notifikacijos
├── firebase/
│   ├── firestore.rules        # Saugumo taisyklės (vaikas gali pasodinti tik save, admin – viską)
│   └── functions/index.js     # Webhook `trip` (Home Assistant / Life360 / Tasker)
└── docs/AUTO_FIKSAVIMAS.md
```

### Firestore duomenų modelis
```
users/{uid}                       { familyId }
invites/{KODAS}                   { familyId }
families/{fid}                    { name, inviteCode, adminUids[], order[], mode, toleranceMin, active }
families/{fid}/members/{uid}      { name, emoji, role, totalSeconds, sessions, lastSatAt }
families/{fid}/sessions/{id}      { uid, startedAt, endedAt, seconds, source, note }
```
Suminis laikas laikomas `members.totalSeconds` (atnaujinamas transakcijoje), istorija – `sessions`.

---

## 🚀 Paleidimas

> 📖 Detalios instrukcijos žingsnis po žingsnio ir dažniausių klaidų sprendimai: **[docs/FIREBASE_SETUP.md](docs/FIREBASE_SETUP.md)**.

1. Sukurk Firebase projektą → [console.firebase.google.com](https://console.firebase.google.com).
2. Pridėk Android app su package `lt.vidurys.app`, atsisiųsk `google-services.json` → įdėk į `app/`.
3. Įjunk **Authentication → Email/Password** ir **Firestore Database**.
4. Įkelk taisykles:
   ```bash
   cd firebase && npx firebase-tools deploy --only firestore:rules
   ```
5. Atidaryk projektą **Android Studio** (Ladybug ar naujesnė) → Run.
6. Tėtis/mama: registruojasi → *Aš admin* → sukuria šeimą → gauna 6 simbolių kodą.
7. Vaikai: registruojasi → *Aš vaikas* → įveda kodą, vardą, emoji.
8. Admin panelėje: nustatyk seką ir režimą (pradžiai 🔁, vėliau ⏱️).

Unit testai:
```bash
./gradlew :core:test
```

---

## 🤖 CI / APK buildai (GitHub Actions)

`.github/workflows/android.yml` po kiekvieno push'o ir PR:
1. paleidžia eilės logikos testus (`:core:test`),
2. sukompiliuoja `vidurys-debug.apk` ir `vidurys.apk` (release),
3. įkelia juos kaip **artifact'ą** (Actions → buildas → *Artifacts*).

Release su APK telefonams:
```bash
git tag v0.1.0
```
```bash
git push origin v0.1.0
```
→ atsiras **Releases** puslapyje; vaikai parsisiunčia `vidurys.apk` ir įsidiegia
(Android paklaus leidimo „diegti iš nežinomų šaltinių“).

### Secret'ai (Settings → Secrets and variables → Actions)

| Secret | Būtinas? | Kas tai |
|---|---|---|
| `GOOGLE_SERVICES_JSON` | **taip**, kad veiktų Firebase | `google-services.json` turinys (tiesiog JSON arba base64) – [kaip gauti](docs/FIREBASE_SETUP.md) |
| `ANDROID_KEYSTORE_BASE64` | rekomenduojama | release keystore, base64 |
| `ANDROID_KEYSTORE_PASSWORD` | su keystore | keystore slaptažodis |
| `ANDROID_KEY_ALIAS` | su keystore | rakto alias |
| `ANDROID_KEY_PASSWORD` | su keystore | rakto slaptažodis |

Be `GOOGLE_SERVICES_JSON` buildas vis tiek praeina (su placeholder konfigu), bet prisijungimas neveiks.
Be keystore release APK pasirašomas CI **debug** raktu, kuris kiekviename builde skiriasi – tada nauja versija
neįsidiegs ant senos (teks pirma ištrinti app'ą; duomenys serveryje liks).
Todėl verta vieną kartą susikurti savo raktą:

```bash
keytool -genkeypair -v -keystore vidurys-release.jks -alias vidurys -keyalg RSA -keysize 2048 -validity 10000
```
```bash
base64 -w0 vidurys-release.jks
```
Išvestį įdėk į `ANDROID_KEYSTORE_BASE64`. `.jks` failą saugok – jį pametus, atnaujinimų pasirašyti nebegalėsi.

---

## 🛡️ Admin galimybės
- Kvietimo kodas vaikams ir „Naujas kodas“ (senas nebegalioja)
- Narių išmetimas (istorija lieka; išmestas vaikas grąžinamas į „prisijungti prie šeimos“ ekraną)
- Režimas 🔁 / ⏱️ ir tolerancija
- Važiavimo notifikacijos – įjungti / išjungti visai šeimai (pagal nutylėjimą išjungtos)
- Sekos keitimas (tie-break)
- Korekcijos: −15 min / +15 min / +1 h (pamiršo paspausti, bonusas, bauda 😈)
- Įrašų pridėjimas rankiniu būdu ir redagavimas: vaikas, data, laikas, trukmė, pastaba (suma perskaičiuojama)
- Įrašų trynimas (suma perskaičiuojama)
- „Naujas sezonas“ – visų sumų nunulinimas
- Gali pradėti / sustabdyti sėdėjimą už bet kurį vaiką

## 🗺️ Roadmap
- [ ] Google Sign-In
- [ ] Home screen widget „Kieno eilė?“ (Glance)
- [ ] Pasiekimai/badge'ai („Vidurio legenda – 10 h“) ir garsai
- [ ] Bluetooth „mašinos“ aptikimas kaip alternatyva Activity Recognition
- [ ] `stopSitting` perkelti į Cloud Function, kad paaugliai negalėtų „pahakinti“ savo statistikos 😏
