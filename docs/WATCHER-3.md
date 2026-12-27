# Watcher 3.0
Your watch. Your rules.

Cilj su Huawei Watch GT 3 Pro Titanium 46 mm (466 × 466) i Motorola Edge 50 Neo s Androidom 16. Ovo je razvojno izdanje. Nijedna nova značajka nema status fizički potvrđene funkcije.

## Arhitektura i promjene

Pregled je obuhvatio inventar 10.138 praćenih datoteka, skripte izgradnje i ciljano čitanje kritičnih putova. Nije obavljen ručni pregled svih upravljačkih programa. Projekt zadržava Android Views, Javu, Kotlin, Gradle i postojeće generatore GB DAO, FIT, Kaitai i Protobuf. Nove granice su paketi i klase unutar modula app. Prijelaz na Compose, Room i Hilt ostaje otvoren.

* Home prikazuje četiri odredišta i postavke. Obavijesti su dostupne iz Automatizacija i Sustava. Prikaz veze čita nepromjenjiv rezultat provjere, bez pokretanja spajanja iz mjerača vremena koji osvježava sučelje. Home i dalje ovisi o modelu GBDevice i nekim aktivnostima.
* WatchPort.Bridge prevodi povezivanje, prekid, sinkronizaciju, traženje i podizanje zapešća na DeviceService. WatcherCore upravlja pokretanjem obnove i praćenjem preko CompanionDeviceManagera. LinkGuard je odgodiva provjera WorkManagera. Usluga DeviceCommunicationService i dalje posjeduje transport i foreground obavijest. BluetoothConnectReceiver, automatsko pokretanje i postojeći kod prvog uparivanja mogu zaobići Watcherov raspored. Nije postignuta potpuna izolacija.
* Za BLE ostaju BtLEQueue, red operacija, provjera instance GATT i zatvaranje resursa u upravljačkom programu. Prijenosni protokol ovisi o uređaju. HuaweiSupportProvider zadržava autentikaciju, dogovor mogućnosti, prijenos datoteka te red zahtjeva. Nema novog trajnog wakelocka. Nestanak iz dometa i korištenje druge aplikacije nisu pouzdano razlikovani.
* Privacy filtrira osobni profil prije NotificationListenera. Rules obrađuje poznate obrasce u memoriji, raspored koji prelazi ponoć, prednost utišavanja nad prioritetom i zaštitom te ograničenu mapu otisaka za duplikate. Pravila vrijede za obavijesti, ne za glasovne pozive. Isključivanje zaštite i puni sadržaj mogu otkriti privatne podatke. Filtri ne pokrivaju sve banke, jezike, slike ni nestandardne poruke. Nova mjerenja čuvaju brojeve događaja, vremena, stanja i bateriju. Otisci su samo u memoriji. Sve naslijeđene zapise i predmemorije protokola još treba pregledati prije tvrdnje o potpunoj redakciji.
* Health računa udio povezanih intervala samo kad razmak susjednih uzoraka ne prelazi 15 min. Nepokriveno vrijeme ne ulazi u nazivnik. Prosjek i najdulji prekid uključuju samo završene i neprekinuto praćene oporavke. Zbroj padova u postotnim bodovima nije prognoza. Brojač predanih obavijesti označava predaju usluzi, ne potvrdu sata. Brojevi zaštićenih i blokiranih događaja nisu međusobno isključivi. Dan za obavijesti je UTC. Do 4096 uzoraka po adresi, prikaz 90 dana ne jamči 90 dana pokrivenosti.
* tools/layouts.py stvara HWT XML, binarne slojeve i preglede. Dio kompozicija razvijen je iz izdanja 2.2. Simulator čita samo ugrađene pakete. Vrijeme i datum dolaze s telefona, baterija sa sata kad je dostupna. Crtica označava nedostupno mjerenje. Sličice galerije su ilustracije. Aktivni brojčanik na satu nije automatski utvrđen. Sekunde u simulaciji ne mijenjaju paket. Uvoz i potvrda prijenosa ostaju u FileInstallerActivity, uklanjanje u AppManagerActivity.
* Otvoreni rizici uključuju utrke pri prijelazu između CDM-a i izvornog automatskog povezivanja, već pokrenute poslove renderiranja nakon promjene zaslona te neobavljeno profiliranje memorije. Izvorni StudioLibrary i tools/studio.py nisu u putu nove galerije. Postojeća baza nije migrirana.

## LinkEngine

