package com.costera.app.data

/**
 * Bundled, source-attributed identity catalogue for reliable demo browsing.
 * Contains no retailer offers or pricing. Values are copied from the supplied Open Facts records.
 */
object DemoProductCatalog {
    val products: List<FirestoreProduct> = listOf(
        product("8901262010016", "Amul Pasteurized Butter", "Amul", "Butters", 100.0, "g", "100.0 g", "https://images.openfoodfacts.org/images/products/890/126/201/0016/front_en.53.400.jpg", "openfoodfacts-contributors, mrudultora, kiliweb, kefirschweiz", "food"),
        product("8901262200196", "Amul Masti Spiced Buttermilk 200ml", "Amul", "Beverages, Milks, Buttermilks", 200.0, "ml", "200mL", "https://images.openfoodfacts.org/images/products/890/126/220/0196/front_en.54.400.jpg", "openfoodfacts-contributors, kiliweb, foodless, moinuddin", "food"),
        product("8901262260121", "Amul Taaza Milky Milk", "Amul, Amul taaza", "Whole pasteurised milks", 500.0, "ml", "500 ml", "https://images.openfoodfacts.org/images/products/890/126/226/0121/front_en.52.400.jpg", "shivangi-motwani, openfoodfacts-contributors, jayeshchauhan, krishanti, shiva03, mastermindankur, chunkieramos", "food"),
        product("8901262010320", "Amul Butter", "Amul", "Butters", 200.0, "g", "200gm", "https://images.openfoodfacts.org/images/products/890/126/201/0320/front_en.3.400.jpg", "iamsid", "food"),
        product("8901262180115", "malai paneer fresh", "Amul", "Paneer", 200.0, "g", "200g", "https://images.openfoodfacts.org/images/products/890/126/218/0115/front_en.6.400.jpg", "helpingtheworld, krishanti", "food"),
        product("8901262020039", "Amul cheese", "Amul", "Cheeses", 200.0, "g", "200 g", "https://images.openfoodfacts.org/images/products/890/126/202/0039/front_en.40.400.jpg", "demonshreder, kiliweb, omkarchend1kar, mudskipper875, halal-food, astroray", "food"),
        product("8901262200189", "Amul Lassi 200ml", "Amul", "Yogurt drinks, Lassi", 200.0, "ml", "200mL", "https://images.openfoodfacts.org/images/products/890/126/220/0189/front_en.26.400.jpg", "openfoodfacts-contributors, kiliweb, buv, foodless", "food"),
        product("8901262150088", "Milk", "Amul", "Whole milks", 200.0, "ml", "200 ml", "https://images.openfoodfacts.org/images/products/890/126/215/0088/front_en.51.400.jpg", "kumr, smoothie-app, ranaghosh555222, retro06111, omnomnotes-app", "food"),
        product("80466468", "DOVE Déodorant Femme Anti-Transpirant Stick Original 50ml", "Dove", "Anti-perspirants", 50.0, "ml", "50 ml", "https://images.openbeautyfacts.org/images/products/000/008/046/6468/front_fr.29.400.jpg", "openfoodfacts-contributors, sebleouf, org-unilever-france-gms, smoothie-app, thaialagata", "beauty"),
        product("8720182264664", "Beauty Cream Bar", "Dove", "Soap", 90.0, "g", "90 g", "https://images.openbeautyfacts.org/images/products/872/018/226/4664/front_en.32.400.jpg", "lerok, thaialagata, maerko, slavendjervida, maddoxschmidlkofer", "beauty")
    )

    fun mergeWithFirestore(remote: List<FirestoreProduct>): List<FirestoreProduct> {
        val validRemote = remote.filterNot(FirestoreProduct::isSampleData)
        val remoteBarcodes = validRemote.mapNotNull { it.barcode?.filter(Char::isDigit) }.toSet()
        val remoteFallbackKeys = validRemote.map(::fallbackIdentity).toSet()
        return validRemote + products.filterNot { demo ->
            demo.barcode?.filter(Char::isDigit) in remoteBarcodes || fallbackIdentity(demo) in remoteFallbackKeys
        }
    }

    private fun fallbackIdentity(product: FirestoreProduct): String =
        listOf(product.brand, product.name, product.quantity.toString(), product.unit)
            .joinToString("|").lowercase()

    private fun product(
        barcode: String,
        name: String,
        brand: String,
        category: String,
        quantity: Double,
        unit: String,
        pack: String,
        imageUrl: String,
        imageAttribution: String,
        database: String
    ) = FirestoreProduct(
        id = "openfacts-$database-$barcode",
        name = name,
        brand = brand,
        category = category,
        quantity = quantity,
        unit = unit,
        searchName = listOf(name, brand, category, pack, barcode).joinToString(" "),
        imageUrl = imageUrl,
        barcode = barcode,
        variant = null,
        sourceDatabase = if (database == "food") "Open Food Facts" else "Open Beauty Facts",
        sourceProductId = barcode,
        sourceUrl = "https://world.open${database}facts.org/product/$barcode",
        imageAttribution = imageAttribution,
        catalogueType = "curated_demo",
        packSizeDescription = pack
    )
}
