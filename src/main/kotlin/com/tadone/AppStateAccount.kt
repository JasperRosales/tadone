package com.tadone

import com.tadone.ai.DEFAULT_MODEL
import com.tadone.ai.GeminiKeys
import com.tadone.data.*
import kotlinx.coroutines.*

// Sign-in, the Gemini key helper and connected apps.

/** Signs in to Composio in the browser (or reuses the CLI login) and stores the account keys. */
fun AppState.signIn(useCli: Boolean) {
    if (signingIn) return
    signingIn = true
    signInJob = scope.launch {
        try {
            val acct = withContext(Dispatchers.IO) {
                (if (useCli) ComposioLogin.fromCli() else null) ?: run {
                    val session = ComposioLogin.start()
                    runCatching { java.awt.Desktop.getDesktop().browse(java.net.URI(session.loginUrl)) }
                        .onFailure { toast = "Open this link to sign in: ${session.loginUrl}" }
                    ComposioLogin.await(session)
                }
            }
            Db.set(Keys.COMPOSIO_KEY, acct.userApiKey)
            Db.set(Keys.COMPOSIO_PROJECT, acct.projectId)
            if (Db.get(Keys.COMPOSIO_USER).isBlank()) Db.set(Keys.COMPOSIO_USER, "default")
            account = listOf(acct.email, acct.projectName).filter { it.isNotBlank() }.joinToString(" · ")
            Db.set(Keys.COMPOSIO_ACCOUNT, account)
            Db.set(Keys.OFFLINE, "")
            signedIn = true
            toast = "Welcome${acct.email.takeIf { it.isNotBlank() }?.let { ", $it" } ?: ""}"
            refreshConnections()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            toast = e.message ?: e.toString()
        } finally { signingIn = false }
    }
}

fun AppState.cancelSignIn() { signInJob?.cancel(); signingIn = false }

fun AppState.useOffline() { Db.set(Keys.OFFLINE, "1"); signedIn = true }

fun AppState.signOut() {
    listOf(Keys.COMPOSIO_KEY, Keys.COMPOSIO_PROJECT, Keys.COMPOSIO_ACCOUNT, Keys.OFFLINE).forEach { Db.set(it, "") }
    account = ""; connections = null; signedIn = false; screen = Screen.Tasks
}

/** Opens AI Studio and waits for a newly copied key; saves it plus a model the key can use. */
fun AppState.getGeminiKey(onSaved: (key: String, model: String) -> Unit) {
    if (gettingGeminiKey) return
    gettingGeminiKey = true
    geminiJob = scope.launch {
        try {
            val (key, model) = withContext(Dispatchers.IO) {
                val before = GeminiKeys.findKey(GeminiKeys.clipboardText())
                java.awt.Desktop.getDesktop().browse(java.net.URI(GeminiKeys.KEY_PAGE))
                val until = System.currentTimeMillis() + 10 * 60_000
                var found: String? = null
                while (found == null && System.currentTimeMillis() < until) {
                    delay(1000)
                    found = GeminiKeys.findKey(GeminiKeys.clipboardText())?.takeIf { it != before }
                }
                found ?: throw IllegalStateException("No key copied. You can paste it into the field instead.")
                jobs["gemini"] = "Checking your Gemini key…"
                val m = GeminiKeys.pickModel(GeminiKeys.models(found), Db.get(Keys.MODEL, DEFAULT_MODEL))
                found to m
            }
            Db.set(Keys.GEMINI_KEY, key); Db.set(Keys.MODEL, model)
            onSaved(key, model)
            toast = "Gemini key saved (model: $model)"
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            toast = e.message ?: e.toString()
        } finally { gettingGeminiKey = false; jobs.remove("gemini") }
    }
}

fun AppState.cancelGeminiKey() { geminiJob?.cancel(); gettingGeminiKey = false }

fun AppState.refreshConnections() {
    if (Env.preview) return
    if (Db.get(Keys.COMPOSIO_KEY).isBlank()) { connections = emptyMap(); return }
    scope.launch {
        runCatching { withContext(Dispatchers.IO) { composio().connections() } }
            .onSuccess { connections = it }
            .onFailure { toast = it.message ?: it.toString() }
    }
}

/** Connects an app: finds/creates its auth config, opens the sign-in page, then waits until it is active. */
fun AppState.connectApp(slug: String) {
    if (slug in connecting) return
    val name = Apps.byId(slug)?.name ?: slug
    connecting = connecting + slug
    connectJobs[slug] = scope.launch {
        try {
            withContext(Dispatchers.IO) {
                val c = composio()
                val ac = c.ensureAuthConfig(slug)
                if (slug == "google_classroom") Db.set(Keys.CLASSROOM_AUTH_CONFIG, ac)
                if (slug == "googledrive") Db.set(Keys.DRIVE_AUTH_CONFIG, ac)
                java.awt.Desktop.getDesktop().browse(java.net.URI(c.connectLink(ac)))
                val until = System.currentTimeMillis() + 5 * 60_000
                while (System.currentTimeMillis() < until) {
                    delay(3000)
                    val now = runCatching { c.connections() }.getOrNull() ?: continue
                    if (slug in now) { connections = now; return@withContext }
                }
                throw ComposioException("Didn't hear back from $name. Try Connect again.")
            }
            notify("Done", "$name connected", target = "screen:Apps", background = true)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            toast = e.message ?: e.toString()
        } finally { connecting = connecting - slug; connectJobs.remove(slug) }
    }
}

fun AppState.cancelConnect(slug: String) { connectJobs.remove(slug)?.cancel(); connecting = connecting - slug }

fun AppState.disconnectApp(slug: String) {
    val id = connections?.get(slug) ?: return
    job("disconnect:$slug", "Disconnecting ${Apps.byId(slug)?.name ?: slug}…") {
        composio().disconnect(id)
        connections = composio().connections()
    }
}