Stanja su izvedena iz dostupnih događaja. Disabled znači isključenu politiku, PermissionRequired nedostatak dopuštenja, BluetoothOff isključen adapter. Disconnected, Discovering i Recovering pokrivaju odspojen i čekajući uređaj. Connecting ima prag 35 s, Authenticating 60 s, NegotiatingCapabilities 45 s. Connected zahtijeva inicijalizaciju. Suspended označava zauzet uređaj, Error potrebu za potvrdom. Synchronizing i Degraded ostaju rezervirani dok nema pouzdanih događaja. Rokovi se procjenjuju prilikom provjere, nisu alarmi točni u sekundu.

Sinkronizirani ulaz po adresi koristi monotono vrijeme, najviše tri zahtjeva unutar jedne sesije od 90 s, s odgodama od 15 i 30 s uvećanim za 0–1,8 s. Pozadinski raspored može produžiti stvarni razmak. Generacije su testirane u jezgri, nisu spojene na svaki naslijeđeni callback. Ručni prekid uklanja adresu s popisa obnove. Prisutan sat može pokrenuti raniju obnovu. Nakon pada vrijedi i postojeća zaštita od petlje ponovnog pokretanja. Namjerno prisilno zaustavljanje u Androidu zahtijeva ponovno otvaranje.

## Matrica

| Funkcija | Stanje | Granica provjere |
|---|---|---|
| Odluka o ponavljanju, istek, serijalizacija u LinkEngineu | Implementirano i automatizirano testirano | Java, virtualno vrijeme |
| Financijski uzorci, kodovi, dvostruke obavijesti, ponoć i prioritet | Implementirano i automatizirano testirano | Java, odabrani slučajevi |
| 24 HWT paketa i usporedba s APK-om | Implementirano i automatizirano testirano | Struktura, bez potvrde firmwarea |
| CDM, boot, povratak u domet i foreground servis | Implementirano, potrebna fizička provjera | Android i sat |
| Paljenje podizanjem zapešća | Eksperimentalno | Samo uz supportsActivateOnLift, naredba nije potvrda stanja |
| Pronađi sat, alarmi, kontakti, pozivi i poruke | Implementirano, potrebna fizička provjera | Ovise o upravljačkom programu i dozvolama |
| Sinkronizacija aktivnosti, trening, lokalne karte, puls i spavanje | Implementirano, potrebna fizička provjera | Dostupni izvori, bez medicinskih zaključaka |
| HWT prijenos, uklanjanje i stvarni AOD | Eksperimentalno | Provjeriti na satu |
| Četiri pravila, opcije aplikacija, statistika, teme i geste | Implementirano, potrebna fizička provjera | Ograničeni izbor okidača |
| Vrijeme, DND, glazba, vibracije i SpO₂ | Eksperimentalno | Samo postojeće opcije koje upravljački program izloži |
| Automatska zamjena brojčanika bez potvrde, proizvoljne vibracije | Nepodržano u ovom izdanju | Nisu ponuđene kao radnje |
| Samostalno prvo uparivanje, potpuna zamjena GB zaslona, GATT vlasnik za sve putove | Neimplementirano | Ostaje postojeća jezgra |
| Potpuni HWT uređivač, undo i redo, izvoz izmijenjenih predložaka | Neimplementirano | Podržano je uređivanje simulacije sekundi |
| Wi-Fi, kalendar, aktivnost, automatske promjene uređaja, proizvoljan uređivač pravila, povijest izvršenja | Neimplementirano | Postoje samo lokalni profili obavijesti |
| RSSI, utvrđivanje druge aplikacije, prognoza baterije, memorija sata, analitika po aplikacijama i brojčanicima | Neimplementirano | Nedovoljno potvrđenih podataka |
| Migracija tajni u Keystore, šifrirana kopija i potpuni povrat postavki | Neimplementirano | Android backup je isključen. Izvoz tajni nije dodan |

## Ponovljiva izgradnja

Koristi zasebnu radnu kopiju jer se četiri predloška nakon generiranja izostavljaju iz APK-a. Potrebni su Linux, Git, Bash, JDK 21, SDK 37.0, Build Tools 37.0.0, Python 3, Lato i DejaVu Serif. Za prvo preuzimanje ovisnosti treba mreža, aplikacija nema INTERNET dopuštenje.

