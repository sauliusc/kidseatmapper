# 🤖 Automatinis sėdėjimo viduryje fiksavimas

Pagrindinė problema: telefonas gali sužinoti, kad **važiuojama**, bet negali sužinoti, **kuris vaikas sėdi per vidurį**.
Todėl geriausias sprendimas – derinys: automatika pasako „važiuojam / sustojom“, o *kas* sėdi – nustato eilė
(arba vienas prilietimas).

## Variantų palyginimas

| # | Būdas | Start | Stop | Patikimumas | Sudėtingumas | Statusas |
|---|---|---|---|---|---|---|
| 1 | **NFC lipdukas ant vidurinės sėdynės** | prilietei telefonu | prilietei dar kartą | ⭐⭐⭐⭐⭐ | ~1 € lipdukas | ✅ įgyvendinta |
| 2 | **Activity Recognition** (Google Play Services) | notifikacija „Važiuojam! Tu viduryje?“ → 1 tap | išlipus – notifikacija „Sustabdyti?“ → 1 tap | ⭐⭐⭐⭐ | nieko papildomai | ✅ įgyvendinta |
| 3 | **Webhook + Home Assistant** (Life360 / HA Companion / mašinos BT) | automatiškai pasodina tą, kurio eilė | automatiškai | ⭐⭐⭐ | reikia HA + Blaze plano | ✅ webhook įgyvendintas |
| 4 | **Tiesioginė Life360 integracija app'e** | – | – | ⭐ | aukštas | ❌ nerekomenduojama |

### Rekomendacija
**1 + 2 kartu.** NFC lipdukas – fun ir 100 % tikslus („tap'ini sėsdamas“), o Activity Recognition
primena išlipus: „Sustabdyti?“ – kad pamiršus laikas nesiskaičiuotų visą dieną.

---

## 1. NFC lipdukas 📲

1. Nusipirk NTAG213/215 lipdukų (~1 € / vnt.).
2. Su nemokama app *NFC Tools* įrašyk **URI įrašą**: `vidurys://seat`
3. Priklijuok ant vidurinės sėdynės porankio / lubų virš vidurio.
4. Sėsdamas – prilieti telefoną → prasideda laikas. Išlipdamas – dar kartą → sustoja ir įskaitoma.

App logika (`AppViewModel.toggleFromTag`): niekas nesėdi → pradeda mane; sėdžiu aš → stop;
sėdi kitas → „Jonas jau sėdi viduryje 👀“.

Tas pats `vidurys://seat` veikia ir kaip deep link (Android shortcut, Tasker ir pan.).

## 2. Activity Recognition 🚗

**Pagal nutylėjimą išjungta.** Įjungia admin: Admin → Notifikacijos → „Važiavimo notifikacijos“ (galioja visai šeimai).
Kol išjungta, telefonas važiavimo nestebi ir leidimų neprašo.

`app/.../auto/TripDetection.kt` registruoja `IN_VEHICLE` ENTER/EXIT perėjimus
(Google Activity Recognition Transition API – vartoja labai mažai baterijos, veikia fone).

- **ENTER** → notifikacija su mygtuku **„AŠ VIDURYJE 🫠“** (1 tap, app atidaryti nereikia).
  Nerodoma, jei kažkas jau sėdi viduryje.
  Siunčiama **tik penktadienį, šeštadienį ir sekmadienį** (telefono laiku) – darbo dienomis tylu
  (`core/.../TripNotificationDays.kt`).
- **EXIT** → jei šiuo metu viduryje sėdi šio telefono savininkas – notifikacija **„Išlipai? [SUSTABDYTI ⏹️]“**.
  Automatiškai nestabdoma – laikas sustoja tik paspaudus (arba app'e / NFC).

Reikia leidimo *Fizinė veikla* (Android 10+) ir notifikacijų (Android 13+); app'as jų paprašo paleidus.
Aptikimas užtrunka ~1–3 min. nuo važiavimo pradžios / pabaigos – tai normalu (įskaičiuojama ±1–2 min.).

## 3. Webhook (Home Assistant / Life360 / Tasker) 🏠

Cloud Function `trip` (`firebase/functions/index.js`):

```http
POST https://europe-west1-<projektas>.cloudfunctions.net/trip
Authorization: Bearer <WEBHOOK_TOKEN>
Content-Type: application/json

{ "familyId": "<fid>", "action": "start" }   # pasodina tą, kurio eilė
{ "familyId": "<fid>", "action": "stop" }    # baigia ir įskaito laiką
```

Diegimas:
```bash
cd firebase
npx firebase-tools functions:secrets:set WEBHOOK_TOKEN
npx firebase-tools deploy --only functions
```
(Functions reikalauja **Blaze** plano; tokiam kiekiui kaina praktiškai 0 €.)

### Home Assistant pavyzdys

Trigeris – **vairuotojo** (tėčio/mamos) telefonas: kai jis važiuoja, vadinasi visa šeima mašinoje.
Galima naudoti bet kurį šaltinį:
- HA Companion app (Android) sensorius `sensor.<telefonas>_detected_activity` = `in_vehicle`, arba
- mašinos Bluetooth: `sensor.<telefonas>_bluetooth_connection` turi mašinos MAC, arba
- Life360 integracijos `device_tracker.<vardas>` atributas `driving: true` (žr. pastabas žemiau).

```yaml
# configuration.yaml
rest_command:
  vidurys_trip:
    url: "https://europe-west1-<projektas>.cloudfunctions.net/trip"
    method: POST
    headers:
      Authorization: !secret vidurys_token   # "Bearer xxx"
    content_type: "application/json"
    payload: '{"familyId": "<fid>", "action": "{{ action }}"}'

# automations.yaml
- alias: "Vidurys – važiuojam"
  trigger:
    - platform: state
      entity_id: sensor.tecio_telefonas_detected_activity
      to: "in_vehicle"
      for: "00:02:00"
  condition:
    # tik kai vaikai irgi kartu (pvz. jų telefonai šalia / ne namie)
    - condition: state
      entity_id: person.jonas
      state: "not_home"
  action:
    - service: rest_command.vidurys_trip
      data: { action: "start" }

- alias: "Vidurys – atvažiavom"
  trigger:
    - platform: state
      entity_id: sensor.tecio_telefonas_detected_activity
      from: "in_vehicle"
      for: "00:03:00"
  action:
    - service: rest_command.vidurys_trip
      data: { action: "stop" }
```

Webhook pasodina tą, **kieno eilė** – vaikams app'e užtenka pamatyti rezultatą. Jei realybėje sėdėjo kitas,
admin pataiso (−/+ korekcijos arba sesijos trynimas).

## 4. Kodėl ne tiesioginė Life360 integracija? ⚠️

- **Life360 neturi oficialaus viešo API.** Visos integracijos (įskaitant Home Assistant) naudoja neoficialius,
  reverse-engineered endpoint'us. Jie ne kartą buvo užblokuoti / pakeisti, ir integracijos lūždavo.
- Reikėtų app'e saugoti **tėvų Life360 prisijungimą** – nesaugu ir prieštarauja Life360 naudojimo sąlygoms.
- Life360 žino „X važiuoja“, bet **nežino sėdėjimo vietos** – vis tiek reikia eilės logikos.

Todėl jei Life360 jau naudojat – geriausia jungtis **per Home Assistant** (jei HA jau turit, 3 variantas):
tada Life360 lūžimas nesugriauna paties app'o, o HA Companion app ar mašinos Bluetooth yra patikimesni
signalai ir be Life360.
