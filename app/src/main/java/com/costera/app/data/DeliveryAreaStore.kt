package com.costera.app.data

import android.content.Context
import com.costera.app.model.DeliveryArea
import org.json.JSONObject

/** Persists a delivery label and its coordinates as one atomic selected-area value. */
class DeliveryAreaStore(context: Context) {
    private val preferences = context.applicationContext.getSharedPreferences(PREFERENCES_NAME, Context.MODE_PRIVATE)

    fun load(): DeliveryArea? {
        val saved = preferences.getString(KEY_SELECTED_AREA, null)
        if (!saved.isNullOrBlank()) {
            return runCatching {
                JSONObject(saved).let {
                    DeliveryArea(
                        label = it.getString("label").trim(),
                        latitude = it.getDouble("latitude"),
                        longitude = it.getDouble("longitude")
                    )
                }
            }.getOrNull()?.takeIf(DeliveryArea::hasValidCoordinates)
        }

        // Migrate the original three-key representation once, only if all values form a valid area.
        val legacy = runCatching {
            val label = preferences.getString(KEY_LABEL, null) ?: return@runCatching null
            val latitude = preferences.getString(KEY_LATITUDE, null)?.toDoubleOrNull() ?: return@runCatching null
            val longitude = preferences.getString(KEY_LONGITUDE, null)?.toDoubleOrNull() ?: return@runCatching null
            DeliveryArea(label, latitude, longitude).takeIf(DeliveryArea::hasValidCoordinates)
        }.getOrNull() ?: return null
        save(legacy)
        return legacy
    }

    fun save(area: DeliveryArea) {
        require(area.hasValidCoordinates) { "Delivery area must include a label and valid coordinates." }
        val value = JSONObject()
            .put("label", area.label.trim())
            .put("latitude", area.latitude)
            .put("longitude", area.longitude)
            .toString()
        preferences.edit()
            .putString(KEY_SELECTED_AREA, value)
            .remove(KEY_LABEL)
            .remove(KEY_LATITUDE)
            .remove(KEY_LONGITUDE)
            .apply()
    }

    private companion object {
        const val PREFERENCES_NAME = "costera_delivery_location"
        const val KEY_SELECTED_AREA = "selected_area"
        const val KEY_LABEL = "label"
        const val KEY_LATITUDE = "latitude"
        const val KEY_LONGITUDE = "longitude"
    }
}
