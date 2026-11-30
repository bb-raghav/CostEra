package com.costera.app.model

data class DeliveryArea(
    val label: String,
    val latitude: Double,
    val longitude: Double,
) {
    val hasValidCoordinates: Boolean
        get() = label.isNotBlank() &&
            (latitude.isFinite() && latitude in -90.0..90.0) &&
            (longitude.isFinite() && longitude in -180.0..180.0)
}
