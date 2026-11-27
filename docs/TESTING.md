
# CostEra — Testing Documentation

## 1. Testing Overview

CostEra uses Kotlin unit tests and Android instrumentation tests to verify its price-comparison logic and Firebase integration.

## 2. Local Unit Tests

Command:

    .\gradlew :app:testDebugUnitTest --max-workers=1 --no-daemon

Latest result: BUILD SUCCESSFUL (25 November 2026).

This confirms that the Gradle unit-test task completed successfully. It does not verify the Android UI or Firebase connectivity.

## 3. Firebase Integration Tests

### FirebaseConnectionTest

Purpose:
- Authenticate anonymously with Firebase.
- Retrieve products from Cloud Firestore.
- Retrieve product offers.
- Compare available prices.

Status:
- Previously passed.
- Latest rerun failed with a Firebase sign-in timeout.

### ProductSearchTest

Purpose:
- Retrieve and search Firestore products.
- Check different product search terms.
- Verify case-insensitive searching.

Status: Previously passed.

## 4. Firebase Configuration Verification

| Component | Status |
|---|---|
| Anonymous Authentication | Enabled |
| Firestore products collection | Verified |
| Firestore offers collection | Verified |
| Firestore security rules | Verified |
| App Check Play Integrity registration | Verified |
| App Check debug token request | Previously succeeded |

## 5. Current Testing Limitations

- Android emulator repeatedly became unresponsive.
- The laptop has approximately 8 GB RAM.
- A physical Android phone was not successfully detected through ADB.
- Android instrumentation tests have not been successfully rerun following App Check setup.
- Complete UI-to-Firebase functionality remains unverified.

## 6. Remaining Tests

- Rerun FirebaseConnectionTest on a stable Android device.
- Rerun ProductSearchTest after App Check setup.
- Verify product search through the app interface.
- Verify Firestore data appears in the comparison results.
- Verify error handling and loading states.
- Test complete user workflows.

## 7. Important Notes

The current Firestore dataset contains sample grocery prices.

These values must not be presented as verified live Blinkit, Zepto, or Instamart prices.

Firebase App Check enforcement should remain disabled until integration testing is completed successfully.
