package ayx.whatsapp

import android.content.Context
import android.util.Log
import java.io.File
import java.io.FileOutputStream
import java.security.MessageDigest
import java.util.concurrent.atomic.AtomicBoolean
import java.util.zip.ZipInputStream

/**
 * Owns the single embedded node process: extracts the bundled node project on
 * first run (or after an app update), sets the env node needs on Android, and
 * starts it exactly once per OS process.
 *
 * v195: the once-per-process rule is load-bearing, not aspirational.
 * Embedded node::Start asserts (SIGABRT, whole app dies) if called twice in
 * one OS process — V8/platform globals from the first Start are still live.
 * The old code reset the start flag when node exited so the next
 * ensureStarted() restarted node in-process; that second Start is the
 * 2026-10-27 tombstone crash class (assert directly inside node::Start,
 * thread "nodejs", seconds after launch: node exits fast, then the 3 s
 * status-poll loop re-ensures). So the start gate below is NEVER reset once
 * nativeStart has been invoked. After a node exit the gateway stays down
 * until a FRESH process starts it (app relaunch, or a NodeRestartReceiver
 * alarm, which always runs in a fresh process). A dead gateway is
 * recoverable; a SIGABRT is not.
 */
object NodeRuntime {
    private const val TAG = "NodeRuntime"
    private val started = AtomicBoolean(false)
    // v195: permanent per-process gate for nativeStart. Set by CAS on the
    // first ensureStarted(); reset ONLY if setup throws before nativeStart
    // ever runs (V8 never initialized, so a retry is safe). Never reset
    // after nativeStart has been invoked.
    private val startAttempted = AtomicBoolean(false)

    const val PORT = 8765
    // v291: the second account's gateway port. Fixed per account:
    // account 1 → 8765 (main process), account 2 → 8766 (:gateway2
    // process). The gateway reads WAGW_PORT from env (main.js:26), so
    // no main.js change is needed — NodeRuntime just sets the env var.
    const val PORT2 = 8766

    /** True while the embedded Node thread is believed alive. */
    fun isStarted(): Boolean = started.get()

    // Fresh install/update par gateway extraction (node_modules hazaro
    // files) phone par 45s se zyada le sakta hai. Tab tak gateway port
    // band rehta hai — ye "gateway dead" nahi hai, setup chal raha hai.
    // Status poll is flag ko dekh ke auto-restart nahi karega, warna
    // restart extraction ko beech me maar deta tha aur har boot par
    // extraction zero se shuru hoke gateway kabhi up hi nahi hota tha
    // (fresh install "gateway isn't responding" loop, uninstall se bhi
    // theek nahi hota tha kyunki extraction har baar fresh hota hai).
    @Volatile private var setupInProgress = false

    // Extraction/setup fail backoff: fail par gate reset hota tha aur
    // status poll har ~1s ensureStarted karke pura extraction dobara
    // shuru kar deta tha — phone garam, gateway kabhi up nahi. Ab
    // fail par exponential backoff (5s -> cap 120s), aur backoff
    // window me isBooting() true rehta hai taaki auto-restart
    // extraction/retry ko beech me na mare.
    @Volatile private var setupFailCount = 0
    @Volatile private var setupRetryNotBeforeMs = 0L

    // Node thread start hone ke baad bhi gateway port khulne me time
    // lagta hai (baileys require + socket). setupInProgress thread
    // start par hi false ho jata tha, to slow boot par status poll
    // 45s me auto-restart maar deta tha, fresh process me phir wahi
    // slow boot, phir restart — loop. Boot grace: nativeStart ke
    // 120s tak gateway "booting" hai, dead nahi.
    @Volatile private var startInvokedAtMs = 0L
    fun isBooting(): Boolean =
        setupInProgress ||
            System.currentTimeMillis() < setupRetryNotBeforeMs ||
            (startInvokedAtMs > 0L && System.currentTimeMillis() - startInvokedAtMs < 120_000L)

