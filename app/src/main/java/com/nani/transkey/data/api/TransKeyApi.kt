package com.nani.transkey.data.api

import com.nani.transkey.data.model.ChatRequest
import com.nani.transkey.data.model.ChatResponse
import com.nani.transkey.data.model.TransliterationRequest
import com.nani.transkey.data.model.TransliterationResponse
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.POST

interface TransKeyApi {

    @GET("/api/health")
    suspend fun health(): Map<String, String>

    @POST("/api/transliterate")
    suspend fun transliterate(@Body body: TransliterationRequest): TransliterationResponse

    @POST("/api/chat")
    suspend fun chat(@Body body: ChatRequest): ChatResponse
}
