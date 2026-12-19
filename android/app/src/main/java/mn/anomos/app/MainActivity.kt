package mn.anomos.app

import android.Manifest
import android.app.Activity
import android.app.DownloadManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.os.Build
import android.net.Uri
import android.os.Bundle
import android.os.Environment
import android.provider.MediaStore
import android.provider.Settings
import android.webkit.JavascriptInterface
import android.webkit.ValueCallback
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import org.json.JSONArray
import org.json.JSONObject

class MainActivity : Activity() {

    private companion object { const val FILE_REQ = 7001 }

    private lateinit var web: WebView
    private var fileCallback: ValueCallback<Array<Uri>>? = null
    private var cameraUri: Uri? = null
    private var updateDownloadId = -1L
    private var updateReceiver: BroadcastReceiver? = null

    private fun sendStatus(s: String) {
        runOnUiThread { web.evaluateJavascript("window.onApkStatus&&window.onApkStatus('$s')", null) }
    }

    /** Шинэ APK-г татаж дуусмагц суулгах цонхыг нээнэ. */
    private fun registerUpdateReceiver() {
        if (updateReceiver != null) return
        val r = object : BroadcastReceiver() {
            override fun onReceive(c: Context, i: Intent) {
                val id = i.getLongExtra(DownloadManager.EXTRA_DOWNLOAD_ID, -1L)
                if (id != updateDownloadId) return
                val dm = getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager
                val uri = dm.getUriForDownloadedFile(id)
                if (uri == null) { sendStatus("error"); return }
                sendStatus("installing")
                startActivity(
                    Intent(Intent.ACTION_VIEW)
                        .setDataAndType(uri, "application/vnd.android.package-archive")
                        .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
                )
            }
        }
        val f = IntentFilter(DownloadManager.ACTION_DOWNLOAD_COMPLETE)
        // DownloadManager-ийн системийн мэдэгдлийг Android 13+ дээр EXPORTED флагтай хүлээн авна.
        if (Build.VERSION.SDK_INT >= 33) registerReceiver(r, f, Context.RECEIVER_EXPORTED) else registerReceiver(r, f)
        updateReceiver = r
    }

