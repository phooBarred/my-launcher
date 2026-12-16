package com.mylauncher

import android.app.Application
import android.content.Intent
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.mylauncher.ui.theme.EdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import androidx.core.content.pm.PackageInfoCompat
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.android.launcher3.BuildConfig
import com.mylauncher.ui.theme.LawnchairTheme
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.OutputStream
import java.net.URL
import java.security.MessageDigest
import javax.net.ssl.HttpsURLConnection
import kotlinx.coroutines.*
import org.json.JSONObject

class UpdatesActivity : ComponentActivity() {
    private val model by viewModels<UpdatesModel>()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            LawnchairTheme {
                EdgeToEdge()
                Surface(Modifier.fillMaxSize()) {
                    Column(
                        Modifier.systemBarsPadding().verticalScroll(rememberScrollState()).padding(24.dp),
                        verticalArrangement = Arrangement.spacedBy(16.dp),
                    ) {
                        TextButton(onClick = { finish() }) { Text("Back to settings") }
                        Text("Updates", style = MaterialTheme.typography.headlineLarge)
                        Text("My Launcher " + BuildConfig.VERSION_NAME)
                        HorizontalDivider()
                        Text(model.status, style = MaterialTheme.typography.titleMedium)
                        model.release?.let { Text(it.notes) }
                        if (model.busy) {
                            if (model.progress < 0) LinearProgressIndicator(Modifier.fillMaxWidth())
                            else LinearProgressIndicator(progress = { model.progress }, modifier = Modifier.fillMaxWidth())
                            TextButton(onClick = model::cancel) { Text("Cancel") }
                        } else {
                            if (model.ready) {
                                Button(onClick = { model.install(this@UpdatesActivity) }) { Text("Install") }
                            } else if (model.release != null) {
                                Button(onClick = model::download) { Text(if (model.failed) "Retry download" else "Download") }
                            }
                            OutlinedButton(onClick = model::check) { Text("Check for updates") }
                        }
                    }
                }
            }
        }
    }
}

data class Release(val code: Long, val name: String, val notes: String, val url: URL, val sha: String)

class UpdatesModel(private val app: Application) : AndroidViewModel(app) {
    private val path = File(app.cacheDir, "updates")
    private val apk = File(path, "My-Launcher.apk")
    private var job: Job? = null
    var release by mutableStateOf<Release?>(null)
    var status by mutableStateOf(if (BuildConfig.UPDATE_FEED.isBlank()) "Update source not configured" else "Ready to check")
    var busy by mutableStateOf(false)
    var failed by mutableStateOf(false)
    var progress by mutableFloatStateOf(-1f)
    var ready by mutableStateOf(false)

    init {
        path.mkdirs()
        apk.delete()
    }

    private fun runTask(action: suspend () -> Unit) {
        if (busy) return
        busy = true
        failed = false
        progress = -1f
        job = viewModelScope.launch {
            try {
                action()
            } catch (e: CancellationException) {
                status = "Canceled"
            } catch (e: Exception) {
                failed = true
                status = if (e is IllegalArgumentException) "Update failed validation" else "Update failed. Check your connection and try again."
            } finally {
                if (!ready) apk.delete()
                busy = false
            }
        }
    }

    fun cancel() { job?.cancel() }

    private fun secure(url: URL) = ReleaseChecks.https(url)

    private suspend fun fetch(url: URL, limit: Long, out: OutputStream) {
        var next = secure(url)
        repeat(5) {
            val connection = next.openConnection() as HttpsURLConnection
            connection.connectTimeout = 12000
            connection.readTimeout = 15000
            connection.instanceFollowRedirects = false
            try {
                if (connection.responseCode in listOf(301, 302, 303, 307, 308)) {
                    next = secure(URL(next, connection.getHeaderField("Location")))
                    return@repeat
                }
                check(connection.responseCode == 200)
                val size = connection.contentLengthLong
                require(size <= limit)
                val buffer = ByteArray(65536)
                var total = 0L
                connection.inputStream.use { input ->
                    while (true) {
                        currentCoroutineContext().ensureActive()
                        val n = input.read(buffer)
                        if (n < 0) break
                        total += n
                        require(total <= limit)
                        out.write(buffer, 0, n)
                        if (size > 0 && limit > 65536) progress = (total.toFloat() / size).coerceAtMost(1f)
                    }
                }
                require(total > 0 && (size < 0 || total == size))
                return
            } finally {
                connection.disconnect()
            }
        }
        error("Too many redirects")
    }

