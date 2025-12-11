# Settings Template App

An Android application to configure and connect to **Microsoft Dynamics 365 Business Central**.  
It allows users to save API credentials, test the connection, and select a company to work with, all from a single **Settings** screen.

## Features

- Configure API credentials for Business Central.
- Scan QR codes to easily input credentials.
- Test the connection to the Business Central API.
- Fetch and select from available environments.
- Fetch and select from available companies.
- Save settings locally on the device.
- Help section with links to documentation.

## Screenshots

<p align="center">
  <img src="app/src/main/screenshots/SettingsScreen.png" alt="Settings Screen 1" width="300"/>
  <img src="app/src/main/screenshots/SettingsScreen2.png" alt="Settings Screen 2" width="300"/>
</p>

## Prerequisites

- Android Studio (latest stable version recommended)
- Kotlin 1.8+ (or as configured in your project)
- An Android device or emulator running API level 21+

## Configuration

To use this app, you will need **API credentials** from your Microsoft Azure Entra ID (formerly Azure Active Directory) tenant.  
These credentials are required to securely connect to the Business Central API.

### Required Credentials

- **Tenant ID**: Your Azure tenant identifier.
- **Client ID**: The Application (client) ID for your registered app in Azure.
- **Client Secret**: The client secret generated for your registered app.

### How to Get Credentials

1. [Register an application with the Microsoft identity platform](https://learn.microsoft.com/en-us/azure/active-directory/develop/quickstart-register-app).
2. [Create a new client secret](https://learn.microsoft.com/en-us/azure/active-directory/develop/quickstart-configure-app-access-web-apis#add-credentials-to-your-web-application).  
   ⚠️ Copy the secret immediately as it won't be fully visible again.
3. Grant the necessary API permissions for **Dynamics 365 Business Central** within your app registration.

Your Tenant ID, Client ID, and Client Secret will be available in your app registration details in the Azure portal.

## How to Use

1. Clone this repository and open it in Android Studio.
2. Build and run the application on an Android device or emulator.
3. Navigate to the **Settings** screen.
4. Enter your **Tenant ID**, **Client ID**, and **Client Secret**, or use the **QR code scanner** for easier input.
5. Click **Test Connection** to verify your credentials.
6. Once the connection is successful, select your **Environment** and **Company**.
7. Enable **Save to phone** to persist your settings locally.

## Dependencies

- Kotlin Coroutines
- AndroidX Compose
- Volley for network requests
- WebView for help/documentation dialogs

## License

This project is licensed under the MIT License - see the [LICENSE](LICENSE) file for details.


