package com.costera.app.domain

import com.google.mlkit.vision.barcode.common.Barcode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertNotNull
import org.junit.Test

class BarcodeResultHandlerTest {
    @Test fun acceptsValueAndFormat() {
        val result = BarcodeResultGate().accept("  0123456789012 ", BarcodeFormatLabel.EAN_13)
        assertEquals(BarcodeScanResult("0123456789012", BarcodeFormatLabel.EAN_13), result)
    }

    @Test fun rejectsEmptyAndUnsupportedResults() {
        val gate = BarcodeResultGate()
        assertNull(gate.accept("  ", BarcodeFormatLabel.QR_CODE))
        assertNull(gate.accept("123", null))
    }

    @Test fun suppressesDuplicateValuesUntilReset() {
        val gate = BarcodeResultGate()
        assertNotNull(gate.accept("123", BarcodeFormatLabel.UPC_A))
        assertNull(gate.accept("123", BarcodeFormatLabel.UPC_A))
        gate.reset()
        assertNotNull(gate.accept("123", BarcodeFormatLabel.UPC_A))
    }

    @Test fun mapsSupportedMlKitFormats() {
        assertEquals(BarcodeFormatLabel.EAN_13, BarcodeFormatLabel.fromMlKit(Barcode.FORMAT_EAN_13))
        assertEquals(BarcodeFormatLabel.EAN_8, BarcodeFormatLabel.fromMlKit(Barcode.FORMAT_EAN_8))
        assertEquals(BarcodeFormatLabel.UPC_A, BarcodeFormatLabel.fromMlKit(Barcode.FORMAT_UPC_A))
        assertEquals(BarcodeFormatLabel.UPC_E, BarcodeFormatLabel.fromMlKit(Barcode.FORMAT_UPC_E))
        assertEquals(BarcodeFormatLabel.QR_CODE, BarcodeFormatLabel.fromMlKit(Barcode.FORMAT_QR_CODE))
        assertNull(BarcodeFormatLabel.fromMlKit(Barcode.FORMAT_CODE_128))
    }
}