    fun check() {
        if (BuildConfig.UPDATE_FEED.isBlank()) {
            status = "Update source not configured"
            return
        }
        ready = false
        release = null
        runTask {
            status = "Checking for updates…"
            val info = withContext(Dispatchers.IO) {
                val out = ByteArrayOutputStream()
                fetch(URL(BuildConfig.UPDATE_FEED), 65536, out)
                val json = JSONObject(out.toString("UTF-8"))
                require(json.getString("package") == app.packageName)
                require(json.getInt("minSdk") <= Build.VERSION.SDK_INT)
                val digest = json.getString("sha256").lowercase()
                require(digest.matches(Regex("[a-f0-9]{64}")))
                Release(json.getLong("versionCode"), json.getString("versionName"),
                    json.getString("notes"), secure(URL(json.getString("url"))), digest)
            }
            if (info.code > BuildConfig.VERSION_CODE) {
                release = info
                status = "Version " + info.name + " available"
            } else status = "Up to date"
        }
    }

    @Suppress("DEPRECATION")
    private fun verify(file: File, info: Release) {
        val digest = MessageDigest.getInstance("SHA-256")
        file.inputStream().use { input ->
            val buf = ByteArray(65536)
            while (true) {
                val n = input.read(buf)
                if (n == -1) break
                digest.update(buf, 0, n)
            }
        }
        val hex = digest.digest().joinToString("") { "%02x".format(it) }
        require(hex == info.sha)
        val flags = if (Build.VERSION.SDK_INT >= 28) PackageManager.GET_SIGNING_CERTIFICATES else PackageManager.GET_SIGNATURES
        val pm = app.packageManager
        val archive = requireNotNull(pm.getPackageArchiveInfo(file.absolutePath, flags))
        val installed = pm.getPackageInfo(app.packageName, flags)
        fun certificate(pkg: PackageInfo): ByteArray {
            val signers = if (Build.VERSION.SDK_INT >= 28) pkg.signingInfo?.apkContentsSigners else pkg.signatures
            return requireNotNull(signers?.singleOrNull()).toByteArray()
        }
        require(archive.versionName == info.name)
        ReleaseChecks.check(
            app.packageName, archive.packageName, PackageInfoCompat.getLongVersionCode(installed),
            info.code, PackageInfoCompat.getLongVersionCode(archive), Build.VERSION.SDK_INT,
            requireNotNull(archive.applicationInfo).minSdkVersion,
            certificate(installed), certificate(archive), info.sha, hex,
        )
    }

    fun download() = runTask {
        val info = requireNotNull(release)
        status = "Downloading " + info.name
        withContext(Dispatchers.IO) {
            apk.outputStream().use { fetch(info.url, 256L * 1024 * 1024, it) }
            verify(apk, info)
        }
        ready = true
        status = "Verified " + info.name
    }

    fun install(activity: ComponentActivity) = runTask {
        if (!app.packageManager.canRequestPackageInstalls()) {
            status = "Allow installs from My Launcher, then return and tap Install"
            activity.startActivity(Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:" + app.packageName)))
            return@runTask
        }
        ready = false
        withContext(Dispatchers.IO) { verify(apk, requireNotNull(release)) }
        ready = true
        val uri = FileProvider.getUriForFile(app, app.packageName + ".fileprovider", apk)
        activity.startActivity(Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, "application/vnd.android.package-archive")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        })
        status = "Confirm installation in Android"
    }
}
