#!/usr/bin/env bash
# One-time setup: creates the signing key on YOUR computer and stores it as
# GitHub Actions secrets. Needs keytool (part of any JDK), openssl and a
# logged-in GitHub CLI (gh auth login).
set -euo pipefail

for tool in keytool openssl gh; do
  command -v "$tool" >/dev/null || { echo "Missing tool: $tool" >&2; exit 1; }
done
gh auth status >/dev/null

# The key was created under the project's first name. Keep the file name and alias:
# changing them would create a new key, and updates would no longer install.
repo="${1:-$(gh repo view --json nameWithOwner --jq .nameWithOwner)}"
keystore="${2:-$HOME/sleepio-release.keystore}"
password_file="$keystore.password"
alias_name=sleepio

if [ ! -f "$keystore" ]; then
  umask 077
  openssl rand -hex 24 > "$password_file"
  STORE_PASS="$(cat "$password_file")" keytool -genkeypair \
    -keystore "$keystore" -storetype PKCS12 \
    -storepass:env STORE_PASS -keypass:env STORE_PASS \
    -alias "$alias_name" -keyalg RSA -keysize 4096 -validity 10000 \
    -dname "CN=Sleepio"
fi
[ -f "$password_file" ] || { echo "Password file not found: $password_file" >&2; exit 1; }
password="$(cat "$password_file")"

openssl base64 -A -in "$keystore" | gh secret set SIGNING_KEYSTORE_BASE64 --repo "$repo"
printf '%s' "$password"   | gh secret set SIGNING_KEYSTORE_PASSWORD --repo "$repo"
printf '%s' "$alias_name" | gh secret set SIGNING_KEY_ALIAS --repo "$repo"
printf '%s' "$password"   | gh secret set SIGNING_KEY_PASSWORD --repo "$repo"

echo
echo "Done. BACK UP these two files somewhere safe (a password manager works):"
echo "  $keystore"
echo "  $password_file"
