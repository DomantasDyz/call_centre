# Call Centre - III dalies galutinė sistema

Šiame projekte įgyvendinau kelioms organizacijoms skirtą skambučių centro sistemą. II etapo skambučių parinkimo logika išliko, o III etape pridėjau REST API, prisijungimą, roles, organizacijų duomenų izoliaciją, organizacijos aktyvių skambučių limito nustatymą ir Docker paleidimą.

## Naudotos technologijos

- Java 21
- Spring Boot REST API
- Gradle
- JUnit 5
- SQLite
- SQLite JDBC
- Docker / Docker Compose

## Pagrindinė architektūra

```text
Naudotojas / curl / Postman
        |
        v
REST API (Controller)
        |
        +--> AuthService -> UserRepository -> SQLite
        |
        +--> OrganizationSettingsRepository -> SQLite
        |
        v
CallQueueService
        |
        v
CallRepository
        |
        v
SQLiteCallRepository -> SQLite
```

`CallQueueService` išlieka pagrindinis verslo logikos modulis. Jis nežino, ar duomenys saugomi SQLite ar atmintyje, nes priklauso nuo `CallRepository` sąsajos.

## Kaip susijungia II ir III etapai

II etape buvo taisyklė: operatorius vienu metu gali turėti tik vieną `ACTIVE` skambutį. III etape ši taisyklė išplėsta į organizacijos konfigūraciją `maxActiveCallsPerOperator`.

- Senas CLI visada naudoja limitą `1`, todėl II etapo elgesys ir seni testai lieka tokie patys.
- REST API prieš kviesdama `takeNextCall()` nuskaito prisijungusios organizacijos limitą iš DB.
- Pvz. ADMIN pakeitus Vilniaus limitą į `2`, Vilniaus operatorius gali turėti du aktyvius skambučius, o Kauno organizacijos limitas lieka `1`.
- VIP taisyklė nebuvo pakeista: VIP skambutis visada turi prioritetą prieš paprastą, o tarp vienodo prioriteto pasirenkamas seniausias.

## Organizacijos

Naudojamos dvi demonstracinės organizacijos:

- `1 - Vilnius Call Centre`
- `2 - Kaunas Call Centre`

Kiekvienas `Call` turi `organizationId`. SQL užklausos filtruoja pagal:

```sql
WHERE organization_id = ? AND operator_id = ?
```

Todėl vienos organizacijos vartotojas negali perskaityti ar pakeisti kitos organizacijos skambučių.

## Prisijungimas ir rolės

Demonstraciniai vartotojai:

| Vartotojas | Slaptažodis | Organizacija | Operatorius | Rolė |
|---|---|---:|---|---|
| `domantas` | `admin123` | 1 | Domantas | ADMIN |
| `jonas` | `operator123` | 1 | Jonas | OPERATOR |
| `ernest` | `admin123` | 2 | Ernest | ADMIN |

Naudojamas HTTP Basic Auth. Tai paprastas kursinio darbo demonstracinis autentifikavimo sprendimas, ne produkcinė slaptažodžių saugojimo schema.

Rolės skirtumas:

- `ADMIN` gali keisti savo organizacijos `maxActiveCallsPerOperator` nustatymą.
- `OPERATOR` negali keisti organizacijos nustatymų ir gauna `403 Forbidden`.
- VIP keitimas per API leidžiamas ir ADMIN, ir OPERATOR, kaip ir II etapo CLI - taip išlaikomas ankstesnės funkcijos elgesys.

## Organizacijos nustatymas

Kiekviena organizacija turi:

```text
maxActiveCallsPerOperator
```

Pradinė reikšmė abiem organizacijoms yra `1`, t. y. elgesys sutampa su II etapo taisykle.

Leidžiamos reikšmės: nuo `1` iki `5`.

Pavyzdys:

```text
Vilnius: maxActiveCallsPerOperator = 2
Kaunas:  maxActiveCallsPerOperator = 1
```

Tada Vilniaus operatorius gali pasiimti du aktyvius skambučius, o Kauno operatoriaus antras `POST /api/calls/next` atmetamas. Nustatymas tiesiogiai veikia `CallQueueService.takeNextCall()`.

## API

Pagrindiniai endpointai:

```text
GET  /api/me
GET  /api/calls
POST /api/calls
POST /api/calls/next
POST /api/calls/active/complete
PUT  /api/calls/{id}/vip
GET  /api/settings
PUT  /api/settings
```

API yra stateless: kiekviena užklausa atsiunčia Basic Auth antraštę, iš jos serveris iš naujo nustato vartotoją, jo organizaciją ir rolę. Ankstesnės užklausos vartotojo būsena nelaikoma globaliame Java kintamajame.

## Paleidimas su Docker

### Reikia

- Docker Engine
- Docker Compose v2

Windows sistemoje paprasčiausias variantas yra Docker Desktop. Linux / Raspberry Pi pakanka Docker Engine ir Compose plugin.

Sistema paleidžiama viena komanda projekto kataloge:

```bash
docker compose up --build
```

API pasiekiama:

```text
http://localhost:8080
```

Portą galima pakeisti per aplinkos kintamąjį `APP_PORT`. Docker konteineryje DB kelias perduodamas per `APP_DATABASE_PATH`.

Jei norima ištrinti demonstracinę DB ir pradėti nuo švarios būsenos:

```bash
docker compose down -v
```

## Greitas demonstravimas

Windows PowerShell rekomenduojama naudoti `curl.exe`. Raspberry Pi/Linux naudokite `curl`.

