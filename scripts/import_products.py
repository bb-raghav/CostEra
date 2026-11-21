
import csv
import os
from pathlib import Path

import firebase_admin
from firebase_admin import credentials, firestore

PROJECT_ID = "costera-898c1"
SCRIPT_DIR = Path(__file__).resolve().parent


def connect_to_firebase():
    key_path = os.environ.get(
        "GOOGLE_APPLICATION_CREDENTIALS"
    )

    if not key_path:
        raise RuntimeError(
            "Firebase credentials not configured."
        )

    credential = credentials.Certificate(key_path)

    if not firebase_admin._apps:
        firebase_admin.initialize_app(
            credential,
            {"projectId": PROJECT_ID}
        )

    return firestore.client()


def import_products(db):
    path = SCRIPT_DIR / "sample_products.csv"

    with path.open(
        newline="", encoding="utf-8-sig"
    ) as file:
        for row in csv.DictReader(file):
            product = {
                "name": row["name"],
                "brand": row["brand"],
                "category": row["category"],
                "quantity": float(row["quantity"]),
                "unit": row["unit"],
                "searchName": row["searchName"].lower(),
                "isSampleData": True
            }

            db.collection("products").document(
                row["id"]
            ).set(product)

            print("Imported product:", row["id"])


def import_offers(db):
    path = SCRIPT_DIR / "sample_offers.csv"

    with path.open(
        newline="", encoding="utf-8-sig"
    ) as file:
        for row in csv.DictReader(file):
            offer = {
                "productId": row["productId"],
                "platform": row["platform"],
                "price": float(row["price"]),
                "available": (
                    row["available"].lower() == "true"
                ),
                "isSampleData": True,
                "updatedAt": firestore.SERVER_TIMESTAMP
            }

            db.collection("offers").document(
                row["id"]
            ).set(offer)

            print("Imported offer:", row["id"])


if __name__ == "__main__":
    db = connect_to_firebase()

    import_products(db)
    import_offers(db)

    print("CostEra sample data imported successfully!")
