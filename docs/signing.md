# Signing Do-day

Every Android app is signed. The signature is the app's identity: Android lets an update install
over an existing app only when both are signed by the same key. Do-day has so far been signed with
the **debug key** — the throwaway key every Android SDK generates — because there is no
`keystore.properties` in this repository. That is fine for a phone you own. It is not an identity:
the debug key is not secret, it expires, and Google Play refuses it.

This document is about making one real key, used by both Do-day and the task app, and not losing
it. Nothing here is automated, and deliberately so: the key's password is yours, it belongs in
your password manager, and it must never pass through a chat, a file in this repository, or a
build log.

---

## 1. Make the key

One keystore, kept outside any repository, holding **one key for both apps**.

This reverses what this document asked for until 4 December, which was one key per app —
`doday` and `taskapp` — so that replacing one would not drag the other along. It cannot be done
that way. Do-day reads the task app's Inbox through a content provider guarded by a
`signature`-level permission, and Android grants such a permission only to an app carrying the
*same* signing certificate. With a key each, the two apps would never be permitted to talk in any
release build: the shared Inbox would work on the debug pair on this PC and nowhere else. See
`superpowers/specs/2026-12-04-inbox-sharing-design.md` → Constraints for the alternative that was
weighed and turned down.

The independence the two keys bought was in any case thin: the apps are always installed as a
pair on one phone, and losing this keystore means re-keying both of them whatever the aliases
were.

`keytool` ships with the JDK and is already on this machine's PATH (Microsoft JDK 21). Run this in
PowerShell:

```powershell
New-Item -ItemType Directory -Force "$env:USERPROFILE\keys" | Out-Null
```

```powershell
keytool -genkeypair -v -keystore "$env:USERPROFILE\keys\olda-release.p12" -storetype PKCS12 -alias olda -keyalg RSA -keysize 4096 -validity 10000 -dname "CN=Oldrich Frydrych, O=Olda, C=CZ"
```

It will ask for a password twice. **Generate it in your password manager, paste it in there, and
save it under a name you will recognise in ten years** — "Android release keystore (Do-day +
task app)". Do not type it into a chat, including this one, and do not put it anywhere in a
repository other than `keystore.properties`, which is git-ignored.

That is the only key. The alias is `olda` rather than `doday`, because it is no longer one app's
key: both repositories point `keyAlias` at it.

What those flags mean, so none of them is cargo:

| Flag | Why |
| --- | --- |
| `-storetype PKCS12` | The current standard. The older JKS format still works, but `keytool` warns on every use and nags you to migrate. |
| `-keysize 4096` | Play requires at least 2048. There is no cost to you in 4096 and it will not need revisiting. |
| `-validity 10000` | About 27 years, to 2054. Play requires a certificate valid past 2033, and an expired key cannot sign an update. |
| `-dname` | Baked into the certificate for its whole life. It is not checked by anything, but it is what `apksigner` will show when you ask who signed an APK. |

Check what you made:

```powershell
keytool -list -v -keystore "$env:USERPROFILE\keys\olda-release.p12"
```

One entry, `olda`, a `PrivateKeyEntry`, valid until 2054.

---

## 2. Point the build at it

In this repository's root, copy [`keystore.properties.example`](../keystore.properties.example) to
`keystore.properties` and fill in the two passwords. For a PKCS12 keystore the key password is the
keystore password — `keytool` does not keep them apart in this format — so both lines get the same
value.

```properties
storeFile=C:/Users/Oldas/keys/olda-release.p12
storePassword=<from your password manager>
keyAlias=olda
keyPassword=<the same>
```

Forward slashes even on Windows: this is a Java properties file, where a backslash escapes the
next character.

The task app's repository gets the same file, the same alias and the same password: it is one
key, and that is what lets the two apps read each other's data at all.

`keystore.properties`, `*.p12`, `*.jks` and `*.keystore` are all in [`.gitignore`](../.gitignore).
The build reads the file if it is there and falls back to the debug key if it is not, so CI — which
has no key — still produces an installable APK. From now on `assembleRelease` and `installRelease`
print which of the two they used, so a debug-signed build cannot slip out quietly again.

---

## 3. Back it up, today

The key cannot be regenerated. Lose it and you can never update an installed Do-day again: the
only way back is uninstalling the app, which wipes its settings.

- **The file**: two copies in two places, at least one not on this PC's disk — a USB stick in a
  drawer, an external disk, or an encrypted archive in cloud storage.
- **The password**: in your password manager, which is itself backed up and recoverable.

The file without the password is useless, and the password without the file is useless, so the two
halves can safely live apart. What must not happen is both halves being in one place that can
burn, or either half existing only once.

---

## 4. The first build with the real key means one uninstall

Do-day is on your phone signed with the debug key. The first APK signed with the new key will
refuse to install over it — Android reports `INSTALL_FAILED_UPDATE_INCOMPATIBLE`. You have to
uninstall Do-day first, once, and that loses:

- the free-time window, dark-mode choice, the font being tried, and the chosen Plán calendar
- **the Inbox: every Někdy item and every goal you have typed.** They live in the app's own
  storage too (`data/LocalInbox.kt`, a DataStore), which this list did not say until 4 December.
  Until the task app shares its Inbox, there is nowhere else they exist — so write your goals
  down on paper before you uninstall, or retype them afterwards. Once the sharing in
  `superpowers/specs/2026-12-04-inbox-sharing-design.md` lands they will be the task app's and
  will survive this, which is why the re-key wants doing *before* that switch rather than after.

and does **not** lose:

- any event, because events live in Android's calendar provider, not in Do-day
- any goal that is kept in the calendar

So it costs you about a minute of re-setting four settings, one time, forever. Worth doing on the
same day the key is made, so it is never a surprise later.

---

## 5. Checking who signed an APK

```powershell
& "$env:LOCALAPPDATA\Android\Sdk\build-tools\36.0.0\apksigner.bat" verify --print-certs -v app\build\outputs\apk\release\app-release.apk
```

A debug-signed APK says `CN=Android Debug, O=Android, C=US`. One signed with the new key says
`CN=Oldrich Frydrych, O=Olda, C=CZ`. This is the check to run before uploading an APK to a GitHub
release — it is how the two debug-signed APKs on v0.3.0 and v0.3.1 should have been caught.

---

## 6. CI stays on the debug key

The release workflow has no access to the keystore and will not get it. Its APK is published as
`do-day-<tag>-ci.apk` and is signed with the runner's own throwaway debug key; the plain
`do-day-<version>.apk` on a release is the one built here, with the real key.

Putting the keystore into GitHub Actions is possible — base64 the file into an encrypted repository
secret, the passwords into two more — and it is not done, on purpose. It would mean the key that
is the app's identity exists in a third place, readable by any workflow that any future commit
adds. For one developer building releases on his own machine, that trade buys nothing.

---

## 7. If Do-day ever goes to Google Play

Play has its own scheme, Play App Signing: Google holds the key that signs what users install, and
the key in this document becomes the **upload key** — the one that proves a build came from you.
That is a strictly better position than it sounds:

- an upload key that is lost or compromised **can** be reset by Google support
- the app signing key, which cannot be reset by anyone, is held and backed up by Google

Until then, this key is both, and section 3 is the whole safety net.
