package com.nani.transkey

data class TransliterationHistoryItem(
    val input: String,
    val output: String,
    val lang: String,
    val mode: String
)