    /**
     * Node is process me chala tha aur ab mar chuka hai (setup beech
     * me nahi hai). Ye gateway is process me kabhi wapas nahi aayega
     * (v195 gate) — recovery sirf fresh process se hai. Boot grace
     * (isBooting) se alag hai: node exit ho gaya to grace ka matlab
     * nahi, dead pakka hai.
     */
    fun isNodeDead(): Boolean = startAttempted.get() && !started.get() && !setupInProgress

    /** True once nativeStart has been invoked in this process (even if node later exited). Lets a second-process service detect a dead gateway that cannot be revived in-process (v195 gate). */
    fun startWasAttempted(): Boolean = startAttempted.get()

    /**
     * v291: [accountId] is the account this process owns. The MAIN process
     * always runs account "1" (null defaults to "1"); the :gateway2
     * process passes "2". Fixed mapping — neither process ever changes
     * role, so switching accounts is a UI concern only (GatewayClient
     * re-points at the other port) and NEVER restarts/kills any process.
     */
    fun ensureStarted(ctx: Context, accountId: String? = null) {
        NodeBridge.nativeInit(ctx.applicationContext)
        AyxHere.init(ctx.applicationContext)
        // Integrity gate: the gateway engine never starts on a failed
        // verdict (re-signed/modded build), no matter which entry point
        // asks — service, receiver or UI retry.
        if (!AyxIntegrity.ok(ctx)) return
        // v195: the old `started` CAS was reset when node exited, so the
        // next ensureStarted() (e.g. the 3 s status-poll loop, a send path,
        // or a service redelivery) invoked nativeStart a SECOND time in
        // this process — and embedded node::Start asserts on a second call
        // (2026-10-27 tombstones: assert directly inside node::Start,
        // thread "nodejs", seconds after launch). startAttempted is the
        // permanent gate: once nativeStart has been invoked, every later
        // ensureStarted() in this process is a no-op.
        // Extraction fail backoff window: retry abhi mat karo,
        // isBooting() is dauran true hai taaki auto-restart na mare.
        if (System.currentTimeMillis() < setupRetryNotBeforeMs) return
        if (!startAttempted.compareAndSet(false, true)) return
        setupInProgress = true

        // Setup may throw (extraction, migration, auth init). If it throws
        // BEFORE nativeStart runs, V8 was never initialized, so reset the
        // gate and let a later ensureStarted() retry. projectDir/mainJs are
        // pure path constructions and stay outside the try.
        val projectDir = File(ctx.filesDir, "nodejs-project")
        try {
            // v148 session privacy: BEFORE node reads the auth dir, run the
            // one-time migration/purge of the legacy public session backup
            // (Download/WhatsAyX/session). A stranded backup is imported into
            // the private auth dir only when no private session exists, and
            // the public copy is then deleted for good. Synchronous on
            // purpose — extractIfNeeded() below already does blocking IO here.
            SessionMigration.runBlockingOnce(ctx)

            // SECURITY: Generate per-installation gateway auth token BEFORE starting Node,
            // so it can be passed via environment (process-private, not on command line).
            val apiToken = GatewayAuth.init(ctx)

            // Smart AI reminders: static app context for the reminder store/scheduler.
            // (Chat composer and .vv are frozen — this init lives at app startup.)
            Reschedule.init(ctx.applicationContext)
            ScheduledSend.rearmAll(ctx.applicationContext)

            // v168: cache the app context for AiKeyStore (app-side encrypted copy
            // of the real aiApiKey) so context-less callers (GatewayClient) can
            // read it. Runs before the gateway serves any settings.
            AiKeyStore.init(ctx)

            // v170: same early init for the settings mirror (Drive backup's
            // encrypted source of real key/prompt values, fed by the
            // GatewayClient.patchSettings choke point) and DriveBackup itself.
            SettingsMirror.init(ctx)
            DriveBackup.init(ctx)

            extractIfNeeded(ctx, projectDir)

            // v291: FIXED per-account mapping (Design A). The main process
            // always runs account 1; the :gateway2 process always runs
            // account 2. Each account gets its OWN auth dir + data dir +
            // media dir AND its own port, so the two Baileys sockets never
            // share a file or a port. Account 1 keeps the historic "auth"/
            // "media" dirs and no WAGW_DATA_DIR (so its messages.json/
            // chats.json/lidmap.json stay exactly where they have always
            // been). Account 2 uses auth2/auth2-data/media2 on port 8766.
            // Switching the ACTIVE account never touches this: the UI just
            // re-points GatewayClient at the other (already live) gateway.
            AccountStore.init(ctx)
            val account = (if (accountId != null) AccountStore.accountById(accountId) else AccountStore.accountById("1"))
                ?: throw IllegalStateException("no account $accountId")
            val port = if (account.id == "2") PORT2 else PORT

            // Android has no /tmp and no HOME — node/npm code assumes both exist.
            val authDir = File(ctx.noBackupFilesDir, account.authDir).apply { mkdirs() }
            // v291: per-account V8 compile cache — the two node processes
            // must not share one (concurrent access to the same cache dir).
            val compileCache = File(ctx.cacheDir, if (account.id == "2") "node-compile-cache2" else "node-compile-cache").apply { mkdirs() }

            NodeBridge.nativeSetenv("TMPDIR", ctx.cacheDir.absolutePath)
            NodeBridge.nativeSetenv("HOME", ctx.filesDir.absolutePath)
            NodeBridge.nativeSetenv("NODE_COMPILE_CACHE", compileCache.absolutePath)
            // V8 sizes old-space from total RAM; cap it so the OS doesn't OOM-kill the app.
            NodeBridge.nativeSetenv("NODE_OPTIONS", "--max-old-space-size-percentage=50")
            NodeBridge.nativeSetenv("WAGW_AUTH_DIR", authDir.absolutePath)
            // v290: only account 2 sets a data dir (account 1 keeps the
            // historic dirname-of-auth location). The gateway's DATA_DIR
            // falls back to dirname(AUTH_DIR) when this is unset.
            val dataDirName = account.dataDir
            if (dataDirName != null) {
                val dataDir = File(ctx.noBackupFilesDir, dataDirName).apply { mkdirs() }
                NodeBridge.nativeSetenv("WAGW_DATA_DIR", dataDir.absolutePath)
            }
            NodeBridge.nativeSetenv("WAGW_PORT", port.toString())
            // SECURITY: Gateway API token — the Node.js gateway requires this on
            // sensitive routes. Passed via env (not argv) to avoid /proc/cmdline exposure.
            // Never log this value.
            NodeBridge.nativeSetenv("WAGW_API_TOKEN", apiToken)
            val mediaDir = File(ctx.filesDir, account.mediaDir).apply { mkdirs() }
            NodeBridge.nativeSetenv("WAGW_MEDIA_DIR", mediaDir.absolutePath)
        } catch (e: Exception) {
            setupInProgress = false
            startAttempted.set(false)
            setupFailCount++
            val backoffMs = minOf(5_000L shl minOf(setupFailCount - 1, 5), 120_000L)
            setupRetryNotBeforeMs = System.currentTimeMillis() + backoffMs
            Log.w(TAG, "node setup failed before start (fail #$setupFailCount), retry after ${backoffMs}ms: ${e.message}")
            return
        }

        val mainJs = File(projectDir, "main.js").absolutePath
        setupFailCount = 0
        setupRetryNotBeforeMs = 0L
        startInvokedAtMs = System.currentTimeMillis()
        setupInProgress = false
        started.set(true)
        Thread({
            Log.i(TAG, "starting node: $mainJs")
            val rc = NodeBridge.nativeStart(arrayOf("node", mainJs), projectDir.absolutePath)
            // v195: do NOT reset startAttempted here. A second nativeStart
            // in this process asserts inside node::Start and SIGABRTs the
            // app (2026-10-27 tombstones). `started` is liveness only, so
            // it still drops — but the gateway only comes back in a FRESH
            // process (app relaunch / NodeRestartReceiver alarm).
            started.set(false)
            Log.w(TAG, "node exited rc=$rc — gateway stays down until a fresh process starts it again (app relaunch / restart alarm)")
        }, "nodejs").start()
    }

