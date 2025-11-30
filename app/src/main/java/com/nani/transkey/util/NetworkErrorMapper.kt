package com.nani.transkey.util

import retrofit2.HttpException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import javax.net.ssl.SSLHandshakeException

object NetworkErrorMapper {

    fun toUserMessage(e: Throwable): String {
        return when (e) {
            is UnknownHostException -> {
                // DNS / host not found — usually backend is down or URL wrong
                "Cannot reach TransKey server. Check if your laptop backend is running and connected to the same network."
            }

            is SocketTimeoutException -> {
                "The request took too long. Please check your internet or try again."
            }

            is SSLHandshakeException -> {
                "Secure connection failed. Please verify your server certificate / HTTPS setup."
            }

            is HttpException -> {
                when (e.code()) {
                    400 -> "The server could not understand the request (400)."
                    401 -> "Unauthorized (401). Check API keys or auth."
                    403 -> "Access forbidden (403)."
                    404 -> "Service not found on server (404)."
                    500, 502, 503, 504 -> "Server error (${e.code()}). Please try again later."
                    else -> "Server responded with error code ${e.code()}."
                }
            }

            else -> {
                // Fallback – last resort
                "Something went wrong: ${e.localizedMessage ?: "Unknown error"}"
            }
        }
    }
}
