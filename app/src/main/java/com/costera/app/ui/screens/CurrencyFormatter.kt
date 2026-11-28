package com.costera.app.ui.screens

import java.text.NumberFormat
import java.util.Locale

internal fun currency(value: Double): String =
    NumberFormat.getCurrencyInstance(Locale.Builder().setLanguage("en").setRegion("IN").build()).format(value)
