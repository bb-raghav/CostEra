# CostEra

Costera is an intelligent shopping comparison platform that helps users make smarter purchasing decisions. It compares product prices, quantities, discounts, delivery charges, and overall cart costs across multiple shopping platforms.



 CostEra — Smart Grocery Price Comparison



CostEra is an Android application developed using Kotlin and Firebase. It aims to help users compare grocery prices across shopping platforms and make cost-effective purchasing decisions.



# Features



## Implemented Backend Features



- Grocery product search

- Product price comparison

- Unit-price calculations

- Discount calculations

- Delivery-fee calculations

- Cart price comparison

- Bulk purchase calculations

- Purchase worthiness evaluation

- Firebase Firestore integration

- Firebase Anonymous Authentication

- Firebase App Check configuration



Some features are implemented as backend logic and are not yet fully integrated into the Android UI.



# Technology Stack



- Kotlin

- Android SDK

- Firebase Authentication

- Cloud Firestore

- Firebase App Check

- Gradle

- Git and GitHub



# Firebase Database



CostEra uses two Firestore collections:



- `products` — Grocery product details

- `offers` — Platform-specific prices and availability



The current database contains 4 sample products and 9 sample offers.



**Disclaimer:** Prices are demonstration data, not verified real-time retailer prices.



# Project Structure



- `app/src/main/java/com/costera/app/` — Android application code

- `app/src/test/` — Local unit tests

- `app/src/androidTest/` — Android instrumentation tests

- `app/src/debug/` — Debug-specific configuration

- `docs/` — Technical documentation

- `scripts/` — Data import utilities



# Setup



1\. Clone the repository.

2\. Open the project in Android Studio.

3\. Create or select a Firebase project and register the Android app using package name `com.costera.app`.

4\. Add the appropriate `google-services.json` to the `app/` directory.

5\. Enable Anonymous Authentication.

6\. Configure Cloud Firestore collections and security rules.

7\. Configure Firebase App Check for the registered Android application.

8\. Build and run the application on a supported Android device.



Do not commit Firebase Admin private keys or App Check debug secrets.



# Testing



Run local unit tests:



&#x20;   .\\gradlew :app:testDebugUnitTest --max-workers=1 --no-daemon



The latest local unit-test task completed successfully.



Firebase instrumentation tests passed previously, but final verification following App Check configuration is pending.



# Documentation



- \[Firebase Setup](docs/FIREBASE\_SETUP.md)

- \[Testing Documentation](docs/TESTING.md)

- \[System Architecture](docs/ARCHITECTURE.md)



# Current Development Status



Completed:

- Comparison and pricing logic

- Firebase sample-data integration

- Anonymous Authentication configuration

- App Check registration

- Local unit-test execution

- Technical documentation



In progress:

- Complete Android UI integration

- Final Firebase instrumentation testing

- End-to-end application verification



# Limitations



- Marketplace prices are currently sample data.

- Live price retrieval is not verified.

- Full UI workflows have not yet been verified.

- App Check enforcement remains disabled pending integration testing.



# License



License information will be added after the project's license has been finalized.



