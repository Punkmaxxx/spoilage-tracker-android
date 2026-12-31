package com.grocerysuite.core.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.grocerysuite.core.Core
import com.grocerysuite.core.GroceryCore
import com.grocerysuite.core.api.ApiException
import com.grocerysuite.core.api.NetworkException
import com.grocerysuite.core.model.SessionInfo
import com.grocerysuite.core.model.parseSession
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import org.json.JSONObject

class AuthActions(
    val logout: () -> Unit,
    val themeMode: () -> ThemeMode,
    val setThemeMode: (ThemeMode) -> Unit,
    val refreshSession: () -> Unit
)

private sealed interface AuthScreen {
    data object Loading : AuthScreen
    data object Login : AuthScreen
    data class ChangePassword(val session: SessionInfo) : AuthScreen
    data class Main(val session: SessionInfo) : AuthScreen
}

@Composable
fun AuthGate(
    appTitle: String,
    content: @Composable (SessionInfo, AuthActions) -> Unit
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val core = remember { GroceryCore.get(context) }
    val scope = rememberCoroutineScope()
    var screen by remember { mutableStateOf<AuthScreen>(AuthScreen.Loading) }
    var themeMode by remember { mutableStateOf(core.themeMode()) }

    val logoutAction: () -> Unit = {
        scope.launch {
            core.api.logoutRaw()
            core.clearSessionData()
            screen = AuthScreen.Login
        }
    }

    val refreshSessionAction: () -> Unit = {
        scope.launch {
            try {
                val raw = core.api.getSessionRaw()
                val updated = parseSession(raw)
                if (updated.authenticated) {
                    core.cacheSessionRaw(raw)
                    screen = if (updated.mustChangePassword) AuthScreen.ChangePassword(updated) else AuthScreen.Main(updated)
                }
            } catch (_: Exception) {
                // Keep the current session screen on transient failures.
            }
        }
    }

    DisposableEffect(core) {
        core.onUnauthorized = {
            scope.launch(Dispatchers.Main) {
                core.clearSessionData()
                screen = AuthScreen.Login
            }
        }
        onDispose { core.onUnauthorized = null }
    }

    LaunchedEffect(Unit) {
        try {
            val raw = core.api.getSessionRaw()
            val session = parseSession(raw)
            if (session.authenticated) {
                core.cacheSessionRaw(raw)
                screen = if (session.mustChangePassword) AuthScreen.ChangePassword(session) else AuthScreen.Main(session)
            } else {
                core.clearCachedSession()
                screen = AuthScreen.Login
            }
        } catch (e: ApiException) {
            if (e.status == 401) {
                core.clearSessionData()
                screen = AuthScreen.Login
            } else {
                screen = fallbackCachedScreen(core)
            }
        } catch (_: NetworkException) {
            screen = fallbackCachedScreen(core)
        } catch (_: Exception) {
            screen = fallbackCachedScreen(core)
        }
    }

    GroceryTheme(themeMode) {
        when (val current = screen) {
            AuthScreen.Loading -> Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center
            ) { CircularProgressIndicator() }

            AuthScreen.Login -> LoginScreen(
                appTitle = appTitle,
                core = core,
                onLoggedIn = { raw, session ->
                    core.cacheSessionRaw(raw)
                    screen = if (session.mustChangePassword) AuthScreen.ChangePassword(session) else AuthScreen.Main(session)
                }
            )

            is AuthScreen.ChangePassword -> ChangePasswordScreen(
                core = core,
                session = current.session,
                onDone = { raw, session ->
                    core.cacheSessionRaw(raw)
                    screen = AuthScreen.Main(session)
                },
                onLogout = logoutAction
            )

            is AuthScreen.Main -> content(
                current.session,
                AuthActions(
                    logout = logoutAction,
                    themeMode = { themeMode },
                    setThemeMode = {
                        themeMode = it
                        core.setThemeMode(it)
                    },
                    refreshSession = refreshSessionAction
                )
            )
        }
    }
}

private fun fallbackCachedScreen(core: Core): AuthScreen {
    val cached = core.cachedSessionRaw() ?: return AuthScreen.Login
    val session = try {
        parseSession(cached)
    } catch (_: Exception) {
        return AuthScreen.Login
    }
    if (!session.authenticated) return AuthScreen.Login
    return if (session.mustChangePassword) AuthScreen.ChangePassword(session) else AuthScreen.Main(session)
}

