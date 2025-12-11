package com.example.settingstemplate.model

import android.content.Context
import android.content.SharedPreferences
import android.util.Log
import android.widget.Toast
import com.example.settingstemplate.utils.SettingSaver
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import okhttp3.*
import org.json.JSONObject
import java.io.IOException

/**
 * TokenManager is a singleton object responsible for:
 * 1. Saving Azure AD credentials and access tokens securely in SharedPreferences
 * 2. Requesting access tokens from Microsoft Identity platform using client credentials
 */
object TokenManager {
    // SharedPreferences file name
    private const val PREFS_NAME = "azure_prefs"

    // Keys for saving tenant, client info, token, and expiry
    private const val KEY_TENANT_ID = "tenant_id"
    private const val KEY_CLIENT_ID = "client_id"
    private const val KEY_CLIENT_SECRET = "client_secret"
    private const val KEY_ACCESS_TOKEN = "access_token"
    private const val KEY_TOKEN_EXPIRY = "token_expiry"

    /**
     * Save Azure AD credentials and access token to SharedPreferences
     * @param tenantId Azure Tenant ID
     * @param clientId Azure App Client ID
     * @param clientSecret Azure App Client Secret
     * @param accessToken OAuth2 access token
     * @param expiry Expiration timestamp in milliseconds
     */
    fun saveCredentials(
        context: Context,
        tenantId: String,
        clientId: String,
        clientSecret: String,
        accessToken: String,
        expiry: Long
    ) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit()
            .putString(KEY_TENANT_ID, tenantId)
            .putString(KEY_CLIENT_ID, clientId)
            .putString(KEY_CLIENT_SECRET, clientSecret)
            .putString(KEY_ACCESS_TOKEN, accessToken)
            .putLong(KEY_TOKEN_EXPIRY, expiry)
            .apply() // Save asynchronously

        Log.d("TokenManager", "✅ Credentials + token saved successfully")
    }

    /**
     * Request an access token from Azure AD using client credentials flow
     * @param tenantId Azure Tenant ID
     * @param clientId Azure App Client ID
     * @param clientSecret Azure App Client Secret
     * @param callback Returns Result<Pair<accessToken, expiry>>
     */
    fun getAccessTokenDirect(
        tenantId: String,
        clientId: String,
        clientSecret: String,
        callback: (Result<Pair<String, Long>>) -> Unit
    ) {
        val client = OkHttpClient() // OkHttp client to perform HTTP requests

        // Azure OAuth2 token endpoint
        val tokenUrl = "https://login.microsoftonline.com/$tenantId/oauth2/v2.0/token"

        // Request body using client credentials
        val formBody = FormBody.Builder()
            .add("client_id", clientId)
            .add("scope", "https://api.businesscentral.dynamics.com/.default") // BC API scope
            .add("client_secret", clientSecret)
            .add("grant_type", "client_credentials") // Client credentials flow
            .build()

        // Build HTTP POST request
        val request = Request.Builder()
            .url(tokenUrl)
            .post(formBody)
            .addHeader("Content-Type", "application/x-www-form-urlencoded")
            .build()

        // Make async request using enqueue
        client.newCall(request).enqueue(object : Callback {
            // Called if network request fails
            override fun onFailure(call: Call, e: IOException) {
                Log.e("TokenManager", "❌ Token request failed", e)
                callback(Result.failure(e))
            }

            // Called if response is received
            override fun onResponse(call: Call, response: Response) {
                response.use {
                    val body = response.body?.string() ?: ""

                    // Check if response is successful
                    if (!response.isSuccessful) {
                        Log.e("TokenManager", "❌ Invalid response: $body")
                        callback(Result.failure(Exception("Invalid credentials")))
                        return
                    }

                    // Parse JSON response
                    val json = JSONObject(body)
                    val token = json.getString("access_token") // Access token
                    val expiresIn = json.getLong("expires_in") // Expiration in seconds
                    val expiry = System.currentTimeMillis() + (expiresIn * 1000) // Convert to milliseconds timestamp

                    Log.d("TokenManager", "✅ Token received successfully")
                    callback(Result.success(Pair(token, expiry))) // Return token + expiry
                }
            }
        })
    }
}
