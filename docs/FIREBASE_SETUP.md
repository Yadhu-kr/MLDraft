# Optional Firebase Cloud Sync Setup

DraftForge works **100% offline** with local DataStore persistence out of the box.
Follow these 4 steps only if you want to sync your mastered heroes and preferred lanes across devices using your Google account:

1. **Create a Firebase Project**
   - Go to the [Firebase Console](https://console.firebase.google.com/) and create a free (Spark plan) project.
   - Add an **Android app** with package name: `com.draftforge.mlcounter`.
   - Add your debug SHA-1 fingerprint (run `./gradlew signingReport` to print it).

2. **Add `google-services.json`**
   - Download `google-services.json` from Firebase Project Settings.
   - Place it at `app/google-services.json`.
   - Gradle automatically enables the `com.google.gms.google-services` plugin when this file exists.

3. **Enable Authentication & Cloud Firestore**
   - In **Authentication → Sign-in method**, enable **Google**.
   - Note your **Web client ID** (from the Google Sign-In provider config) and paste it into `app/src/main/res/values/strings.xml` as:
     ```xml
     <string name="default_web_client_id">YOUR_WEB_CLIENT_ID.apps.googleusercontent.com</string>
     ```
     *(If `google-services.json` includes a `client_type: 3` OAuth client, Gradle automatically generates `default_web_client_id` for you.)*
   - In **Firestore Database**, create a database in production mode.

4. **Deploy Security Rules**
   - Paste or deploy the provided [`firestore.rules`](../firestore.rules) file in **Firestore Database → Rules** (or run `firebase deploy --only firestore:rules`).
   - Rules restrict reads/writes strictly to `users/{uid}/profile/draftforge` for the signed-in owner with schema validation.
