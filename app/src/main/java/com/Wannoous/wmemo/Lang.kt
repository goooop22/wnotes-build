package com.Wannoous.wmemo

import androidx.compose.runtime.mutableStateOf
import java.util.Locale

/** 0 = follow the device, 1 = العربية, 2 = English. */
const val LANG_AUTO = 0
const val LANG_AR = 1
const val LANG_EN = 2

/** The language the UI is drawn in right now: "ar" or "en". */
val uiLang = mutableStateOf("ar")

fun isEn(): Boolean = uiLang.value == "en"

/** Picks the text for the current language. Every on-screen string goes through here. */
fun s(ar: String, en: String): String = if (uiLang.value == "en") en else ar

fun langLocale(): Locale = if (isEn()) Locale.US else Locale("ar")

fun resolveLang(mode: Int): String = when (mode) {
    LANG_AR -> "ar"
    LANG_EN -> "en"
    else -> if (Locale.getDefault().language == "ar") "ar" else "en"
}

fun langIndex(mode: Int): Int = when (mode) {
    LANG_AR -> 1
    LANG_EN -> 2
    else -> 0
}
