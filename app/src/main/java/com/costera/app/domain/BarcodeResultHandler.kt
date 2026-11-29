package com.costera.app.domain

import com.google.mlkit.vision.barcode.common.Barcode

enum class BarcodeFormatLabel(val label: String) {
    EAN_13("EAN-13"),
    EAN_8("EAN-8"),
    UPC_A("UPC-A"),
    UPC_E("UPC-E"),
    QR_CODE("QR");

    companion object {
        fun fromMlKit(format: Int): BarcodeFormatLabel? = when (format) {
            Barcode.FORMAT_EAN_13 -> EAN_13
            Barcode.FORMAT_EAN_8 -> EAN_8
            Barcode.FORMAT_UPC_A -> UPC_A
            Barcode.FORMAT_UPC_E -> UPC_E
            Barcode.FORMAT_QR_CODE -> QR_CODE
            else -> null
        }
    }
}

data class BarcodeScanResult(val value: String, val format: BarcodeFormatLabel)

class BarcodeResultGate {
    private var lastValue: String? = null

    @Synchronized
    fun accept(value: String?, format: BarcodeFormatLabel?): BarcodeScanResult? {
        val normalized = value?.trim()?.takeIf(String::isNotEmpty) ?: return null
        val detectedFormat = format ?: return null
        if (normalized == lastValue) return null
        lastValue = normalized
        return BarcodeScanResult(normalized, detectedFormat)
    }

    @Synchronized
    fun reset() {
        lastValue = null
    }
}