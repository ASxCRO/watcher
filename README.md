# Watcher

Android aplikacija za Huawei Watch GT 3 Pro s lokalnim filtriranjem obavijesti. Izvedena iz [Gadgetbridgea](https://codeberg.org/Freeyourgadget/Gadgetbridge) 2026.11.1. Neslužbeno razvojno izdanje, bez potvrde na fizičkom satu.

## Vlastiti katalog za F-Droid

Tek nakon uspješne prve stabilne objave dostupni su [adresa s otiskom](https://raw.githubusercontent.com/ASxCRO/watcher/fdroid/address.txt) i [QR kod](https://raw.githubusercontent.com/ASxCRO/watcher/fdroid/qr.png). U postavkama F-Droida dodaj repozitorij punom adresom i provjeri otisak iz lokalne skripte. Katalog vodi vlasnik Watchera. Službeni F-Droid ne provjerava ova izdanja.

Za svaku stabilnu oznaku oblika v1.2.3 automatizacija provjerava potpis APK-a i objavljuje posljednju verziju na grani fdroid. Ako je izdanje već objavljeno, a izrada kataloga nije uspjela, pokreni Watcher F-Droid s istom oznakom izdanja. Testno pokretanje na izmjenu workflowa ne objavljuje katalog.

## Prvo povezivanje

1. Zaustavi drugu aplikaciju koja upravlja satom. Ne vraćaj sat na tvorničke postavke.
2. U kartici **Sat** odaberi **Uređaji i povezivanje**. Dopusti pristup uređajima u blizini i potvrdi uparivanje na satu.
3. Kada se prikaže veza, odaberi jedan od četiri brojčanika i potvrdi prijenos. Kompatibilnost ovisi o firmwareu.
4. U **Porukama** odaberi izvore. Uključi pristup obavijestima samo ako prihvaćaš opseg te dozvole.
5. U **Postavkama** možeš omogućiti signal poziva, prijenos odabranih kontakata i rad u pozadini. Automatski pokušaji povezivanja nisu jamstvo neprekinute veze.

## Privatnost

Android može dostaviti pune obavijesti svih aplikacija. Watcher prije obrade izdvaja naslov samo za odabrane izvore iz ograničenog popisa. Zadano nema odabranih izvora. Naslov može uključivati privatni sadržaj. Filtar odbacuje četiri uzastopne znamenke, ali ne može pouzdano prepoznati sve tajne. SMS i RCS koriste obavijesti Google poruka. Aplikacija ne traži izravan pristup internetu, SMS bazi ni zapisniku poziva. Android i Play Protect mogu ograničiti instalaciju ili pristup osjetljivim dozvolama. Nemoj isključivati zaštitu.

## Izgradnja

JDK 21, Android SDK Platform 37.0 i Build Tools 37.0.0. Izvori Gadgetbridgea sada su izravno u repozitoriju. Postavi ANDROID_HOME i JAVA_HOME. Na Linuxu uz Bash, Python 3 i standardne Unix alate jedna naredba pokreće provjere, gradi testni APK i provjerava potpis i dozvole. GitHub Actions nije potreban.

```sh
bash watcher.sh debug
```

Rezultat je `build/watcher/Watcher-debug.apk`. Za lokalni potpis upotrijebi `bash watcher.sh release` s varijablama WATCHER_KEYSTORE (putanja do privatnog spremnika), WATCHER_STORE_PASSWORD, WATCHER_KEY_PASSWORD i WATCHER_ALIAS. Ne spremaj tajne u Git.

## GitHub Releases

Kad je repozitorij javan, prelazak na javnu vidljivost, promjena koda na grani master ili ručno pokretanje Watcher Android pokreću izgradnju i objavu [testnog izdanja](https://github.com/ASxCRO/watcher/releases). Zahtjevi za spajanje samo provjeravaju i grade kod. Izmjene isključivo u Markdownu ne pokreću izgradnju na push. Automatizacija pretpostavlja da GitHub dopušta Actions i upis izdanja.

Bez tajni se za svako testno izdanje stvara zaseban jednokratni ključ. Android ne dopušta nadogradnju između različitih potpisa. Uklanjanjem stare instalacije gube se lokalni podaci. Za redovite nadogradnje postavi trajni ključ prije prve instalacije.

### Prvi trajni potpis s mobitela

Samo za prvi put bez postojećih ključeva. Vlasnik može izraditi kratkotrajni fine-grained token ograničen na ASxCRO/watcher s pravom Environments (Read and write) i spremiti ga kao WATCHER_SETUP_TOKEN u Settings → Environments → release → Environment secrets. Na grani master ručno pokreni [Watcher - aktivacija](https://github.com/ASxCRO/watcher/actions/workflows/bootstrap.yml). Nakon izvršavanja opozovi token u GitHub postavkama čak i ako postupak ne uspije. Ako je ostao u okruženju, ukloni samo WATCHER_SETUP_TOKEN.

Ovaj način nema neovisnu sigurnosnu kopiju. Gubitak tajni može onemogućiti buduće nadogradnje. Ako postavljanje djelomično uspije, provjeri korak koji je stao prije bilo kakve izmjene. Za izdavanje s već postavljenim ključevima koristi Watcher Android.

### Alternativa s lokalnom sigurnosnom kopijom

Vlasnik projekta na Linuxu treba JDK 21, OpenSSL, Git i GitHub CLI s pravom upravljanja tajnama okruženja release i pokretanja workflowa. U vlastitoj provjerenoj kopiji repozitorija pokreni:

```bash
gh auth status
bash tools/setup-watcher-signing.sh
```

Skripta stvara dva spremnika u `~/.local/share/watcher-signing/` pod imenima `watcher-release.p12` i `watcher-index.p12`. Sačuvaj šifriranu kopiju i lozinku odvojeno prije potvrde. Ne šalji ključ ni lozinku u razgovor, prijave problema ili Git. Skripta učitava šest tajni i dva javna otiska u okruženje release i pokreće izdanje v1.0.0. Prije objave uspoređuje se SHA-256 certifikata u APK-u s lokalnim otiskom. Ako je izdanje prekinuto nakon spremanja tajni, ponovi pokretanje Watcher Android iz kartice Actions s opcijom publish_first_release i javnim otiskom certifikata bez dvotočaka. Zaštiti granu master i ograniči pristup okruženju release na pouzdane grane i oznake. Za iduća izdanja povećaj versionCode i versionName. F-Droid odlučuje zasebno o uvrštenju.

Izvorište je arhiva F-Droida nodomain.freeyourgadget.gadgetbridge_257_src.tar.gz, SHA-256 cecf87d6d20c1f557b54e6fc09bb8cadfa3b773ce8c923ba6dd2e45fdb86925c. Zadržane su licence i autorska prava izvornika. Pogledaj [izvornu dokumentaciju](UPSTREAM.md), [licencu](LICENSE), [autore](CONTRIBUTORS.rst) i [licence grafike](LICENSE.artwork). Izmjene aplikacije dostupne su pod AGPLv3.
