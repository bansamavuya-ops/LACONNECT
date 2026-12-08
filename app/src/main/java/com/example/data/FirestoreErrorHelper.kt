package com.example.data

import android.util.Log
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import org.json.JSONArray
import org.json.JSONObject

enum class OperationType(val value: String) {
  CREATE("create"),
  UPDATE("update"),
  DELETE("delete"),
  LIST("list"),
  GET("get"),
  WRITE("write"),
}

fun handleFirestoreError(
  error: Exception,
  operationType: OperationType,
  path: String?,
) {
  val currentUser = Firebase.auth.currentUser
  val providerList = JSONArray()
  currentUser?.providerData?.forEach { profile ->
    providerList.put(
      JSONObject().apply {
        put("providerId", profile.providerId)
        put("displayName", profile.displayName ?: JSONObject.NULL)
        put("photoUrl", profile.photoUrl?.toString() ?: JSONObject.NULL)
      }
    )
  }

  val errJson =
    JSONObject().apply {
      put("error", error.message ?: "Unknown Firestore error")
      put("operationType", operationType.value)
      put("path", path ?: JSONObject.NULL)
      put(
        "authInfo",
        JSONObject().apply {
          put("userId", currentUser?.uid ?: JSONObject.NULL)
          put("displayName", currentUser?.displayName ?: JSONObject.NULL)
          put("providerInfo", providerList)
        },
      )
    }
  Log.e("FirestoreError", errJson.toString())
}
