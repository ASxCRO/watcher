#!/usr/bin/env bash
# Pokreni na vlastitom računalu izvan CI-ja. Nikad ne ispisuj ključ ili lozinku.
set +x
set -euo pipefail
umask 077
export GH_HOST=github.com
repo=ASxCRO/watcher
if [[ -n "${CI:-}" || ! -t 0 ]]; then echo 'Pokreni u lokalnom terminalu.' >&2; exit 1; fi
for cmd in gh keytool openssl base64; do command -v "$cmd" >/dev/null || { echo "Nedostaje $cmd" >&2; exit 1; }; done
gh auth status --hostname github.com >/dev/null
test "$(gh api user --jq .login)" = ASxCRO || { echo 'Prijavi se kao ASxCRO.' >&2; exit 1; }
dir="$HOME/.local/share/watcher-signing"
mkdir -p "$dir"
cd "$dir"
if git rev-parse --is-inside-work-tree >/dev/null 2>&1; then echo 'Mapa za ključeve ne smije biti u Gitu.' >&2; exit 1; fi
chmod 700 "$dir"
file=watcher-release.p12
index=watcher-index.p12
names=$(gh secret list --repo "$repo" --env release --json name --jq '.[].name')
repo_names=$(gh secret list --repo "$repo" --json name --jq '.[].name')
if grep -Eq '^WATCHER_(KEYSTORE_BASE64|STORE_PASSWORD|KEY_PASSWORD|ALIAS|REPO_PASSWORD|REPO_KEYSTORE)$' <<< "$repo_names"; then
  echo 'Postoje tajne na razini repozitorija. Provjeri postojeći potpis prije bilo kakve izmjene.' >&2; exit 1
fi
if [[ ! -f "$file" || ! -f "$index" ]] && grep -q '^WATCHER_' <<< "$names"; then
  echo 'Postoji konfiguracija za potpis. Obnovi izvorni spremnik iz sigurnosne kopije.' >&2; exit 1
fi
read -r -s -p 'Lozinka za lokalni spremnik (barem 16 znakova, spremi u upravitelj lozinki): ' PW
echo
[[ ${#PW} -ge 16 ]] || exit 1
export PW
trap 'unset PW' EXIT
if [[ ! -f "$file" ]]; then
  read -r -s -p 'Ponovi lozinku: ' confirm; echo
  [[ "$confirm" == "$PW" ]] || { echo 'Lozinke se razlikuju.' >&2; exit 1; }
  unset confirm
  keytool -genkeypair -keystore "$file" -storetype PKCS12 -storepass:env PW -keypass:env PW -alias watcher -keyalg RSA -keysize 4096 -validity 12000 -dname 'CN=Watcher Android'
fi
fp=$(keytool -exportcert -alias watcher -keystore "$file" -storepass:env PW | openssl dgst -sha256 -r | cut -d' ' -f1)
if [[ ! -f "$index" ]]; then
  keytool -genkeypair -keystore "$index" -storetype PKCS12 -storepass:env PW -keypass:env PW -alias watcherindex -keyalg RSA -keysize 4096 -validity 12000 -dname 'CN=Watcher Catalog'
fi
idx=$(keytool -exportcert -alias watcherindex -keystore "$index" -storepass:env PW | openssl dgst -sha256 -r | cut -d' ' -f1)
vars=$(gh variable list --repo "$repo" --env release --json name,value --jq '.[] | select(.name=="WATCHER_APK_SHA256" or .name=="WATCHER_INDEX_SHA256") | [.name,.value] | join("=")')
for pair in "WATCHER_APK_SHA256=$fp" "WATCHER_INDEX_SHA256=$idx"; do
  if grep -q "^${pair%%=*}=" <<< "$vars" || grep -q '^WATCHER_' <<< "$names"; then
    grep -Fxq "$pair" <<< "$vars" || { echo 'Provjeri postojeće certifikate.' >&2; exit 1; }
  fi
done
echo "APK SHA-256: $fp"
echo "F-Droid nakon uspješne objave: https://raw.githubusercontent.com/ASxCRO/watcher/fdroid/repo?fingerprint=${idx^^}"
echo "Sačuvaj šifriranu sigurnosnu kopiju obiju datoteka .p12 iz $dir izvan Gita."
read -r -p 'Učitaj oba ključa i lozinku u GitHub Secrets za ASxCRO/watcher i objavi v1.0.0 te katalog? [da/NE] ' consent
[[ "$consent" == da ]] || exit 1
put() { gh secret set "$1" --repo "$repo" --env release; }
gh variable set WATCHER_APK_SHA256 --repo "$repo" --env release --body "$fp"
gh variable set WATCHER_INDEX_SHA256 --repo "$repo" --env release --body "$idx"
printf %s "$PW" | put WATCHER_REPO_PASSWORD
base64 < "$index" | tr -d '\n' | put WATCHER_REPO_KEYSTORE
printf %s watcher | put WATCHER_ALIAS
printf %s "$PW" | put WATCHER_STORE_PASSWORD
printf %s "$PW" | put WATCHER_KEY_PASSWORD
base64 < "$file" | tr -d '\n' | put WATCHER_KEYSTORE_BASE64
unset PW
echo 'Ključevi su postavljeni. Pokrećem provjeru potpisa na grani master.'
gh workflow run android.yml --repo "$repo" --ref master -f publish_first_release=true -f signing_fingerprint="$fp"
