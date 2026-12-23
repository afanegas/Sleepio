# Nightwindow

A private sleep diary for Android, built to support sleep restriction
(Bettzeitrestriktion), a well-studied treatment for insomnia. Written in Kotlin
with Jetpack Compose.

This is a personal project, not a medical device, and no substitute for medical
advice.

## What it does

- **Introduction:** what sleep restriction is and how the app works, on the first start and
  again in Settings
- **Morning diary:** a few questions, one at a time, about the night, sleep quality,
  sleeping pills and daytime sleepiness
- **Sleep efficiency:** time asleep divided by time in bed, per night and on average
- **Safety check:** no sleep window if a condition makes sleep restriction risky
- **Sleep window:** a first window after 7 baseline nights, then a weekly suggestion
  that you accept, decline or replace with your own bedtime
- **Protection:** a warning and a longer window when you are too sleepy, advice to see
  a doctor when progress stalls, and a clear end once you feel good
- **History:** charts and averages for a week, a month or 4 months, compared with the time
  before; look up, correct or delete any night
- **Reminders:** in the morning if the diary is empty, and 30 minutes before bedtime
- **Backup:** save the diary to a file and restore it

The diary stays on the phone. The app has no internet permission and no account.
Uninstalling it deletes the diary, so save a backup first.

To update, open **Settings > About Nightwindow > See the newest version**. This opens the
release page in the browser. If its version is higher than yours, download the APK and
open it.

## Method

| Rule | Value |
| --- | --- |
| Baseline | 7 nights within 14 days |
| First window | average sleep, rounded to 15 minutes |
| Shortest and longest window | 6 and 9 hours |
| Review | every 7 days, with at least 5 recorded nights |
| 15 minutes longer | from 85% average efficiency |
| 15 minutes shorter | below 80% average efficiency |
| 30 minutes longer | after nodding off once, or 3 very sleepy days in a week |
| Advice to see a doctor | 3 weeks in the shortest window with less than 85% |
| Finish | after 2 weeks or more, with at least 80% and no very sleepy days in the last week |

If the baseline efficiency is already 85% or more, no window is suggested. The values
are the cautious end of the ranges in these sources. The limits for sleepiness, seeing a
doctor and finishing are this app's own choices, because the sources leave them to a
therapist.

- Deutsche Gesellschaft für Schlafforschung und Schlafmedizin (DGSM). *S3-Leitlinie Insomnie bei Erwachsenen*, update 2025, AWMF
  register no. 063-003, table 7.
- Spielman, A. J., Yang, C.-M., Glovinsky, P. B. (2011). Sleep Restriction
  Therapy. In *Behavioral Treatments for Sleep Disorders*, chapter 1. Elsevier.
- Spielman, A. J., Saskin, P., Thorpy, M. J. (1987). Treatment of chronic insomnia
  by restriction of time in bed. *Sleep*, 10(1), 45–56.

## Releases

Every push to `main` runs the tests, builds a signed APK and publishes it as a
[GitHub Release](../../releases).

## One-time setup: the signing key

Android only installs an update over an existing app if both are signed with the
same key. The key is stored in GitHub Actions secrets, never in this repository.

Run this once on your own computer (needs a JDK, `openssl` and the
[GitHub CLI](https://cli.github.com), logged in with `gh auth login`):

```bash
bash scripts/setup-signing.sh
```

It creates a keystore in your home folder with a random password and sets the four
secrets. **Back up the keystore and its `.password` file.** If you lose them, you
have to uninstall the app before you can install a newer version.

### Without the script

```bash
keytool -genkeypair -keystore release.keystore -storetype PKCS12 \
  -alias release -keyalg RSA -keysize 4096 -validity 10000 -dname "CN=Nightwindow"
base64 < release.keystore | tr -d '\n' > keystore.base64.txt
```

Then add these under **Settings → Secrets and variables → Actions**:

| Secret | Value |
| --- | --- |
| `SIGNING_KEYSTORE_BASE64` | contents of `keystore.base64.txt` |
| `SIGNING_KEYSTORE_PASSWORD` | the password you typed |
| `SIGNING_KEY_ALIAS` | `release` |
| `SIGNING_KEY_PASSWORD` | the same password |

Delete `keystore.base64.txt` afterwards.

## Install on your phone

1. Open the latest release on your phone and download the `.apk` file.
2. Open it. When Android asks, allow your browser to install unknown apps.
3. Later versions install over the old one in the same way.
