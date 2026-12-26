# Watcher

Android aplikacija za Huawei Watch GT 3 Pro s lokalnim filtriranjem obavijesti. Izvedena iz [Gadgetbridgea](https://codeberg.org/Freeyourgadget/Gadgetbridge) 2026.11.1. Neslužbeno razvojno izdanje, bez potvrde na fizičkom satu.

## Prvo povezivanje

1. Zaustavi drugu aplikaciju koja upravlja satom. Ne vraćaj sat na tvorničke postavke.
2. U kartici **Sat** odaberi **Uređaji i povezivanje**. Dopusti pristup uređajima u blizini i potvrdi uparivanje na satu.
3. Kada se prikaže veza, odaberi jedan od četiri brojčanika i potvrdi prijenos. Kompatibilnost ovisi o firmwareu.
4. U **Porukama** odaberi izvore. Uključi pristup obavijestima samo ako prihvaćaš opseg te dozvole.
5. U **Postavkama** možeš omogućiti signal poziva, prijenos odabranih kontakata i rad u pozadini. Automatski pokušaji povezivanja nisu jamstvo neprekinute veze.

## Privatnost

Android može dostaviti pune obavijesti svih aplikacija. Watcher prije obrade izdvaja naslov samo za odabrane izvore iz ograničenog popisa. Zadano nema odabranih izvora. Naslov može uključivati privatni sadržaj. Filtar odbacuje četiri uzastopne znamenke, ali ne može pouzdano prepoznati sve tajne. SMS i RCS koriste obavijesti Google poruka. Aplikacija ne traži izravan pristup internetu, SMS bazi ni zapisniku poziva. Android i Play Protect mogu ograničiti instalaciju ili pristup osjetljivim dozvolama. Nemoj isključivati zaštitu.

## Izgradnja

JDK 21, Android SDK Platform 37.0 i Build Tools 37.0.0. Izvorni kod Gadgetbridgea pohranjen je u dijelovima u mapi vendor dok se ne uveze cijelo stablo. Skripta provjerava SHA-256 i raspakirava samo datoteke koje nedostaju. Postavi ANDROID_HOME i JAVA_HOME. Na Linuxu uz Bash, Python 3 i standardne Unix alate jedna naredba pokreće provjere, gradi testni APK i provjerava potpis i dozvole. GitHub Actions nije potreban.

```sh
bash watcher.sh debug
```

Rezultat je `build/watcher/Watcher-debug.apk`. Za lokalni potpis upotrijebi `bash watcher.sh release` s varijablama WATCHER_KEYSTORE (putanja do privatnog spremnika), WATCHER_STORE_PASSWORD, WATCHER_KEY_PASSWORD i WATCHER_ALIAS. Ne spremaj tajne u Git.

## GitHub Releases

Kad je repozitorij javan, prelazak na javnu vidljivost, promjena koda na grani master ili ručno pokretanje Watcher Android pokreću izgradnju i objavu [testnog izdanja](https://github.com/ASxCRO/watcher/releases). Zahtjevi za spajanje samo provjeravaju i grade kod. Izmjene isključivo u Markdownu ne pokreću izgradnju na push. Automatizacija pretpostavlja da GitHub dopušta Actions i upis izdanja.

Bez tajni se za svako testno izdanje stvara zaseban jednokratni ključ. Android ne dopušta nadogradnju između različitih potpisa. Uklanjanjem stare instalacije gube se lokalni podaci. Za redovite nadogradnje postavi trajni ključ prije prve instalacije.

Za trajni potpis postavi WATCHER_KEYSTORE_BASE64, WATCHER_STORE_PASSWORD, WATCHER_ALIAS i WATCHER_KEY_PASSWORD u tajne repozitorija ili okruženja release. Spremnik ključa čuvaj i u sigurnosnoj kopiji izvan Gita. Oznaka v1.0.0 pokreće stabilnu objavu samo uz trajni potpis i odgovarajući versionName. Za iduća izdanja povećaj versionCode i versionName. F-Droid odlučuje zasebno o uvrštenju.

Izvorište je arhiva F-Droida nodomain.freeyourgadget.gadgetbridge_257_src.tar.gz, SHA-256 cecf87d6d20c1f557b54e6fc09bb8cadfa3b773ce8c923ba6dd2e45fdb86925c. Zadržane su licence i autorska prava izvornika. Pogledaj [izvornu dokumentaciju](UPSTREAM.md), [licencu](LICENSE), [autore](CONTRIBUTORS.rst) i [licence grafike](LICENSE.artwork). Izmjene aplikacije dostupne su pod AGPLv3.
