
# CostEra — Firebase Setup

## 1. Project Information

- Firebase project ID: `costera-898c1`
- Android package: `com.costera.app`
- Backend: Firebase Authentication and Cloud Firestore
- Security: Firebase App Check

## 2. Firebase Authentication

CostEra uses Firebase Anonymous Authentication to allow users to access product and offer data without creating an account.

Configuration:
- Firebase Console → Authentication → Sign-in method
- Anonymous provider: Enabled

The Android app uses `FirebaseAuthHelper.kt` to perform anonymous sign-in.

## 3. Cloud Firestore

CostEra stores grocery product information and price offers in two collections.

### products

Each document represents a grocery product.

Example fields:
- name
- brand
- category
- quantity
- unit
- searchName

### offers

Each document represents a platform-specific product offer.

Example fields:
- productId
- platform
- price
- available
- isSampleData

Current dataset:
- 4 sample products
- 9 sample offers

Important: The current prices are demonstration data, not verified live marketplace prices.

## 4. Firestore Security Rules

For both `products` and `offers`:
- Reads require Firebase Authentication.
- Client-side writes are denied.

Anonymous users are considered authenticated and can read the data.

Product and offer updates must be performed through an appropriately authorized backend or administrative process.

## 5. Firebase App Check

CostEra uses Firebase App Check.

- Production provider: Play Integrity
- Debug provider: Firebase App Check Debug
- Android app registration: Completed
- Debug token request: Previously verified successfully

App Check enforcement remains disabled pending final Android integration verification.

Never commit App Check debug secrets or Firebase Admin private keys to GitHub.

## 6. Firebase Integration Components

- `FirebaseAuthHelper.kt` — Anonymous authentication
- `ProductRepository.kt` — Product and offer retrieval
- `ProductSearchRepository.kt` — Product searching
- `CostEraApplication.kt` — Production App Check configuration
- `DebugCostEraApplication.kt` — Debug App Check configuration

## 7. Testing Status

Completed:
- Kotlin local unit-test task — BUILD SUCCESSFUL
- Firestore sample data — Verified in Firebase Console
- Anonymous Authentication — Enabled
- Firestore security rules — Verified
- Play Integrity registration — Verified
- App Check debug token request — Previously succeeded

Previously passed:
- FirebaseConnectionTest
- ProductSearchTest

Pending:
- Repeat Android Firebase integration testing after App Check configuration.
- Verify end-to-end operation on a stable Android device.

Testing was interrupted by Android emulator instability and unsuccessful physical-device connection.

## 8. Current Limitations

- Marketplace prices currently use sample data.
- Live retailer integration has not been verified.
- Firebase integration requires final Android device verification.
- App Check enforcement must remain disabled until the application is validated.

## 9. Firebase Console

https://console.firebase.google.com/project/costera-898c1/overview