    private fun extractIfNeeded(ctx: Context, projectDir: File) {
        // v291: the main process and the :gateway2 process can start at
        // once on a fresh install/update — both would see "no marker" and
        // extract into the same dir concurrently, corrupting main.js. A
        // file lock serializes extraction; the second process waits, then
        // sees the marker and skips. The lock is released when the channel
        // closes (the `.use` blocks).
        val lockFile = File(ctx.filesDir, "nodejs-project.lock")
        java.io.RandomAccessFile(lockFile, "rw").channel.use { ch ->
            // FileLock is AutoCloseable, not Closeable — no `.use` on it;
            // release explicitly in finally.
            val lock = ch.lock()
            try {
                // Hash marker, NOT lastUpdateTime: every app update used to
                // delete + re-extract the whole project (node_modules
                // included, 20 s+ on phone) even when the gateway code was
                // byte-identical — port 8765 stayed closed that whole time
                // ("Engine down · starting...", settings save 5 s timeout).
                // Now extraction happens only when the bundled gateway
                // actually changed: marker = "<rootJsSha256>:<pkgSha256>".
                // CI writes assets/nodejs-project.hash (two lines:
                // root=<sha> / pkg=<sha>); builds without it fall back to
                // hashing the zip entries directly.
                val marker = File(projectDir, ".version")
                val bundled = bundledGatewayHash(ctx)
                val existing = if (marker.exists()) marker.readText().trim() else ""
                // Size>0 bhi: 0-byte critical file (killed mid-write)
                // exists() par pass hoke marker good likhwa deti thi,
                // node har boot crash, extraction kabhi dobara nahi.
                val mainJsPresent = File(projectDir, "main.js").let { it.exists() && it.length() > 0L }
                val baileysPresent = File(projectDir, "node_modules/@whiskeysockets/baileys/package.json").let { it.exists() && it.length() > 0L }
                // Critical modules sab present hon tabhi skip — aadha
                // extraction marker good likh ke gateway permanently
                // down kar deta tha (QR black, gateway not responding).
                val criticalPresent = listOf(
                    "main.js", "custom-ai.js", "opus.js", "package.json",
                    "node_modules/@whiskeysockets/baileys/lib/index.js",
                    "node_modules/express/package.json",
                    "node_modules/pino/package.json",
                    "node_modules/qrcode/package.json"
                ).all { val f = File(projectDir, it); f.exists() && f.length() > 0L }
                if (existing == bundled && mainJsPresent && baileysPresent && criticalPresent) return

                // Only the root JS changed and node_modules is already on
                // disk → refresh root files only, keep node_modules. A
                // package.json change (deps may differ), a missing
                // node_modules, or no/legacy marker → full extract.
                val bundledPkg = bundled.substringAfter(':', "")
                val existingPkg = existing.substringAfter(':', "")
                val rootOnly = existingPkg.isNotEmpty() && existingPkg == bundledPkg &&
                    File(projectDir, "node_modules").isDirectory && mainJsPresent && baileysPresent && criticalPresent

                Log.i(TAG, "extracting nodejs-project.zip (rootOnly=$rootOnly)")
                if (!rootOnly) {
                    projectDir.deleteRecursively()
                    projectDir.mkdirs()
                }

                ctx.assets.open("nodejs-project.zip").use { raw ->
                    ZipInputStream(raw).use { zip ->
                        var e = zip.nextEntry
                        val buf = ByteArray(64 * 1024)
                        val baseCanonical = projectDir.canonicalPath + File.separator
                        while (e != null) {
                            if (rootOnly && (e.name.startsWith("node_modules/") || e.name == "node_modules")) {
                                zip.closeEntry()
                                e = zip.nextEntry
                                continue
                            }
                            val out = File(projectDir, e.name)
                            if (!out.canonicalPath.startsWith(baseCanonical) && out.canonicalPath != projectDir.canonicalPath) {
                                throw SecurityException("Blocked zip entry: ${e.name}")
                            }
                            if (e.isDirectory) {
                                out.mkdirs()
                            } else {
                                out.parentFile?.mkdirs()
                                FileOutputStream(out).use { fos ->
                                    var n = zip.read(buf)
                                    while (n >= 0) { fos.write(buf, 0, n); n = zip.read(buf) }
                                }
                            }
                            zip.closeEntry()
                            e = zip.nextEntry
                        }
                    }
                }
                // Verify BEFORE writing the marker: a half-finished
                // extraction (killed mid-write, truncated zip entry)
                // must never be marked good — node would crash on a
                // missing module every boot and the marker would stop
                // re-extraction forever. Throwing here resets the start
                // gate and the next ensureStarted() re-extracts clean.
                val criticalOk = listOf(
                    "main.js", "custom-ai.js", "opus.js", "package.json",
                    "node_modules/@whiskeysockets/baileys/lib/index.js",
                    "node_modules/express/package.json",
                    "node_modules/pino/package.json",
                    "node_modules/qrcode/package.json"
                ).all { val f = File(projectDir, it); f.exists() && f.length() > 0L }
                if (!criticalOk) {
                    throw IllegalStateException("gateway extraction incomplete (critical module missing) — will re-extract")
                }
                marker.writeText(bundled)
                Log.i(TAG, "extraction done")
            } finally {
                lock.release()
            }
        }
    }

