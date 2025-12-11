package com.example.settingstemplate.model

import android.content.Context
import android.os.Environment
import android.os.Handler
import android.os.Looper
import android.util.Log
import android.widget.Toast
import com.android.volley.toolbox.JsonObjectRequest
import com.android.volley.toolbox.StringRequest
import com.android.volley.toolbox.Volley
import com.example.settingstemplate.utils.SettingSaver
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

/**
 * BCApiService is a singleton object that handles all interactions
 * with the Microsoft Business Central API, including:
 * 1. Fetching environments
 * 2. Fetching companies
 * 3. Testing connection
 * 4. Returning configured connection details
 */
object BCApiService {
    /**
     * Retrieves the saved connection configuration from local storage.
     * Returns a Triple of (full API base URL, company ID, company name).
     * Uses SettingSaver to read saved credentials and configuration.
     */
    public suspend fun getConnectionConfig(context: Context): Triple<String, String, String> {
        val settings = SettingSaver.getSettings(context)

        val baseUrl = settings?.baseUrl ?: error("Base URL not configured")
        val tenantId = settings?.tenantId ?: error("Tenant ID not configured")
        val environment = settings?.environment ?: error("Environment not configured")
        val companyName = settings?.company ?: error("Company not selected")
        val companyId = settings.companyId ?: error("Company not selected")

        // Show Toasts if any critical value is missing (helps user know what to fix)
        if (baseUrl.isNullOrBlank()) {
            Toast.makeText(context, "Base URL not configured", Toast.LENGTH_LONG).show()
        }
        if (tenantId.isNullOrBlank()) {
            Toast.makeText(context, "Tenant ID not configured", Toast.LENGTH_LONG).show()
        }
        if (environment.isNullOrBlank()) {
            Toast.makeText(context, "Environment not configured", Toast.LENGTH_LONG).show()
        }
        if (companyName.isNullOrBlank() || companyId.isNullOrBlank()) {
            Toast.makeText(context, "Company not selected or missing ID", Toast.LENGTH_LONG).show()
        }

        val fullBaseUrl = "$baseUrl/$tenantId/$environment/api/v2.0"
        Log.d("FULL_URL", fullBaseUrl)

        return Triple(fullBaseUrl, companyId, companyName)
    }

    /**
     * Fetches the list of environments for a given tenant using Volley.
     * Requires tenantId, clientId, clientSecret to request a token first.
     * Returns a list of Pair(friendlyName, environmentName).
     */
    suspend fun fetchEnvironmentsVolley(
        context: Context,
        tenantId: String,
        clientId: String,
        clientSecret: String
    ): List<Pair<String, String>> = suspendCancellableCoroutine { cont ->
        CoroutineScope(Dispatchers.IO).launch {
            Log.d("FETCH_ENVIRONMENTS", "Starting environment fetch...")

            // Validate credentials
            if (clientId.isBlank() || clientSecret.isBlank()) {
                Log.e("FETCH_ENVIRONMENTS", "Client ID or Secret missing")
                cont.resume(emptyList())
                return@launch
            }

            // Get access token
            TokenManager.getAccessTokenDirect(tenantId, clientId, clientSecret) { tokenResult ->
                tokenResult.onSuccess { (token, expiry) ->
                    Log.d("FETCH_ENVIRONMENTS", "✅ Token retrieved, expires at $expiry")

                    val queue = Volley.newRequestQueue(context)
                    val url =
                        "https://api.businesscentral.dynamics.com/admin/v2.16/applications/businesscentral/environments"
                    Log.d("FETCH_ENVIRONMENTS", "Fetching from URL: $url")

                    // API request to fetch environments
                    val request = object : JsonObjectRequest(
                        Method.GET, url, null,
                        { response ->
                            try {
                                Log.d("FETCH_ENVIRONMENTS", "✅ Response: ${response.toString(2)}")

                                val values = response.optJSONArray("value") ?: org.json.JSONArray()
                                val environments = mutableListOf<Pair<String, String>>()

                                // Parse each environment
                                for (i in 0 until values.length()) {
                                    val obj = values.getJSONObject(i)
                                    val name = obj.optString("friendlyName", "")
                                    val type = obj.optString("type", "")
                                    val envName = obj.optString("name", "")
                                    val displayName = envName
                                    if (name.isNotBlank()) environments.add(name to displayName)
                                }

                                Log.d("FETCH_ENVIRONMENTS", "✅ Parsed environments: $environments")
                                if (!cont.isCompleted) cont.resume(environments)
                            } catch (e: Exception) {
                                Log.e("FETCH_ENVIRONMENTS", "❌ Parse error", e)
                                if (!cont.isCompleted) cont.resume(emptyList())
                            }
                        },
                        { error ->
                            val msg = error.networkResponse?.data?.let { String(it) } ?: error.message
                            Log.e("FETCH_ENVIRONMENTS", "❌ Network error: $msg", error)
                            if (!cont.isCompleted) cont.resume(emptyList())
                        }
                    ) {
                        // Set Authorization header
                        override fun getHeaders(): MutableMap<String, String> = mutableMapOf(
                            "Authorization" to "Bearer $token",
                            "Accept" to "application/json"
                        )
                    }

                    queue.add(request)
                }

                // Token retrieval failure
                tokenResult.onFailure { e ->
                    Log.e("FETCH_ENVIRONMENTS", "❌ Token retrieval failed: ${e.message}", e)
                    if (!cont.isCompleted) cont.resume(emptyList())
                }
            }
        }
    }

