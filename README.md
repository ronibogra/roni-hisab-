# roni-hisab-
roni-hisab 

## Google Drive backup (one-time setup)

Settings → "Google Drive ব্যাকআপ" saves the password-encrypted backup to a
"Roni Hisab Backup" folder in your Drive (daily auto backup, keeps the last 10,
restore from the list). It uses the `drive.file` scope, so the app sees only
the files it created.

Google must recognise the app once:

1. Open https://console.cloud.google.com/ and create a project (any name).
2. APIs & Services → Library → enable **Google Drive API**.
3. APIs & Services → OAuth consent screen → External, fill app name and your
   email, add your Gmail under **Test users** (or press "Publish app").
4. APIs & Services → Credentials → Create credentials → OAuth client ID →
   **Android**: package name `com.roni.hisab`, SHA-1 from the "Signing
   certificate" note of the latest "Build Android APK" run.

No key or client ID goes into the code.
