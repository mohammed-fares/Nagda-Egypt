# Nagda Egypt — Kali Linux + Firebase setup

## Project identifiers
- Firebase project: `com-nagda-egypt`
- Android applicationId: `com.nagda.egypt`
- Storage bucket: `com-nagda-egypt.firebasestorage.app`
- Firestore database configured by this repository: `ai-studio-android-754b960c-dbd0-4eaa-a0a4-b3652f0691cc`

## 1. Prepare Kali Linux
Install a supported JDK (use the JDK version required by the Android Gradle Plugin), Git, Node.js 22, and Android command-line tools/SDK. Configure `JAVA_HOME`, `ANDROID_HOME`, and add the SDK `platform-tools` and `cmdline-tools/latest/bin` directories to PATH.

Install Android SDK packages using sdkmanager after accepting licenses:
```bash
sdkmanager --licenses
sdkmanager "platform-tools" "platforms;android-37" "build-tools;37.0.0"
```
Install Android Studio only if you need the IDE or emulator GUI. A physical Android device with USB debugging is an alternative for testing.

## 2. Clone and prepare
```bash
git clone https://github.com/mohammed-fares/Nagda-Egypt.git
cd Nagda-Egypt
git checkout setup/kali-firebase-storage
chmod +x gradlew
```
Create a local debug keystore (never commit it):
```bash
keytool -genkeypair -v -keystore debug.keystore -storepass android \
  -alias androiddebugkey -keypass android -keyalg RSA -keysize 2048 \
  -validity 10000 -dname "CN=Android Debug,O=Android,C=US"
```

## 3. Configure Firebase Android app
In Firebase Console, open project `com-nagda-egypt`, confirm that an Android app exists with package `com.nagda.egypt`, then download its `google-services.json` and place it at:
`app/google-services.json`
The file is intentionally ignored by Git in this setup; provide it locally or through a protected CI secret. Do not paste service-account private keys into the Android app.

Enable Authentication providers actually used by the app. Enable Cloud Firestore and Cloud Storage in the Firebase console. Confirm the Storage bucket shown there is `com-nagda-egypt.firebasestorage.app`. Storage availability and billing requirements depend on the Firebase project plan and current Firebase policy.

## 4. Deploy rules and functions
Review `firebase.json`, `firestore.rules`, and `storage.rules` before deploying. The Storage rules are deny-by-default and use UID-scoped paths. They do not make files public.
```bash
npm install
cd functions && npm install && cd ..
npx firebase-tools login
npx firebase-tools use --add
# Select com-nagda-egypt when prompted
npx firebase-tools deploy --only storage
npx firebase-tools deploy --only firestore:rules,firestore:indexes
npx firebase-tools deploy --only functions
```
Do not deploy until the Firestore database ID and the functions' collection paths have been verified against the app repository. The existing application still has a known mismatch between its SOS request path and the server function's `sos_tickets` path.

## 5. Build and test
```bash
./gradlew --version
./gradlew clean
./gradlew :app:assembleDebug
./gradlew :app:testDebugUnitTest
```
Install to a connected device:
```bash
adb devices
./gradlew :app:installDebug
adb shell monkey -p com.nagda.egypt 1
```
Debug APK output: `app/build/outputs/apk/debug/app-debug.apk`.

Release AAB requires a locally configured release keystore and environment variables `KEYSTORE_PATH`, `STORE_PASSWORD`, and `KEY_PASSWORD`:
```bash
./gradlew :app:bundleRelease
```
Never commit release keystores or passwords.

## 6. Storage path convention
- `users/{uid}/profiles/{fileName}`
- `users/{uid}/sos/{ticketId}/images/{fileName}`
- `users/{uid}/sos/{ticketId}/videos/{fileName}`
- `technicians/{uid}/documents/{fileName}`
- `merchants/{uid}/products/{fileName}`

The current Storage rules allow only the authenticated owner and admin claim to read these private objects. Technician verification and cross-party SOS evidence sharing need a trusted server-mediated authorization design before enabling access for other participants.