@Composable
private fun LoginScreen(
    appTitle: String,
    core: Core,
    onLoggedIn: (JSONObject, SessionInfo) -> Unit
) {
    val scope = rememberCoroutineScope()
    var username by rememberSaveable { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var baseUrl by remember { mutableStateOf(core.baseUrl()) }
    var showServer by remember { mutableStateOf(false) }
    var loading by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf("") }

    val doLogin: () -> Unit = {
        if (!loading && username.isNotBlank() && password.isNotBlank()) {
            loading = true
            error = ""
            scope.launch {
                try {
                    core.setBaseUrl(baseUrl)
                    val raw = core.api.loginRaw(username.trim(), password)
                    val session = parseSession(raw, forceAuthenticated = true)
                    if (!session.authenticated) {
                        error = "Sign in failed."
                    } else {
                        password = ""
                        onLoggedIn(raw, session)
                    }
                } catch (e: ApiException) {
                    error = e.message
                } catch (e: NetworkException) {
                    error = e.message ?: "Offline — connect to sign in."
                } catch (e: Exception) {
                    error = e.message ?: "Sign in failed."
                } finally {
                    loading = false
                }
            }
        }
    }

    Scaffold { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(vertical = 8.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Card(modifier = Modifier.widthIn(max = 480.dp).padding(horizontal = 16.dp)) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        appTitle,
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        "Sign in with your store account",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    GroceryTextField(
                        value = username,
                        onValueChange = { username = it },
                        label = "Username",
                        modifier = Modifier.fillMaxWidth(),
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next)
                    )
                    GroceryTextField(
                        value = password,
                        onValueChange = { password = it },
                        label = "Password",
                        modifier = Modifier.fillMaxWidth(),
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Password,
                            imeAction = ImeAction.Done
                        ),
                        keyboardActions = KeyboardActions(onDone = { doLogin() })
                    )
                    if (error.isNotBlank()) {
                        Text(error, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                    }
                    Button(
                        onClick = doLogin,
                        enabled = !loading && username.isNotBlank() && password.isNotBlank(),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        if (loading) {
                            CircularProgressIndicator(
                                modifier = Modifier.padding(vertical = 2.dp),
                                strokeWidth = 2.dp,
                                color = MaterialTheme.colorScheme.onPrimary
                            )
                        } else {
                            Text("Sign in")
                        }
                    }
                    TextButton(onClick = { showServer = !showServer }) {
                        Text(if (showServer) "Hide server address" else "Server: $baseUrl")
                    }
                    if (showServer) {
                        GroceryTextField(
                            value = baseUrl,
                            onValueChange = { baseUrl = it },
                            label = "Server URL",
                            modifier = Modifier.fillMaxWidth(),
                            supportingText = "For test beds only — production is ${Core.DEFAULT_BASE_URL}"
                        )
                        TextButton(onClick = { baseUrl = Core.DEFAULT_BASE_URL }) {
                            Text("Use default server")
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ChangePasswordScreen(
    core: Core,
    session: SessionInfo,
    onDone: (JSONObject, SessionInfo) -> Unit,
    onLogout: () -> Unit
) {
    val scope = rememberCoroutineScope()
    var password by remember { mutableStateOf("") }
    var confirm by remember { mutableStateOf("") }
    var loading by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf("") }

    val submit: () -> Unit = {
        if (!loading && password.length >= 6 && password == confirm) {
            loading = true
            error = ""
            scope.launch {
                try {
                    core.api.execute(
                        "POST",
                        "api/change-password",
                        JSONObject()
                            .put("new_password", password)
                            .put("confirm_password", confirm)
                    )
                    val raw = core.api.getSessionRaw()
                    val updated = parseSession(raw)
                    onDone(raw, updated)
                } catch (e: ApiException) {
                    error = e.message
                } catch (e: NetworkException) {
                    error = e.message ?: "Offline — connect to change your password."
                } catch (e: Exception) {
                    error = e.message ?: "Could not change password."
                } finally {
                    loading = false
                }
            }
        } else if (password != confirm) {
            error = "New password and confirmation do not match."
        } else if (password.length < 6) {
            error = "Password must be at least 6 characters."
        }
    }

    Scaffold { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(vertical = 16.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Card(modifier = Modifier.widthIn(max = 480.dp).padding(horizontal = 24.dp)) {
                Column(
                    modifier = Modifier.padding(24.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text("Set a new password", style = MaterialTheme.typography.headlineSmall)
                    Text(
                        "${session.user?.username ?: "This account"} must choose a new password before continuing.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    GroceryTextField(
                        value = password,
                        onValueChange = { password = it },
                        label = "New password (min 6)",
                        modifier = Modifier.fillMaxWidth(),
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, imeAction = ImeAction.Next)
                    )
                    GroceryTextField(
                        value = confirm,
                        onValueChange = { confirm = it },
                        label = "Confirm new password",
                        modifier = Modifier.fillMaxWidth(),
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, imeAction = ImeAction.Done),
                        keyboardActions = KeyboardActions(onDone = { submit() })
                    )
                    if (error.isNotBlank()) {
                        Text(error, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                    }
                    Button(onClick = submit, enabled = !loading, modifier = Modifier.fillMaxWidth()) {
                        Text(if (loading) "Saving…" else "Change password")
                    }
                    TextButton(onClick = onLogout) { Text("Sign out") }
                }
            }
        }
    }
}
