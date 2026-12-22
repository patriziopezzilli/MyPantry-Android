package com.patriziopezzilli.mypantry.ui.screens.scanner

import com.patriziopezzilli.mypantry.services.ProductInfo

sealed class ScanResult {
    data class Product(val info: ProductInfo, val barcode: String) : ScanResult()
    data class Manual(val barcode: String?) : ScanResult()
}

sealed class ScannerState {
    data object Scanning : ScannerState()
    data class LookingUp(val barcode: String) : ScannerState()
    data class Found(val barcode: String, val info: ProductInfo) : ScannerState()
    data class NotFound(val barcode: String) : ScannerState()
    data class Failed(val barcode: String) : ScannerState()
}