```bash
git clone --branch v3.0.1 https://github.com/ASxCRO/watcher.git
cd watcher
bash watcher-tests/restore-source.sh
bash watcher-tests/check.sh
python3 -m venv /tmp/watcher-studio
/tmp/watcher-studio/bin/pip install Pillow==11.3.0
/tmp/watcher-studio/bin/python tools/layouts.py
mkdir -p /tmp/watcher-templates
mv app/src/main/assets/{DigitalPro,SportGT,TacticalOLED,TitaniumMinimal}.hwt /tmp/watcher-templates/
bash gradlew --no-daemon --max-workers=1 -Pkotlin.compiler.execution.strategy=in-process :app:assembleMainlineRelease
```

Ovaj postupak proizvodi nepotpisan APK. CI zasebno potpisuje zaštićenim ključem, provjerava certifikat, poravnanje i dopuštenja konačnog APK-a. Ne dijeliti privatne ključeve.

## Licence

Gadgetbridge i izvedeni Watcher koriste AGPLv3 prema datoteci LICENSE i zaglavljima izvora. Pri distribuciji sačuvati autorske napomene, licencu, izmjene i pristup odgovarajućem izvornom kodu, uključujući skripte izgradnje. Izvorna arhiva i SHA-256 navedeni su u README-u. Lato i DejaVu koriste se za rasterizaciju prikaza u izgradnji. Nisu ugrađeni preuzeti komercijalni HWT paketi. Ovaj inventar nije potpuni pregled svih tranzitivnih licenci.

## Fizički test

1. Ažuriraj bez uklanjanja stare verzije. Potvrdi spremljeni uređaj, kontakte, pristup obavijestima i postavke baterije. Uključi praćenje sata u Sustavu.
2. Bez drugog upravljača telefona napravi deset odlazaka iz dometa. Mjeri od povratka do stanja Povezano te zabilježi i neuspjele pokušaje. Ponovi uz zaključan ekran, Battery Saver, ponovno pokretanje i isključenje Bluetootha.
3. Provjeri ručno odspajanje, povlačenje dozvola, hladni start i istek autentikacije. Kod problema usporedi vrijeme s dnevnikom i razlogom izlaska Androida.
4. Isprobaj bezopasnu probnu poruku s izmišljenim kodom, običnu poruku, poziv spremljenog kontakta, zaključavanje i noćno pravilo. Provjeri što je vidljivo na satu.
5. Kad je ponuđeno, uključi podizanje zapešća, provjeri ga bez Huawei Healtha i ponovi s isključenim DND-om. Provjeri aktivni i AOD prikaz po jednog modela iz svake zbirke. Ne prekidaj prijenos firmwarea.
6. Tijekom 24 h zasebno mjeri poznatu dostupnost sata i vrijeme bez veze, bateriju i broj oporavaka. Za 99,9 % potrebno je manje od 86,4 s nedostupnosti u punom danu dostupnosti. Perfetto i Android Studio Profiler trebaju potvrditi hladni start, okvire i memoriju. Ni jedan od tih ciljeva još nije izmjeren na fizičkom uređaju.

## Izvještaj za 3.0.1

* [Reprodukcija na Androidu 16](https://github.com/ASxCRO/watcher/actions/runs/52113982108) potvrdila je NullPointerException pri pokretanju 3.0.0 u Home.theme(). Pristup sistemskim trakama premješten je nakon postavljanja i vezivanja korijenskog pogleda.
* [Izgradnja i testovi](https://github.com/ASxCRO/watcher/actions/runs/52115456101) prošli su provjeru pravila, logike veze i paketa te prvo i ponovljeno pokretanje probno potpisane kopije. Java testovi uključuju 1000 ciklusa modela s istekom autentikacije, 1000 različitih razmaka poziva i 10.000 parova obavijesti. Nije simuliran potpuni Bluetooth transport.
* [Test potpisanog izdanja](https://github.com/ASxCRO/watcher/actions/runs/52114370203) prošao je na čistom emulatoru Androida 16. Potvrđena je navigacija kroz sedam prikaza i snimljene su [slike](https://github.com/ASxCRO/watcher/releases/download/v3.0.1/Watcher-Android16.zip). Ispitana je i nadogradnja s 2.2.0 bez sparenog sata. Izmjereno hladno pokretanje od 3551 ms na emulatoru prelazi cilj od 1500 ms. Jedan uzorak PSS od 45.578 KiB ne isključuje curenje memorije.
* [Potpisani katalog](https://github.com/ASxCRO/watcher/actions/runs/52116445826) objavljen je s versionCode 313. Usporedba slika s referentnim pikselima, dugotrajni Doze, GATT paketi, prekinuti prijenos, promjena firmwarea, nadogradnja s aktivnim satom i fizički testovi nisu provedeni.
