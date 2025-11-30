package com.nani.transkey.data.model

data class TransliterationRequest(
    val text: String,
    val source_lang: String,
    val target_lang: String,
    val mode: String
)

data class TransliterationCandidate(
    val text: String,
    val score: Double? = null
)

data class TransliterationResponse(
    val input_text: String,
    val primary: String,
    val candidates: List<TransliterationCandidate>,
    val source_lang: String,
    val target_lang: String,
    val mode: String,
    val provider: String
)
