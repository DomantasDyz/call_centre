# Našumo bandymo rezultatas

I etape nustatytas kriterijus: turint 1 000 laukiančių skambučių ir atliekant 100 parinkimo operacijų, 95 % parinkimų turi būti greitesni nei 200 ms.

III etape pridėtas pakartojamas JUnit testas:

```text
src/test/java/lt/callcentre/service/CallQueuePerformanceTest.java
```

Pakartojimo komanda:

```bash
./gradlew test --tests lt.callcentre.service.CallQueuePerformanceTest
```

Kuriant III dalį analogiškas matavimas su tuo pačiu `CallQueueService` algoritmu Java 21 aplinkoje parodė:

```text
95 procentilis: 0.484 ms
maksimali išmatuota trukmė: 0.866 ms
```

Išvada: 0.484 ms < 200 ms, todėl I etape nustatytas našumo sėkmės kriterijus pasiektas. Galutiniame gynime JUnit testą reikia paleisti dar kartą demonstravimo kompiuteryje ir parodyti faktinę jo išvestį.
