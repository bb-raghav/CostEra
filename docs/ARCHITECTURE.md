
# CostEra — System Architecture

## 1. Project Overview

CostEra is a Kotlin-based Android application designed to compare grocery product prices across different shopping platforms.

The comparison engine calculates prices and helps users identify lower-cost purchase options.

Current marketplace prices are sample data, not verified live prices.

## 2. Technology Stack

- Language: Kotlin
- Platform: Android
- Backend: Firebase
- Database: Cloud Firestore
- Authentication: Firebase Anonymous Authentication
- App protection: Firebase App Check
- Build system: Gradle

## 3. Architecture Overview

The intended data flow is:

User Interface
↓
Product Search Repository
↓
Firebase Authentication
↓
Cloud Firestore
↓
Product Repository
↓
Comparison Engine
↓
Price Comparison Results
↓
User Interface

This represents the intended integration flow. Complete UI-to-Firebase operation has not yet been verified.

## 4. Data Layer

### ProductRepository.kt

Responsible for:
- Fetching products from Firestore
- Fetching offers for selected products
- Converting Firestore data into app models

### ProductSearchRepository.kt

Responsible for:
- Retrieving searchable product data
- Matching products by name, brand, or category
- Supporting case-insensitive search

### FirebaseAuthHelper.kt

Responsible for:
- Signing users in anonymously
- Handling authentication success and failure

## 5. Comparison and Calculation Layer

### ComparisonEngine.kt

Compares product prices across available shopping platforms.

### PriceCalculator.kt

Supports standardized price calculations using product quantities and units.

### DiscountCalculator.kt

Calculates discounts and adjusted prices.

### DeliveryFeeCalculator.kt

Accounts for delivery charges when comparing purchase costs.

### CartComparisonEngine.kt

Supports comparing prices across shopping carts.

### BulkPurchaseCalculator.kt

Evaluates bulk purchasing costs.

### PurchaseWorthinessCalculator.kt

Helps evaluate whether a purchase offers reasonable value.

## 6. Firebase Data Model

### products

Stores grocery product information.

Example document ID: `aashirvaad_atta_5kg`

Fields include:
- name
- brand
- category
- quantity
- unit
- searchName

### offers

Stores platform-specific prices.

Example document ID: `atta_blinkit`

Fields include:
- productId
- platform
- price
- available
- isSampleData

Each offer uses `productId` to reference a product document.

## 7. Security Architecture

- Anonymous Firebase Authentication is enabled.
- Firestore reads require authentication.
- Firestore client writes are denied.
- Firebase App Check is configured.
- Play Integrity is registered for Android.
- A debug App Check provider is used for development.

App Check enforcement remains disabled until final integration verification.

## 8. Testing and Verification

Completed:
- Local Kotlin unit-test task
- Firebase console configuration checks
- Sample-data verification
- Previous Firebase instrumentation tests

Pending:
- Repeat Android Firebase tests after App Check configuration
- Verify complete UI-to-Firebase integration
- Test full search-to-comparison workflows

## 9. Current Limitations

- The available grocery prices are sample data.
- Live marketplace price fetching is not verified.
- Full Android UI integration requires testing.
- End-to-end Firebase behavior after App Check setup remains unverified.
