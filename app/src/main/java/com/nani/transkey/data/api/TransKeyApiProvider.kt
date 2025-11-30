package com.nani.transkey.data.api

object TransKeyApiProvider {
    val api: TransKeyApi by lazy {
        ApiClient.retrofit.create(TransKeyApi::class.java)
    }
}
