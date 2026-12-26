# VM Dialer (`com.vm.dialer`)

Native Android Phone App built with Kotlin, Jetpack Compose, Material 3, MVVM, Coroutines/Flow, Room, and DataStore.

- **100% offline & private**: Zero `INTERNET` permission, no ads, no analytics, no cloud sync.
- **Bilingual**: Hindi (Devanagari, first run) and English with instant switching in Settings.
- **Full Telecom integration**: `RoleManager.ROLE_DIALER` (API 29+) / `TelecomManager` (API 26–28), `InCallService`, lock-screen incoming call UI, call waiting, hold/swap/merge, DTMF keypad, Bluetooth/speaker/earpiece/wired routing, proximity screen-off.
- **System Provider truth**: Reads/writes Android Contacts & CallLog directly. Room stores only `speed_dial` and `contact_sim_preference`. DataStore stores app settings.

## Build via GitHub Actions

Push this repo to GitHub. `.github/workflows/build-apk.yml` automatically:
1. Runs unit tests (`gradle testDebugUnitTest`)
2. Builds a signed release APK if GitHub Secrets are configured (or a debug APK fallback otherwise)
3. Uploads the APK as the `VM-Dialer-APK` artifact.

### Consistent Signing Key (Android Phone / Termux)

To make updates install cleanly over older versions, create one keystore in Termux:

```bash
pkg install openjdk-17
keytool -genkeypair -v -keystore ~/vm-dialer-release.jks -alias vm_dialer -keyalg RSA -keysize 2048 -validity 10000
base64 -w 0 ~/vm-dialer-release.jks > ~/vm-dialer-release.b64
```

Add these 4 Repository Secrets in GitHub (`Settings → Secrets and variables → Actions → New repository secret`):
- `VM_KEYSTORE_BASE64`: contents of `~/vm-dialer-release.b64`
- `VM_KEYSTORE_PASSWORD`: your keystore password
- `VM_KEY_ALIAS`: `vm_dialer`
- `VM_KEY_PASSWORD`: your key password

**Never commit `.jks`, `.b64`, or passwords to Git.** Back them up securely offline.

## Download & Install APK

1. Open your GitHub repository → **Actions** tab.
2. Tap the latest green **Build VM Dialer APK** workflow run.
3. Under **Artifacts**, download **VM-Dialer-APK** (ZIP).
4. Extract the `.apk` file and tap to install (enable *Install unknown apps* if prompted).
5. Open **VM Dialer** and tap **Set as Default** to replace your phone app.

## Termux Quick Push Command

```bash
cd /storage/emulated/0/GitHubProject/VM-Dialer && unzip -o /storage/emulated/0/Download/VM-Dialer.zip && git add -A && git commit -m "Initial VM Dialer native Android project (v1.0.0)" && git push
```

## Note on Limitations

Telecom behaviors (real incoming/outgoing calls, lock screen wake, Bluetooth/wired routing, Dual SIM switching, call waiting/swap/merge) must be verified on a physical Android device with active SIM(s).