    /**
     * "<rootJsSha256>:<packageJsonSha256>" of the BUNDLED gateway.
     * Fast path: CI writes assets/nodejs-project.hash next to the zip
     * (root=<sha> / pkg=<sha>, root = sha256 of the sorted root *.js
     * files concatenated). Fallback for builds without that asset:
     * stream the zip and hash the same entries directly (slower, but
     * still no disk writes — and only until the marker is written).
     */
    private fun bundledGatewayHash(ctx: Context): String {
        try {
            val lines = ctx.assets.open("nodejs-project.hash").bufferedReader().use { it.readLines() }
            var root = ""
            var pkg = ""
            for (line in lines) {
                val t = line.trim()
                if (t.startsWith("root=")) root = t.removePrefix("root=").trim()
                if (t.startsWith("pkg=")) pkg = t.removePrefix("pkg=").trim()
            }
            if (root.isNotEmpty() && pkg.isNotEmpty()) return "$root:$pkg"
        } catch (_: Exception) {
            // No hash asset in this build — fall through to zip scan.
        }
        val rootFiles = sortedMapOf<String, ByteArray>()
        var pkgBytes: ByteArray? = null
        var lockBytes: ByteArray? = null
        ctx.assets.open("nodejs-project.zip").use { raw ->
            ZipInputStream(raw).use { zip ->
                var e = zip.nextEntry
                while (e != null) {
                    val name = e.name
                    if (!e.isDirectory && !name.contains('/')) {
                        if (name.endsWith(".js")) rootFiles[name] = zip.readBytes()
                        else if (name == "package.json") pkgBytes = zip.readBytes()
                        else if (name == "package-lock.json") lockBytes = zip.readBytes()
                    }
                    zip.closeEntry()
                    e = zip.nextEntry
                }
            }
        }
        val rootDigest = MessageDigest.getInstance("SHA-256")
        for ((_, bytes) in rootFiles) rootDigest.update(bytes)
        val pkgDigest = MessageDigest.getInstance("SHA-256")
        pkgBytes?.let { pkgDigest.update(it) }
        rootFiles["patch-baileys.js"]?.let { pkgDigest.update(it) }
        lockBytes?.let { pkgDigest.update(it) }
        return rootDigest.digest().toHex() + ":" + pkgDigest.digest().toHex()
    }

    private fun ByteArray.toHex(): String = joinToString("") { "%02x".format(it) }
}