### 1. Prisijungęs vartotojas

```bash
curl -u domantas:admin123 http://localhost:8080/api/me
```

### 2. Vilniaus operatoriaus skambučiai

```bash
curl -u domantas:admin123 http://localhost:8080/api/calls
```

### 3. Klientų / organizacijų izoliacija

Kauno organizacijos demonstraciniai skambučių ID yra `50` ir `51`. Prisijungus kaip Vilniaus vartotojas bandoma pakeisti Kauno įrašą:

```bash
curl -u domantas:admin123 -X PUT http://localhost:8080/api/calls/50/vip \
  -H "Content-Type: application/json" -d '{"vip":true}'
```

Laukiamas rezultatas: `404 Not Found`. Serveris neieško įrašo globaliai - jis visada prideda prisijungusio vartotojo `organizationId` ir `operatorId` filtrą.

### 4. II etapo VIP funkcija išliko

`jonas` yra OPERATOR ir gali pakeisti savo skambučio VIP reikšmę:

```bash
curl -u jonas:operator123 -X PUT http://localhost:8080/api/calls/1/vip \
  -H "Content-Type: application/json" -d '{"vip":true}'
```

Laukiamas rezultatas: `200 OK`. Tai parodo, kad III etapas nepanaikino II etapo VIP funkcijos.

### 5. Rolės patikra - organizacijos nustatymas

`jonas` yra OPERATOR, todėl organizacijos limito keisti negali:

```bash
curl -i -u jonas:operator123 -X PUT http://localhost:8080/api/settings \
  -H "Content-Type: application/json" -d '{"maxActiveCallsPerOperator":2}'
```

Laukiamas rezultatas: `403 Forbidden`.

ADMIN gali:

```bash
curl -u domantas:admin123 -X PUT http://localhost:8080/api/settings \
  -H "Content-Type: application/json" -d '{"maxActiveCallsPerOperator":2}'
```

Laukiamas rezultatas: Vilniaus nustatymas tampa `2`.

Kauno nustatymas lieka `1`:

```bash
curl -u ernest:admin123 http://localhost:8080/api/settings
```

### 6. Pagrindinio modulio + III etapo nustatymo demonstracija

Po švaraus DB paleidimo Domantas turi du laukiančius skambučius. Su pradiniu limitu `1`:

```bash
curl -u domantas:admin123 -X POST http://localhost:8080/api/calls/next
curl -i -u domantas:admin123 -X POST http://localhost:8080/api/calls/next
```

Pirmas request parenka skambutį, antras atmetamas su `409 Conflict`, nes pasiektas limitas `1`.

Tada ADMIN nustato limitą `2`:

```bash
curl -u domantas:admin123 -X PUT http://localhost:8080/api/settings \
  -H "Content-Type: application/json" -d '{"maxActiveCallsPerOperator":2}'
```

Jei prieš demonstraciją DB yra švari, galima iš naujo paleisti scenarijų. Su limitu `2` du `POST /api/calls/next` gali sėkmingai sukurti du `ACTIVE` skambučius. Trečias būtų atmetamas, jei eilėje dar būtų laukiančių skambučių.

Svarbu: skambučio parinkimo prioritetas nesikeičia - VIP visada parenkamas prieš paprastą, kaip II etape.

## Testai

Visi testai:

```bash
./gradlew test
```

Windows:

```powershell
.\gradlew.bat test
```

Svarbiausi III etapo testai:

- `OrganizationActiveCallLimitTest` - organizacijos aktyvių skambučių limito poveikis, II etapo limito `1` išlaikymas ir organizacijų izoliacija.
- `SaasApiTest` - prisijungimas, `401`, kitos organizacijos įrašo blokavimas, OPERATOR `403` keičiant organizacijos nustatymą ir ADMIN nustatymo izoliacija.
- `CallQueuePerformanceTest` - I etape pasirinktas našumo kriterijus.

II etapo `CallQueueServiceTest` paliktas projekte ir tikrina seną VIP, FIFO, klaidų ir vieno aktyvaus skambučio elgesį.

## Kokybės atributas - našumas

I etape pasirinktas atributas: **našumas (greitaveika)**.

Sėkmės kriterijus:

- sugeneruojama 1 000 laukiančių skambučių;
- atliekama 100 parinkimo operacijų;
- 95 % parinkimo operacijų turi būti greitesnės nei 200 ms.

Pakartojamas testas:

```bash
./gradlew test --tests lt.callcentre.service.CallQueuePerformanceTest
```

Testas išveda 95 procentilio trukmę ir nepraeina, jei ji yra 200 ms arba daugiau.

Kuriant III dalį analogiškas matavimas Java 21 aplinkoje parodė apie `0.484 ms` 95 procentiliui. Galutiniam atsiskaitymui rekomenduojama paleisti testą savo Raspberry Pi / kompiuteryje ir parodyti jo faktinę išvestį.

## Senas CLI

II etapo `Main.java` paliktas projekte. CLI naudoja `takeNextCall(operatorId)`, kuris išlaiko II etapo limitą `1` ir seną VIP prioritetą. III etapo SaaS funkcijos demonstruojamos per REST API.

## Architektūros dokumentas

III etapo architektūros dokumentas yra:

```text
docs/III_ARCHITEKTUROS_DOKUMENTAS.pdf
```

Tekstinė versija:

```text
docs/III_ARCHITEKTUROS_DOKUMENTAS.md
```
