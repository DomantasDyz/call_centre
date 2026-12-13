# Skambučių eilės valdymo sistema - III etapo architektūros dokumentas

## Projektavimas galutinėje sistemoje

### Naudotojo veiksmas

Nagrinėjamas veiksmas - prisijungęs operatorius pasirenka kitą aptarnautiną skambutį per `POST /api/calls/next`.

Serveris iš kiekvienos HTTP užklausos Basic Auth duomenų nustato vartotoją, jo `organizationId`, `operatorId` ir rolę. Pagal `organizationId` nuskaitomas organizacijos nustatymas `maxActiveCallsPerOperator`. Tada `CallQueueService.takeNextCall(organizationId, operatorId, maxActiveCallsPerOperator)` patikrina aktyvių skambučių limitą, pritaiko II etapo VIP ir laukimo laiko taisykles ir išsaugo naują būseną per `CallRepository`.

### Sistemos schema

```text
Naudotojas
   |
   | Basic Auth + POST /api/calls/next
   v
CallController
   |
   +--> AuthService --> UserRepository --> SQLite
   |
   +--> OrganizationSettingsRepository --> SQLite
   |
   v
CallQueueService.takeNextCall(...)
   |
   | 1. patikrina maxActiveCallsPerOperator
   | 2. VIP pirmiau
   | 3. tarp vienodo prioriteto - seniausias
   v
CallRepository
   |
   v
SQLiteCallRepository --> SQLite
   |
   v
JSON atsakymas su parinktu Call
```

### Komponentų atsakomybės ir vieta kode

| Komponentas | Atsakomybė | Vieta kode |
|---|---|---|
| `CallController` | Priima HTTP užklausą, autentifikuoja naudotoją, gauna jo organizacijos nustatymą ir perduoda duomenis service sluoksniui | `api/CallController.java` |
| `AuthService` | Iš Basic Auth nustato vartotoją ir tikrina rolę | `auth/AuthService.java` |
| `OrganizationSettingsRepository` | Nuskaito ir saugo konkrečios organizacijos aktyvių skambučių limitą | `repository/SQLiteOrganizationSettingsRepository.java` |
| `CallQueueService` | Taiko aktyvių skambučių limitą ir II etapo VIP / laukimo laiko taisykles | `service/CallQueueService.java` |
| `CallRepository` | Atskira duomenų prieigos sąsaja, nuo kurios priklauso service | `repository/CallRepository.java` |
| `SQLiteCallRepository` | Vykdo SQL ir visada filtruoja pagal organizaciją bei operatorių | `repository/SQLiteCallRepository.java` |

### Pasirinkimas ir jo pagrindimas

Pagrindinis projektavimo sprendimas - `CallQueueService` priklauso nuo `CallRepository` sąsajos, o ne tiesiogiai nuo `SQLiteCallRepository`. Tai yra priklausomybės inversijos principo taikymas paprasta forma: verslo logikai nesvarbu, kur fiziškai saugomi duomenys. Realioje demonstracijoje naudojamas SQLite repository, o unit testuose - `InMemoryCallRepository`.

III etape organizacijos nustatymas nepridėtas kaip atskira nesusijusi funkcija. Jis išplečia II etapo taisyklę, kuri neleido operatoriui pasiimti antro aktyvaus skambučio. Senas CLI vis dar naudoja limitą `1`, o API limitą nuskaito iš prisijungusios organizacijos nustatymų.

VIP taisyklė III etape nepakeista: VIP skambutis visada turi prioritetą, o tarp vienodo prioriteto pasirenkamas seniausias.

### Nedidelis pakeitimas ir testas

Jei reikėtų pakeisti organizacijos leidžiamą aktyvių skambučių skaičių, keičiamas ne `CallQueueService` kodas, o `maxActiveCallsPerOperator` reikšmė per `PUT /api/settings`. `OrganizationActiveCallLimitTest` tikrina, kad su limitu `1` antras aktyvus skambutis atmetamas, o su limitu `2` operatorius gali pasiimti du skambučius. Tame pačiame teste patvirtinama, kad VIP parinkimo taisyklė išliko tokia pati.

## Pagrindinis kokybės atributas

### Atributas ir įgyvendintas sprendimas

I etape pasirinktas atributas - **našumas (greitaveika)**. Operatorius turi gauti kitą skambutį beveik iš karto, todėl pagrindinė parinkimo logika laikoma atskiroje klasėje ir vieno parinkimo metu atlieka paprastą sąrašo perėjimą.

### Pakartojamas bandymas

`CallQueuePerformanceTest` kiekvienam iš 100 matavimų sukuria 1 000 laukiančių skambučių, tada matuoja tik `takeNextCall(...)` vykdymo laiką. Rezultatai surūšiuojami ir tikrinamas 95 procentilis.

Komanda:

```bash
./gradlew test --tests lt.callcentre.service.CallQueuePerformanceTest
```

### Rezultatas

Sėkmės kriterijus iš I etapo: **95 % operacijų < 200 ms**.

Kuriant III etapą analogiškas matavimas Java 21 aplinkoje parodė **0.484 ms** 95 procentiliui, todėl kriterijus pasiektas su didele atsarga. Galutiniam gynimui tą patį JUnit testą reikia pakartoti savo aplinkoje ir parodyti faktinę išvestį.

## SaaS veikimas ir paleidimas

### Prisijungimas ir klientų izoliacija

