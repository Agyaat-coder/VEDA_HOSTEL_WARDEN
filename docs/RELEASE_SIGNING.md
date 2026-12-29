# VEDA Smart Warden App — Release Signing & Production Guide

This guide explains how to generate production-signed Android App Bundles (AAB) or APKs for the VEDA Smart Warden Android App (`com.devesh.vedahostelwarden`).

---

## 1. Production Keystore Requirements

To publish or update the VEDA Smart Warden App on the Google Play Store, you must generate or obtain a production Android signing keystore (`.jks` or `.keystore`).

### Generating a New Production Keystore (Owner Only)

Run the following command in a terminal (outside the version-controlled repository):

```bash
keytool -genkey -v -keystore ~/keystores/veda-warden-release.jks \
  -alias veda_warden_key \
  -keyalg RSA \
  -keysize 2048 \
  -validity 10000
```

> **IMPORTANT:**
> - Keep the keystore file and passwords in a **secure location outside of Git**.
> - **NEVER** commit `.jks`, `.keystore`, or password files into the Git repository.
> - Maintain an encrypted offline backup. If the production keystore is lost, future Play Store app updates will not be accepted unless Play App Signing key reset is invoked.

---

## 2. Supplying Production Credentials Safely

You can supply production signing credentials to Gradle in one of two ways:

### Option A: Environment Variables (Recommended for CI/CD)

Set the following environment variables before executing Gradle build:

```bash
export RELEASE_STORE_FILE="/path/to/keystores/veda-warden-release.jks"
export RELEASE_STORE_PASSWORD="your_keystore_password"
export RELEASE_KEY_ALIAS="veda_warden_key"
export RELEASE_KEY_PASSWORD="your_key_password"
```

### Option B: Local User Gradle Properties (Recommended for Local Machine)

Add the following lines to your user-level Gradle properties file (`~/.gradle/gradle.properties`):

```properties
RELEASE_STORE_FILE=/path/to/keystores/veda-warden-release.jks
RELEASE_STORE_PASSWORD=your_keystore_password
RELEASE_KEY_ALIAS=veda_warden_key
RELEASE_KEY_PASSWORD=your_key_password
```

---

## 3. Building Production Artifacts

Once signing credentials are configured:

### Build Signed Release Android App Bundle (AAB)

```bash
./gradlew clean bundleRelease
```

The signed bundle will be generated at:
`app/build/outputs/bundle/release/app-release.aab`

### Build Signed Release APK

```bash
./gradlew clean assembleRelease
```

The signed APK will be generated at:
`app/build/outputs/apk/release/app-release.apk`

---

## 4. Verifying Signing Certificate

Verify the public certificate fingerprint using `keytool` or `apksigner`:

```bash
keytool -printcert -jarfile app/build/outputs/apk/release/app-release.apk
```

---

## 5. Security Checklist

- [x] Application ID verified (`com.devesh.vedahostelwarden`).
- [x] No plaintext passwords or keystores committed to Git.
- [x] `.gitignore` configured to ignore `*.jks`, `*.keystore`, and `keystore.properties`.
- [x] `google-services.json` contains no private service account keys.
- [x] Debug builds continue operating with default debug signing.
