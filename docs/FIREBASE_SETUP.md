# 🔥 Firebase ir `GOOGLE_SERVICES_JSON` nustatymas

`google-services.json` – failas, kuris susieja app'ą su **tavo** Firebase projektu (kur saugomi vartotojai,
eilė ir sėdėjimų istorija). Jo repozitorijoje nėra (žr. `.gitignore`), todėl:

- **lokaliai** jis turi gulėti `app/google-services.json`;
- **GitHub Actions** jį gauna iš secret'o `GOOGLE_SERVICES_JSON`.

Be jo APK vis tiek susikompiliuoja (su placeholder konfigu), bet prisijungti nepavyks.

Visa procedūra užtrunka ~15 min. Reikia Google paskyros. Firebase **Spark (nemokamo)** plano užtenka.

---

## 1. Sukurk Firebase projektą

1. Eik į <https://console.firebase.google.com> ir prisijunk Google paskyra.
2. **Create a project** (arba **Add project**).
3. Pavadinimas, pvz. `vidurys`. Firebase pasiūlys projekto ID (pvz. `vidurys-1a2b3`) – jo vėliau prireiks.
4. **Google Analytics** – gali išjungti (app'ui nereikia). → **Create project**.

## 2. Užregistruok Android app'ą

1. Projekto apžvalgoje spausk **Android** ikoną (arba ⚙️ **Project settings → General → Your apps → Add app → Android**).
2. Užpildyk:
   | Laukas | Reikšmė |
   |---|---|
   | **Android package name** | `lt.vidurys.app` ← **turi sutapti tiksliai**, kitaip buildas lūš |
   | App nickname | `VIDURYS` (bet kas) |
   | Debug signing certificate SHA-1 | gali palikti tuščią (reikės tik jei vėliau dėsim Google Sign-In) |
3. **Register app**.
4. **Download google-services.json** – parsisiųsk failą.
5. Likusius vedlio žingsnius („Add Firebase SDK“) praleisk – projekte jie jau padaryti. Spausk **Next → Continue to console**.

> Pamestą failą bet kada vėl parsisiųsi: ⚙️ **Project settings → General → Your apps → VIDURYS → google-services.json**.

## 3. Įjunk prisijungimą el. paštu

1. Kairėje **Build → Authentication → Get started**.
2. Skirtukas **Sign-in method** → **Email/Password** → įjunk pirmą jungiklį (**Enable**) → **Save**.
   (Antro – „Email link“ – nereikia.)

## 4. Sukurk Firestore duomenų bazę

1. **Build → Firestore Database → Create database**.
2. **Location**: `eur3 (europe-west)` arba `europe-central2 (Warsaw)`.
   ⚠️ Vietos vėliau **pakeisti negalima**.
3. Režimas: **Start in production mode** (taisykles įkelsim kitame žingsnyje).
4. **Create**.

## 5. Įkelk saugumo taisykles

Be jų production režime app'as gaus `PERMISSION_DENIED`.

**A variantas – per naršyklę (paprasčiausia):**
1. **Firestore Database → Rules**.
2. Ištrink visą turinį ir įklijuok failą [`firebase/firestore.rules`](../firebase/firestore.rules).
3. **Publish**.

**B variantas – per CLI:**
```bash
npm install -g firebase-tools
```
```bash
firebase login
```
```bash
cd firebase && firebase use --add
```
(pasirink savo projektą, alias pvz. `default`)
```bash
firebase deploy --only firestore:rules
```

## 6. Lokalus naudojimas (Android Studio)

Įdėk parsisiųstą failą čia:
```
kidseatmapper/
└── app/
    └── google-services.json   ← čia
```
Jis yra `.gitignore`, todėl į git nepateks. Android Studio → **Sync Project with Gradle Files** → **Run**.

## 7. GitHub secret `GOOGLE_SERVICES_JSON`

CI priima failo turinį **tiesiog kaip JSON** arba **base64** – abu veikia.

### Per GitHub svetainę
1. Atidaryk <https://github.com/sauliusc/kidseatmapper/settings/secrets/actions>
   (**Settings → Secrets and variables → Actions**).
2. **New repository secret**.
3. **Name**: `GOOGLE_SERVICES_JSON`
4. **Secret**: atidaryk `google-services.json` teksto redaktoriumi, nukopijuok **visą** turinį
   (nuo pirmo `{` iki paskutinio `}`) ir įklijuok.
5. **Add secret**.

### Arba per `gh` CLI (savo kompiuteryje)
```bash
gh secret set GOOGLE_SERVICES_JSON --repo sauliusc/kidseatmapper < app/google-services.json
```

### Arba base64 (jei kopijuojant „sugadinamos“ kabutės / tarpai)
macOS:
```bash
base64 -i app/google-services.json | pbcopy
```
Linux:
```bash
base64 -w0 app/google-services.json
```
Windows (PowerShell):
```powershell
[Convert]::ToBase64String([IO.File]::ReadAllBytes("app\google-services.json")) | Set-Clipboard
```
Gautą eilutę įklijuok kaip secret'o reikšmę.

## 8. Patikrink, kad veikia

1. **Actions → Android build → Run workflow** (`main` šaka) arba tiesiog sujunk bet kurį PR.
2. Atidaryk buildą → žingsnis **google-services.json**. Turi būti:
   - ✅ `Naudojamas GOOGLE_SERVICES_JSON (JSON)` arba `(base64)`;
   - ❌ jei matai geltoną įspėjimą *„secret'as nenustatytas – … placeholder“* – secret'as neįdėtas arba pavadinimas su klaida.
3. Parsisiųsk APK iš **Artifacts**, įsidiek, užsiregistruok.
   Firebase konsolėje **Authentication → Users** turi atsirasti naujas vartotojas.
4. Sukūrus šeimą – **Firestore Database → Data** atsiras `families`, `invites`, `users`.

---

## 🔐 Ar tai paslaptis?

Ne visai. `google-services.json` (ypač `api_key`) **vis tiek įkompiliuojamas į APK**, todėl jį galima ištraukti iš app'o.
Tikroji apsauga – **Firestore taisyklės** (5 žingsnis) ir Authentication. Secret'e laikom tam, kad konfigas
nesimėtytų viešai ir būtų lengva pakeisti.

Papildomai (nebūtina):
- **API rakto apribojimas**: <https://console.cloud.google.com/apis/credentials> → pasirink savo projektą →
  raktas „Android key (auto created by Firebase)“ → **Application restrictions → Android apps** →
  pridėk `lt.vidurys.app` + release keystore SHA-1.
  ⚠️ Pridėk ir CI/debug SHA-1, kitaip debug APK nebeprisijungs.
- **App Check** (Play Integrity) – apsaugo nuo užklausų ne iš tikro app'o.

## 🛠️ Dažniausios problemos

| Simptomas | Priežastis | Sprendimas |
|---|---|---|
| Build: `No matching client found for package name 'lt.vidurys.app'` | Firebase app'as užregistruotas kitu package | Firebase pridėk naują Android app'ą su `lt.vidurys.app`, parsisiųsk naują failą |
| Build: `Malformed root json` / JSON klaida | Secret'e ne visas failas arba sugadintos kabutės | Įdėk iš naujo arba naudok base64 variantą |
| CI loguose placeholder įspėjimas | Secret'o nėra / klaidingas pavadinimas | Pavadinimas turi būti tiksliai `GOOGLE_SERVICES_JSON` (repository secret, ne environment) |
| App: `CONFIGURATION_NOT_FOUND` arba „operation not allowed“ registruojantis | Neįjungtas Email/Password | 3 žingsnis |
| App: `PERMISSION_DENIED` kuriant šeimą | Neįkeltos taisyklės | 5 žingsnis |
| App: „Kodas negalioja, bro 🤨“ | Vaikas įvedė neteisingą kodą arba admin dar nesukūrė šeimos | Kodas – Admin skiltyje, 6 simboliai |
| Pakeitei secret'ą, bet APK senas | Buildas nepaleistas iš naujo | Actions → Run workflow |
