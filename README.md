# Sleepio

A small Android app written in Kotlin with Jetpack Compose.

Every push to `main` builds a signed APK and publishes it as a
[GitHub Release](../../releases).

## One-time setup: the signing key

Android only installs an update over an existing app if both are signed with the
same key. The key is stored in GitHub Actions secrets, never in this repository.

Run this once on your own computer (needs a JDK, `openssl` and the
[GitHub CLI](https://cli.github.com), logged in with `gh auth login`):

```bash
bash scripts/setup-signing.sh
```

It creates `~/sleepio-release.keystore` with a random password and sets the four
secrets. **Back up the keystore and its `.password` file.** If you lose them, you
have to uninstall the app before you can install a newer version.

### Without the script

```bash
keytool -genkeypair -keystore sleepio-release.keystore -storetype PKCS12 \
  -alias sleepio -keyalg RSA -keysize 4096 -validity 10000 -dname "CN=Sleepio"
base64 < sleepio-release.keystore | tr -d '\n' > keystore.base64.txt
```

Then add these under **Settings → Secrets and variables → Actions**:

| Secret | Value |
| --- | --- |
| `SIGNING_KEYSTORE_BASE64` | contents of `keystore.base64.txt` |
| `SIGNING_KEYSTORE_PASSWORD` | the password you typed |
| `SIGNING_KEY_ALIAS` | `sleepio` |
| `SIGNING_KEY_PASSWORD` | the same password |

Delete `keystore.base64.txt` afterwards.

## Install on your phone

1. Open the latest release on your phone and download the `.apk` file.
2. Open it. When Android asks, allow your browser to install unknown apps.
3. Later versions install over the old one in the same way.
