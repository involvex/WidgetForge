package com.example.firebase

import android.content.Context
import android.content.Intent
import android.util.Log
import com.google.firebase.FirebaseApp
import com.google.firebase.FirebaseOptions
import com.google.firebase.appcheck.FirebaseAppCheck
import com.google.firebase.appcheck.debug.DebugAppCheckProviderFactory
import com.google.firebase.appcheck.recaptcha.RecaptchaAppCheckProviderFactory
import dev.involvex.BuildConfig

private const val TAG = "AppCheckInit"
private const val DEBUG_TOKEN_EXTRA = "FIREBASE_APPCHECK_DEBUG_TOKEN"
private const val DEBUG_STORE_PREFIX = "com.google.firebase.appcheck.debug.store."
private const val DEBUG_SECRET_KEY = "com.google.firebase.appcheck.debug.DEBUG_SECRET"
private const val RECAPTCHA_SITE_KEY_RES = "recaptcha_site_key"

private val firebaseInitLock = Any()

@Volatile
private var appCheckInstalled = false

fun hasDefaultFirebaseApp(context: Context): Boolean {
  val appContext = context.applicationContext ?: context
  return FirebaseApp.getApps(appContext).any { it.name == FirebaseApp.DEFAULT_APP_NAME }
}

fun ensureFirebaseInitialized(context: Context): Boolean {
  val appContext = context.applicationContext ?: context
  synchronized(firebaseInitLock) {
    if (FirebaseApp.getApps(appContext).any { it.name == FirebaseApp.DEFAULT_APP_NAME }) {
      return true
    }

    val initialized =
      runCatching { FirebaseApp.initializeApp(appContext) }
        .onFailure { Log.e(TAG, "Default FirebaseApp.initializeApp failed.", it) }
        .getOrNull()
    if (initialized != null) {
      Log.d(TAG, "Default FirebaseApp initialized via FirebaseOptions.fromResource.")
      return true
    }

    val fallbackOptions = buildFirebaseOptionsFromResources(appContext)
    if (fallbackOptions != null) {
      return runCatching {
          FirebaseApp.initializeApp(appContext, fallbackOptions, FirebaseApp.DEFAULT_APP_NAME)
        }
        .onSuccess { Log.d(TAG, "Default FirebaseApp initialized via resource fallback.") }
        .onFailure { Log.e(TAG, "Fallback FirebaseApp initialization failed.", it) }
        .getOrNull() != null
    }

    Log.e(
      TAG,
      "Missing Firebase string resources (google_app_id / google_api_key) in package ${appContext.packageName}.",
    )
    return false
  }
}

fun ensureFirebaseAndAppCheck(context: Context, intent: Intent? = null): Boolean {
  if (!ensureFirebaseInitialized(context)) {
    return false
  }
  if (!appCheckInstalled) {
    configureAppCheck(context, intent)
  }
  return true
}

fun firebaseNotConfiguredMessage(context: Context): String =
  "Firebase is not initialized for ${context.packageName}. " +
    "Rebuild the app with the updated app/google-services.json, or switch to a custom API key provider below."

private fun buildFirebaseOptionsFromResources(context: Context): FirebaseOptions? {
  val candidatePackages =
    listOf(context.packageName, BuildConfig.APPLICATION_ID, "dev.involvex").distinct()

  fun readString(resName: String): String? {
    for (pkg in candidatePackages) {
      val resId = context.resources.getIdentifier(resName, "string", pkg)
      if (resId != 0) {
        val value = runCatching { context.getString(resId) }.getOrNull()
        if (!value.isNullOrBlank()) return value
      }
    }
    return null
  }

  val appId = readString("google_app_id") ?: return null
  val apiKey = readString("google_api_key") ?: return null

  return FirebaseOptions.Builder()
    .setApplicationId(appId)
    .setApiKey(apiKey)
    .apply {
      readString("project_id")?.let(::setProjectId)
      readString("gcm_defaultSenderId")?.let(::setGcmSenderId)
      readString("google_storage_bucket")?.let(::setStorageBucket)
      readString("firebase_database_url")?.let(::setDatabaseUrl)
      readString("ga_trackingId")?.let(::setGaTrackingId)
      // Firebase still exposes recaptcha site key only through this deprecated builder method.
      @Suppress("DEPRECATION")
      readString(RECAPTCHA_SITE_KEY_RES)?.let(::setRecaptchaSiteKey)
    }
    .build()
}

fun configureAppCheck(context: Context, intent: Intent?) {
  try {
    if (!ensureFirebaseInitialized(context)) {
      Log.e(TAG, "Skipping App Check setup because default FirebaseApp could not be initialized.")
      return
    }

    if (BuildConfig.DEBUG) {
      val debugToken = intent?.getStringExtra(DEBUG_TOKEN_EXTRA)
      if (!debugToken.isNullOrEmpty()) {
        val persistenceKey = FirebaseApp.getInstance().persistenceKey
        val prefs =
          context.getSharedPreferences("$DEBUG_STORE_PREFIX$persistenceKey", Context.MODE_PRIVATE)
        prefs.edit().putString(DEBUG_SECRET_KEY, debugToken).commit()
        Log.d(TAG, "App Check debug secret configured successfully.")
      } else {
        Log.w(TAG, "No debug token found in Intent extra.")
      }

      FirebaseAppCheck.getInstance()
        .installAppCheckProviderFactory(DebugAppCheckProviderFactory.getInstance())
      appCheckInstalled = true
      Log.d(TAG, "DebugAppCheckProviderFactory installed.")
    } else {
      val resId =
        context.resources.getIdentifier(RECAPTCHA_SITE_KEY_RES, "string", context.packageName)
      if (resId != 0) {
        val siteKey = context.getString(resId)
        if (siteKey.isNotBlank()) {
          FirebaseAppCheck.getInstance()
            .installAppCheckProviderFactory(RecaptchaAppCheckProviderFactory.getInstance(siteKey))
          appCheckInstalled = true
          Log.d(TAG, "RecaptchaAppCheckProviderFactory installed.")
        } else {
          Log.e(TAG, "recaptcha_site_key resource string is blank.")
        }
      } else {
        Log.e(TAG, "recaptcha_site_key string resource not found in package.")
      }
    }
  } catch (e: Exception) {
    Log.e(TAG, "Failed to initialize Firebase App Check", e)
  }
}