Kiekvienas vartotojas DB turi `organization_id`. API vartotojui neleidžia pačiam nurodyti organizacijos ID - jis gaunamas iš prisijungusio vartotojo.

Skambučių SQL užklausos naudoja:

```sql
WHERE organization_id = ? AND operator_id = ?
```

Todėl Vilniaus organizacijos vartotojui pakeitus URL skambučio ID į Kauno organizacijos skambučio ID, įrašas nebus rastas jo organizacijos kontekste. `SaasApiTest.organizationOneUserCannotModifyOrganizationTwoCallByChangingId()` tikrina, kad toks bandymas grąžina 404.

### Rolės

Naudojamos dvi rolės:

- `ADMIN`
- `OPERATOR`

VIP keitimas išlieka prieinamas operatoriui kaip II etape. Rolės skirtumas III etape taikomas organizacijos konfigūracijai: tik `ADMIN` gali keisti `maxActiveCallsPerOperator`. `OPERATOR` bandymas pakeisti šį nustatymą grąžina 403. Tai tikrina `SaasApiTest.operatorRoleCannotChangeOrganizationLimit()`.

### Kliento konfigūracija

`organization_settings` lentelėje kiekviena organizacija turi atskirą `max_active_calls_per_operator` reikšmę.

Pradinė reikšmė abiem organizacijoms yra `1`, todėl pradinis elgesys sutampa su II etapu. ADMIN per `PUT /api/settings` gali, pavyzdžiui, Vilniaus organizacijai nustatyti `2`. Kauno reikšmė lieka `1`.

`POST /api/calls/next` nuskaito tik prisijungusios organizacijos nustatymą ir perduoda jį pagrindiniam moduliui. Todėl tas pats `CallQueueService` skirtingoms organizacijoms gali taikyti skirtingą aktyvių skambučių limitą, tačiau VIP parinkimo logika išlieka vienoda.

### API užklausa ir stateless veikimas

Serveris nelaiko `currentUser`, `currentOrganization` ar ankstesnės užklausos duomenų globaliuose kintamuosiuose. Kiekviena užklausa turi Basic Auth antraštę. `AuthService` kiekvieną kartą iš jos nustato vartotoją ir vartotojo duomenis gauna iš repository. Skambučių ir nustatymų būsena saugoma SQLite.

Todėl kitą užklausą galėtų aptarnauti kitas serverio procesas, turintis prieigą prie tos pačios saugyklos - jam nereikia ankstesnės HTTP užklausos būsenos proceso atmintyje.

### Vietinis paleidimas

Po Docker Engine / Compose paruošimo visa sistema paleidžiama viena komanda:

```bash
docker compose up --build
```

Docker Compose perduoda:

- `APP_PORT`
- `APP_DATABASE_PATH`

SQLite katalogas prijungiamas kaip Docker volume, todėl DB duomenys neišnyksta perkūrus konteinerį.

## Kas pasikeitė nuo I etapo ir kodėl

- **JavaFX vartotojo sąsaja -> REST API + išlikęs II etapo CLI.** III etape reikalaujama API ir stateless serverio veikimo. Verslo logika nebuvo perkelta į controller.
- **Vienas lokalus operatoriaus kontekstas -> organizacijos + vartotojai + rolės.** III etapas reikalauja kelių klientų SaaS izoliacijos ir teisių patikrų.
- **SQLite -> SQLite išliko.** Lokaliam demonstraciniam SaaS sprendimui pakanka ir nereikia atskiro DB serverio.
- **Operatorius gali turėti tik 1 aktyvų skambutį -> organizacija gali nustatyti aktyvių skambučių limitą.** API naudoja `maxActiveCallsPerOperator`, o CLI toliau naudoja `1`. Taip III etapo kliento konfigūracija natūraliai išplečia jau buvusią II etapo taisyklę.
- **VIP visada turi prioritetą -> VIP visada turi prioritetą.** II etapo verslo taisyklė išsaugota nepakeista.
- **Paleidimas per IntelliJ -> Docker Compose viena komanda.** III etapas reikalauja konteinerizuoto paleidimo ir aplinkos kintamųjų.
- **Našumo atributas -> tas pats atributas ir automatinis testas.** I etapo pasirinkimas pasiteisino; kriterijus išlaikytas nepakeistas.

## AI panaudojimas

Naudotas ChatGPT kaip pagalbinė priemonė projektuojant III etapo struktūrą, aiškinantis Spring Boot/Docker integraciją, rengiant testų pradines versijas ir dokumentaciją.

AI pasiūlymai nebuvo laikomi galutiniu rezultatu. Jie buvo derinami su III etapo reikalavimais, pritaikyti esamai II etapo projekto struktūrai ir tikrinami per kodo peržiūrą bei automatinių testų scenarijus. Pirmas pasiūlytas kliento nustatymas `vipPriorityEnabled` buvo atmestas, nes per daug keitė II etape jau įgyvendintą VIP logiką. Jis pakeistas į `maxActiveCallsPerOperator`, kuris tiesiogiai išplečia ankstesnę aktyvaus skambučio taisyklę.

Nebuvo pridėta AI pagrįsta sistemos funkcija - skambučio parinkimas išliko deterministinis.

## Papildomų balų įrodymai

Papildomos mobiliosios aplikacijos, diegimo debesyje ar AI pagrįstos pagrindinės funkcijos šiame variante neįgyvendintos. Pagrindinis tikslas - pilnai padengti 5 bazinius III etapo balus.