    /**
     * Tests the connection to Business Central by requesting an access token
     * and hitting the environments API endpoint. Returns true if successful.
     */
    suspend fun testConnectionVolley(
        context: Context,
        baseUrl: String,
        tenantId: String,
        clientId: String,
        clientSecret: String
    ): Boolean = suspendCancellableCoroutine { cont ->
        CoroutineScope(Dispatchers.IO).launch {

            Log.d("TEST_CONNECTION", "Starting connection test...")

            if (clientId.isNullOrBlank() || clientSecret.isNullOrBlank()) {
                Log.e("TEST_CONNECTION", "Client ID or Client Secret missing in settings")
                cont.resume(false)
                return@launch
            }

            Log.d("TEST_CONNECTION", "Requesting access token for tenant: $tenantId")
            TokenManager.getAccessTokenDirect(tenantId, clientId, clientSecret) { tokenResult ->
                tokenResult.onSuccess { (token, expiry) ->
                    Log.d("TEST_CONNECTION", "Access token retrieved successfully, expires at $expiry")

                    val queue = Volley.newRequestQueue(context)
                    val url = "https://api.businesscentral.dynamics.com/admin/v2.16/applications/businesscentral/environments"
                    Log.d("TEST_CONNECTION", "Testing URL: $url")

                    val request = object : JsonObjectRequest(
                        Method.GET, url, null,
                        { response ->
                            Log.d("TEST_CONNECTION", "Response received: ${response.toString()}")
                            if (!cont.isCompleted) cont.resume(true) // Successful connection
                        },
                        { error ->
                            val msg = error.networkResponse?.data?.let { String(it) } ?: error.message
                            Log.e("TEST_CONNECTION", "Error during request: $msg")
                            if (!cont.isCompleted) cont.resume(false)
                        }
                    ) {
                        override fun getHeaders(): MutableMap<String, String> = mutableMapOf(
                            "Authorization" to "Bearer $token",
                            "Content-Type" to "application/json"
                        )
                    }

                    queue.add(request)
                }

                // Token failure
                tokenResult.onFailure { e ->
                    Log.e("TEST_CONNECTION", "Failed to get access token: ${e.message}", e)
                    if (!cont.isCompleted) cont.resume(false)
                }
            }
        }
    }

    /**
     * Fetches all companies for a given environment using Volley.
     * Requires saved client credentials to request an access token.
     * Returns a list of Pair(companyId, companyName)
     */
    suspend fun fetchCompaniesVolley(
        context: Context,
        baseUrl: String,
        tenantId: String,
        environment: String
    ): List<Pair<String, String>> = suspendCancellableCoroutine { cont ->

        CoroutineScope(Dispatchers.IO).launch {
            val settings = SettingSaver.getSettings(context)
            val clientId = settings?.clientId
            val clientSecret = settings?.clientSecret

            if (clientId == null || clientSecret == null) {
                if (!cont.isCompleted) cont.resume(emptyList())
                return@launch
            }

            // Request access token
            TokenManager.getAccessTokenDirect(
                tenantId = tenantId,
                clientId = clientId,
                clientSecret = clientSecret
            ) { result ->
                result.onSuccess { (token, expiry) ->
                    val queue = Volley.newRequestQueue(context)
                    val url = "$baseUrl/$tenantId/$environment/api/v2.0/companies"

                    val request = object : JsonObjectRequest(
                        Method.GET,
                        url,
                        null,
                        { response ->
                            try {
                                val values = response.optJSONArray("value") ?: org.json.JSONArray()
                                val companies = mutableListOf<Pair<String, String>>()

                                // Parse company ID and name
                                for (i in 0 until values.length()) {
                                    val obj = values.getJSONObject(i)
                                    val id = obj.optString("id", "")
                                    val displayName = obj.optString("displayName", "")
                                    val name = obj.optString("name", "")
                                    val finalName = if (displayName.isNotBlank()) displayName else name
                                    if (id.isNotBlank()) companies.add(id to finalName)
                                }

                                if (!cont.isCompleted) cont.resume(companies)
                            } catch (e: Exception) {
                                Log.e("FETCH_COMPANIES", "❌ Parsing error", e)
                                if (!cont.isCompleted) cont.resume(emptyList())
                            }
                        },
                        { error ->
                            Log.e("FETCH_COMPANIES", "❌ API Error", error)
                            if (!cont.isCompleted) cont.resume(emptyList())
                        }
                    ) {
                        override fun getHeaders(): MutableMap<String, String> {
                            return mutableMapOf(
                                "Authorization" to "Bearer $token",
                                "Content-Type" to "application/json"
                            )
                        }
                    }

                    queue.add(request)
                }

                result.onFailure { e ->
                    Log.e("FETCH_COMPANIES", "❌ Token retrieval failed", e)
                    if (!cont.isCompleted) cont.resume(emptyList())
                }
            }
        }
    }
}