    override fun onDestroy() {
        updateReceiver?.let { try { unregisterReceiver(it) } catch (_: Exception) {} }
        super.onDestroy()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        web = WebView(this)
        setContentView(web)
        web.settings.javaScriptEnabled = true
        web.settings.domStorageEnabled = true
        val url = BuildConfig.APP_URL
        val remote = !url.contains("YOUR_DOMAIN")
        val origin = Uri.parse(url).let { "${it.scheme}://${it.host}" }
        web.webViewClient = object : WebViewClient() {
            override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean {
                val u = request.url
                if (u.scheme == "file" || (remote && u.toString().startsWith(origin))) return false
                startActivity(Intent(Intent.ACTION_VIEW, u))   // гадны холбоосыг хөтөчид нээнэ
                return true
            }
            override fun onReceivedError(view: WebView, request: WebResourceRequest, error: WebResourceError) {
                if (request.isForMainFrame) view.loadUrl("file:///android_asset/offline.html")
            }
        }
        web.addJavascriptInterface(Bridge(), "AndroidBridge")
        // Зураг/файл сонгох (<input type="file">) WebView дээр өөрөө ажилладаггүй тул энд зохицуулна.
        web.webChromeClient = object : WebChromeClient() {
            override fun onShowFileChooser(
                view: WebView, callback: ValueCallback<Array<Uri>>, params: FileChooserParams
            ): Boolean {
                fileCallback?.onReceiveValue(null)
                fileCallback = callback
                cameraUri = null
                val pick = Intent(Intent.ACTION_GET_CONTENT).addCategory(Intent.CATEGORY_OPENABLE).setType("image/*")
                val extras = ArrayList<Intent>()
                if (Build.VERSION.SDK_INT >= 29) {
                    try {
                        val v = ContentValues().apply {
                            put(MediaStore.Images.Media.DISPLAY_NAME, "anomos_${System.currentTimeMillis()}.jpg")
                            put(MediaStore.Images.Media.MIME_TYPE, "image/jpeg")
                            put(MediaStore.Images.Media.RELATIVE_PATH, "Pictures/Anomos")
                        }
                        cameraUri = contentResolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, v)
                        cameraUri?.let {
                            extras.add(
                                Intent(MediaStore.ACTION_IMAGE_CAPTURE)
                                    .putExtra(MediaStore.EXTRA_OUTPUT, it)
                                    .addFlags(Intent.FLAG_GRANT_WRITE_URI_PERMISSION or Intent.FLAG_GRANT_READ_URI_PERMISSION)
                            )
                        }
                    } catch (_: Exception) { cameraUri = null }
                }
                val chooser = Intent(Intent.ACTION_CHOOSER)
                    .putExtra(Intent.EXTRA_INTENT, pick)
                    .putExtra(Intent.EXTRA_TITLE, "Зураг авах эсвэл сонгох")
                    .putExtra(Intent.EXTRA_INITIAL_INTENTS, extras.toTypedArray())
                return try {
                    startActivityForResult(chooser, FILE_REQ)
                    true
                } catch (e: Exception) {
                    fileCallback = null
                    callback.onReceiveValue(null)
                    false
                }
            }
        }
        // Вэб хувилбарыг серверээс ачаалдаг тул шинэчлэлт шууд ирнэ. Хаяг тохируулаагүй бол суулгасан хувилбарыг (зөвхөн хөгжүүлэлтэд) ашиглана.
        web.loadUrl(if (remote) url else "file:///android_asset/index.html")
        if (Build.VERSION.SDK_INT >= 33) {
            requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 1)
        }
    }

    @Deprecated("Deprecated in Java")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        if (requestCode != FILE_REQ) { super.onActivityResult(requestCode, resultCode, data); return }
        val picked = data?.data
        val cameraUsed = resultCode == RESULT_OK && picked == null && cameraUri != null
        val result: Array<Uri>? = when {
            resultCode != RESULT_OK -> null
            picked != null -> arrayOf(picked)
            cameraUri != null -> arrayOf(cameraUri!!)
            else -> null
        }
        if (!cameraUsed) cameraUri?.let { try { contentResolver.delete(it, null, null) } catch (_: Exception) {} }
        fileCallback?.onReceiveValue(result)
        fileCallback = null
        cameraUri = null
    }

    @Deprecated("Deprecated in Java")
    override fun onBackPressed() {
        if (web.canGoBack()) web.goBack() else super.onBackPressed()
    }

    inner class Bridge {

        @JavascriptInterface
        fun isAccessibilityEnabled(): Boolean {
            val enabled = Settings.Secure.getString(
                contentResolver, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES
            ) ?: return false
            return enabled.split(':').any {
                ComponentName.unflattenFromString(it)?.let { c ->
                    c.packageName == packageName && c.className.endsWith("BlockerService")
                } ?: false
            }
        }

        @JavascriptInterface
        fun openAccessibilitySettings() {
            startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        }

        @JavascriptInterface
        fun getInstalledApps(): String {
            val pm = packageManager
            val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
            val list = pm.queryIntentActivities(intent, 0)
                .filter { it.activityInfo.packageName != packageName }
                .map { JSONObject().put("pkg", it.activityInfo.packageName).put("label", it.loadLabel(pm).toString()) }
                .sortedBy { it.getString("label").lowercase() }
            val arr = JSONArray()
            list.forEach { arr.put(it) }
            return arr.toString()
        }

        @JavascriptInterface
        fun startBlock(pkgsJson: String, minutes: Int) {
            val arr = JSONArray(pkgsJson)
            val set = HashSet<String>()
            for (i in 0 until arr.length()) set.add(arr.getString(i))
            getSharedPreferences("block", Context.MODE_PRIVATE).edit()
                .putStringSet("pkgs", set)
                .putLong("until", System.currentTimeMillis() + minutes * 60_000L)
                .apply()
        }

        @JavascriptInterface
        fun getAppVersion(): String {
            val info = packageManager.getPackageInfo(packageName, 0)
            @Suppress("DEPRECATION")
            val code = if (Build.VERSION.SDK_INT >= 28) info.longVersionCode else info.versionCode.toLong()
            return JSONObject().put("name", info.versionName ?: "").put("code", code).toString()
        }

        /** Зөвхөн өөрийн (APP_URL) домэйн дээрх https хаягаас татна. */
        @JavascriptInterface
        fun installUpdate(url: String): String {
            if (BuildConfig.APP_URL.contains("YOUR_DOMAIN")) return "rejected"
            val u = Uri.parse(url)
            if (u.scheme != "https" || u.host != Uri.parse(BuildConfig.APP_URL).host) return "rejected"
            if (Build.VERSION.SDK_INT >= 26 && !packageManager.canRequestPackageInstalls()) {
                startActivity(
                    Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:$packageName"))
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                )
                return "permission"
            }
            val dm = getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager
            val req = DownloadManager.Request(u)
                .setTitle("Anomos шинэчлэлт")
                .setMimeType("application/vnd.android.package-archive")
                .setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
                .setDestinationInExternalFilesDir(this@MainActivity, Environment.DIRECTORY_DOWNLOADS, "anomos-update.apk")
            updateDownloadId = dm.enqueue(req)
            registerUpdateReceiver()
            return "downloading"
        }

        @JavascriptInterface
        fun getBlockRemaining(): Long {
            val until = getSharedPreferences("block", Context.MODE_PRIVATE).getLong("until", 0L)
            return maxOf(0L, until - System.currentTimeMillis())
        }

        @JavascriptInterface
        fun shareText(title: String, text: String) {
            val send = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, text)
            startActivity(Intent.createChooser(send, title).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        }

        @JavascriptInterface
        fun showNotification(id: String, title: String, body: String) {
            val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            val channel = "tasks"
            if (Build.VERSION.SDK_INT >= 26) {
                nm.createNotificationChannel(NotificationChannel(channel, "Даалгавар", NotificationManager.IMPORTANCE_DEFAULT))
            }
            val open = android.app.PendingIntent.getActivity(
                this@MainActivity, 0, Intent(this@MainActivity, MainActivity::class.java),
                android.app.PendingIntent.FLAG_IMMUTABLE or android.app.PendingIntent.FLAG_UPDATE_CURRENT
            )
            val b = if (Build.VERSION.SDK_INT >= 26) android.app.Notification.Builder(this@MainActivity, channel)
                    else android.app.Notification.Builder(this@MainActivity)
            b.setSmallIcon(applicationInfo.icon).setContentTitle(title).setContentText(body)
                .setContentIntent(open).setAutoCancel(true)
            nm.notify(id.hashCode(), b.build())
        }

        @JavascriptInterface
        fun syncNotifications(pendingIdsJson: String) {
            // Дууссан, алдсан, устсан даалгаврын мэдэгдлийг үлдээхгүй.
            val keep = HashSet<Int>()
            val arr = JSONArray(pendingIdsJson)
            for (i in 0 until arr.length()) keep.add(arr.getString(i).hashCode())
            val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            if (Build.VERSION.SDK_INT >= 23) {
                nm.activeNotifications.forEach { if (it.id !in keep) nm.cancel(it.id) }
            }
        }

        @JavascriptInterface
        fun cancelNotify(id: String) {
            (getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager).cancel(id.hashCode())
        }
    }
}
