package com.example.core

import android.util.Log
import com.example.BuildConfig
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import org.json.JSONArray
import org.json.JSONObject
import java.util.Locale

enum class OperationType(val value: String) {
    CREATE("create"),
    UPDATE("update"),
    DELETE("delete"),
    LIST("list"),
    GET("get"),
    WRITE("write"),
}

fun handleFirestoreError(
    exception: Throwable,
    operationType: OperationType,
    path: String?,
): String {
    val causes = generateSequence(exception) { it.cause }
    val fsError = causes.filterIsInstance<FirebaseFirestoreException>().firstOrNull()
    val rootError = fsError
        ?: causes.firstOrNull { it !is CancellationException }
        ?: exception

    val currentUser = FirebaseAuth.getInstance().currentUser

    val providerInfoList = currentUser?.providerData?.map { provider ->
        JSONObject().apply {
            put("providerId", provider.providerId)
            if (BuildConfig.DEBUG) {
                put("email", provider.email)
            }
        }
    } ?: emptyList()

    val authInfoJson = JSONObject().apply {
        put("hasUser", currentUser != null)
        put("userId", currentUser?.uid)
        if (BuildConfig.DEBUG) {
            put("email", currentUser?.email)
        }
        put("emailVerified", currentUser?.isEmailVerified)
        put("tenantId", currentUser?.tenantId)
        put("providerInfo", JSONArray(providerInfoList))
    }

    val errorDetail = if (BuildConfig.DEBUG) {
        rootError.message ?: rootError.javaClass.simpleName
    } else {
        fsError?.code?.name ?: rootError.javaClass.simpleName
    }

    val errorInfoJson = JSONObject().apply {
        put("error", errorDetail)
        put("operationType", operationType.value)
        put("path", path)
        put("authInfo", authInfoJson)
    }

    val jsonString = errorInfoJson.toString()
    Log.e("FirestoreError", "Firestore Error: $jsonString")
    return jsonString
}

fun Throwable.toUserFriendlyFirestoreMessage(fallback: String): String {
    val causes = generateSequence(this) { it.cause }
    val fsError = causes.filterIsInstance<FirebaseFirestoreException>().firstOrNull()
    if (fsError != null) {
        val raw = fsError.message.orEmpty()
        if (raw.contains("Quota exceeded", ignoreCase = true)) {
            return "Daily database quota exceeded. It resets tomorrow."
        }
        return when (fsError.code) {
            FirebaseFirestoreException.Code.PERMISSION_DENIED ->
                "You do not have permission for this action."
            FirebaseFirestoreException.Code.UNAUTHENTICATED ->
                "Your session expired. Please sign in again."
            FirebaseFirestoreException.Code.UNAVAILABLE ->
                "Service temporarily unavailable. Check your connection and try again."
            FirebaseFirestoreException.Code.DEADLINE_EXCEEDED ->
                "Request timed out. Please try again."
            FirebaseFirestoreException.Code.NOT_FOUND ->
                "The requested record was not found."
            FirebaseFirestoreException.Code.RESOURCE_EXHAUSTED ->
                "Too many requests right now. Please wait a moment and try again."
            FirebaseFirestoreException.Code.ABORTED ->
                "The record changed while saving. Please try again."
            FirebaseFirestoreException.Code.FAILED_PRECONDITION ->
                "This action could not be completed in the current state."
            else -> fallback
        }
    }
    // Preserve deliberate validation messages raised via require(...) / check(...) in repositories.
    val validation = causes.firstOrNull { it is IllegalArgumentException || it is IllegalStateException }
    val validationMessage = validation?.message?.trim()
    if (!validationMessage.isNullOrEmpty() && validationMessage.length <= 240) {
        return validationMessage
    }
    return fallback
}

/**
 * Maps AI SDK/network failures to fixed, safe messages without echoing raw upstream payloads.
 */
fun Throwable.toUserFriendlyAiMessage(fallback: String): String {
    val low = message.orEmpty().lowercase(Locale.US)
    return when {
        "app check" in low || "403" in low || "401" in low || "permission" in low || "unauthenticated" in low ->
            "App verification failed for AI features. Please reopen the app and try again."
        "429" in low || "quota" in low || "rate limit" in low || "resource exhausted" in low ->
            "AI service is temporarily busy. Please wait a moment and try again."
        "503" in low || "unavailable" in low || "overloaded" in low ->
            "AI service is temporarily unavailable. Please try again shortly."
        "network" in low || "unable to resolve host" in low || "failed to connect" in low || "socket" in low ->
            "Network error while contacting the AI service. Check your connection and try again."
        else -> fallback
    }
}
