# Setting up Google Tasks in Mido (one time, about 10 minutes)

Mido asks Google for permission to read your Google Tasks. Google only allows that for apps registered
in the Google Cloud Console, so you register Mido once. No money or billing is involved.

1. Go to https://console.cloud.google.com and sign in with the Google account whose tasks you want.
   Use your existing project (the one with your Maps key) or make a new one.
2. **Turn on the API.** Menu → APIs & Services → Library → search "Google Tasks API" → Enable.
3. **Consent screen.** Menu → APIs & Services → OAuth consent screen (may be called "Google Auth platform").
   - User type: External. App name: Mido. Add your email as support and developer contact.
   - Scopes: add `https://www.googleapis.com/auth/tasks`.
   - Audience / Test users: add your own Gmail address.
   - Publishing status: while it says "Testing", Google makes you approve again every 7 days. Press
     "Publish app" to stop that. For an app only you use, Google just shows an "unverified app" warning
     the first time, which you can click through.
4. **Register the app.** Menu → APIs & Services → Credentials → Create credentials → OAuth client ID.
   - Application type: Android. Package name: `app.mido`.
   - SHA-1 certificate fingerprint: the fingerprint of the key your APK is signed with (see below).
   - Make one client per signing key. If you install both a debug build from Android Studio and a signed
     release build, make two (the SHA-1 differs).
5. Install Mido, open Settings → Google Tasks → **Connect Google Tasks**, and approve.

## Finding the SHA-1

- Easiest: install the APK you built, open Mido → Settings → Google Tasks → **Show my app's SHA-1 (for setup)**,
  then **Copy**. It shows the fingerprint of whatever key signed that exact copy of the app.

- Release key (the keystore you made when you built the signed APK):
  `keytool -list -v -keystore path\to\your.jks` (Android Studio's JDK has keytool in its `jbr\bin` folder).
  Copy the line that says `SHA1:`.
- Debug key: in Android Studio open the Gradle panel → app → Tasks → android → signingReport.

## How it behaves

- Google → Mido: tasks you add in Google Tasks show up in Mido as all-day tasks (Google Tasks has a due
  date but no time). Finished or deleted tasks there are finished or removed in Mido.
- Mido → Google: only "done" (and un-done) goes back. Nothing else you make in Mido is sent to Google.
- Checks every ~15 minutes, when you open the app, and right after you finish an imported task.
