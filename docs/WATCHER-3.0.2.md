# Watcher 3.0.2 · provjera izdanja

Izvor je [5265d579](https://github.com/ASxCRO/watcher/commit/5265d579e979170184a49267d8b281d5049ae6b6). Za raniju arhitekturu, licencu i slijed stanja vidi [Watcher 3](WATCHER-3.md). Za instalaciju i test koristi samo verziju čiji su build i potpis prošli. Hardver GT 3 Pro Titanium 46 mm i Edge 50 Neo nije bio dostupan za fizičku provjeru.

## Pregled repozitorija

[Inventar s datotekama za pregled](https://github.com/ASxCRO/watcher/actions/runs/52120151476) obuhvaća 10 152 datoteke. Uz aplikaciju postoje FitCodeGenerator, GBDaoGenerator, GBProtobufGenerator i KaitaiAuxGenerator. Izgradnja vraća izvorne datoteke skriptom restore-source.sh. Pregled uključuje ciljano čitanje glavnih putova u aplikaciji, povijest promjena, konfiguraciju izgradnje, dozvole, pregled resursa i pretragu oznaka. Nije ručno pregledana svaka linija svih upravljačkih programa.

* Pretraga Java, Kotlin, Python i XML izvora našla je 2 595 redaka s oznakama koje uključuju TODO, FIXME, mock i placeholder. Od toga su 293 u Huawei putanjama i nijedan u paketu io/github/asxcro. Rezultati uključuju tekstove i testove. To nije broj potvrđenih grešaka.
* Devet naziva slikovnih resursa nije imalo izravnu referencu u pretraženim izvorima. Prije uklanjanja treba provjeriti dinamičke reference i varijante izgradnje.
* WatchPort.Bridge delegira radnje DeviceServiceu. DeviceCommunicationService ostaje vlasnik prijenosa s foreground tipom connectedDevice. HuaweiSupportProvider i dalje obavlja pregovaranje, autentikaciju i protokol. LinkEngine vodi pokušaje za adresu i vremenske rokove, a ne sve GATT pozive. LinkGuard je odgodiva provjera svakih 15 minuta uz uvjete, a ne jamstvo brzog oporavka. Ova iteracija ne mijenja autentikaciju, Bluetooth ni dozvole.
* Home i dalje koristi Android Views. Baza dolazi preko GBApplication.acquireDbReadOnly i sample providera odabranog uređaja. Ostaju ovisnosti o ekranu instalacije FileInstallerActivity, pregledima treninga, kartama Mapsforge i naprednim postavkama. Nema novog SDK-a ni mrežnih izvora.
* Tehnički dug uključuje veličinu klase Home, red čekanja zajedničkog izvršitelja za upite i učitavanje slika te potrebu za testiranjem životnog ciklusa pri rotaciji telefona, velikim datotekama i gubitku dozvola. Provjera curenja memorije nije provedena.

## Podaci i sučelje

Na početnom zaslonu prioritet su stanje veze i radnja za odabrani sat. Datum i baterija ostaju iznad modela. U Brojčanicima se prvo odabire dizajn, zatim prijenos gotovog paketa ili odvojeni nacrt. U Uvidima se otvara lokalni zapis. Zadržane su četiri kartice i postavke u zaglavlju zbog postojećih radnji i navigacije.

* Twin koristi vlastite poligone, ortografsku projekciju, sortiranje prema dubini i sjenčanje ploha. Prednja ploha se osvježava odvojeno od geometrije. Povlačenje zakreće sat, dva prsta mijenjaju povećanje, dvostruki dodir vraća početni položaj. To je aproksimacija, bez CAD modela, Filamenta, PBR-a, HDR-a i mjerenja vremena iscrtavanja. Pregled predstavlja izabrani brojčanik, bez potvrde aktivnog brojčanika na uređaju.
* DaySeries zbraja nenegativne korake od lokalne ponoći do trenutka čitanja za odabrani uređaj. Nedostupna vrijednost razlikuje se od nule. Za puls vrijede uzorci 1–254 s vremenom mjerenja. Pregled skriva uzorak nakon 300 s, graf prekida liniju nakon 300 s i prikazuje najbliži izmjereni uzorak. Min i max se odnose na dostupne uzorke dana. Oznaka vremena uzorka nije vrijeme sinkronizacije. Vrijednosti prije sinkronizacije mogu biti nepotpune.
* Zadržana je sistemska tipografija uz tabularne znamenke za sažetak i prilagodbu teme. [Izvor ikona](design/watcher.svg) je list od 30 vektora u mreži 24 × 24. APK zasad iscrtava ikone klasom Glyph.
* Uređivač podržava jedan lokalni nacrt, do 32 sloja, 60 promjena za poništavanje u otvorenom uređivaču, tekstualne elemente, pomicanje, središnje poravnanje, boje, pisma, rotaciju, zaključavanje, dupliciranje, 3D pregled i JSON izvoz. Ogledni puls, koraci i baterija postoje samo u simulaciji. Crveni okvir upozorava na mogući izlazak iz kruga. Nema izvoza vlastitog HWT-a, uvoza SVG-a ili PNG-a, grupiranja ni odvojenog uređivanja AOD-a.

## HWT i granice provjere

Četiri ulazna predloška ostaju nepromijenjena radi regresijskog testa. APK sadrži 24 generirana paketa. HuaweiWatchfaceManager mapira HWHD09 na 466 × 466. Identifikatori izvora 0, 2 i 9 te spremnici 10, 11 i 17 odgovaraju [referentnim opažanjima](https://github.com/dzulfikar08/joyofit/blob/5f819a1ee198d77c28980e7c1001357bf49dbf0d/packages/hwt/src/valuetypes.ts). [V2 struktura](https://github.com/dzulfikar08/joyofit/blob/5f819a1ee198d77c28980e7c1001357bf49dbf0d/packages/hwt/src/schema-v2.ts) opisuje polja Element 8, Container 6 i Container 8. Nije preuzet tuđi brojčanik. To je eksperimentalna primjena opaženog formata. Ne postoji potvrda da baš ovaj firmware traži spremnike ili da su oni riješili problem.

Binarni dekoder u watcher-tests/hwt.py radi neovisno o funkciji layout. Provjerava oznake podataka, položaje, zadane resurse i brojeve znamenki. Ostale provjere uključuju sažetke, metapodatke, dimenzije, odabrane tipove, prozirne maske, međusobno preklapanje digitalnih polja i rub kruga. Nisu provjerene sve kombinacije kazaljki s ukrasima i tiskanim natpisima. Test 12/24 provjerava dostupnost znamenki, a ne automatsku promjenu formata na satu. Kalorije i udaljenost nisu označene kao podržani izvori u generiranim paketima. Sličice nemaju lažne zdravstvene vrijednosti.

## GPS

Uvidi → Otvori rutu. Izvor se samo čita, bez trajne kopije u aplikaciji. Uvoz prihvaća GPX/TCX u UTF-8 do 12 MiB i 100 000 točaka. DTD i deklaracije entiteta su zabranjene. Trag i grafikon dijele indeks uzorka. Vremenska reprodukcija zahtijeva strogo rastuće potpune vremenske oznake. Inače se pregledava po točkama. Brzine su 1×, 2×, 5× i 10×. Kružnica označava početak, kvadrat kraj. Radi se o lokalnoj projekciji bez podloge. Nema procjene visine iz karte.

Udaljenost je zbroj hipotenuza lokalnih pomaka. Jedan stupanj širine vrijedi približno 111 195 m, a razlika dužine svodi se na ±180° i množi kosinusom srednje širine. Brzina je 3,6 puta segment u metrima podijeljen sekundama. Promjena segmenta, nevaljana lokacija, razmak preko 120 s, nepozitivan interval, brzina preko 55 m/s ili pomak preko kilometra bez vremena prekidaju zbrajanje. Uspon i spust su zbrojevi pozitivnih i apsolutnih negativnih visinskih razlika susjednih valjanih uzoraka. Šum može uvećati uspon. Izolirani skok i dalje može proširiti kadar. Ovo nije geodetski izračun, 3D teren, satelitska karta, FIT uvoz ili zamjena za sportski dnevnik.

## Ponovljiva provjera

Slijedi postupak iz WATCHER-3.md s oznakom v3.0.2 te dodaj `/tmp/watcher-studio/bin/python watcher-tests/hwt.py` nakon layouts.py. Testovi DayTest i RouteTest izvode se unutar check.sh. Izgradnja zahtijeva pregled dozvola završnog APK-a, provjeru potpisa, čisto pokretanje i ponovno pokretanje na API-ju 36. AGPLv3 i postojeće obveze ostaju na snazi. Nove klase ne dodaju biblioteke trećih strana.

## Provjera na stvarnom satu

1. Ažuriraj preko prethodne verzije bez brisanja podataka. Provjeri je li ostao odabran isti sat.
2. U Brojčanicima odaberi Digital → Terminal (W312). Prenesi paket uz potvrdu u instalacijskom ekranu. Zabilježi verziju firmwarea i rezultat prijenosa odvojeno od prikaza.
3. Na satu usporedi bateriju s izbornikom sustava, puls nakon završenog mjerenja i korake prije i nakon hodanja. Ponovi nakon promjene minute. Usporedi s tvorničkim brojčanikom. Ne koristi prikaz na telefonu kao dokaz.
4. Provjeri AOD, datum na brojčaniku koji ga podržava i vraćanje izvan dometa. Zasebno izmjeri odziv i potrošnju na Motoroli. Bez ovih mjerenja nema tvrdnje o 60 FPS, dostupnosti ili vremenu oporavka.

## Izvršeni testovi i objava

* [Izgradnja i provjera](https://github.com/ASxCRO/watcher/actions/runs/52119979668) uspješno je završila. DayTest, RouteTest, politika veze, privatnost, rasporedi, 10 000 parova duplikata i provjera dozvola su prošli. Generirana su 24 paketa i odbijene 72 negativne varijante. Usporedba APK-a s arhivom HWT-a je prošla.
* Emulator API 36 vratio je Status ok za dva hladna pokretanja s vremenima 6015 i 2866 ms. Cilj od 1500 ms nije ostvaren u ovim mjerenjima.
* [Izdanje i nadogradnja](https://github.com/ASxCRO/watcher/actions/runs/52119134245) prošli su provjeru SHA-256, instalaciju, otvaranje, gestu rotacije uz provjeru promjene snimke, navigaciju i nadogradnju s 3.0.1. Test nadogradnje potvrđuje pokretanje bez stvarnih korisničkih podataka. [Snimke](https://github.com/ASxCRO/watcher/releases/download/v3.0.2/Watcher-Android16.zip)
* [Test uređivača](https://github.com/ASxCRO/watcher/actions/runs/52120100724) prošao je na 1200 × 2670. Otvoreni su slojevi, dodani su koraci, provjereni scenarij maksimuma, prikaz modela, poništavanje i ponavljanje. Provjerena je dostupnost ulaza za uvoz GPX/TCX. Učitavanje stvarne rute kroz sistemski birač, reprodukcija i izvoz JSON-a nisu obuhvaćeni testom sučelja. [Snimke uređivača](https://github.com/ASxCRO/watcher/releases/download/v3.0.2/Watcher-Studio-QA.zip)
* [Indeks vlastitog F-Droid repozitorija](https://github.com/ASxCRO/watcher/actions/runs/52121296457) za 314 navodi 81 888 413 bajtova. SHA-256 paketa je `13f221b043826eba8a441648ec97c5d51ef83c7483f7d3abab4921c839a38c03`. Potpisnik je `de0c069506a7bfd90bd4a17426b9460ff8c0937727b686a80e736f4b5c0118a2`. APK je prošao provjeru odsutnosti dozvole INTERNET. Prihvaćanje na drugim uređajima nije zajamčeno.
