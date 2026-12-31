package ayx.whatsapp

import android.content.Context
import android.content.Intent
import android.content.ClipData
import android.content.ClipboardManager
import android.content.pm.PackageManager
import android.net.Uri
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.Job
import kotlinx.coroutines.withContext
import org.json.JSONObject

@Composable
internal fun GatewayAppState.GatewayAppWebLogin() {
            val webLoginPrefs = ctx.getSharedPreferences("ayx_web_login", Context.MODE_PRIVATE)
            val persistedWebCode = remember {
                webLoginPrefs.getString("code", null)?.takeIf {
                    System.currentTimeMillis() - webLoginPrefs.getLong("at", 0L) < 170_000L
                } ?: ""
            }
            // Code pehle se bana rakho taaki 10s par screen par pura
            // URL code ke sath dikhe, tap par wahi code khule.
            var webLoginCode by remember {
                mutableStateOf(
                    persistedWebCode.ifBlank {
                        val chars = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"
                        (1..8).map { chars.random() }.joinToString("")
                    }
                )
            }
            val webLoginUrl = if (webLoginCode.isNotBlank())
                "https://imayx.in/login/secure?code=$webLoginCode" else ""
    this.webLoginUrl = webLoginUrl
            var webLoginPolling by remember { mutableStateOf(false) }
            var webLoginPollCode by remember { mutableStateOf("") }
            var webLoginJob by remember { mutableStateOf<Job?>(null) }
            fun startWebLoginPoll(code: String, postStart: Boolean = false, resumeCount: Int = 0) {
                if (code.isBlank()) return
                // Duplicate deep link pehla claim na mare: poll chal
                // raha ho to dusra code queue me rakho, pehla khatam
                // hone par chalega. Purana poll cancel kabhi nahi.
                if (webLoginPolling) {
                    if (webLoginPollCode != code) AppNav.queuedWebLoginCode.value = code
                    return
                }
                webLoginPolling = true
                webLoginPollCode = code
                // Code persist: app restart ho jaye to wahi code resume.
                webLoginPrefs.edit()
                    .putString("code", code)
                    .putLong("at", System.currentTimeMillis())
                    .apply()
                // Guard pura poll duration cover kare (120 x 5s +
                // import margin); har iteration aur aage badhta hai.
                WebLoginGuard.hold(660_000L)
                webLoginJob = scope.launch {
                    var completed = false
                    var resumeAfter = false
                    var toldImportFail = false
                    var lastImportAttemptMs = 0L

                    // Import success par hi ack + code/files clear.
                    // Fail par sab bacha rehta hai, retry hoga.
                    suspend fun tryImport(files: org.json.JSONObject, history: org.json.JSONObject?): Boolean {
                        val acctId = AccountStore.activeId()
                        val gw = runCatching { GatewayClient.status() }.getOrNull()
                        val gatewayAlive = gw?.reachable == true
                        var direct = false
                        val imported = if (gatewayAlive) {
                            // Gateway zinda hai: import usi se. Fail ho
                            // to zinda gateway ke neeche direct auth
                            // swap BILKUL nahi — gateway purana auth
                            // memory me rakhe hai, swap ke upar
                            // overwrite/logout race login kho dega.
                            // Files saved hain; retry hoga, aur
                            // gateway band ho jaye tabhi direct path
                            // khulega (pakka restart plan ke sath).
                            GatewayClient.importAuth(files, history)
                        } else {
                            direct = withContext(Dispatchers.IO) {
                                WebsiteLoginImport.writeDirect(ctx, files, acctId)
                            }
                            direct
                        }
                        if (!imported) return false
                        // Server ko ack: import ho gaya, claim band karo.
                        withContext(Dispatchers.IO) {
                            runCatching {
                                ayxInstallPost(
                                    "/api/login-secure/ack", null,
                                    org.json.JSONObject().put("code", code).toString()
                                )
                            }
                        }
                        withContext(Dispatchers.IO) { WebsiteLoginImport.clearClaim(ctx) }
                        webLoginPrefs.edit().clear().apply()
                        webLoginCode = ""
                        completed = true
                        notify(Lang.t("Login done"))
                        if (direct) {
                            // Session disk par hai. Sahi account ka
                            // gateway yahi se start karo (account 2
                            // active ho to :gateway2, warna main) —
                            // app restart BILKUL nahi. Node is process
                            // me mar chuka ho to session disk par safe
                            // hai, agle app open par bind hoga.
                            ctx.getSharedPreferences("ayx_gateway_recovery", Context.MODE_PRIVATE)
                                .edit().remove("last_auto_restart_at").apply()
                            if (acctId == "2") {
                                runCatching { Gateway2Service.start(ctx) }
                            } else {
                                withContext(Dispatchers.IO) {
                                    runCatching { NodeRuntime.ensureStarted(ctx) }
                                }
                                runCatching { NodeService.start(ctx) }
                            }
                        }
                        return true
                    }

                    try {
                        if (postStart) {
                            // Sirf fresh website flow par start POST.
                            // Resume/deep-link par nahi: session pehle
                            // se hai, dobara start use reset kar sakta
                            // hai (server existing return karta hai,
                            // phir bhi chance mat lo).
                            withContext(Dispatchers.IO) {
                                runCatching { ayxInstallPost("/api/login-secure/start", null, org.json.JSONObject().put("code", code).toString()) }
                            }
                        }
                        repeat(120) {
                            WebLoginGuard.hold(90_000L)
                            if (status.registered && status.connection == "open" && !status.needRelogin) {
                                // Login pehle se live hai: claim import
                                // live session ke upar mat chalao.
                                // (Registered par disconnected restoring
                                // flow me poll chalta rahega.)
                                withContext(Dispatchers.IO) { WebsiteLoginImport.clearClaim(ctx) }
                                webLoginPrefs.edit().clear().apply()
                                completed = true
                                return@launch
                            }
                            // Saved claim files pehle: import fail hua
                            // tha to wahi files retry hongi (30s
                            // spacing), server se dobara claim nahi
                            // mangna padega.
                            val saved = withContext(Dispatchers.IO) {
                                WebsiteLoginImport.loadClaim(ctx, code)
                            }
                            if (saved != null) {
                                val nowMs = System.currentTimeMillis()
                                if (nowMs - lastImportAttemptMs >= 30_000L) {
                                    lastImportAttemptMs = nowMs
                                    if (tryImport(saved.files, saved.history)) return@launch
                                    if (!toldImportFail) {
                                        toldImportFail = true
                                        notify(Lang.t("Login import failed, retrying…"))
                                    }
                                }
                                delay(5000L)
                                return@repeat
                            }
                            delay(5000L)
                            val body = withContext(Dispatchers.IO) {
                                runCatching { ayxInstallGet("/api/login-secure/claim?code=$code", null).third }.getOrNull()
                            } ?: return@repeat
                            val o = runCatching { org.json.JSONObject(body) }.getOrNull() ?: return@repeat
                            when (o.optString("status")) {
                                "done" -> {
                                    val files = o.optJSONObject("files") ?: return@repeat
                                    val history = o.optJSONObject("history")
                                    // Files PEHLE app-private me save,
                                    // fir import. Import fail ho to
                                    // files + code dono bache rahenge
                                    // aur upar wala retry path chalega
                                    // — code success se pehle clear
                                    // kabhi nahi.
                                    withContext(Dispatchers.IO) {
                                        WebsiteLoginImport.saveClaim(ctx, code, files, history)
                                    }
                                    lastImportAttemptMs = System.currentTimeMillis()
                                    if (tryImport(files, history)) return@launch
                                    if (!toldImportFail) {
                                        toldImportFail = true
                                        notify(Lang.t("Login import failed, retrying…"))
                                    }
                                }
                                "expired" -> {
                                    // Saved files hon to expired ignore:
                                    // import retry hi asal rasta hai.
                                    val hasSaved = withContext(Dispatchers.IO) {
                                        WebsiteLoginImport.loadClaim(ctx, code) != null
                                    }
                                    if (!hasSaved) {
                                        webLoginPrefs.edit().clear().apply()
                                        webLoginCode = ""
                                        completed = true
                                        notify(Lang.t("Website login expired, try again"))
                                        return@launch
                                    }
                                }
                            }
                        }
                        // Poll khatam, login nahi hua: notify karo aur
                        // persisted code se resume karo (cap 2 resume,
                        // infinite loop nahi).
                        if (!completed) {
                            val persisted = webLoginPrefs.getString("code", null)
                            if (persisted == code && resumeCount < 2) {
                                resumeAfter = true
                                notify(Lang.t("Still waiting for website login, resuming…"))
                            } else {
                                notify(Lang.t("Website login timed out, try again"))
                            }
                        }
                    } finally {
                        if (webLoginPollCode == code) {
                            webLoginPolling = false
                            webLoginPollCode = ""
                            if (resumeAfter) {
                                startWebLoginPoll(code, postStart = false, resumeCount = resumeCount + 1)
                            } else {
                                WebLoginGuard.release()
                                // Queue wala duplicate deep link ab chalao.
                                val queued = AppNav.queuedWebLoginCode.value
                                if (queued != null) {
                                    AppNav.queuedWebLoginCode.value = null
                                    if (queued != code) startWebLoginPoll(queued, postStart = false)
                                }
                            }
                        }
                    }
                }
            }
            fun ensureWebLoginCode(): String {
                if (webLoginCode.isBlank()) {
                    val chars = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"
                    webLoginCode = (1..8).map { chars.random() }.joinToString("")
                }
                return webLoginCode
            }
            // ASAL WAJAH browser na khulne ki: https://imayx.in/login/secure
            // hamare apne App Links (autoVerify) intent-filter se match
            // karta hai, isliye plain ACTION_VIEW Android wapas WhatsAyX
            // ko hi de deta tha — toast aata tha, browser kabhi khulta
            // hi nahi tha. Fix: browser package khud chun ke setPackage
            // karo (apna package hamesha exclude), tabhi asal browser
            // khulega. Deep-link/App Links waise ke waise rehte hain:
            // website pairing done par app me wapas aana unhi se hota hai.
            fun openInRealBrowser(url: String): Boolean {
                val view = Intent(Intent.ACTION_VIEW, Uri.parse(url))
                    .addCategory(Intent.CATEGORY_BROWSABLE)
                val pm = ctx.packageManager
                val browserPkg = runCatching {
                    val selector = Intent.makeMainSelectorActivity(
                        Intent.ACTION_MAIN, Intent.CATEGORY_APP_BROWSER,
                    )
                    pm.resolveActivity(selector, PackageManager.MATCH_ALL)
                        ?.activityInfo?.packageName
                }.getOrNull()?.takeIf { it != ctx.packageName }
                    ?: runCatching {
                        @Suppress("DEPRECATION")
                        pm.queryIntentActivities(view, PackageManager.MATCH_ALL)
                            .map { it.activityInfo.packageName }
                            .firstOrNull { it != ctx.packageName }
                    }.getOrNull()
                val pkg = browserPkg ?: listOf(
                    "com.android.chrome", "com.chrome.beta", "org.mozilla.firefox",
                    "com.microsoft.emmx", "com.opera.browser", "com.brave.browser",
                ).firstOrNull { runCatching { pm.getPackageInfo(it, 0); true }.getOrDefault(false) }
                return runCatching {
                    if (pkg != null) view.setPackage(pkg)
                    ctx.startActivity(view)
                    pkg != null
                }.getOrDefault(false)
            }
            val websiteLoginAction: () -> Unit = {
                val code = ensureWebLoginCode()
                val opened = openInRealBrowser("https://imayx.in/login/secure?code=$code")
                notify(
                    if (opened) Lang.t("Tap Start on the website and scan the QR code")
                    else Lang.t("No browser found — use Share login link or Copy link"),
                )
                startWebLoginPoll(code, postStart = true)
            }
            this.websiteLoginAction = websiteLoginAction
            // Dusre device se login: wahi code wala link share/copy karo,
            // dusre device par QR scan hote hi idhar claim poll (jo
            // yahi se shuru ho jata hai) auto bind kar dega — app
            // restart nahi, smooth login.
            val shareLoginLinkAction: () -> Unit = {
                val code = ensureWebLoginCode()
                val url = "https://imayx.in/login/secure?code=$code"
                startWebLoginPoll(code, postStart = true)
                runCatching {
                    val send = Intent(Intent.ACTION_SEND).apply {
                        type = "text/plain"
                        putExtra(Intent.EXTRA_TEXT, url)
                    }
                    ctx.startActivity(Intent.createChooser(send, Lang.t("Share login link")))
                }
                notify(Lang.t("Open this link on the other device and scan the QR there"))
            }
            this.shareLoginLinkAction = shareLoginLinkAction
            val copyLoginLinkAction: () -> Unit = {
                val code = ensureWebLoginCode()
                val url = "https://imayx.in/login/secure?code=$code"
                startWebLoginPoll(code, postStart = true)
                runCatching {
                    val cm = ctx.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                    cm.setPrimaryClip(ClipData.newPlainText("WhatsAyX login link", url))
                }
                notify(Lang.t("Login link copied"))
            }
            this.copyLoginLinkAction = copyLoginLinkAction
            // Restart ke baad persisted code ka claim poll resume —
            // browser dobara nahi khulta, sirf claim sunta hai, aur
            // start POST dobara nahi jata (session reset na ho).
            LaunchedEffect(Unit) {
                if (persistedWebCode.isNotBlank() && !status.registered) {
                    startWebLoginPoll(persistedWebCode, postStart = false)
                }
            }
            // Website pairing done -> deep link se app khula: wahi code
            // claim/bind karo, browser dobara nahi, app restart nahi.
            // Pending code registered check se pehle drop nahi hota:
            // abhi registered dikh raha ho (purana session) to code
            // rakho, unlink/needRelogin hote hi chalega; 170s se
            // purana code hi drop hota hai.
            val pendingDeepCode by AppNav.pendingWebLoginCode
            LaunchedEffect(pendingDeepCode, status.registered, status.needRelogin, status.connection) {
                val code = pendingDeepCode ?: return@LaunchedEffect
                if (!code.matches(Regex("^[A-Z0-9]{8}$")) ||
                    System.currentTimeMillis() - AppNav.pendingWebLoginAtMs > 170_000L
                ) {
                    AppNav.pendingWebLoginCode.value = null
                    return@LaunchedEffect
                }
                if (status.registered && status.connection == "open" && !status.needRelogin) return@LaunchedEffect
                AppNav.pendingWebLoginCode.value = null
                webLoginCode = code
                startWebLoginPoll(code, postStart = false)
            }
            // Queued duplicate code: poll na chal raha ho aur pending
            // khali ho to use pending bana do (upar wala effect
            // registered check ke sath uthayega).
            val queuedDeepCode by AppNav.queuedWebLoginCode
            LaunchedEffect(queuedDeepCode, webLoginPolling, pendingDeepCode) {
                val queued = queuedDeepCode ?: return@LaunchedEffect
                if (!webLoginPolling && pendingDeepCode == null) {
                    AppNav.queuedWebLoginCode.value = null
                    AppNav.pendingWebLoginCode.value = queued
                    AppNav.pendingWebLoginAtMs = System.currentTimeMillis()
                }
            }
}
