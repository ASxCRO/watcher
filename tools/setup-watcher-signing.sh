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
file=watcher-release.p12
names=$(gh secret list --repo "$repo" --env release --json name --jq '.[].name')
repo_names=$(gh secret list --repo "$repo" --json name --jq '.[].name')
if grep -Eq '^WATCHER_(KEYSTORE_BASE64|STORE_PASSWORD|KEY_PASSWORD|ALIAS)$' <<< "$repo_names"; then
  echo 'Postoje tajne na razini repozitorija. Provjeri postojeći potpis prije bilo kakve izmjene.' >&2; exit 1
fi
if [[ ! -f "$file" ]] && grep -q '^WATCHER_' <<< "$names"; then
  echo 'Postoji konfiguracija za potpis. Obnovi izvorni spremnik iz sigurnosne kopije.' >&2; exit 1
fi
if grep -qx WATCHER_KEYSTORE_BASE64 <<< "$names"; then
  echo 'Ključ je već postavljen. Neću ga prepisati.' >&2; exit 1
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
echo "Javni SHA-256 certifikata: $fp"
echo "Sačuvaj šifriranu sigurnosnu kopiju datoteke $dir/$file izvan Gita."
read -r -p 'Učitaj ključ u GitHub Secrets za ASxCRO/watcher i objavi v1.0.0? [da/NE] ' consent
[[ "$consent" == da ]] || exit 1
put() { gh secret set "$1" --repo "$repo" --env release; }
printf %s watcher | put WATCHER_ALIAS
printf %s "$PW" | put WATCHER_STORE_PASSWORD
printf %s "$PW" | put WATCHER_KEY_PASSWORD
base64 < "$file" | tr -d '\n' | put WATCHER_KEYSTORE_BASE64
unset PW
echo 'Ključ je postavljen. Pokrećem provjeru potpisa na grani master.'
gh workflow run android.yml --repo "$repo" --ref master -f publish_first_release=true -f signing_fingerprint="$fp"
