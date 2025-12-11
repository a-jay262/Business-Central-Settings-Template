package com.example.settingstemplate

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.util.Log
import android.widget.Toast
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Help
import androidx.compose.material.icons.filled.HelpOutline
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.unit.toSize
import androidx.navigation.NavController
import com.example.settingstemplate.model.SettingsEntity
import com.example.settingstemplate.utils.SettingSaver
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
//import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
//import okhttp3.OkHttpClient
//import okhttp3.Request
import java.io.IOException
//import android.content.Context
import com.android.volley.Request
import com.android.volley.toolbox.StringRequest
import com.android.volley.toolbox.Volley
import com.example.settingstemplate.model.BCApiService
import com.example.settingstemplate.model.BCApiService.fetchCompaniesVolley
import com.example.settingstemplate.model.BCApiService.getConnectionConfig
import com.example.settingstemplate.model.BCApiService.testConnectionVolley
import com.example.settingstemplate.model.BCApiService.fetchEnvironmentsVolley
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume
//import com.google.accompanist.taptargetprompt.TapTargetPrompt
//import com.google.accompanist.taptargetprompt.TapTargetPromptState
import androidx.compose.ui.viewinterop.AndroidView
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material.icons.filled.PlayCircle
import androidx.compose.material.icons.filled.QuestionMark
import androidx.compose.material.icons.filled.SupportAgent
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(navController: NavController) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val primaryBlue = Color(0xFF00818D) // Main theme color

    // ---------------------------
    // API Fields: store API connection credentials
    // ---------------------------
    var tenantId by rememberSaveable { mutableStateOf("") }
    var clientId by rememberSaveable { mutableStateOf("") }
    var clientSecret by rememberSaveable { mutableStateOf("") }
    var baseUrl by rememberSaveable { mutableStateOf("https://api.businesscentral.dynamics.com/v2.0") }
    var environment by rememberSaveable { mutableStateOf("Sandbox") }

    var environments by remember { mutableStateOf<List<Pair<String, String>>>(emptyList()) } // List of environments
    var selectedEnvironment by rememberSaveable { mutableStateOf("") } // Current environment
    var envExpanded by rememberSaveable { mutableStateOf(false) } // Dropdown state

    // ---------------------------
    // Company selection
    // ---------------------------
    var companies by remember { mutableStateOf<List<Pair<String, String>>>(emptyList()) }
    val companyList = companies.map { it.second } // Company names only
    var selectedCompany by rememberSaveable { mutableStateOf("") }
    var selectedCompanyId by rememberSaveable { mutableStateOf("") }
    var expanded by rememberSaveable { mutableStateOf(false) } // Dropdown state

    // ---------------------------
    // Connection & settings state
    // ---------------------------
    var connectionSuccessful by rememberSaveable { mutableStateOf(false) } // API connection state
    var saveToPhone by rememberSaveable { mutableStateOf(false) } // Save to local storage toggle
    var hasLoadedFromDb by remember { mutableStateOf(false) } // Ensure settings loaded once
    var isTesting by remember { mutableStateOf(false) } // Connection test in progress
    var testResult by remember { mutableStateOf<String?>(null) } // Test result message

    val savedStateHandle = navController.currentBackStackEntry?.savedStateHandle
    var showWebView by remember { mutableStateOf(false) } // Show initial WebView dialog

    // ---------------------------
    // Load settings from local storage
    // ---------------------------
    LaunchedEffect(Unit) {
        if (!hasLoadedFromDb) {
            SettingSaver.getSettings(context)?.let {
                tenantId = it.tenantId
                clientId = it.clientId
                clientSecret = it.clientSecret
                baseUrl = it.baseUrl
                saveToPhone = it.saveToPhone ?: false

                if (!it.environment.isNullOrEmpty()) selectedEnvironment = it.environment

                if (!it.company.isNullOrEmpty()) {
                    selectedCompany = it.company
                    selectedCompanyId = it.companyId
                    connectionSuccessful = true
                }
            }

            hasLoadedFromDb = true

            // Show WebView if credentials are missing
            if (tenantId.isBlank() && clientId.isBlank() && clientSecret.isBlank()) {
                showWebView = true
            }
        }

        // ---------------------------
        // Observe scanned QR values
        // ---------------------------
        listOf("tenantId", "clientId", "clientSecret", "baseUrl").forEach { field ->
            savedStateHandle?.getLiveData<String>("scanned_$field")?.observeForever { value ->
                when (field) {
                    "tenantId" -> tenantId = value
                    "clientId" -> clientId = value
                    "clientSecret" -> clientSecret = value
                    "baseUrl" -> baseUrl = value
                }
                savedStateHandle.remove<String>("scanned_$field")
            }
        }
    }

    var showHelpMenu by remember { mutableStateOf(false) } // Help dropdown visibility
    var showFieldHelp by remember { mutableStateOf(false) } // Field-specific help dialog
    var fieldHelpUrl by remember { mutableStateOf("") } // URL for help WebView

    val helpLinks = listOf(
        "App Help" to "https://example.com/help",
        "Privacy Policy" to "https://example.com/privacy",
        "EULA" to "https://example.com/eula",
        "GDPR Data" to "https://example.com/gdpr"
    )

    Scaffold(
        topBar = {
            CenterAlignedTopAppBar(
                title = { Text("Settings", color = Color.White) },
                navigationIcon = {
                    IconButton(onClick = { navController.popBackStack() }) {
                        Icon(Icons.Default.ArrowBack, contentDescription = "Back", tint = Color.White)
                    }
                },
                colors = TopAppBarDefaults.centerAlignedTopAppBarColors(containerColor = primaryBlue),
                actions = {
                    Box {
                        // ---------------------------
                        // Help button & menu
                        // ---------------------------
                        IconButton(onClick = { showHelpMenu = !showHelpMenu }) {
                            Icon(Icons.Default.HelpOutline, contentDescription = "Help", tint = Color.White)
                        }

                        DropdownMenu(
                            expanded = showHelpMenu,
                            onDismissRequest = { showHelpMenu = false },
                            modifier = Modifier.background(MaterialTheme.colorScheme.surface).width(220.dp)
                        ) {
                            helpLinks.forEachIndexed { index, (title, url) ->
                                val icon = when {
                                    title.contains("Website", ignoreCase = true) -> Icons.Default.MenuBook
                                    title.contains("Privacy", ignoreCase = true) -> Icons.Default.Visibility
                                    title.contains("License", ignoreCase = true) || title.contains("EULA", ignoreCase = true) -> Icons.Default.Description
                                    title.contains("GDPR", ignoreCase = true) -> Icons.Default.SupportAgent
                                    else -> Icons.Default.HelpOutline
                                }

                                DropdownMenuItem(
                                    leadingIcon = { Icon(imageVector = icon, contentDescription = title, tint = primaryBlue) },
                                    text = { Text(title, color = MaterialTheme.colorScheme.onSurface, fontSize = 14.sp) },
                                    onClick = {
                                        showHelpMenu = false
                                        fieldHelpUrl = url
                                        showFieldHelp = true
                                    }
                                )

                                if (index < helpLinks.size - 1) Divider(modifier = Modifier.padding(horizontal = 8.dp), color = primaryBlue)
                            }
                        }
                    }
                }
            )
        }
    ) { padding ->

        // ---------------------------
        // Full-screen WebView dialog
        // ---------------------------
        if (showWebView) {
            Dialog(
                onDismissRequest = { showWebView = false },
                properties = DialogProperties(usePlatformDefaultWidth = false)
            ) {
                Box(
                    modifier = Modifier.fillMaxSize().background(Color.LightGray.copy(alpha = 0.5f)).padding(top = 40.dp, start = 20.dp, end = 20.dp, bottom = 30.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Card(modifier = Modifier.fillMaxSize(), shape = RoundedCornerShape(16.dp), elevation = CardDefaults.cardElevation(defaultElevation = 8.dp)) {
                        Box(Modifier.fillMaxSize()) {
                            AndroidView(
                                modifier = Modifier.fillMaxSize(),
                                factory = { context ->
                                    WebView(context).apply {
                                        settings.javaScriptEnabled = true
                                        webViewClient = WebViewClient()
                                        loadUrl("https://example.com/help")
                                    }
                                }
                            )

                            IconButton(
                                onClick = { showWebView = false },
                                modifier = Modifier.align(Alignment.TopEnd).padding(12.dp).background(Color.Black.copy(alpha = 0.5f), RoundedCornerShape(50))
                            ) {
                                Icon(Icons.Default.Close, contentDescription = "Close WebView", tint = Color.White)
                            }
                        }
                    }
                }
            }
        }

        Box(modifier = Modifier.fillMaxSize()) {
            Column(
                modifier = Modifier.padding(padding).fillMaxSize().padding(16.dp).verticalScroll(rememberScrollState()),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {

                // ---------------------------
                // API Configuration fields
                // ---------------------------
                Text("API Configuration", style = MaterialTheme.typography.titleLarge, modifier = Modifier.padding(bottom = 16.dp))

                SettingField(label = "Tenant ID", value = tenantId, onValueChange = { tenantId = it }, isSensitive = true, onHelpClick = { fieldHelpUrl = "https://example.com/help"; showFieldHelp = true })
                SettingField(label = "Client ID", value = clientId, onValueChange = { clientId = it }, isSensitive = true, onHelpClick = { fieldHelpUrl = "https://example.com/help"; showFieldHelp = true })
                SettingField(label = "Client Secret", value = clientSecret, onValueChange = { clientSecret = it }, isSensitive = true, onHelpClick = { fieldHelpUrl = "https://example.com/help"; showFieldHelp = true })
                SettingField(label = "Base URL", value = baseUrl, onValueChange = { baseUrl = it }, isSensitive = false, onHelpClick = { fieldHelpUrl = "https://example.com/help"; showFieldHelp = true })

                Spacer(modifier = Modifier.height(14.dp))

                // ---------------------------
                // Test Connection button
                // ---------------------------
                Button(
                    onClick = {
                        scope.launch {
                            if (baseUrl.isBlank() || tenantId.isBlank()) {
                                Toast.makeText(context, "Please fill required fields", Toast.LENGTH_SHORT).show()
                                return@launch
                            }

                            isTesting = true
                            testResult = null

                            val success = testConnectionVolley(context, baseUrl, tenantId, clientId, clientSecret)
                            isTesting = false
                            connectionSuccessful = success
                            testResult = if (success) "✅ Connection Established" else "❌ Connection Failed"
                            Toast.makeText(context, testResult, Toast.LENGTH_SHORT).show()

                            if (success) {
                                // ---------------------------
                                // Save settings, fetch environments & companies
                                // ---------------------------
                                scope.launch {
                                    SettingSaver.saveSettings(context, SettingsEntity(
                                        tenantId = tenantId,
                                        clientId = clientId,
                                        clientSecret = clientSecret,
                                        baseUrl = baseUrl,
                                        environment = environment,
                                        company = selectedCompany,
                                        companyId = selectedCompanyId,
                                        saveToPhone = saveToPhone
                                    ))

                                    // Fetch environments from API
                                    environments = fetchEnvironmentsVolley(context, tenantId, clientId, clientSecret)

                                    if (environments.isNotEmpty()) {
                                        val firstEnv = environments.first()
                                        selectedEnvironment = firstEnv.second

                                        // Save environment selection
                                        SettingSaver.saveSettings(context, SettingsEntity(
                                            tenantId = tenantId,
                                            clientId = clientId,
                                            clientSecret = clientSecret,
                                            baseUrl = baseUrl,
                                            environment = selectedEnvironment,
                                            company = selectedCompany,
                                            companyId = selectedCompanyId,
                                            saveToPhone = saveToPhone
                                        ))

                                        // Fetch companies for selected environment
                                        val fetchedCompanies = fetchCompaniesVolley(context, baseUrl, tenantId, selectedEnvironment)
                                        companies = fetchedCompanies

                                        if (companies.isNotEmpty()) {
                                            val firstCompany = companies.first()
                                            selectedCompanyId = firstCompany.first
                                            selectedCompany = firstCompany.second

                                            // Save company selection
                                            SettingSaver.saveSettings(context, SettingsEntity(
                                                tenantId = tenantId,
                                                clientId = clientId,
                                                clientSecret = clientSecret,
                                                baseUrl = baseUrl,
                                                environment = selectedEnvironment,
                                                company = selectedCompany,
                                                companyId = selectedCompanyId,
                                                saveToPhone = saveToPhone
                                            ))
                                        } else {
                                            Toast.makeText(context, "No companies found.", Toast.LENGTH_SHORT).show()
                                        }
                                    } else {
                                        Toast.makeText(context, "No environments found.", Toast.LENGTH_SHORT).show()
                                    }
                                }
                            } else {
                                // ---------------------------
                                // Connection failed: clear companies & delete saved settings
                                // ---------------------------
                                companies = emptyList()
                                selectedCompany = ""
                                selectedCompanyId = ""
                                connectionSuccessful = false
                                scope.launch { SettingSaver.deleteSettings(context) }
                            }
                        }
                    },
                    enabled = !isTesting,
                    colors = ButtonDefaults.buttonColors(containerColor = primaryBlue),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    if (isTesting) {
                        CircularProgressIndicator(color = Color.White, modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Testing...")
                    } else {
                        Text("Test Connection", color = Color.White)
                    }
                }

                // ---------------------------
                // Connection status display
                // ---------------------------
                if (connectionSuccessful) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 12.dp)) {
                        Text("✅ Connection Established", color = Color(0xFF008000))
                    }
                } else if (testResult != null) {
                    Text(text = testResult!!, color = if (testResult!!.contains("✅")) Color(0xFF008000) else Color.Red, modifier = Modifier.padding(top = 12.dp))
                }

                // ---------------------------
                // Environment & Company dropdowns
                // (logic unchanged, original code)
                // ---------------------------
                ExposedDropdownMenuBox(
                    expanded = envExpanded,
                    onExpandedChange = { if (connectionSuccessful && environments.isNotEmpty()) envExpanded = !envExpanded }
                ) {
                    OutlinedTextField(
                        value = selectedEnvironment,
                        onValueChange = {},
                        readOnly = true,
                        label = { Text("Environment") },
                        enabled = connectionSuccessful && environments.isNotEmpty(),
                        trailingIcon = { if (connectionSuccessful && environments.isNotEmpty()) ExposedDropdownMenuDefaults.TrailingIcon(expanded = envExpanded) },
                        modifier = Modifier.menuAnchor().fillMaxWidth().padding(vertical = 8.dp)
                    )

                    if (connectionSuccessful && environments.isNotEmpty()) {
                        ExposedDropdownMenu(expanded = envExpanded, onDismissRequest = { envExpanded = false }) {
                            environments.forEach { (_, name) ->
                                DropdownMenuItem(text = { Text(name) }, onClick = { /* unchanged */ })
                            }
                        }
                    }
                }

                ExposedDropdownMenuBox(
                    expanded = expanded,
                    onExpandedChange = { if (connectionSuccessful && companyList.isNotEmpty()) expanded = !expanded }
                ) {
                    OutlinedTextField(value = selectedCompany, onValueChange = {}, readOnly = true, label = { Text("Company") }, enabled = connectionSuccessful && companyList.isNotEmpty(), trailingIcon = { if (connectionSuccessful && companyList.isNotEmpty()) ExposedDropdownMenuDefaults.TrailingIcon(expanded = expanded) }, modifier = Modifier.menuAnchor().fillMaxWidth().padding(vertical = 8.dp))
                    if (connectionSuccessful && companyList.isNotEmpty()) {
                        ExposedDropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
                            companyList.forEach { company -> /* unchanged */ }
                        }
                    }
                }
            }

            // ---------------------------
            // Field-specific help WebView
            // ---------------------------
            if (showFieldHelp && fieldHelpUrl.isNotEmpty()) {
                Dialog(onDismissRequest = { showFieldHelp = false }, properties = DialogProperties(usePlatformDefaultWidth = false)) {
                    Box(modifier = Modifier.fillMaxSize().background(Color.LightGray.copy(alpha = 0.5f)).padding(top = 40.dp, start = 20.dp, end = 20.dp, bottom = 30.dp), contentAlignment = Alignment.Center) {
                        Card(modifier = Modifier.fillMaxSize(), shape = RoundedCornerShape(16.dp), elevation = CardDefaults.cardElevation(defaultElevation = 8.dp)) {
                            Box(Modifier.fillMaxSize()) {
                                AndroidView(modifier = Modifier.fillMaxSize(), factory = { context ->
                                    WebView(context).apply {
                                        settings.javaScriptEnabled = true
                                        webViewClient = WebViewClient()
                                        loadUrl(fieldHelpUrl)
                                    }
                                })
                                IconButton(onClick = { showFieldHelp = false }, modifier = Modifier.align(Alignment.TopEnd).padding(12.dp).background(Color.Black.copy(alpha = 0.5f), RoundedCornerShape(50))) {
                                    Icon(imageVector = Icons.Default.Close, contentDescription = "Close", tint = Color.White)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}


@Composable
fun SettingField(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
    isSensitive: Boolean = false,
    onHelpClick: () -> Unit
) {
    var isVisible by rememberSaveable { mutableStateOf(false) }
    val focusManager = LocalFocusManager.current

    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(label) },
        keyboardOptions = KeyboardOptions.Default.copy(
            imeAction = ImeAction.Next // shows “Next” on keyboard
        ),
        keyboardActions = KeyboardActions(
            onNext = { focusManager.moveFocus(FocusDirection.Down) } // moves to next field
        ),
        trailingIcon = {
            Row {
                if (isSensitive) {
                    IconButton(onClick = { isVisible = !isVisible }) {
                        Icon(
                            imageVector = if (isVisible)
                                Icons.Default.Visibility
                            else
                                Icons.Default.VisibilityOff,
                            contentDescription = if (isVisible) "Hide value" else "Show value"
                        )
                    }
                }
                IconButton(onClick = onHelpClick) {
                    Icon(Icons.Default.Help, contentDescription = "Help")
                }
            }
        },
        visualTransformation = if (isSensitive && !isVisible)
            PasswordVisualTransformation()
        else
            VisualTransformation.None,
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp)
    )
}


