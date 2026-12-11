package com.inworking.browser

import android.app.Activity
import android.app.AlertDialog
import android.app.DownloadManager
import android.print.PrintAttributes
import android.print.PrintManager
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Intent
import android.content.pm.PackageManager
import android.content.ActivityNotFoundException
import android.content.BroadcastReceiver
import android.content.Context
import android.content.IntentFilter
import android.content.ContentValues
import android.os.Build
import android.provider.MediaStore
import android.util.Base64
import android.graphics.Color
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.net.TrafficStats
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.os.Environment
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import android.webkit.*
import android.widget.*
import java.net.HttpURLConnection
import java.net.URL
import java.io.BufferedInputStream
import java.io.ByteArrayOutputStream
import java.io.BufferedOutputStream
import java.io.File
import java.io.FileOutputStream
import java.util.concurrent.Executors
import com.google.android.gms.auth.api.phone.SmsRetriever
import com.google.android.gms.common.api.CommonStatusCodes
import com.google.android.gms.common.api.Status
import com.google.android.gms.common.api.Scope
import com.google.android.gms.auth.api.identity.AuthorizationRequest
import com.google.android.gms.auth.api.identity.Identity
import android.provider.DocumentsContract

class MainActivity : Activity() {
    private data class Tab(val web: WebView, var title: String = "تب جدید")
    private val tabs = mutableListOf<Tab>()
    private var active = 0
    private lateinit var address: EditText
    private lateinit var host: FrameLayout
    private lateinit var progress: ProgressBar
    private lateinit var tabTitle: TextView
    private lateinit var tabsStrip: LinearLayout
    private lateinit var tabsScroll: HorizontalScrollView
    private lateinit var goButton: Button
    private lateinit var scrollButton: Button
    private lateinit var tabsButton: Button
    private lateinit var projectReportText: TextView
    private lateinit var buildStatusBadge: TextView
    private val githubHandler = Handler(Looper.getMainLooper())
    private val internetMeterHandler = Handler(Looper.getMainLooper())
    private var internetMeterText: TextView? = null
    private var internetMeterWindowStart = 0L
    private var internetMeterWindowBytes = 0L
    private var internetMeterWindowMode = false
    private val internetMeterTask = object : Runnable {
        override fun run() {
            updateInternetMeter()
            internetMeterHandler.postDelayed(this, 5000L)
        }
    }
    private val githubExecutor = Executors.newSingleThreadExecutor()
    private val aiExecutor = Executors.newSingleThreadExecutor()
    private val sctExecutor = Executors.newSingleThreadExecutor()
    private val sctHandler = Handler(Looper.getMainLooper())
    @Volatile private var sctRunning = false
    @Volatile private var sctSessionId = 0
    private var sctButton: Button? = null
    @Volatile private var aiRequestRunning = false
    @Volatile private var aiAccessTokenForSession: String? = null
    @Volatile private var githubRequestRunning = false
    @Volatile private var githubTokenForSession: String? = null
    private var latestBuildSummary = "هنوز نتیجه‌ای دریافت نشده است"
    private var latestBuildUrl: String? = null
    private var latestBuildState = "unknown"
    private val githubPollTask = object : Runnable {
        override fun run() {
            refreshGitHubBuildStatus()
            githubHandler.postDelayed(this, githubPollIntervalMs())
        }
    }
    private var tabsLongPressHandled = false
    private var appInBackground = false
    private lateinit var newsTopText: TextView
    private lateinit var newsBottomText: TextView
    private lateinit var newsPlayButton: Button
    private var newsRunning = true
    @Volatile private var tvRecording = false
    @Volatile private var tvRecordConnection: HttpURLConnection? = null
    private var tvRecordThread: Thread? = null
    private var tvRecordUri: Uri? = null
    private var tvRecordMime: String = "application/octet-stream"
    private var tvMediaPlayer: android.media.MediaPlayer? = null
    private var tvVideoView: VideoView? = null
    private var tvStatusView: TextView? = null
    private var tvCurrentUrl: String = ""
    private val newsHandler = Handler(Looper.getMainLooper())
    private val newsExecutor = Executors.newSingleThreadExecutor()
    private val newsRefreshTask = object : Runnable {
        override fun run() {
            refreshNews()
            newsHandler.postDelayed(this, newsRefreshIntervalMs())
        }
    }
    private val documentExportRequest = 705
    private val dateFormat = java.text.SimpleDateFormat("yyyy-MM-dd HH:mm", java.util.Locale.getDefault())
    private val downloadHandler = Handler(Looper.getMainLooper())
    private val activeDownloadIds = linkedSetOf<Long>()
    private var activeBlobDownloads = 0
    private var activeSaveAsDownloads = 0
    private var downloadCompletionUntil = 0L
    private var downloadIndicatorFrame = false
    private var downloadPollRunning = false
    private var fileCallback: ValueCallback<Array<Uri>>? = null
    private var pendingWebPermission: PermissionRequest? = null
    private val webMediaPermissionRequest = 706
    private val smsConsentRequest = 707
    private var pendingOtpHost: String? = null
    private var smsReceiverRegistered = false
    private val fileRequest = 701
    private val cloudflareIndexOpenRequest = 710
    private val cloudflareIndexSaveRequest = 711
    private val textEditorOpenRequest = 712
    private val textEditorSaveRequest = 713
    private val senderFilesRequest = 714
    private val senderFolderRequest = 715
    private val senderAuthorizationRequest = 716
    private val fileCreatorSaveRequest = 717
    private var pendingFileCreatorContent: String? = null
    private var pendingFileCreatorName: String = "created_file.txt"
    private val senderExecutor = Executors.newSingleThreadExecutor()
    private val senderPendingUris = mutableListOf<Uri>()
    private var senderPendingTree: Uri? = null
    @Volatile private var senderAccessToken: String? = null
    @Volatile private var senderUploadDone = 0
    @Volatile private var senderUploadFailed = 0
    private var pendingTextEditorContent: String? = null
    private var pendingTextEditorName: String = "document.txt"
    private var pendingCloudflareIndexScript = ""
    private var pendingCloudflareIndexSource: String? = null
    private val visionImageRequest = 708
    private var selectedVisionImage: Uri? = null
    private val prefs by lazy { getSharedPreferences("inworking", MODE_PRIVATE) }
    private val downloadExecutor = Executors.newSingleThreadExecutor()
    private data class PendingDownload(val url: String, val fileName: String, val mime: String, val userAgent: String, val cookies: String?, val referer: String?)
    private var pendingSaveAs: PendingDownload? = null
    private val saveAsRequest = 702
    private data class PendingPageSave(val web: WebView, val format: String, val fileName: String)
    private var pendingPageSave: PendingPageSave? = null
    private val pageSaveRequest = 703
    private val blobSaveAsRequest = 704
    private var pendingBlobFile: File? = null
    private val desktopUserAgent = "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Safari/537.36"

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.statusBarColor = Color.rgb(255, 224, 190)
        val root = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setBackgroundColor(Color.WHITE) }
        val top = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL; setBackgroundColor(Color.rgb(255, 218, 155)) }
        address = EditText(this).apply {
            setSingleLine(true); textSize = 14f; setTextColor(Color.BLACK); setHintTextColor(Color.LTGRAY); setPadding(dp(5), 0, dp(3), 0)
            hint = "example"; setText("https://chatgpt.com/"); imeOptions = android.view.inputmethod.EditorInfo.IME_ACTION_GO
            setBackgroundColor(Color.WHITE)
            setOnEditorActionListener { _, action, _ -> if (action == android.view.inputmethod.EditorInfo.IME_ACTION_GO) { navigate(); true } else false }
        }
        top.addView(address, weight(1.40f, 48))
        top.addView(button("GO", 15f, Color.rgb(255,224,75)) { navigate() }, weight(.45f,48))
        top.addView(View(this).apply { setBackgroundColor(Color.rgb(150,125,75)) }, LinearLayout.LayoutParams(dp(1), dp(30)))
        top.addView(button("Save\nPage", 13f, Color.rgb(255,183,115)) { savePage() }, weight(.62f,48))
        top.addView(View(this).apply { setBackgroundColor(Color.rgb(190,125,75)) }, LinearLayout.LayoutParams(dp(1), dp(32)))
        top.addView(button("Setup", 16f, Color.rgb(255,183,115)) { setup() }, weight(.62f,48))
        top.addView(button("Cloudflare", 12f, Color.rgb(255,196,125)) { showCloudflareHub() }, weight(.78f,48))
        root.addView(top, LinearLayout.LayoutParams(-1, dp(50)))

        // Project report ticker: fixed directly beneath the address bar.
        val projectReportRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setBackgroundColor(Color.rgb(238, 244, 248))
            setPadding(dp(3), dp(2), dp(3), dp(2))
        }
        projectReportText = TextView(this).apply {
            text = "گزارش پروژه: آماده دریافت دستور"
            textSize = 11f
            gravity = Gravity.CENTER_VERTICAL
            setTextColor(Color.rgb(35, 65, 82))
            isSingleLine = true
            ellipsize = android.text.TextUtils.TruncateAt.MARQUEE
            marqueeRepeatLimit = -1
            isSelected = true
            setPadding(dp(7), 0, dp(7), 0)
        }
        projectReportRow.addView(projectReportText, LinearLayout.LayoutParams(0, dp(30), 1f))
        buildStatusBadge = TextView(this).apply {
            text = "● Build"
            textSize = 11f
            gravity = Gravity.CENTER
            setTextColor(Color.GRAY)
            setPadding(dp(7), 0, dp(7), 0)
            setBackgroundColor(Color.rgb(225, 232, 237))
            setOnClickListener { showLatestBuildDetails() }
            setOnLongClickListener { configureGitHubBuild(); true }
        }
        projectReportRow.addView(buildStatusBadge, LinearLayout.LayoutParams(dp(82), dp(30)))
        root.addView(projectReportRow, LinearLayout.LayoutParams(-1, dp(34)))

        val row = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL; setBackgroundColor(Color.rgb(255,225,194)) }
        tabsButton = button("Tabs",20f,Color.rgb(255,132,0)) { openBlankTab() }
        tabsButton.setOnLongClickListener { showTabs(); true }
        row.addView(tabsButton, weight(.72f,52))
        tabsScroll = HorizontalScrollView(this).apply {
            isHorizontalScrollBarEnabled = true
            isFillViewport = false
            setBackgroundColor(Color.rgb(255,238,218))
        }
        tabsStrip = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        tabsScroll.addView(tabsStrip, android.widget.FrameLayout.LayoutParams(-2, -1))
        row.addView(tabsScroll, LinearLayout.LayoutParams(0,dp(52),3f))
        row.addView(button("BACK",17f,Color.rgb(255,132,0)) { back() }, weight(.60f,52))
        row.addView(View(this).apply { setBackgroundColor(Color.rgb(190,125,75)) }, LinearLayout.LayoutParams(dp(1), dp(32)))
        row.addView(button("FORWARD",12f,Color.rgb(255,132,0)) { forward() }, weight(.72f,52))
        root.addView(row, LinearLayout.LayoutParams(-1,dp(54)))

        // Blue page-loading indicator: real WebView progress, immediately below row two.
        progress = ProgressBar(this,null,android.R.attr.progressBarStyleHorizontal).apply {
            max = 100; progressTintList = android.content.res.ColorStateList.valueOf(Color.rgb(55,153,207))
            progressBackgroundTintList = android.content.res.ColorStateList.valueOf(Color.rgb(225,240,246)); visibility = View.GONE
        }
        root.addView(progress, LinearLayout.LayoutParams(-1,dp(3)))
        host = FrameLayout(this).apply { setBackgroundColor(Color.WHITE) }
        root.addView(host, LinearLayout.LayoutParams(-1,0,1f))

        val bottom = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL; setBackgroundColor(Color.rgb(255,238,185)) }
        val items = listOf<Pair<String, () -> Unit>>(
            "Favorites" to { showFavorites() }, "History" to { showHistory() },
            "Files" to { pageFile() }, "Enter" to { pressEnter() }
        )
        // A single direction button replaces the former Up and Down pair.
        scrollButton = button("Down", 14f, Color.rgb(255,247,208)) {
            val goDown = scrollButton.text.toString().equals("Down", true)
            scroll(!goDown)
        }
        bottom.addView(scrollButton, LinearLayout.LayoutParams(0, dp(86), 0.78f))
        items.forEachIndexed { i, item ->
            bottom.addView(
                button(item.first, if(i==0||i==1) 10f else 14f, if(i%2==0) Color.rgb(255,247,208) else Color.rgb(255,239,180), item.second),
                LinearLayout.LayoutParams(0, dp(86), 0.78f)
            )
            if (i == 1) {
                val textAndScreen = LinearLayout(this).apply {
                    orientation = LinearLayout.VERTICAL
                    gravity = Gravity.CENTER
                }
                textAndScreen.addView(
                    button("Text Size", 11f, Color.rgb(255,247,208)) { textSize() },
                    LinearLayout.LayoutParams(-1, 0, 1f)
                )
                textAndScreen.addView(View(this).apply { setBackgroundColor(Color.rgb(190,160,105)) }, LinearLayout.LayoutParams(-1, dp(1)))
                textAndScreen.addView(
                    button("Full Screen", 10f, Color.rgb(255,239,180)) { fullscreen() },
                    LinearLayout.LayoutParams(-1, 0, 1f)
                )
                bottom.addView(textAndScreen, LinearLayout.LayoutParams(0, dp(86), 0.82f))

                // Copy and Past are now one vertical two-button group.
                val copyAndPast = LinearLayout(this).apply {
                    orientation = LinearLayout.VERTICAL
                    gravity = Gravity.CENTER
                }
                copyAndPast.addView(
                    button("Copy", 12f, Color.rgb(255,247,208)) { copy() },
                    LinearLayout.LayoutParams(-1, 0, 1f)
                )
                copyAndPast.addView(View(this).apply { setBackgroundColor(Color.rgb(190,160,105)) }, LinearLayout.LayoutParams(-1, dp(1)))
                copyAndPast.addView(
                    button("Past", 12f, Color.rgb(255,239,180)) { paste() },
                    LinearLayout.LayoutParams(-1, 0, 1f)
                )
                bottom.addView(copyAndPast, LinearLayout.LayoutParams(0, dp(86), 0.82f))

                // Go sits immediately beside the vertical Copy/Past group and
                // performs the same navigation action as the top-row Go button.
                goButton = button("Go", 14f, Color.rgb(255,224,75)) { navigate() }
                bottom.addView(goButton, LinearLayout.LayoutParams(0, dp(86), 0.82f))
            }
        }
        bottom.addView(View(this).apply { setBackgroundColor(Color.rgb(190,160,105)) }, LinearLayout.LayoutParams(dp(1), dp(62)))
        bottom.addView(
            button("Send",24f,Color.rgb(255,247,208)) { pageSend() },
            LinearLayout.LayoutParams(0,dp(86),1.70f)
        )
        root.addView(bottom, LinearLayout.LayoutParams(-1,dp(88)))
        val newsPanel = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Color.rgb(205,225,243))
            setPadding(dp(3), dp(2), dp(3), dp(2))
        }
        fun makeNewsRow(label: String): Pair<LinearLayout, TextView> {
            val line = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
            line.addView(TextView(this).apply {
                text = label; textSize = 10f; gravity = Gravity.CENTER
                setTextColor(Color.rgb(28,76,105)); setBackgroundColor(Color.rgb(225,238,248))
            }, LinearLayout.LayoutParams(dp(72), -1))
            val ticker = TextView(this).apply {
                text = "در حال دریافت آخرین خبرها..."; textSize = 12f; gravity = Gravity.CENTER_VERTICAL
                setTextColor(Color.rgb(20,52,76)); isSingleLine = true; ellipsize = android.text.TextUtils.TruncateAt.MARQUEE
                marqueeRepeatLimit = -1; isSelected = true; setPadding(dp(7), 0, dp(7), 0)
            }
            line.addView(ticker, LinearLayout.LayoutParams(0, -1, 1f))
            return Pair(line, ticker)
        }
        val topNewsRow = makeNewsRow("هواشناسی • زلزله • سهام")
        val bottomNewsRow = makeNewsRow("سیاست • جهان • آسیا • اروپا")
        newsTopText = topNewsRow.second
        newsBottomText = bottomNewsRow.second
        newsPanel.addView(topNewsRow.first, LinearLayout.LayoutParams(-1, 0, 1f))
        newsPanel.addView(View(this).apply { setBackgroundColor(Color.rgb(170,195,215)) }, LinearLayout.LayoutParams(-1, dp(1)))
        newsPanel.addView(bottomNewsRow.first, LinearLayout.LayoutParams(-1, 0, 1f))
        newsPlayButton = button("توقف", 10f, Color.rgb(255,224,150)) { toggleNewsTicker() }
        val newsFrame = FrameLayout(this)
        newsFrame.addView(newsPanel, FrameLayout.LayoutParams(-1, -1))
        newsFrame.addView(newsPlayButton, FrameLayout.LayoutParams(dp(52), -1, Gravity.RIGHT or Gravity.CENTER_VERTICAL))
        // Keep the ticker controls at the far right without covering the scrolling text.
        newsPanel.setPadding(dp(3), dp(2), dp(56), dp(2))
        root.addView(newsFrame, LinearLayout.LayoutParams(-1, dp(70)))
        setContentView(root)
        resetInternetMeterWindow()
        internetMeterHandler.post(internetMeterTask)
        registerSmsConsentReceiver()
        newTab("https://chatgpt.com/")
        newsHandler.post(newsRefreshTask)
        updateProjectReport("مرورگر آماده است؛ گزارش اجرای GitHub در انتظار دریافت")
        githubHandler.post(githubPollTask)
    }

    private fun newTab(url: String) {
        val web = WebView(this)
        web.settings.javaScriptEnabled = true; web.settings.domStorageEnabled = true
        web.settings.loadsImagesAutomatically = true; web.settings.builtInZoomControls = true; web.settings.displayZoomControls = false
        web.settings.domStorageEnabled = true
        web.settings.databaseEnabled = true
        web.settings.javaScriptCanOpenWindowsAutomatically = true
        web.settings.setSupportMultipleWindows(false)
        web.settings.mediaPlaybackRequiresUserGesture = false
        web.settings.cacheMode = WebSettings.LOAD_DEFAULT
        web.settings.loadsImagesAutomatically = !lowPowerImagesDisabled() && !internetSavingEnabled()
        web.settings.blockNetworkImage = lowPowerImagesDisabled() || internetSavingEnabled()
        web.settings.cacheMode = if (internetSavingEnabled()) WebSettings.LOAD_CACHE_ELSE_NETWORK else WebSettings.LOAD_DEFAULT
        web.settings.mediaPlaybackRequiresUserGesture = internetSavingEnabled()
        web.settings.setSupportZoom(true)
        web.settings.mixedContentMode = WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE
        web.settings.userAgentString = userAgentForUrl(url)
        CookieManager.getInstance().setAcceptCookie(true)
        CookieManager.getInstance().setAcceptThirdPartyCookies(web, true)
        web.addJavascriptInterface(BlobDownloadBridge(), "SBBDownloadBridge")
        web.addJavascriptInterface(OtpConsentBridge(web), "SBBOtpBridge")
        web.setOnScrollChangeListener { _, _, _, _, _ ->
            if (isActive(web) && ::scrollButton.isInitialized) updateScrollButtonState(web)
        }
        web.webViewClient = object : WebViewClient() {
            override fun onPageStarted(v: WebView?, u: String?, icon: android.graphics.Bitmap?) { if (isActive(web)) { updateProjectReport("در حال بارگذاری صفحه"); progress.progress=0; progress.visibility=View.VISIBLE; if (::scrollButton.isInitialized) scrollButton.text = "Down"; u?.takeIf { it != "about:blank" }?.let { address.setText(it) } } }
            override fun onPageFinished(v: WebView?, u: String?) {
                installBlobDownloadSupport(web)
                installScrollSupport(web)
                installOtpDetection(web)
                applyWebFont(web)
                if (isActive(web)) { updateProjectReport("بارگذاری صفحه کامل شد"); progress.progress=100; progress.postDelayed({ if(progress.progress==100) progress.visibility=View.GONE },250); u?.takeIf { it != "about:blank" }?.let { address.setText(it); prefs.edit().putString("last",it).apply(); recordHistory(it) }; updateTitle() }
            }
            override fun shouldInterceptRequest(v: WebView?, request: WebResourceRequest?): WebResourceResponse? {
                val uri = request?.url
                if (uri?.host == "sbb-assets.local" && uri.path?.startsWith("/") == true) {
                    val fontName = uri.lastPathSegment ?: return null
                    val allowedFonts = setOf("Persian.ttf", "Thai.ttf", "Hindi.ttf", "Chinese.ttf", "French.ttf", "American.ttf", "Korean.ttf")
                    if (fontName in allowedFonts) {
                        return try {
                            val headers = mapOf("Access-Control-Allow-Origin" to "*", "Cache-Control" to "public, max-age=31536000")
                            WebResourceResponse("font/ttf", "binary", 200, "OK", headers, assets.open(fontName))
                        } catch (_: Exception) { null }
                    }
                }
                return super.shouldInterceptRequest(v, request)
            }
            override fun shouldOverrideUrlLoading(v: WebView?, r: WebResourceRequest?): Boolean {
                val uri=r?.url ?: return false
                if (uri.scheme == "http" || uri.scheme == "https") {
                    // ناوبری عادی (از جمله گزینه Google در پنجره حساب) باید در WebView ادامه یابد.
                    // لمس هر پیوند به‌تنهایی نشانه دانلود نیست؛ فقط پسوندهای شناخته‌شده
                    // یا رویداد واقعی DownloadListener باید پنجره دانلود را باز کنند.
                    if (isAuthenticationUrl(uri.toString())) return false
                    val path = (uri.lastPathSegment ?: "").lowercase(java.util.Locale.ROOT)
                    val extension = path.substringAfterLast('.', "")
                    val downloadExtensions = setOf("zip", "rar", "7z", "apk", "pdf", "doc", "docx", "xls", "xlsx", "ppt", "pptx", "txt", "csv", "mp3", "wav", "m4a", "mp4", "mkv", "avi", "jpg", "jpeg", "png", "gif", "webp", "svg", "epub")
                    if (extension in downloadExtensions && r.isForMainFrame) {
                        showDownloadDialog(uri.toString(), web.settings.userAgentString, null, null, web)
                        return true
                    }
                    return false
                }
                return handleExternalUri(uri)
            }
        }
        web.webChromeClient = object : WebChromeClient() {
            override fun onProgressChanged(v: WebView?, p: Int) { if(isActive(web)) { progress.progress=p; progress.visibility=if(p in 1..99) View.VISIBLE else if(p==100) View.GONE else progress.visibility } }
            override fun onReceivedTitle(v: WebView?, title: String?) { tabs.firstOrNull{it.web===web}?.title=title ?: "تب جدید"; if(isActive(web)) updateTitle() }
            override fun onShowFileChooser(v: WebView?, cb: ValueCallback<Array<Uri>>?, params: FileChooserParams?): Boolean {
                fileCallback?.onReceiveValue(null); fileCallback=cb
                return try { startActivityForResult(params?.createIntent(),fileRequest); true } catch (_:Exception) { fileCallback=null; false }
            }
            override fun onPermissionRequest(request: PermissionRequest?) {
                if (request == null) return
                runOnUiThread {
                    val requested = request.resources ?: emptyArray()
                    val androidPermissions = mutableListOf<String>()
                    if (requested.contains(PermissionRequest.RESOURCE_VIDEO_CAPTURE)) androidPermissions.add(android.Manifest.permission.CAMERA)
                    if (requested.contains(PermissionRequest.RESOURCE_AUDIO_CAPTURE)) androidPermissions.add(android.Manifest.permission.RECORD_AUDIO)
                    if (androidPermissions.isEmpty()) { request.deny(); return@runOnUiThread }
                    val missing = androidPermissions.filter { checkSelfPermission(it) != PackageManager.PERMISSION_GRANTED }
                    if (missing.isEmpty()) request.grant(requested)
                    else {
                        pendingWebPermission = request
                        requestPermissions(missing.toTypedArray(), webMediaPermissionRequest)
                    }
                }
            }
            override fun onPermissionRequestCanceled(request: PermissionRequest?) {
                if (pendingWebPermission === request) pendingWebPermission = null
            }
        }
        web.setDownloadListener { u, agent, disposition, mime, _ ->
            if (isAuthenticationUrl(u)) {
                // برخی پاسخ‌های OAuth با MIME عمومی یا نامی مانند login_with.bin
                // به‌صورت attachment می‌آیند؛ این پاسخ‌ها فایل دانلودی کاربر نیستند.
                showAuthenticationRecoveryDialog(u, web)
            } else if (u.startsWith("blob:") || u.startsWith("data:")) {
                web.evaluateJavascript("window.SBBDownloadFromUrl && window.SBBDownloadFromUrl(${org.json.JSONObject.quote(u)}, ${org.json.JSONObject.quote(URLUtil.guessFileName(u, disposition, mime))}, ${org.json.JSONObject.quote(mime ?: "application/octet-stream")})", null)
            } else showDownloadDialog(u, agent, disposition, mime, web)
        }
        tabs.add(Tab(web)); active=tabs.lastIndex
        host.addView(web,FrameLayout.LayoutParams(-1,-1))
        if (lowPowerEnabled() && prefs.getBoolean("low_power_pause_tabs", true)) tabs.forEachIndexed { index, tab -> if (index != active) tab.web.onPause() }
        if (url == "about:blank") {
            address.setText("")
            address.hint = "example"
        } else {
            address.setText(url)
        }
        web.loadUrl(url)
        updateTitle()
        refreshTabsStrip()
    }
    private fun mobileChromeUserAgent(): String {
        val base = WebSettings.getDefaultUserAgent(this)
        return if (base.contains("Chrome/", true)) base else base + " Chrome/131.0.0.0 Mobile Safari/537.36"
    }

    private fun userAgentForUrl(url: String): String {
        val hostName = Uri.parse(url).host?.lowercase().orEmpty()
        return if (hostName == "whatsapp.com" || hostName.endsWith(".whatsapp.com")) desktopUserAgent
        else if (prefs.getBoolean("desktop_mode", false)) desktopUserAgent else mobileChromeUserAgent()
    }

    private fun handleExternalUri(uri: Uri): Boolean {
        val scheme = uri.scheme?.lowercase() ?: return true
        val intent = when (scheme) {
            "tel" -> Intent(Intent.ACTION_DIAL, uri)
            "sms", "smsto", "mms", "mmsto" -> Intent(Intent.ACTION_SENDTO, uri)
            "mailto" -> Intent(Intent.ACTION_SENDTO, uri)
            "intent" -> try { Intent.parseUri(uri.toString(), Intent.URI_INTENT_SCHEME) } catch (_: Exception) { null }
            else -> Intent(Intent.ACTION_VIEW, uri)
        } ?: return true
        return try {
            startActivity(intent)
            true
        } catch (_: ActivityNotFoundException) {
            val fallback = try { Intent.parseUri(uri.toString(), Intent.URI_INTENT_SCHEME).getStringExtra("browser_fallback_url") } catch (_: Exception) { null }
            if (!fallback.isNullOrBlank() && (fallback.startsWith("https://") || fallback.startsWith("http://"))) {
                current()?.loadUrl(fallback)
            } else toast("برنامه‌ای برای این پیوند در دستگاه پیدا نشد")
            true
        } catch (_: Exception) {
            toast("بازکردن پیوند خارجی ممکن نشد")
            true
        }
    }

    private fun openBlankTab() {
        newTab("about:blank")
        toast("تب خالی جدید باز شد")
    }

    private inner class OtpConsentBridge(private val sourceWeb: WebView) {
        @JavascriptInterface
        fun requestSmsConsent() {
            runOnUiThread {
                val pageUri = Uri.parse(sourceWeb.url ?: "")
                val hostName = pageUri.host ?: return@runOnUiThread
                if (pageUri.scheme != "https") return@runOnUiThread
                if (pendingOtpHost == hostName) return@runOnUiThread
                pendingOtpHost = hostName
                try {
                    SmsRetriever.getClient(this@MainActivity).startSmsUserConsent(null)
                        .addOnFailureListener {
                            pendingOtpHost = null
                            runOnUiThread { toast("دریافت خودکار کد در این دستگاه در دسترس نیست؛ کد را دستی وارد کنید") }
                        }
                } catch (_: Exception) {
                    toast("سرویس دریافت کد پیامکی در دستگاه فعال نیست")
                }
            }
        }
    }

    private fun installOtpDetection(web: WebView) {
        val script = """(function(){
            if(window.__sbbOtpWatcher)return;window.__sbbOtpWatcher=true;
            if(location.protocol!=='https:')return;
            document.addEventListener('focusin',function(e){
                var x=e.target;if(!x||!(/^(INPUT|TEXTAREA)$/i.test(x.tagName)))return;
                var hint=((x.autocomplete||'')+' '+(x.name||'')+' '+(x.id||'')+' '+(x.placeholder||'')+' '+(x.getAttribute('aria-label')||'')).toLowerCase();
                if(x.autocomplete==='one-time-code'||/(otp|code|verify|verification|رمز|کد|تایید|تأیید)/i.test(hint)){
                    try{window.SBBOtpBridge.requestSmsConsent()}catch(_){}
                }
            },true);
        })();"""
        web.evaluateJavascript(script, null)
    }

    private fun registerSmsConsentReceiver() {
        if (smsReceiverRegistered) return
        val filter = IntentFilter(SmsRetriever.SMS_RETRIEVED_ACTION)
        try {
            if (Build.VERSION.SDK_INT >= 33) {
                registerReceiver(smsConsentReceiver, filter, SmsRetriever.SEND_PERMISSION, null, Context.RECEIVER_EXPORTED)
            } else {
                @Suppress("DEPRECATION")
                registerReceiver(smsConsentReceiver, filter, SmsRetriever.SEND_PERMISSION, null)
            }
            smsReceiverRegistered = true
        } catch (_: Exception) {
            smsReceiverRegistered = false
        }
    }

    private val smsConsentReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            if (intent?.action != SmsRetriever.SMS_RETRIEVED_ACTION) return
            @Suppress("DEPRECATION")
            val status = intent.getParcelableExtra<Status>(SmsRetriever.EXTRA_STATUS)
            if (status?.statusCode == CommonStatusCodes.SUCCESS) {
                @Suppress("DEPRECATION")
                val consentIntent = intent.getParcelableExtra<Intent>(SmsRetriever.EXTRA_CONSENT_INTENT)
                if (consentIntent != null) {
                    try { startActivityForResult(consentIntent, smsConsentRequest) }
                    catch (_: Exception) { pendingOtpHost = null; toast("پنجره تأیید پیامک باز نشد") }
                }
            } else {
                pendingOtpHost = null
            }
        }
    }

    private fun acceptSmsCode(message: String?) {
        val hostName = pendingOtpHost
        pendingOtpHost = null
        if (message.isNullOrBlank() || hostName.isNullOrBlank()) return
        val currentWeb = current() ?: return
        if (Uri.parse(currentWeb.url ?: "").host != hostName) return
        val normalized = message
            .replace('۰','0').replace('۱','1').replace('۲','2').replace('۳','3').replace('۴','4')
            .replace('۵','5').replace('۶','6').replace('۷','7').replace('۸','8').replace('۹','9')
            .replace('٠','0').replace('١','1').replace('٢','2').replace('٣','3').replace('٤','4')
            .replace('٥','5').replace('٦','6').replace('٧','7').replace('٨','8').replace('٩','9')
        val code = Regex("(?<!\\\\d)\\\\d{4,8}(?!\\\\d)").findAll(normalized).lastOrNull()?.value ?: return
        val js = """(function(){var code=${org.json.JSONObject.quote(code)};var a=document.activeElement;
            var fields=[...document.querySelectorAll('input:not([type=hidden]),input[autocomplete="one-time-code"]')].filter(x=>x.offsetParent!==null);
            if(a&&a.tagName==='INPUT'&&a.maxLength===1&&fields.length>1){var group=fields.filter(x=>x.maxLength===1);if(group.length>=code.length){group.slice(0,code.length).forEach((x,i)=>{var setter=Object.getOwnPropertyDescriptor(HTMLInputElement.prototype,'value').set;setter.call(x,code[i]);x.dispatchEvent(new Event('input',{bubbles:true}));x.dispatchEvent(new Event('change',{bubbles:true}))});return}}
            var target=(a&&/^(INPUT|TEXTAREA)$/.test(a.tagName))?a:fields.find(x=>x.autocomplete==='one-time-code'||/(otp|code|verify|رمز|کد)/i.test((x.name||'')+' '+(x.id||'')+' '+(x.placeholder||'')));
            if(target){var setter=Object.getOwnPropertyDescriptor(HTMLInputElement.prototype,'value').set;setter.call(target,code);target.dispatchEvent(new Event('input',{bubbles:true}));target.dispatchEvent(new Event('change',{bubbles:true}))}
        })()"""
        currentWeb.evaluateJavascript(js, null)
        toast("کد پیامکی در کادر ورود قرار گرفت")
    }

    private fun installBlobDownloadSupport(web: WebView) {
        val script = """(function(){if(window.__sbbDlInstalled)return;window.__sbbDlInstalled=true;
            var queue=[],busy=false;
            function runNext(){if(busy||!queue.length)return;busy=true;var task=queue.shift();
              fetch(task.url).then(function(r){if(!r.ok)throw new Error('HTTP '+r.status);return r.blob();}).then(function(blob){
                var b=window.SBBDownloadBridge;if(!b)throw new Error('Download bridge unavailable');
                b.beginDownload(task.name||'download',task.mime||blob.type||'application/octet-stream');var size=49152,off=0;
                function next(){if(off>=blob.size){b.finishDownload();busy=false;runNext();return;}var reader=new FileReader(),part=blob.slice(off,Math.min(off+size,blob.size));
                  reader.onload=function(){try{var bytes=new Uint8Array(reader.result),str='';for(var i=0;i<bytes.length;i++)str+=String.fromCharCode(bytes[i]);b.appendDownloadChunk(btoa(str));off+=bytes.length;next();}catch(e){b.failDownload(String(e));busy=false;runNext();}};
                  reader.onerror=function(){b.failDownload('FileReader error');busy=false;runNext();};reader.readAsArrayBuffer(part);}
                next();
              }).catch(function(e){try{window.SBBDownloadBridge.failDownload(String(e));}catch(_){}busy=false;runNext();});
            }
            window.SBBDownloadFromUrl=function(url,name,mime){queue.push({url:url,name:name,mime:mime});runNext();};
            document.addEventListener('click',function(ev){var a=ev.target;while(a&&a.tagName!=='A')a=a.parentElement;if(!a)return;var href=a.href||'',dl=a.getAttribute('download');if((href.indexOf('blob:')===0||href.indexOf('data:')===0)&&(dl!==null||href.indexOf('blob:')===0)){ev.preventDefault();ev.stopImmediatePropagation();window.SBBDownloadFromUrl(href,dl||'download',a.type||'application/octet-stream');}},true);
        })();"""
        web.evaluateJavascript(script, null)
    }

    inner class BlobDownloadBridge {
        private var output: FileOutputStream? = null
        private var tempFile: File? = null
        private var fileName: String = "download"
        private var mimeType: String = "application/octet-stream"
        private var indicatorStarted = false

        @Synchronized @JavascriptInterface
        fun beginDownload(name: String?, mime: String?) {
            try {
                output?.close()
                fileName = cleanDownloadName(name ?: "download").ifBlank { "download" }
                mimeType = mime?.takeIf { it.isNotBlank() } ?: "application/octet-stream"
                tempFile = File(cacheDir, "sbb_blob_${System.currentTimeMillis()}.part")
                output = FileOutputStream(tempFile!!, false)
                if (!indicatorStarted) { indicatorStarted = true; beginBlobDownloadIndicator() }
            } catch (e: Exception) { failDownload(e.message ?: "Cannot create temporary file") }
        }

        @Synchronized @JavascriptInterface
        fun appendDownloadChunk(base64: String?) {
            try {
                val bytes = Base64.decode(base64 ?: return, Base64.DEFAULT)
                output?.write(bytes) ?: throw IllegalStateException("Download was not initialized")
            } catch (e: Exception) { failDownload(e.message ?: "Cannot write download chunk") }
        }

        @Synchronized @JavascriptInterface
        fun finishDownload() {
            try {
                output?.flush(); output?.close(); output = null
                val file = tempFile ?: throw IllegalStateException("No downloaded file")
                val completedName = fileName
                val completedMime = mimeType
                tempFile = null
                if (indicatorStarted) { indicatorStarted = false; finishBlobDownloadIndicator(true) }
                runOnUiThread { publishBlobDownload(file, completedName, completedMime) }
            } catch (e: Exception) { failDownload(e.message ?: "Download could not finish") }
        }

        @Synchronized @JavascriptInterface
        fun failDownload(reason: String?) {
            try { output?.close() } catch (_: Exception) {}
            output = null
            tempFile?.delete(); tempFile = null
            if (indicatorStarted) { indicatorStarted = false; finishBlobDownloadIndicator(false) }
            runOnUiThread { toast("دانلود فایل صفحه ناموفق بود: ${reason ?: "خطا"}") }
        }
    }

    private fun publishBlobDownload(file: File, name: String, mime: String) {
        try {
            if (Build.VERSION.SDK_INT >= 29) {
                val values = ContentValues().apply {
                    put(MediaStore.Downloads.DISPLAY_NAME, name)
                    put(MediaStore.Downloads.MIME_TYPE, mime)
                    put(MediaStore.Downloads.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS)
                    put(MediaStore.Downloads.IS_PENDING, 1)
                }
                val uri = contentResolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
                    ?: throw IllegalStateException("ساخت فایل در پوشه Downloads ناموفق بود")
                contentResolver.openOutputStream(uri)?.use { out -> file.inputStream().use { it.copyTo(out) } }
                    ?: throw IllegalStateException("مسیر ذخیره باز نشد")
                values.clear(); values.put(MediaStore.Downloads.IS_PENDING, 0)
                contentResolver.update(uri, values, null, null)
                file.delete(); toast("دانلود کامل شد: $name")
            } else {
                pendingBlobFile = file
                val intent = Intent(Intent.ACTION_CREATE_DOCUMENT).apply {
                    addCategory(Intent.CATEGORY_OPENABLE); type = mime; putExtra(Intent.EXTRA_TITLE, name)
                }
                startActivityForResult(intent, blobSaveAsRequest)
            }
        } catch (e: Exception) { file.delete(); toast("ذخیره فایل ناموفق بود: ${e.message ?: "خطا"}") }
    }

    private fun copyBlobToUri(file: File, uri: Uri) {
        try {
            contentResolver.openOutputStream(uri, "w")?.use { out -> file.inputStream().use { it.copyTo(out) } }
                ?: throw IllegalStateException("مسیر ذخیره باز نشد")
            toast("دانلود کامل شد")
        } catch (e: Exception) { toast("ذخیره فایل ناموفق بود: ${e.message}") }
        finally { file.delete() }
    }

    private fun isActive(web:WebView)=tabs.getOrNull(active)?.web===web
    private fun lowPowerEnabled() = prefs.getBoolean("low_power", false)
    private fun lowPowerImagesDisabled() = lowPowerEnabled() && prefs.getBoolean("low_power_no_images", false)
    private fun internetSavingEnabled() = prefs.getBoolean("decrease_internet", false)
    private fun githubPollIntervalMs() = if (internetSavingEnabled()) 5 * 60 * 1000L else 60_000L
    private fun newsRefreshIntervalMs() = if (internetSavingEnabled()) 2 * 60 * 60 * 1000L else 30 * 60 * 1000L
    private fun applyLowPowerSettings() {
        tabs.forEachIndexed { index, tab ->
            tab.web.settings.loadsImagesAutomatically = !lowPowerImagesDisabled() && !internetSavingEnabled()
            tab.web.settings.blockNetworkImage = lowPowerImagesDisabled() || internetSavingEnabled()
            tab.web.settings.cacheMode = if (internetSavingEnabled()) WebSettings.LOAD_CACHE_ELSE_NETWORK else WebSettings.LOAD_DEFAULT
            tab.web.settings.mediaPlaybackRequiresUserGesture = internetSavingEnabled()
            if (appInBackground) tab.web.onPause()
            else if (index == active) tab.web.onResume()
            else if (lowPowerEnabled() && prefs.getBoolean("low_power_pause_tabs", true)) tab.web.onPause()
            else tab.web.onResume()
        }
    }
    private fun toggleLowPower() {
        prefs.edit().putBoolean("low_power", !lowPowerEnabled()).apply()
        applyLowPowerSettings()
        toast(if (lowPowerEnabled()) "حالت کم‌مصرف روشن شد" else "حالت عادی روشن شد")
    }
    private fun lowPowerSetup() {
        val checks = arrayOf("فعال‌سازی حالت کم‌مصرف", "جلوگیری از بارگذاری خودکار تصاویر در حالت کم‌مصرف", "مکث تب‌های غیرفعال")
        val values = booleanArrayOf(lowPowerEnabled(), prefs.getBoolean("low_power_no_images", false), prefs.getBoolean("low_power_pause_tabs", true))
        AlertDialog.Builder(this).setTitle("Low Power Mode")
            .setMultiChoiceItems(checks, values) { _, which, checked -> values[which] = checked }
            .setPositiveButton("ذخیره") { _, _ ->
                prefs.edit().putBoolean("low_power", values[0]).putBoolean("low_power_no_images", values[1]).putBoolean("low_power_pause_tabs", values[2]).apply()
                applyLowPowerSettings()
                toast("تنظیمات کم‌مصرف ذخیره شد")
            }.setNegativeButton("لغو", null).show()
    }
    private fun decreaseInternetSetup() {
        val meter = TextView(this).apply {
            text = internetMeterReport()
            textSize = 12f
            setTextColor(Color.rgb(25, 75, 55))
            setPadding(dp(10), dp(8), dp(10), dp(8))
            setBackgroundColor(Color.rgb(232, 245, 236))
        }
        internetMeterText = meter
        val check = CheckBox(this).apply {
            text = "Decrease Internet"
            textSize = 17f
            isChecked = internetSavingEnabled()
            setPadding(dp(8), dp(12), dp(8), dp(12))
        }
        val note = TextView(this).apply {
            text = "با فعال‌سازی، تصاویر خودکار بارگیری نمی‌شوند، صفحات تا حد امکان از حافظهٔ نهان استفاده می‌کنند، پخش خودکار رسانه محدود می‌شود و فاصلهٔ بررسی خودکار اخبار و GitHub بیشتر می‌شود. برای دیدن تصاویر یا تازه‌ترین نسخهٔ صفحه، این گزینه را موقتاً خاموش کنید. پخش زنده و ضبط تلویزیون/رادیو همچنان به‌اندازهٔ جریان دریافتی اینترنت مصرف می‌کند."
            textSize = 13f
            setTextColor(Color.DKGRAY)
            setPadding(dp(8), dp(4), dp(8), dp(8))
        }
        val box = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(12), dp(4), dp(12), dp(4)); addView(check); addView(note); addView(meter, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(6) }) }
        AlertDialog.Builder(this).setTitle("Decrease Internet")
            .setView(box)
            .setPositiveButton("ذخیره") { _, _ ->
                prefs.edit().putBoolean("decrease_internet", check.isChecked).apply()
                resetInternetMeterWindow()
                applyLowPowerSettings()
                githubHandler.removeCallbacks(githubPollTask)
                newsHandler.removeCallbacks(newsRefreshTask)
                githubHandler.postDelayed(githubPollTask, githubPollIntervalMs())
                newsHandler.postDelayed(newsRefreshTask, newsRefreshIntervalMs())
                toast(if (internetSavingEnabled()) "کاهش مصرف اینترنت فعال شد" else "کاهش مصرف اینترنت غیرفعال شد")
                updateProjectReport(if (internetSavingEnabled()) "Decrease Internet: فعال؛ بارگذاری تصاویر و بررسی‌های خودکار محدود شد" else "Decrease Internet: غیرفعال؛ تنظیمات عادی بازگشت")
            }.setNegativeButton("لغو", null).show().setOnDismissListener { internetMeterText = null }
    }

    private fun uidNetworkBytes(): Long {
        val rx = TrafficStats.getUidRxBytes(android.os.Process.myUid())
        val tx = TrafficStats.getUidTxBytes(android.os.Process.myUid())
        if (rx < 0L || tx < 0L) return -1L
        return rx + tx
    }

    private fun resetInternetMeterWindow() {
        internetMeterWindowStart = SystemClock.elapsedRealtime()
        internetMeterWindowBytes = uidNetworkBytes().coerceAtLeast(0L)
        internetMeterWindowMode = internetSavingEnabled()
    }

    private fun formatDataSize(bytes: Long): String {
        val value = bytes.coerceAtLeast(0L).toDouble()
        return when {
            value >= 1024.0 * 1024.0 -> String.format(java.util.Locale.US, "%.2f MB", value / (1024.0 * 1024.0))
            value >= 1024.0 -> String.format(java.util.Locale.US, "%.1f KB", value / 1024.0)
            else -> "${value.toLong()} B"
        }
    }

    private fun internetMeterReport(): String {
        val baseline = prefs.getLong("internet_normal_bytes_per_minute", 0L)
        val current = uidNetworkBytes()
        if (current < 0L) return "آمار ترافیک شبکه در این دستگاه در دسترس نیست."
        val elapsed = (SystemClock.elapsedRealtime() - internetMeterWindowStart).coerceAtLeast(1L)
        val used = (current - internetMeterWindowBytes).coerceAtLeast(0L)
        val expected = if (baseline > 0L) baseline * elapsed / 60_000L else 0L
        val saving = if (internetMeterWindowMode && baseline > 0L) (expected - used).coerceAtLeast(0L) else 0L
        val prefix = if (internetMeterWindowMode) "حالت کاهش اینترنت روشن" else "برای ساخت خط مبنا، حالت عادی روشن است"
        val estimate = when {
            !internetMeterWindowMode -> "صرفه‌جویی تخمینی: پس از ثبت مصرف عادی قابل محاسبه است."
            baseline <= 0L -> "صرفه‌جویی تخمینی: در حال جمع‌آوری خط مبنا؛ ابتدا یک دقیقه مصرف عادی لازم است."
            else -> "کاهش تخمینی نسبت به مصرف عادی: ${formatDataSize(saving)} در دقیقه جاری (مقایسه با میانگین مصرف عادی)."
        }
        return "$prefix\nمصرف واقعی در دقیقه جاری: ${formatDataSize(used)}\n$estimate"
    }

    private fun updateInternetMeter() {
        val current = uidNetworkBytes()
        if (current >= 0L) {
            val now = SystemClock.elapsedRealtime()
            val mode = internetSavingEnabled()
            if (mode != internetMeterWindowMode) resetInternetMeterWindow()
            val elapsed = now - internetMeterWindowStart
            if (elapsed >= 60_000L) {
                val used = (current - internetMeterWindowBytes).coerceAtLeast(0L)
                if (!internetMeterWindowMode && used > 0L) {
                    val old = prefs.getLong("internet_normal_bytes_per_minute", 0L)
                    val average = if (old <= 0L) used else (old * 4L + used) / 5L
                    prefs.edit().putLong("internet_normal_bytes_per_minute", average).apply()
                }
                resetInternetMeterWindow()
            }
        }
        internetMeterText?.let { if (it.isShown) it.text = internetMeterReport() }
    }

    private fun toggleNewsTicker() {
        newsRunning = !newsRunning
        newsTopText.isSelected = newsRunning
        newsBottomText.isSelected = newsRunning
        newsPlayButton.text = if (newsRunning) "توقف" else "اجرا"
        toast(if (newsRunning) "نمایش اخبار اجرا شد" else "نمایش اخبار متوقف شد")
    }

    private fun refreshNews() {
        if (!::newsTopText.isInitialized) return
        newsExecutor.execute {
            val weather = buildWeatherSummary()
            val quake = buildEarthquakeSummary()
            val feeds = listOf(
                "https://www.irna.ir/rss",
                "https://www.yjc.ir/fa/rss/allnews",
                "https://www.tasnimnews.ir/fa/rss/feed/0/0/8/1/TopStories",
                "https://news.google.com/rss/search?q=%DA%86%DB%8C%D9%86+OR+%DA%98%D8%A7%D9%BE%D9%86+OR+%D9%81%D8%B1%D8%A7%D9%86%D8%B3%D9%87&hl=fa&gl=IR&ceid=IR:fa",
                "https://news.google.com/rss/search?q=%D8%B3%D9%87%D8%A7%D9%85+%D8%B9%D8%AF%D8%A7%D9%84%D8%AA&hl=fa&gl=IR&ceid=IR:fa"
            )
            val headlines = mutableListOf<String>()
            feeds.forEach { feed -> try { headlines.addAll(readRssTitles(feed)) } catch (_: Exception) {} }
            val distinct = headlines.distinct().take(80)
            val justiceTerms = listOf("سهام عدالت", "سود سهام", "جاماندگان سهام", "واریز سود")
            val justice = distinct.filter { title -> justiceTerms.any { title.contains(it, true) } }.take(3)
            val worldTerms = listOf("چین", "ژاپن", "فرانسه", "پاریس", "توکیو", "پکن", "اروپا", "آمریکا", "جهان", "بین الملل", "بین‌الملل")
            val world = distinct.filter { title -> worldTerms.any { title.contains(it, true) } }.take(8)
            val political = distinct.filter { title -> !world.contains(title) }.take(5)
            val topLine = listOf(weather, quake, if (justice.isNotEmpty()) "سهام عدالت: ${justice.joinToString(" | ")}" else "سهام عدالت: خبر تازه‌ای در فیدهای بررسی‌شده پیدا نشد").filter { it.isNotBlank() }.joinToString("     •     ")
            val bottomLine = (political + world).distinct().take(12).joinToString("     •     ").ifBlank { "خبرهای سیاسی و بین‌المللی در حال دریافت است" }
            runOnUiThread {
                if (!isFinishing && ::newsTopText.isInitialized) {
                    newsTopText.text = topLine
                    newsBottomText.text = bottomLine
                    newsTopText.isSelected = newsRunning
                    newsBottomText.isSelected = newsRunning
                }
            }
        }
    }

    private fun fetchText(urlText: String): String {
        val connection = (URL(urlText).openConnection() as HttpURLConnection).apply {
            connectTimeout = 7000; readTimeout = 7000
            setRequestProperty("User-Agent", "SBB Android Browser/1.0")
            setRequestProperty("Accept", "application/rss+xml, application/xml, application/json, */*")
        }
        return try { connection.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() } } finally { connection.disconnect() }
    }

    private fun readRssTitles(feedUrl: String): List<String> {
        val xml = fetchText(feedUrl)
        val parser = android.util.Xml.newPullParser()
        parser.setInput(xml.reader())
        val result = mutableListOf<String>()
        var event = parser.eventType
        var insideItem = false
        while (event != org.xmlpull.v1.XmlPullParser.END_DOCUMENT && result.size < 35) {
            when (event) {
                org.xmlpull.v1.XmlPullParser.START_TAG -> {
                    if (parser.name.equals("item", true) || parser.name.equals("entry", true)) insideItem = true
                    else if (insideItem && parser.name.equals("title", true)) {
                        val title = parser.nextText().replace(Regex("<[^>]+>"), " ").replace(Regex("\\s+"), " ").trim()
                        if (title.length > 8) result.add(title)
                    }
                }
                org.xmlpull.v1.XmlPullParser.END_TAG -> if (parser.name.equals("item", true) || parser.name.equals("entry", true)) insideItem = false
            }
            event = parser.next()
        }
        return result
    }

    private fun buildWeatherSummary(): String {
        val places = listOf(
            Triple("ایران/تهران", 35.6892, 51.3890),
            Triple("اروپا/پاریس", 48.8566, 2.3522),
            Triple("آمریکا/نیویورک", 40.7128, -74.0060)
        )
        return places.mapNotNull { place ->
            try {
                val url = "https://api.open-meteo.com/v1/forecast?latitude=${place.second}&longitude=${place.third}&current=temperature_2m,relative_humidity_2m&timezone=auto"
                val json = org.json.JSONObject(fetchText(url)).getJSONObject("current")
                "${place.first}: ${json.getDouble("temperature_2m").toInt()}°، رطوبت ${json.getInt("relative_humidity_2m")}٪"
            } catch (_: Exception) { null }
        }.joinToString(" | ").ifBlank { "هواشناسی: دریافت اطلاعات ممکن نشد" }
    }

    private fun buildEarthquakeSummary(): String {
        return try {
            val json = org.json.JSONObject(fetchText("https://earthquake.usgs.gov/earthquakes/feed/v1.0/summary/significant_day.geojson"))
            val features = json.optJSONArray("features")
            if (features == null || features.length() == 0) "زلزله مهم جهان: مورد مهمی در ۲۴ ساعت اخیر ثبت نشده"
            else {
                val props = features.getJSONObject(0).getJSONObject("properties")
                val magnitude = props.optDouble("mag", 0.0)
                val place = props.optString("place", "مکان نامشخص")
                "زلزله مهم جهان: ${String.format(java.util.Locale.US, "%.1f", magnitude)} ریشتر، $place"
            }
        } catch (_: Exception) { "زلزله مهم جهان: دریافت اطلاعات ممکن نشد" }
    }

    private fun current()=tabs.getOrNull(active)?.web
    private fun updateTitle() {
        tabs.getOrNull(active)?.let {
            if (it.web.url != "about:blank") address.setText(it.web.url ?: "")
            else address.setText("")
        }
        refreshTabsStrip()
    }
    private fun refreshTabsStrip() {
        if (!::tabsStrip.isInitialized) return
        tabsStrip.removeAllViews()
        tabs.forEachIndexed { index, tab ->
            val label = tab.title.takeIf { it.isNotBlank() && it != "تب جدید" }?.take(18) ?: "Tab ${index + 1}"
            val tabButton = button(label, 12f,
                if (index == active) Color.rgb(255, 183, 90) else Color.rgb(255, 224, 190)
            ) {
                active = index
                tabs.forEachIndexed { n, item ->
                    item.web.visibility = if (n == active) View.VISIBLE else View.GONE
                    if (n == active && !appInBackground) item.web.onResume()
                    else if (n != active && lowPowerEnabled() && prefs.getBoolean("low_power_pause_tabs", true)) item.web.onPause()
                }
                updateTitle()
                tabsScroll.post { tabsScroll.smoothScrollTo(tabButtonLeft(index), 0) }
            }
            tabButton.maxLines = 1
            tabButton.setPadding(dp(10), 0, dp(10), 0)
            tabButton.setOnLongClickListener {
                if (tabs.size > 1) {
                    if (index == active) closeCurrentTab()
                    else {
                        active = index
                        closeCurrentTab()
                    }
                } else toast("حداقل یک تب باید باز بماند")
                true
            }
            tabsStrip.addView(tabButton, LinearLayout.LayoutParams(dp(116), dp(44)).apply {
                setMargins(dp(2), dp(3), dp(2), dp(3))
            })
        }
    }
    private fun tabButtonLeft(index: Int): Int {
        if (!::tabsStrip.isInitialized || index !in 0 until tabsStrip.childCount) return 0
        return tabsStrip.getChildAt(index).left
    }
    private fun navigate(){ var u=address.text.toString().trim(); if(u.isEmpty())return; if(!u.contains("://")) u=if(u.contains(".")&&!u.contains(" "))"https://$u" else "https://www.google.com/search?q="+Uri.encode(u); current()?.let { it.settings.userAgentString = userAgentForUrl(u); it.loadUrl(u) }; address.clearFocus() }
    private fun back(){ current()?.let{if(it.canGoBack())it.goBack()} }
    private fun forward(){ current()?.let{if(it.canGoForward())it.goForward()} }
    private fun installScrollSupport(web: WebView) {
        val script = """(function(){
          if(window.__iwScrollInstalled) return;
          window.__iwScrollInstalled=true;
          function scrollables(){
            return Array.from(document.querySelectorAll('body,html,*')).filter(function(e){
              if(!e || !e.getBoundingClientRect) return false;
              var st=getComputedStyle(e), oy=st.overflowY;
              return e.scrollHeight>e.clientHeight+8 && /(auto|scroll|overlay)/.test(oy) && e.clientHeight>40;
            });
          }
          function remember(e){
            var n=e;
            while(n && n!==document.body){
              if(n.scrollHeight>n.clientHeight+8 && /(auto|scroll|overlay)/.test(getComputedStyle(n).overflowY)){window.__iwLastScrollable=n;return;}
              n=n.parentElement;
            }
          }
          document.addEventListener('touchstart',function(e){remember(e.target);},{passive:true,capture:true});
          document.addEventListener('wheel',function(e){remember(e.target);},{passive:true,capture:true});
          window.__iwScroll=function(dir){
            var list=scrollables(), target=window.__iwLastScrollable;
            if(!target || !document.contains(target)) target=null;
            var candidates=list.filter(function(e){return e!==document.body && e!==document.documentElement;});
            if(dir==='down'){
              var possible=candidates.filter(function(e){return e.scrollTop+e.clientHeight<e.scrollHeight-5;});
              if(target && possible.indexOf(target)>=0){} else target=possible.sort(function(a,b){return (b.scrollHeight-b.clientHeight)-(a.scrollHeight-a.clientHeight);})[0]||null;
              if(target){target.scrollBy({top:Math.max(240,target.clientHeight*.78),behavior:'smooth'});window.__iwLastScrollable=target;}
              else window.scrollBy({top:Math.max(300,window.innerHeight*.8),behavior:'smooth'});
            }else{
              var possibleUp=candidates.filter(function(e){return e.scrollTop>5;});
              if(target && possibleUp.indexOf(target)>=0){} else target=possibleUp.sort(function(a,b){return b.scrollTop-a.scrollTop;})[0]||null;
              if(target){target.scrollBy({top:-Math.max(240,target.clientHeight*.78),behavior:'smooth'});window.__iwLastScrollable=target;}
              else window.scrollTo({top:0,behavior:'smooth'});
            }
            setTimeout(window.__iwScrollState,350);
          };
          window.__iwScrollState=function(){
            var list=scrollables(), up=window.scrollY>5, down=(document.documentElement.scrollHeight-window.innerHeight)>window.scrollY+5;
            list.forEach(function(e){if(e!==document.body&&e!==document.documentElement){if(e.scrollTop>5)up=true;if(e.scrollTop+e.clientHeight<e.scrollHeight-5)down=true;}});
            return JSON.stringify({up:up,down:down});
          };
        })();""".trimIndent()
        web.evaluateJavascript(script) { if (isActive(web)) updateScrollButtonState(web) }
    }

    private fun updateScrollButtonState(web: WebView) {
        if (!::scrollButton.isInitialized || !isActive(web)) return
        web.evaluateJavascript("window.__iwScrollState ? window.__iwScrollState() : JSON.stringify({up:window.scrollY>5,down:(document.documentElement.scrollHeight-window.innerHeight)>window.scrollY+5})") { result ->
            if (!isActive(web) || !::scrollButton.isInitialized) return@evaluateJavascript
            try {
                val state = org.json.JSONObject(result?.trim('"')?.let { it.replace("\\\"", "\"") } ?: "{}")
                val canUp = state.optBoolean("up", false)
                val canDown = state.optBoolean("down", false)
                scrollButton.text = if (canDown) "Down" else "Up"
                scrollButton.isEnabled = canUp || canDown
                scrollButton.alpha = if (scrollButton.isEnabled) 1f else 0.55f
            } catch (_: Exception) { scrollButton.text = "Down"; scrollButton.isEnabled = true }
        }
    }

    private fun scroll(up:Boolean){
        val web = current() ?: return
        val direction = if (up) "up" else "down"
        web.evaluateJavascript("if(window.__iwScroll){window.__iwScroll('$direction')}else{window.scrollBy({top:${if (up) "-" else ""}Math.max(300,window.innerHeight*.8),behavior:'smooth'})}") {
            updateScrollButtonState(web)
        }
    }
    private fun pageSend(){ current()?.evaluateJavascript("""(()=>{let b=[...document.querySelectorAll('button')].find(x=>!x.disabled&&(/send/i.test(x.getAttribute('aria-label')||'')||/send/i.test(x.getAttribute('data-testid')||'')));if(b)b.click()})()""",null) }

    private fun pressEnter() {
        val web = current() ?: return
        web.dispatchKeyEvent(android.view.KeyEvent(android.view.KeyEvent.ACTION_DOWN, android.view.KeyEvent.KEYCODE_ENTER))
        web.dispatchKeyEvent(android.view.KeyEvent(android.view.KeyEvent.ACTION_UP, android.view.KeyEvent.KEYCODE_ENTER))
    }
    private fun pageFile(){
        val web = current() ?: return
        val script = """(function(){
          var inputs=Array.from(document.querySelectorAll('input[type="file"]'));
          var usable=inputs.find(function(x){return !x.disabled;});
          if(usable){usable.click();return 'input';}
          var nodes=Array.from(document.querySelectorAll('button,[role="button"],label,[data-testid], [title]'));
          var words=/attach|upload|file|photo|image|picture| افزودن |پیوست|بارگذاری|آپلود|عکس|فایل/i;
          var b=nodes.find(function(x){
            var s=[x.innerText,x.getAttribute('aria-label'),x.getAttribute('data-testid'),x.getAttribute('title')].join(' ').toLowerCase();
            return !x.disabled && words.test(s) && x.getClientRects().length;
          });
          if(b){b.click();return 'button';}
          var plus=nodes.find(function(x){var s=[x.innerText,x.getAttribute('aria-label'),x.getAttribute('data-testid'),x.getAttribute('title')].join(' ').toLowerCase();return /(^|[^a-z])(plus|add|more)([^a-z]|$)|composer-plus/.test(s)&&x.getClientRects().length;});
          if(plus){plus.click();setTimeout(function(){var m=Array.from(document.querySelectorAll('button,[role="menuitem"],[role="button"]')).find(function(x){return /upload|file|photo|image|فایل|عکس|بارگذاری|آپلود/i.test([x.innerText,x.getAttribute('aria-label'),x.getAttribute('data-testid')].join(' '))&&x.getClientRects().length;});if(m)m.click();},250);return 'menu';}
          return 'missing';
        })()""".trimIndent()
        web.evaluateJavascript(script) { result ->
            when (result?.trim('"')) {
                "missing", "null" -> toast("دکمه بارگذاری فایل در این صفحه پیدا نشد")
                else -> { /* WebView file chooser handles the selected page input. */ }
            }
        }
    }
    private fun isAuthenticationUrl(rawUrl: String): Boolean {
        val uri = try { Uri.parse(rawUrl) } catch (_: Exception) { return false }
        val hostName = uri.host?.lowercase(java.util.Locale.ROOT).orEmpty()
        val path = (uri.path ?: "").lowercase(java.util.Locale.ROOT)
        val query = (uri.encodedQuery ?: "").lowercase(java.util.Locale.ROOT)
        val authHosts = hostName == "accounts.google.com" ||
            hostName == "oauth2.googleapis.com" ||
            hostName == "auth.openai.com" ||
            hostName == "login.openai.com" ||
            hostName == "chatgpt.com" ||
            hostName.endsWith(".chatgpt.com") ||
            hostName == "openai.com" ||
            hostName.endsWith(".openai.com")
        if (!authHosts) return false
        return path.contains("/auth/") || path.contains("/oauth") ||
            path.contains("/signin") || path.contains("/sign-in") ||
            path.contains("/login") || path.contains("/authorize") ||
            path.contains("/callback") || path.contains("login_with") ||
            path.contains("/accounts/") || path.contains("/identity/") ||
            query.contains("oauth") || query.contains("callback") ||
            query.contains("response_type") || query.contains("code_challenge") ||
            query.contains("client_id=") || query.contains("redirect_uri=")
    }

    private fun showAuthenticationRecoveryDialog(url: String, web: WebView) {
        AlertDialog.Builder(this)
            .setTitle("ادامه ورود به حساب")
            .setMessage("این پاسخ مربوط به فرایند ورود یا تأیید هویت است، نه دانلود معمولی. InWorking آن را به‌عنوان فایل ذخیره نمی‌کند. اگر ورود متوقف شده است، می‌توانید صفحه ورود را دوباره باز کنید یا پیوند را در مرورگر خارجی امتحان کنید.")
            .setNegativeButton("بازگشت به صفحه ورود") { _, _ ->
                if (web.canGoBack()) web.goBack()
                else web.loadUrl("https://chatgpt.com/")
            }
            .setNeutralButton("بازکردن در مرورگر خارجی") { _, _ ->
                try {
                    startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
                } catch (_: ActivityNotFoundException) {
                    toast("مرورگر خارجی پیدا نشد")
                }
            }
            .setPositiveButton("بستن", null)
            .show()
    }

    private fun showDownloadDialog(url: String, userAgent: String?, disposition: String?, mimeType: String?, web: WebView) {
        if (!url.startsWith("http://") && !url.startsWith("https://")) {
            toast("این نوع پیوند دانلود مستقیم پشتیبانی نمی‌شود")
            return
        }
        val mime = mimeType?.takeIf { it.isNotBlank() } ?: "application/octet-stream"
        val guessed = suggestDownloadFileName(url, disposition, mime)
        val urlInput = EditText(this).apply {
            setSingleLine(true)
            setText(url)
            hint = "پیوند دانلود؛ قابل ویرایش"
            textSize = 12f
        }
        val nameInput = EditText(this).apply {
            setSingleLine(true)
            setText(guessed)
            setSelection(text.length)
            hint = "نام فایل همراه پسوند"
        }
        val details = TextView(this).apply {
            text = "پیوند را در صورت نیاز ویرایش کنید؛ سپس Download یا Save As را انتخاب کنید.\nنوع محتوا: $mime"
            textSize = 12f
            setTextColor(Color.DKGRAY)
            setPadding(dp(12), dp(8), dp(12), dp(8))
        }
        val content = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            addView(details)
            addView(urlInput, LinearLayout.LayoutParams(-1, dp(52)))
            addView(nameInput, LinearLayout.LayoutParams(-1, dp(52)))
        }
        val dialog = AlertDialog.Builder(this).setTitle("Download / ویرایش نام فایل")
            .setView(content)
            .setNegativeButton("لغو", null)
            .setNeutralButton("Save As", null)
            .setPositiveButton("Download", null)
            .create()
        dialog.setOnShowListener {
            dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener {
                val chosen = cleanDownloadName(nameInput.text.toString())
                if (chosen.isBlank()) { nameInput.error = "نام فایل را وارد کن"; return@setOnClickListener }
                val editedUrl = normalizeDownloadUrl(urlInput.text.toString())
                if (editedUrl == null) { urlInput.error = "پیوند معتبر http یا https وارد کنید"; return@setOnClickListener }
                val item = PendingDownload(editedUrl, chosen, mime, userAgent ?: web.settings.userAgentString,
                    CookieManager.getInstance().getCookie(editedUrl), web.url)
                startDownloadManager(item)
                dialog.dismiss()
            }
            dialog.getButton(AlertDialog.BUTTON_NEUTRAL).setOnClickListener {
                val chosen = cleanDownloadName(nameInput.text.toString())
                if (chosen.isBlank()) { nameInput.error = "نام فایل را وارد کن"; return@setOnClickListener }
                val editedUrl = normalizeDownloadUrl(urlInput.text.toString())
                if (editedUrl == null) { urlInput.error = "پیوند معتبر http یا https وارد کنید"; return@setOnClickListener }
                pendingSaveAs = PendingDownload(editedUrl, chosen, mime, userAgent ?: web.settings.userAgentString,
                    CookieManager.getInstance().getCookie(editedUrl), web.url)
                val intent = Intent(Intent.ACTION_CREATE_DOCUMENT).apply {
                    addCategory(Intent.CATEGORY_OPENABLE)
                    type = mime
                    putExtra(Intent.EXTRA_TITLE, chosen)
                }
                try { startActivityForResult(intent, saveAsRequest); dialog.dismiss() }
                catch (_: Exception) { pendingSaveAs = null; toast("پنجره Save As در دسترس نیست") }
            }
        }
        dialog.show()
    }


    /** نام فایل را با اولویت نام واقعی اعلام‌شده توسط سرور تعیین می‌کند. */
    private fun suggestDownloadFileName(url: String, disposition: String?, mime: String?): String {
        fun decodeName(value: String): String {
            val unquoted = value.trim().removeSurrounding("\"").removeSurrounding("'")
            return runCatching { Uri.decode(unquoted) }.getOrDefault(unquoted)
        }

        // RFC 5987: filename*=UTF-8''original%20name.ext
        val extended = disposition?.let {
            Regex("(?i)filename\\*\\s*=\\s*(?:UTF-8'')?([^;]+)").find(it)?.groupValues?.getOrNull(1)
        }?.let(::decodeName)?.takeIf { it.isNotBlank() }
        val regular = disposition?.let {
            Regex("(?i)filename\\s*=\\s*(\"[^\"]*\"|[^;]+)").find(it)?.groupValues?.getOrNull(1)
        }?.let(::decodeName)?.takeIf { it.isNotBlank() }

        val pathName = runCatching {
            Uri.parse(url).lastPathSegment?.let(::decodeName)?.takeIf { it.isNotBlank() }
        }.getOrNull()
        val serverName = extended ?: regular
        val candidate = serverName ?: pathName ?: "download"
        val cleanCandidate = cleanDownloadName(candidate).ifBlank { "download" }
        val mimeValue = mime?.substringBefore(';')?.trim()?.lowercase(java.util.Locale.ROOT)
        val mimeExtension = mimeValue?.takeIf { it.isNotBlank() && it != "application/octet-stream" && it != "binary/octet-stream" }
            ?.let { android.webkit.MimeTypeMap.getSingleton().getExtensionFromMimeType(it) }
        val currentExtension = cleanCandidate.substringAfterLast('.', "").lowercase(java.util.Locale.ROOT)
        val genericExtension = currentExtension in setOf("bin", "dat", "download")
        if (mimeExtension != null && (currentExtension.isBlank() || genericExtension)) {
            val base = if (currentExtension.isBlank()) cleanCandidate else cleanCandidate.substringBeforeLast('.')
            return "$base.$mimeExtension"
        }
        // اگر سرور نام اصلی را نداده، پسوند URL بر حدس عمومی URLUtil مقدم است.
        if (serverName == null && pathName == null) {
            val guessed = URLUtil.guessFileName(url, disposition, mime)
            if (guessed.isNotBlank() && !guessed.endsWith(".bin", true)) return cleanDownloadName(guessed)
        }
        return cleanCandidate
    }

    private fun normalizeDownloadUrl(raw: String): String? {
        val value = raw.trim()
        if (value.isBlank()) return null
        val normalized = if (value.contains("://")) value else "https://$value"
        val uri = runCatching { Uri.parse(normalized) }.getOrNull() ?: return null
        return normalized.takeIf { uri.scheme == "http" || uri.scheme == "https" }
    }

    private fun cleanDownloadName(raw: String): String {
        val cleaned = raw.trim().replace(Regex("[\\\\/:*?\\\"<>|]"), "_").trim('.')
        return cleaned.take(180)
    }

    private fun startDownloadManager(item: PendingDownload) {
        try {
            val request = DownloadManager.Request(Uri.parse(item.url))
                .setMimeType(item.mime)
                .addRequestHeader("User-Agent", item.userAgent)
                .setTitle(item.fileName)
                .setDescription(item.url)
                .setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
                .setDestinationInExternalPublicDir(Environment.DIRECTORY_DOWNLOADS, item.fileName)
            item.cookies?.takeIf { it.isNotBlank() }?.let { request.addRequestHeader("Cookie", it) }
            item.referer?.takeIf { it.isNotBlank() }?.let { request.addRequestHeader("Referer", it) }
            val id = (getSystemService(DOWNLOAD_SERVICE) as DownloadManager).enqueue(request)
            activeDownloadIds.add(id)
            refreshDownloadIndicator()
            scheduleDownloadPolling()
            toast("دانلود آغاز شد: ${item.fileName}")
        } catch (e: Exception) { toast("شروع دانلود ناموفق بود: ${e.message ?: "خطا"}") }
    }

    private fun beginBlobDownloadIndicator() {
        runOnUiThread { activeBlobDownloads++; refreshDownloadIndicator() }
    }

    private fun finishBlobDownloadIndicator(success: Boolean) {
        runOnUiThread {
            activeBlobDownloads = (activeBlobDownloads - 1).coerceAtLeast(0)
            if (success) showDownloadCompletion()
            refreshDownloadIndicator()
        }
    }

    private fun showDownloadCompletion() {
        downloadCompletionUntil = System.currentTimeMillis() + 3000L
        refreshDownloadIndicator()
    }

    private fun refreshDownloadIndicator() {
        if (!::goButton.isInitialized) return
        val downloading = activeDownloadIds.isNotEmpty() || activeBlobDownloads > 0 || activeSaveAsDownloads > 0
        val completed = !downloading && System.currentTimeMillis() < downloadCompletionUntil
        goButton.text = if (completed) "Go ●" else "Go"
        goButton.alpha = if (downloading || completed) { if (downloadIndicatorFrame) 1f else 0.72f } else 1f
        goButton.setTextColor(if (completed) Color.rgb(0, 150, 65) else Color.rgb(20, 52, 76))
        if (downloading || completed) {
            downloadIndicatorFrame = !downloadIndicatorFrame
            downloadHandler.removeCallbacks(downloadIndicatorTicker)
            downloadHandler.postDelayed(downloadIndicatorTicker, 300L)
        } else {
            downloadHandler.removeCallbacks(downloadIndicatorTicker)
        }
    }

    private val downloadIndicatorTicker = object : Runnable {
        override fun run() {
            refreshDownloadIndicator()
        }
    }

    private fun scheduleDownloadPolling() {
        if (downloadPollRunning) return
        downloadPollRunning = true
        downloadHandler.postDelayed(downloadPoller, 500L)
    }

    private val downloadPoller = object : Runnable {
        override fun run() {
            val manager = getSystemService(DOWNLOAD_SERVICE) as DownloadManager
            val iterator = activeDownloadIds.iterator()
            var changed = false
            while (iterator.hasNext()) {
                val id = iterator.next()
                var finished = false
                var successful = false
                try {
                    manager.query(DownloadManager.Query().setFilterById(id)).use { cursor ->
                        if (cursor == null || !cursor.moveToFirst()) {
                            finished = true
                        } else {
                            val status = cursor.getInt(cursor.getColumnIndexOrThrow(DownloadManager.COLUMN_STATUS))
                            if (status == DownloadManager.STATUS_SUCCESSFUL) { finished = true; successful = true }
                            else if (status == DownloadManager.STATUS_FAILED) finished = true
                        }
                    }
                } catch (_: Exception) { finished = true }
                if (finished) {
                    iterator.remove()
                    changed = true
                    if (successful) showDownloadCompletion()
                }
            }
            if (changed) refreshDownloadIndicator()
            if (activeDownloadIds.isNotEmpty()) downloadHandler.postDelayed(this, 500L)
            else { downloadPollRunning = false; refreshDownloadIndicator() }
        }
    }

    private fun saveAsToUri(item: PendingDownload, destination: Uri) {
        activeSaveAsDownloads++
        refreshDownloadIndicator()
        toast("در حال دریافت فایل...")
        downloadExecutor.execute {
            var connection: HttpURLConnection? = null
            try {
                connection = (URL(item.url).openConnection() as HttpURLConnection).apply {
                    instanceFollowRedirects = true
                    connectTimeout = 20000
                    readTimeout = 30000
                    setRequestProperty("User-Agent", item.userAgent)
                    item.cookies?.takeIf { it.isNotBlank() }?.let { setRequestProperty("Cookie", it) }
                    item.referer?.takeIf { it.isNotBlank() }?.let { setRequestProperty("Referer", it) }
                }
                val code = connection.responseCode
                if (code !in 200..299) throw Exception("HTTP $code")
                val input = BufferedInputStream(connection.inputStream)
                val output = contentResolver.openOutputStream(destination, "w") ?: throw Exception("مسیر ذخیره باز نشد")
                input.use { source -> BufferedOutputStream(output).use { target -> source.copyTo(target) } }
                runOnUiThread {
                    activeSaveAsDownloads = (activeSaveAsDownloads - 1).coerceAtLeast(0)
                    showDownloadCompletion()
                    refreshDownloadIndicator()
                    toast("ذخیره شد: ${item.fileName}")
                }
            } catch (e: Exception) {
                runOnUiThread {
                    activeSaveAsDownloads = (activeSaveAsDownloads - 1).coerceAtLeast(0)
                    refreshDownloadIndicator()
                    toast("ذخیره ناموفق بود: ${e.message ?: "خطای شبکه"}")
                }
            } finally { connection?.disconnect() }
        }
    }

    private fun showTabs() {
        val labels = tabs.mapIndexed { i, t -> "${i + 1}. ${t.title.take(24)}" }.toTypedArray()
        AlertDialog.Builder(this).setTitle("مدیریت تب‌ها")
            .setItems(labels) { _, index ->
                active = index
                tabs.forEachIndexed { n, tab ->
                    tab.web.visibility = if (n == index) View.VISIBLE else View.GONE
                    if (n == index && !appInBackground) tab.web.onResume()
                    else if (lowPowerEnabled() && prefs.getBoolean("low_power_pause_tabs", true)) tab.web.onPause()
                }
                progress.visibility = View.GONE
                updateTitle()
            }
            .setPositiveButton("تب خالی جدید") { _, _ -> openBlankTab() }
            .setNeutralButton("بستن تب فعال") { _, _ -> closeTab() }
            .setNegativeButton("بستن", null).show()
    }
    private fun closeTab() = closeCurrentTab()
    private fun closeCurrentTab() {
        if (tabs.size <= 1) {
            current()?.loadUrl("https://chatgpt.com/")
            return
        }
        val old = tabs.removeAt(active)
        host.removeView(old.web)
        old.web.destroy()
        active = (active - 1).coerceAtLeast(0)
        tabs.forEachIndexed { i, tab ->
            tab.web.visibility = if (i == active) View.VISIBLE else View.GONE
            if (i == active && !appInBackground) tab.web.onResume()
            else if (lowPowerEnabled() && prefs.getBoolean("low_power_pause_tabs", true)) tab.web.onPause()
        }
        updateTitle()
    }
    private fun savePage(){
        val w=current()?:return
        val formats=arrayOf("Web Archive (.mhtml)","HTML page (.html)","Plain text (.txt)","PDF document (.pdf)")
        val extensions=arrayOf("mhtml","html","txt","pdf")
        val mimes=arrayOf("multipart/related","text/html","text/plain","application/pdf")
        val title=(w.title?:"SBB_Page").replace(Regex("[\\/:*?\"<>|]"),"_").take(70).ifBlank{"SBB_Page"}
        AlertDialog.Builder(this).setTitle("Save Page — انتخاب فرمت")
            .setItems(formats){_,which->
                val fileName=if(title.endsWith("."+extensions[which],true)) title else "$title.${extensions[which]}"
                if(which==3){
                    try { val pm=getSystemService(PRINT_SERVICE) as PrintManager; pm.print(fileName.removeSuffix(".pdf"),w.createPrintDocumentAdapter(fileName),PrintAttributes.Builder().setMediaSize(PrintAttributes.MediaSize.ISO_A4).setResolution(PrintAttributes.Resolution("sbb", "SBB PDF", 300, 300)).setMinMargins(PrintAttributes.Margins.NO_MARGINS).build()) }
                    catch(e:Exception){toast("PDF در دسترس نیست: ${e.message}")}
                } else {
                    pendingPageSave=PendingPageSave(w,extensions[which],fileName)
                    val intent=Intent(Intent.ACTION_CREATE_DOCUMENT).apply{addCategory(Intent.CATEGORY_OPENABLE);type=mimes[which];putExtra(Intent.EXTRA_TITLE,fileName)}
                    try{startActivityForResult(intent,pageSaveRequest)}catch(e:Exception){pendingPageSave=null;toast("پنجره Save As باز نشد")}
                }
            }.setNegativeButton("لغو",null).show()
    }
    private fun writePageToUri(item:PendingPageSave,uri:Uri){
        if(item.format=="mhtml"){
            val dir=cacheDir;val temp=java.io.File(dir,"SBB_${System.currentTimeMillis()}.mhtml")
            item.web.saveWebArchive(temp.absolutePath,false){path->runOnUiThread{
                if(path==null){toast("ذخیره MHTML ناموفق بود");return@runOnUiThread}
                try{contentResolver.openOutputStream(uri)?.use{out->temp.inputStream().use{it.copyTo(out)}};toast("صفحه با فرمت MHTML ذخیره شد")}
                catch(e:Exception){toast("ذخیره ناموفق بود: ${e.message}")}
                finally{temp.delete()}
            }}
        }else{
            val script=if(item.format=="txt") "document.body ? document.body.innerText : document.documentElement.innerText" else "'<!doctype html>\n'+document.documentElement.outerHTML"
            item.web.evaluateJavascript("(function(){return encodeURIComponent($script)})()") { encoded->
                try{
                    val value=android.net.Uri.decode(encoded?.trim('"')?:"")
                    contentResolver.openOutputStream(uri)?.bufferedWriter(Charsets.UTF_8)?.use{it.write(value)}
                    toast(if(item.format=="txt")"متن صفحه ذخیره شد" else "صفحه HTML ذخیره شد")
                }catch(e:Exception){toast("ذخیره ناموفق بود: ${e.message}")}
            }
        }
    }
    private fun downloads(){ try{startActivity(Intent(DownloadManager.ACTION_VIEW_DOWNLOADS))}catch(_:Exception){toast("مدیریت دانلود در دسترس نیست")} }
    private fun copy(){ val cm=getSystemService(CLIPBOARD_SERVICE) as ClipboardManager;cm.setPrimaryClip(ClipData.newPlainText("URL",current()?.url?:address.text.toString()));toast("نشانی کپی شد") }
    private fun paste() {
        val cm = getSystemService(CLIPBOARD_SERVICE) as ClipboardManager
        if (!cm.hasPrimaryClip()) {
            toast("متنی برای جای‌گذاری در حافظه موقت نیست")
            return
        }
        val pasted = cm.primaryClip?.getItemAt(0)?.coerceToText(this)?.toString().orEmpty()
        address.setText(pasted)
        address.setSelection(address.text.length)
        address.requestFocus()
        (getSystemService(INPUT_METHOD_SERVICE) as android.view.inputmethod.InputMethodManager)
            .showSoftInput(address, android.view.inputmethod.InputMethodManager.SHOW_IMPLICIT)
    }
    private fun textSize(){ AlertDialog.Builder(this).setTitle("Text Size").setItems(arrayOf("کوچک‌تر","بزرگ‌تر","اندازه عادی")){_,i->val js=when(i){0->"document.body.style.zoom='0.9'";1->"document.body.style.zoom='1.1'";else->"document.body.style.zoom='1'"};current()?.evaluateJavascript(js,null)}.show() }
    private fun fullscreen(){ val f=WindowManager.LayoutParams.FLAG_FULLSCREEN;if(window.attributes.flags and f!=0){window.clearFlags(f);window.decorView.systemUiVisibility=View.SYSTEM_UI_FLAG_VISIBLE}else{window.addFlags(f);window.decorView.systemUiVisibility=View.SYSTEM_UI_FLAG_FULLSCREEN or View.SYSTEM_UI_FLAG_HIDE_NAVIGATION or View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY} }
    private fun recordHistory(url: String) {
        if (url.isBlank() || url == "about:blank") return
        val list = readRecords("history")
        val now = System.currentTimeMillis()
        val title = tabs.firstOrNull { it.web === current() }?.title.orEmpty()
        val item = org.json.JSONObject().put("url", url).put("title", title).put("time", now)
        val updated = mutableListOf<org.json.JSONObject>()
        updated.add(item)
        list.filter { it.optString("url") != url }.take(149).forEach { updated.add(it) }
        writeRecords("history", updated)
    }

    private fun readRecords(key: String): MutableList<org.json.JSONObject> {
        val raw = prefs.getString(key, "") ?: ""
        val result = mutableListOf<org.json.JSONObject>()
        if (raw.isBlank()) return result
        try {
            val arr = org.json.JSONArray(raw)
            for (i in 0 until arr.length()) result.add(arr.getJSONObject(i))
        } catch (_: Exception) {
            // Migrate the earlier newline-separated URL format.
            raw.split("\\n").filter { it.isNotBlank() }.forEach { url ->
                result.add(org.json.JSONObject().put("url", url).put("title", Uri.parse(url).host ?: url).put("time", 0L))
            }
        }
        return result
    }

    private fun writeRecords(key: String, records: List<org.json.JSONObject>) {
        val array = org.json.JSONArray()
        records.forEach { array.put(it) }
        prefs.edit().putString(key, array.toString()).apply()
    }

    private fun addFavorite() {
        val url = current()?.url?.takeIf { it.isNotBlank() && it != "about:blank" } ?: return
        val items = readRecords("favorites")
        if (items.none { it.optString("url") == url }) {
            items.add(0, org.json.JSONObject().put("url", url).put("title", current()?.title ?: Uri.parse(url).host))
            writeRecords("favorites", items.take(300))
            toast("نشانک ذخیره شد")
        } else toast("این صفحه قبلاً ذخیره شده است")
    }

    private fun showFavorites() {
        val items = readRecords("favorites")
        if (items.isEmpty()) {
            AlertDialog.Builder(this).setTitle("نشانک‌ها").setMessage("هنوز نشانی ذخیره نشده است.")
                .setPositiveButton("افزودن صفحه فعلی") { _, _ -> addFavorite() }
                .setNegativeButton("بستن", null).show()
            return
        }
        val labels = items.map { it.optString("title").ifBlank { Uri.parse(it.optString("url")).host ?: it.optString("url") } }.toTypedArray()
        AlertDialog.Builder(this).setTitle("نشانک‌ها")
            .setItems(labels) { _, index -> address.setText(items[index].optString("url")); navigate() }
            .setPositiveButton("افزودن صفحه فعلی") { _, _ -> addFavorite() }
            .setNeutralButton("حذف نشانک‌ها") { _, _ ->
                AlertDialog.Builder(this).setMessage("همه نشانک‌ها حذف شوند؟")
                    .setPositiveButton("حذف") { _, _ -> prefs.edit().remove("favorites").apply(); toast("نشانک‌ها حذف شدند") }
                    .setNegativeButton("لغو", null).show()
            }.setNegativeButton("بستن", null).show()
    }

    private fun showHistory() {
        val items = readRecords("history")
        if (items.isEmpty()) {
            AlertDialog.Builder(this).setTitle("History").setMessage("تاریخچه خالی است.")
                .setPositiveButton("باشه", null).show()
            return
        }
        val labels = items.map { item ->
            val url = item.optString("url")
            val hostName = Uri.parse(url).host ?: url
            val stamp = item.optLong("time", 0L)
            val date = if (stamp > 0L) dateFormat.format(java.util.Date(stamp)) else "تاریخ نامشخص"
            val kind = if (url.startsWith("https://")) "HTTPS" else if (url.startsWith("http://")) "HTTP" else "محلی"
            "$date  •  $kind\n$hostName"
        }.toTypedArray()
        AlertDialog.Builder(this).setTitle("History • ${items.size}")
            .setItems(labels) { _, index -> address.setText(items[index].optString("url")); navigate() }
            .setNeutralButton("پاک‌کردن تاریخچه") { _, _ ->
                AlertDialog.Builder(this).setMessage("تاریخچه پاک شود؟")
                    .setPositiveButton("پاک‌کردن") { _, _ -> prefs.edit().remove("history").apply(); toast("تاریخچه پاک شد") }
                    .setNegativeButton("لغو", null).show()
            }.setNegativeButton("بستن", null).show()
    }

    private fun exportFavorites() {
        val items = readRecords("favorites")
        if (items.isEmpty()) { toast("نشانکی برای خروجی وجود ندارد"); return }
        val array = org.json.JSONArray()
        items.forEach { array.put(it) }
        val intent = Intent(Intent.ACTION_CREATE_DOCUMENT).apply {
            addCategory(Intent.CATEGORY_OPENABLE)
            type = "application/json"
            putExtra(Intent.EXTRA_TITLE, "SBB_Bookmarks.json")
        }
        try {
            pendingExportJson = array.toString(2)
            startActivityForResult(intent, documentExportRequest)
        } catch (_: Exception) {
            pendingExportJson = null
            toast("ساخت فایل خروجی ممکن نشد")
        }
    }
    private var pendingExportJson: String? = null

    private fun chooseFont() {
        val fonts = arrayOf("خودکار؛ تشخیص زبان صفحه", "پیش‌فرض دستگاه", "فارسی", "تایلندی", "هندی", "چینی", "فرانسوی", "آمریکایی", "کره‌ای")
        val files = arrayOf("", "__device__", "Persian.ttf", "Thai.ttf", "Hindi.ttf", "Chinese.ttf", "French.ttf", "American.ttf", "Korean.ttf")
        AlertDialog.Builder(this).setTitle("فونت صفحه‌ها").setItems(fonts) { _, index ->
            prefs.edit().putString("web_font", files[index]).apply()
            applyWebFont(current())
            toast(if (index == 1) "فونت پیش‌فرض دستگاه فعال شد" else if (index == 0) "انتخاب خودکار فونت فعال شد" else "فونت ${fonts[index]} فعال شد")
        }.show()
    }

    private fun applyWebFont(web: WebView?) {
        // A manually selected font wins. If the user leaves the setting on the
        // device default, select the bundled local font from the page language
        // or the scripts actually present in its text.
        val selectedFile = prefs.getString("web_font", "") ?: ""
        if (selectedFile == "__device__") {
            web?.evaluateJavascript("document.getElementById('sbb-user-font')?.remove()", null)
            return
        }
        val js = """(function(){
            const selected = ${org.json.JSONObject.quote(selectedFile)};
            const lang = (document.documentElement.lang || navigator.language || '').toLowerCase();
            const sample = ((document.body && document.body.innerText) || '').slice(0, 16000);
            let file = selected;
            if (!file) {
                if (/^(fa|ar|ur)(-|$)/.test(lang) || /[\u0600-\u06ff\ufb50-\ufeff]/.test(sample)) file = 'Persian.ttf';
                else if (/^th(-|$)/.test(lang) || /[\u0e00-\u0e7f]/.test(sample)) file = 'Thai.ttf';
                else if (/^(hi|mr|ne)(-|$)/.test(lang) || /[\u0900-\u097f\ua8e0-\ua8ff]/.test(sample)) file = 'Hindi.ttf';
                else if (/^zh(-|$)/.test(lang) || /[\u3400-\u4dbf\u4e00-\u9fff\uf900-\ufaff]/.test(sample)) file = 'Chinese.ttf';
                else if (/^ko(-|$)/.test(lang) || /[\uac00-\ud7af\u1100-\u11ff]/.test(sample)) file = 'Korean.ttf';
                else if (/^fr(-|$)/.test(lang)) file = 'French.ttf';
                else if (/^(en|en-|$)/.test(lang) || /[\u0000-\u024f]/.test(sample)) file = 'American.ttf';
            }
            const old = document.getElementById('sbb-user-font');
            if (!file) { if (old) old.remove(); return; }
            const allowed = ['Persian.ttf','Thai.ttf','Hindi.ttf','Chinese.ttf','French.ttf','American.ttf','Korean.ttf'];
            if (!allowed.includes(file)) return;
            let style = old;
            if (!style) { style = document.createElement('style'); style.id = 'sbb-user-font'; (document.head || document.documentElement).appendChild(style); }
            style.textContent = "@font-face{font-family:'SBBUserFont';src:url('https://sbb-assets.local/" + file + "') format('truetype');font-display:swap} body{font-family:'SBBUserFont',sans-serif !important}";
        })()""".trimIndent()
        web?.evaluateJavascript(js, null)
    }


    private fun updateProjectReport(message: String) {
        if (!::projectReportText.isInitialized) return
        runOnUiThread {
            projectReportText.text = "گزارش پروژه: $message"
            projectReportText.isSelected = true
        }
    }

    private fun setBuildIndicator(state: String, label: String) {
        latestBuildState = state
        if (!::buildStatusBadge.isInitialized) return
        val color = when (state) {
            "success" -> Color.rgb(35, 145, 75)
            "failure", "timed_out", "action_required" -> Color.rgb(205, 55, 55)
            "in_progress", "queued", "requested", "waiting", "pending" -> Color.rgb(205, 145, 20)
            else -> Color.GRAY
        }
        buildStatusBadge.setTextColor(color)
        buildStatusBadge.text = "● $label"
        buildStatusBadge.contentDescription = "وضعیت آخرین Build: $label"
    }

    private fun configureGitHubBuild() {
        val owner = EditText(this).apply {
            hint = "GitHub owner (نام کاربری یا سازمان)"
            setSingleLine(true)
            setText(prefs.getString("github_owner", ""))
        }
        val repo = EditText(this).apply {
            hint = "Repository name"
            setSingleLine(true)
            setText(prefs.getString("github_repo", ""))
        }
        val token = EditText(this).apply {
            hint = "توکن GitHub (برای مخزن خصوصی؛ برای عمومی اختیاری)"
            setSingleLine(true)
            inputType = android.text.InputType.TYPE_CLASS_TEXT or android.text.InputType.TYPE_TEXT_VARIATION_PASSWORD
        }
        val box = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(18), dp(8), dp(18), 0)
            addView(owner)
            addView(repo)
            addView(token)
        }
        AlertDialog.Builder(this)
            .setTitle("اتصال گزارش Build به GitHub")
            .setMessage("نام مالک و مخزن را وارد کنید. برای مخزن عمومی توکن لازم نیست؛ برای مخزن خصوصی توکن با دسترسی خواندن Actions لازم است. برای امنیت، توکن فقط تا زمان بسته‌شدن برنامه در حافظه نگهداری می‌شود.")
            .setView(box)
            .setPositiveButton("ذخیره و بررسی") { _, _ ->
                val o = owner.text.toString().trim()
                val r = repo.text.toString().trim()
                val t = token.text.toString().trim()
                if (o.isBlank() || r.isBlank()) {
                    toast("نام مالک و مخزن الزامی است")
                } else {
                    prefs.edit().putString("github_owner", o).putString("github_repo", r).apply()
                    githubTokenForSession = t.ifBlank { null }
                    updateProjectReport("تنظیمات GitHub ذخیره شد؛ در حال دریافت نتیجه واقعی Actions")
                    refreshGitHubBuildStatus()
                }
            }
            .setNeutralButton("پاک‌کردن اتصال") { _, _ ->
                prefs.edit().remove("github_owner").remove("github_repo").apply()
                githubTokenForSession = null
                latestBuildUrl = null
                latestBuildSummary = "اتصال GitHub تنظیم نشده است"
                setBuildIndicator("unknown", "تنظیم‌نشده")
                updateProjectReport("اتصال GitHub پاک شد")
            }
            .setNegativeButton("انصراف", null)
            .show()
    }

    private fun refreshGitHubBuildStatus() {
        val owner = prefs.getString("github_owner", "").orEmpty().trim()
        val repo = prefs.getString("github_repo", "").orEmpty().trim()
        if (owner.isBlank() || repo.isBlank() || githubRequestRunning) {
            if (owner.isBlank() || repo.isBlank()) setBuildIndicator("unknown", "تنظیم‌نشده")
            return
        }
        githubRequestRunning = true
        githubExecutor.execute {
            var connection: HttpURLConnection? = null
            try {
                val api = URL("https://api.github.com/repos/${Uri.encode(owner)}/${Uri.encode(repo)}/actions/runs?per_page=1")
                connection = (api.openConnection() as HttpURLConnection).apply {
                    requestMethod = "GET"
                    connectTimeout = 12000
                    readTimeout = 12000
                    setRequestProperty("Accept", "application/vnd.github+json")
                    setRequestProperty("X-GitHub-Api-Version", "2022-11-28")
                    setRequestProperty("User-Agent", "InWorking-Android")
                    githubTokenForSession?.takeIf { it.isNotBlank() }
                        ?.let { setRequestProperty("Authorization", "Bearer $it") }
                }
                val code = connection.responseCode
                val body = (if (code in 200..299) connection.inputStream else connection.errorStream)
                    ?.bufferedReader()?.use { it.readText() }.orEmpty()
                if (code !in 200..299) {
                    val message = try { org.json.JSONObject(body).optString("message", "HTTP $code") } catch (_: Exception) { "HTTP $code" }
                    runOnUiThread {
                        latestBuildSummary = "دریافت نتیجه ناموفق: $message (HTTP $code)"
                        setBuildIndicator("unknown", "خطای API")
                        updateProjectReport("دریافت نتیجه GitHub ناموفق بود: $message")
                    }
                } else {
                    val runs = org.json.JSONObject(body).optJSONArray("workflow_runs")
                    if (runs == null || runs.length() == 0) {
                        runOnUiThread {
                            latestBuildSummary = "هنوز هیچ اجرای GitHub Actions برای این مخزن ثبت نشده است"
                            latestBuildUrl = null
                            setBuildIndicator("unknown", "بدون اجرا")
                            updateProjectReport("هنوز اجرای GitHub Actions پیدا نشد")
                        }
                    } else {
                        val run = runs.getJSONObject(0)
                        val status = run.optString("status", "unknown")
                        val conclusion = run.optString("conclusion", "")
                        val state = if (status == "completed" && conclusion.isNotBlank() && conclusion != "null") conclusion else status
                        val number = run.optInt("run_number", 0)
                        val branch = run.optString("head_branch", "—")
                        val sha = run.optString("head_sha", "").take(7)
                        val url = run.optString("html_url", "")
                        val created = run.optString("created_at", "")
                        val workflow = run.optString("name", "GitHub Actions")
                        val summary = "$workflow | اجرا #$number | شاخه $branch | Commit $sha | وضعیت $state | $created"
                        runOnUiThread {
                            latestBuildSummary = summary
                            latestBuildUrl = url.takeIf { it.startsWith("https://github.com/") }
                            val label = when (state) {
                                "success" -> "موفق"
                                "failure", "timed_out", "action_required" -> "ناموفق"
                                "in_progress" -> "درحال اجرا"
                                "queued", "requested", "waiting", "pending" -> "در صف"
                                "cancelled" -> "لغوشده"
                                "skipped" -> "ردشده"
                                else -> state
                            }
                            setBuildIndicator(state, label)
                            updateProjectReport("آخرین Build واقعی GitHub: $label؛ اجرا #$number؛ شاخه $branch")
                        }
                    }
                }
            } catch (e: Exception) {
                runOnUiThread {
                    latestBuildSummary = "خطا در ارتباط با GitHub: ${e.message ?: "اتصال برقرار نشد"}"
                    setBuildIndicator("unknown", "بدون اتصال")
                    updateProjectReport("ارتباط با GitHub برقرار نشد")
                }
            } finally {
                connection?.disconnect()
                githubRequestRunning = false
            }
        }
    }

    private fun showLatestBuildDetails() {
        val builder = AlertDialog.Builder(this).setTitle("نتیجه واقعی GitHub Actions")
            .setMessage(latestBuildSummary)
            .setPositiveButton("به‌روزرسانی") { _, _ -> refreshGitHubBuildStatus() }
            .setNegativeButton("بستن", null)
        val url = latestBuildUrl
        if (!url.isNullOrBlank()) {
            builder.setNeutralButton("مشاهده در GitHub") { _, _ ->
                try { startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))) }
                catch (_: Exception) { toast("بازکردن GitHub ممکن نشد") }
            }
        } else {
            builder.setNeutralButton("تنظیم مخزن") { _, _ -> configureGitHubBuild() }
        }
        builder.show()
    }


    private fun openCloudflarePage(url: String) {
        try { startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))) }
        catch (_: Exception) { toast("بازکردن صفحه Cloudflare ممکن نشد") }
    }

    private fun configureAiBridge() {
        val endpoint = EditText(this).apply {
            hint = "https://your-worker.your-subdomain.workers.dev"
            setSingleLine(true)
            inputType = android.text.InputType.TYPE_CLASS_TEXT or android.text.InputType.TYPE_TEXT_VARIATION_URI
            setText(prefs.getString("ai_worker_url", ""))
        }
        val accessToken = EditText(this).apply {
            hint = "APP_ACCESS_TOKEN"
            setSingleLine(true)
            inputType = android.text.InputType.TYPE_CLASS_TEXT or android.text.InputType.TYPE_TEXT_VARIATION_PASSWORD
        }
        val actionRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
        }
        actionRow.addView(button("Creat Key", 13f, Color.rgb(255, 229, 130)) {
            openCloudflarePage("https://dash.cloudflare.com/profile/api-tokens")
        }, LinearLayout.LayoutParams(0, dp(44), 1f))
        actionRow.addView(button("Creat Action", 13f, Color.rgb(255, 205, 145)) {
            openCloudflarePage("https://dash.cloudflare.com/?to=/:account/workers-and-pages")
        }, LinearLayout.LayoutParams(0, dp(44), 1f))
        val requestTitle = TextView(this).apply {
            text = "Your Request (درخواست شما)"
            textSize = 16f
            setTextColor(Color.rgb(20, 52, 76))
            setPadding(0, dp(14), 0, dp(5))
        }
        val conversationalRequest = EditText(this).apply {
            hint = "درخواستتان را محاوره‌ای بنویسید؛ مثلاً: لطفاً این خطا را بررسی کن و راه‌حل بده..."
            minLines = 3
            maxLines = 6
            gravity = Gravity.TOP or Gravity.START
            setPadding(dp(10), dp(9), dp(10), dp(9))
            inputType = android.text.InputType.TYPE_CLASS_TEXT or
                android.text.InputType.TYPE_TEXT_FLAG_CAP_SENTENCES or
                android.text.InputType.TYPE_TEXT_FLAG_MULTI_LINE
        }
        val sendRequestButton = button("Send Request", 14f, Color.rgb(255, 229, 130)) {
            val message = conversationalRequest.text.toString().trim()
            if (message.isBlank()) {
                conversationalRequest.error = "درخواستتان را بنویسید"
            } else {
                val requestUrl = endpoint.text.toString().trim().trimEnd('/')
                val requestToken = accessToken.text.toString().trim()
                val requestUri = runCatching { Uri.parse(requestUrl) }.getOrNull()
                if (requestUri == null || requestUri.scheme != "https" || requestUri.host.isNullOrBlank()) {
                    endpoint.error = "نشانی معتبر HTTPS برای Worker وارد کنید"
                } else if (requestToken.isBlank() && aiAccessTokenForSession.isNullOrBlank()) {
                    accessToken.error = "APP_ACCESS_TOKEN را وارد کنید"
                } else {
                    prefs.edit().putString("ai_worker_url", requestUrl).apply()
                    if (requestToken.isNotBlank()) aiAccessTokenForSession = requestToken
                    AlertDialog.Builder(this)
                        .setTitle("ارسال درخواست به Cloudflare")
                        .setMessage("درخواست محاوره‌ای شما از طریق Worker به مدل هوش مصنوعی Cloudflare ارسال شود؟")
                        .setPositiveButton("ارسال") { _, _ -> sendAiRequest(message) }
                        .setNegativeButton("انصراف", null)
                        .show()
                }
            }
        }
        val box = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(18), dp(8), dp(18), 0)
            addView(endpoint)
            addView(accessToken)
            addView(actionRow)
            addView(requestTitle)
            addView(conversationalRequest, LinearLayout.LayoutParams(-1, dp(112)))
            addView(sendRequestButton, LinearLayout.LayoutParams(-1, dp(44)))
            addView(TextView(this@MainActivity).apply {
                text = "این کادر درخواست محاوره‌ای را واقعاً به مسیر /v1/assistant در Worker متصل می‌کند. برای مدیریت حساب، CLOUDFLARE_ACCOUNT_ID و Secret با نام CLOUDFLARE_API_TOKEN را فقط در تنظیمات خود Worker ثبت کنید. کلید مدیریتی را در این برنامه وارد نکنید."
                textSize = 12f
                setTextColor(Color.DKGRAY)
                setPadding(0, dp(8), 0, 0)
            })
        }
        AlertDialog.Builder(this)
            .setTitle("اتصال و درخواست Cloudflare")
            .setMessage("Workers AI رایگان؛ ارسال متن محاوره‌ای از کادر Your Request به Worker متصل‌شده.")
            .setView(ScrollView(this).apply { addView(box) })
            .setPositiveButton("ذخیره و آزمایش") { _, _ ->
                val rawUrl = endpoint.text.toString().trim().trimEnd('/')
                val token = accessToken.text.toString().trim()
                val uri = runCatching { Uri.parse(rawUrl) }.getOrNull()
                if (uri == null || uri.scheme != "https" || uri.host.isNullOrBlank()) {
                    toast("نشانی معتبر HTTPS برای Worker وارد کنید")
                } else if (token.isBlank()) {
                    toast("APP_ACCESS_TOKEN الزامی است")
                } else {
                    prefs.edit().putString("ai_worker_url", rawUrl).apply()
                    aiAccessTokenForSession = token
                    testAiBridge()
                }
            }
            .setNeutralButton("پاک‌کردن اتصال") { _, _ ->
                prefs.edit().remove("ai_worker_url").apply()
                aiAccessTokenForSession = null
                updateProjectReport("اتصال دستیار هوشمند پاک شد")
                toast("اتصال هوشمند پاک شد")
            }
            .setNegativeButton("انصراف", null)
            .show()
    }

    /** Runs a one-minute authenticated Cloudflare health/keep-alive check.
     * Cloudflare Workers are stateless: this verifies reachability repeatedly,
     * but does not hold a permanent server process or socket open.
     */
    private fun toggleSctConnection() {
        if (sctRunning) {
            sctRunning = false
            sctSessionId++
            sctButton?.apply { text = "Sct"; setBackgroundColor(Color.rgb(255, 239, 180)) }
            updateProjectReport("آزمون یک‌دقیقه‌ای ارتباط Cloudflare متوقف شد")
            toast("Sct متوقف شد")
            return
        }
        val base = prefs.getString("ai_worker_url", "").orEmpty().trimEnd('/')
        val token = aiAccessTokenForSession
        if (base.isBlank() || token.isNullOrBlank()) {
            AlertDialog.Builder(this)
                .setTitle("تنظیم اتصال Cloudflare")
                .setMessage("ابتدا در Setup نشانی Worker و APP_ACCESS_TOKEN را ثبت و اتصال را آزمایش کنید. سپس Sct را بزنید.")
                .setPositiveButton("بازکردن Setup") { _, _ -> setup() }
                .setNegativeButton("بستن", null).show()
            return
        }
        sctRunning = true
        sctSessionId++
        val thisSession = sctSessionId
        sctButton?.apply { text = "Sct…"; setBackgroundColor(Color.rgb(190, 235, 190)) }
        updateProjectReport("Sct: آغاز بررسی و گرم‌نگه‌داشتن ارتباط Cloudflare برای ۶۰ ثانیه")
        toast("بررسی یک‌دقیقه‌ای Cloudflare آغاز شد")
        sctExecutor.execute {
            val startedAt = android.os.SystemClock.elapsedRealtime()
            var successCount = 0
            var failureCount = 0
            var lastError = ""
            while (sctRunning && sctSessionId == thisSession && android.os.SystemClock.elapsedRealtime() - startedAt < 60_000L) {
                var connection: HttpURLConnection? = null
                try {
                    connection = (URL("$base/health").openConnection() as HttpURLConnection).apply {
                        requestMethod = "GET"
                        connectTimeout = 7000
                        readTimeout = 7000
                        setRequestProperty("Authorization", "Bearer $token")
                        setRequestProperty("Accept", "application/json")
                        setRequestProperty("Cache-Control", "no-cache")
                    }
                    val code = connection.responseCode
                    val body = (if (code in 200..299) connection.inputStream else connection.errorStream)
                        ?.bufferedReader()?.use { it.readText() }.orEmpty()
                    val healthy = code in 200..299 &&
                        runCatching { org.json.JSONObject(body).optBoolean("ok", false) }.getOrDefault(false)
                    if (healthy) successCount++ else {
                        failureCount++
                        lastError = "HTTP $code"
                    }
                } catch (e: Exception) {
                    failureCount++
                    lastError = e.message ?: "خطای شبکه"
                } finally {
                    connection?.disconnect()
                }
                val elapsed = android.os.SystemClock.elapsedRealtime() - startedAt
                runOnUiThread {
                    if (sctRunning && sctSessionId == thisSession) updateProjectReport("Sct: ${elapsed / 1000}/۶۰ ثانیه؛ پاسخ موفق $successCount؛ ناموفق $failureCount")
                }
                val remaining = 60_000L - (android.os.SystemClock.elapsedRealtime() - startedAt)
                if (remaining > 0 && sctRunning && sctSessionId == thisSession) try { Thread.sleep(minOf(10_000L, remaining)) } catch (_: InterruptedException) { break }
            }
            val wasRunning = sctRunning && sctSessionId == thisSession
            if (wasRunning) sctRunning = false
            runOnUiThread {
                if (sctSessionId != thisSession) return@runOnUiThread
                sctButton?.apply { text = if (wasRunning && successCount > 0) "Sct ✓" else "Sct"; setBackgroundColor(if (wasRunning && successCount > 0) Color.rgb(185, 235, 190) else Color.rgb(255, 239, 180)) }
                if (wasRunning && successCount > 0) {
                    updateProjectReport("بررسی Sct پایان یافت: $successCount پاسخ سالم؛ دستیار برای درخواست‌های بعدی آماده است. Worker اتصال دائمی نگه نمی‌دارد.")
                    toast("Cloudflare پاسخ‌گو است؛ ارتباط آزمایش شد")
                } else {
                    updateProjectReport("Sct: $successCount پاسخ موفق و $failureCount خطا${if (lastError.isNotBlank()) "؛ $lastError" else ""}. اتصال را بررسی کنید.")
                    toast("ارتباط کامل تأیید نشد؛ Setup و اینترنت را بررسی کنید")
                }
            }
        }
    }

    private fun testAiBridge() {
        val base = prefs.getString("ai_worker_url", "").orEmpty().trimEnd('/')
        val token = aiAccessTokenForSession
        if (base.isBlank() || token.isNullOrBlank()) {
            toast("ابتدا پل هوشمند را تنظیم کنید")
            return
        }
        if (aiRequestRunning) return
        aiRequestRunning = true
        updateProjectReport("در حال آزمایش پل هوشمند Cloudflare")
        aiExecutor.execute {
            var connection: HttpURLConnection? = null
            try {
                connection = (URL("$base/health").openConnection() as HttpURLConnection).apply {
                    requestMethod = "GET"
                    connectTimeout = 12000
                    readTimeout = 12000
                    setRequestProperty("Authorization", "Bearer $token")
                    setRequestProperty("Accept", "application/json")
                }
                val code = connection.responseCode
                val body = (if (code in 200..299) connection.inputStream else connection.errorStream)
                    ?.bufferedReader()?.use { it.readText() }.orEmpty()
                val json = runCatching { org.json.JSONObject(body) }.getOrNull()
                val ok = code in 200..299 && json?.optBoolean("ok", false) == true
                runOnUiThread {
                    if (ok) {
                        updateProjectReport("پل هوشمند متصل است؛ سرویس ${json?.optString("service", "Cloudflare Worker")}")
                        toast("اتصال Cloudflare موفق بود")
                    } else {
                        updateProjectReport("آزمایش پل هوشمند ناموفق بود؛ HTTP $code")
                        toast("اتصال ناموفق بود؛ تنظیمات Worker را بررسی کنید")
                    }
                }
            } catch (e: Exception) {
                runOnUiThread {
                    updateProjectReport("خطا در اتصال به پل هوشمند: ${e.message ?: "شبکه در دسترس نیست"}")
                    toast("ارتباط با Worker برقرار نشد")
                }
            } finally {
                connection?.disconnect()
                aiRequestRunning = false
            }
        }
    }

    private fun showAiAssistant() {
        val base = prefs.getString("ai_worker_url", "").orEmpty()
        if (base.isBlank() || aiAccessTokenForSession.isNullOrBlank()) {
            AlertDialog.Builder(this)
                .setTitle("دستیار هوشمند هنوز متصل نیست")
                .setMessage("ابتدا نشانی Worker و APP_ACCESS_TOKEN را تنظیم کنید.")
                .setPositiveButton("تنظیم اتصال") { _, _ -> configureAiBridge() }
                .setNegativeButton("بستن", null)
                .show()
            return
        }
        val command = EditText(this).apply {
            hint = "درخواست خود را بنویسید؛ مثلاً این تصویر را به چیدمان Android تبدیل کن"
            minLines = 3
            maxLines = 7
            gravity = Gravity.TOP or Gravity.START
            setPadding(dp(10), dp(8), dp(10), dp(8))
        }
        val imageStatus = TextView(this).apply {
            text = if (selectedVisionImage == null) "تصویری انتخاب نشده است" else "تصویر قبلی انتخاب شده است"
            textSize = 12f
            setTextColor(Color.DKGRAY)
            setPadding(0, dp(7), 0, dp(7))
        }
        val box = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16), dp(8), dp(16), 0)
            addView(command, LinearLayout.LayoutParams(-1, dp(112)))
            addView(imageStatus)
        }
        val dialog = AlertDialog.Builder(this)
            .setTitle("دستیار متنی و تحلیل تصویر")
            .setMessage("متن یا عکس نمونه صفحه را ارسال کنید. تصویر فقط برای همین درخواست به Worker فرستاده می‌شود.")
            .setView(box)
            .setPositiveButton("ارسال برای بررسی", null)
            .setNeutralButton("انتخاب عکس", null)
            .setNegativeButton("بستن", null)
            .create()
        dialog.setOnShowListener {
            dialog.getButton(AlertDialog.BUTTON_NEUTRAL).setOnClickListener {
                val pick = Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
                    addCategory(Intent.CATEGORY_OPENABLE)
                    type = "image/*"
                }
                try { startActivityForResult(pick, visionImageRequest) }
                catch (_: Exception) { toast("انتخاب‌گر تصویر در دسترس نیست") }
            }
            dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener {
                val text = command.text.toString().trim()
                val image = selectedVisionImage
                if (text.isBlank() && image == null) {
                    toast("متن درخواست یا تصویر را وارد کنید")
                    return@setOnClickListener
                }
                if (aiRequestRunning) {
                    toast("درخواست قبلی هنوز در حال بررسی است")
                    return@setOnClickListener
                }
                dialog.dismiss()
                if (image != null) sendVisionRequest(text.ifBlank { "این تصویر را تحلیل کن و چیدمان و اجزای آن را برای ساخت برنامه توضیح بده." }, image)
                else sendAiRequest(text)
            }
        }
        dialog.show()
    }

    private fun sendVisionRequest(userPrompt: String, imageUri: Uri) {
        val base = prefs.getString("ai_worker_url", "").orEmpty().trimEnd('/')
        val token = aiAccessTokenForSession ?: return
        aiRequestRunning = true
        updateProjectReport("در حال آماده‌سازی و تحلیل تصویر با Cloudflare Vision AI")
        val progressDialog = AlertDialog.Builder(this)
            .setTitle("تحلیل تصویر")
            .setMessage("در حال فشرده‌سازی تصویر و ارسال به مدل تصویری Cloudflare...")
            .setCancelable(false)
            .create()
        progressDialog.show()
        aiExecutor.execute {
            var connection: HttpURLConnection? = null
            var answer = ""
            var error = ""
            try {
                val source = contentResolver.openInputStream(imageUri)
                    ?: throw IllegalStateException("خواندن تصویر انتخاب‌شده ممکن نشد")
                val original = source.use { BitmapFactory.decodeStream(it) }
                    ?: throw IllegalArgumentException("فرمت تصویر پشتیبانی نمی‌شود")
                val maxSide = 1280
                val scale = minOf(1f, maxSide.toFloat() / maxOf(original.width, original.height))
                val resized = if (scale < 1f) Bitmap.createScaledBitmap(
                    original, (original.width * scale).toInt().coerceAtLeast(1),
                    (original.height * scale).toInt().coerceAtLeast(1), true
                ) else original
                val output = ByteArrayOutputStream()
                resized.compress(Bitmap.CompressFormat.JPEG, 82, output)
                if (resized !== original) resized.recycle()
                original.recycle()
                val encoded = Base64.encodeToString(output.toByteArray(), Base64.NO_WRAP)
                val payload = org.json.JSONObject()
                    .put("prompt", userPrompt)
                    .put("image", "data:image/jpeg;base64,$encoded")
                connection = (URL("$base/v1/vision").openConnection() as HttpURLConnection).apply {
                    requestMethod = "POST"
                    connectTimeout = 25000
                    readTimeout = 120000
                    doOutput = true
                    setRequestProperty("Authorization", "Bearer $token")
                    setRequestProperty("Content-Type", "application/json; charset=utf-8")
                    setRequestProperty("Accept", "application/json")
                }
                connection.outputStream.use { it.write(payload.toString().toByteArray(Charsets.UTF_8)) }
                val code = connection.responseCode
                val body = (if (code in 200..299) connection.inputStream else connection.errorStream)
                    ?.bufferedReader()?.use { it.readText() }.orEmpty()
                val result = org.json.JSONObject(body)
                if (code !in 200..299 || !result.optBoolean("ok", false)) {
                    error = result.optString("error", "پاسخ ناموفق از Worker (HTTP $code)")
                } else answer = result.optString("answer", "پاسخ تصویری دریافت نشد")
            } catch (e: Exception) {
                error = e.message ?: "خطای تحلیل تصویر"
            } finally {
                connection?.disconnect()
                aiRequestRunning = false
            }
            runOnUiThread {
                progressDialog.dismiss()
                selectedVisionImage = null
                if (error.isNotBlank()) {
                    updateProjectReport("تحلیل تصویر ناموفق بود: $error")
                    AlertDialog.Builder(this).setTitle("خطا در تحلیل تصویر")
                        .setMessage(error).setPositiveButton("باشه", null).show()
                } else {
                    updateProjectReport("تحلیل تصویر با Cloudflare دریافت شد")
                    AlertDialog.Builder(this).setTitle("نتیجه تحلیل تصویر")
                        .setMessage(answer)
                        .setPositiveButton("کپی پاسخ") { _, _ ->
                            val clipboard = getSystemService(CLIPBOARD_SERVICE) as ClipboardManager
                            clipboard.setPrimaryClip(ClipData.newPlainText("InWorking Vision", answer))
                            toast("پاسخ کپی شد")
                        }
                        .setNegativeButton("بستن", null).show()
                }
            }
        }
    }

    private fun performCloudflareRequest(path: String, method: String = "GET", payload: org.json.JSONObject? = null,
                                         callback: (Int, org.json.JSONObject) -> Unit) {
        val base = prefs.getString("ai_worker_url", "").orEmpty().trimEnd('/')
        val token = aiAccessTokenForSession
        if (base.isBlank() || token.isNullOrBlank()) {
            toast("ابتدا اتصال Cloudflare را تنظیم کنید")
            return
        }
        aiExecutor.execute {
            var connection: HttpURLConnection? = null
            var code = 0
            val result = try {
                connection = (URL(base + path).openConnection() as HttpURLConnection).apply {
                    requestMethod = method
                    connectTimeout = 15000
                    readTimeout = 30000
                    setRequestProperty("Authorization", "Bearer $token")
                    setRequestProperty("Accept", "application/json")
                    if (payload != null) {
                        doOutput = true
                        setRequestProperty("Content-Type", "application/json; charset=utf-8")
                    }
                }
                if (payload != null) connection.outputStream.use { it.write(payload.toString().toByteArray(Charsets.UTF_8)) }
                code = connection.responseCode
                val body = (if (code in 200..299) connection.inputStream else connection.errorStream)
                    ?.bufferedReader()?.use { it.readText() }.orEmpty()
                org.json.JSONObject(body)
            } catch (e: Exception) {
                org.json.JSONObject().put("error", e.message ?: "خطای ارتباطی")
            } finally { connection?.disconnect() }
            runOnUiThread { callback(code, result) }
        }
    }

    private fun showTvRadio() {
        val root = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(10), dp(8), dp(10), dp(6)) }
        val input = EditText(this).apply {
            hint = "نام شبکه یا نشانی مستقیم پخش (URL)"
            setSingleLine(true)
            textSize = 15f
            setTextColor(Color.BLACK)
            setHintTextColor(Color.GRAY)
        }
        root.addView(input, LinearLayout.LayoutParams(-1, dp(52)))
        val openRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        val openButton = button("Open", 14f, Color.rgb(255, 224, 100)) { openTvRadio(input.text.toString(), root) }
        openRow.addView(openButton, LinearLayout.LayoutParams(0, dp(46), 1f))
        val stopButton = button("Stop", 14f, Color.rgb(255, 190, 160)) { stopTvPlayback() }
        openRow.addView(stopButton, LinearLayout.LayoutParams(0, dp(46), 1f))
        root.addView(openRow)
        val video = VideoView(this).apply { setBackgroundColor(Color.BLACK); visibility = View.GONE }
        tvVideoView = video
        root.addView(video, LinearLayout.LayoutParams(-1, dp(205)))
        val status = TextView(this).apply {
            text = if (internetSavingEnabled()) "Decrease Internet فعال است؛ جستجو و بارگذاری تصاویر محدود می‌شود. پخش زنده همچنان متناسب با کیفیت جریان، اینترنت مصرف می‌کند." else "نام شبکه را جستجو کنید یا نشانی مستقیم پخش را وارد کنید."
            textSize = 13f; setTextColor(Color.DKGRAY); setPadding(dp(4), dp(8), dp(4), dp(8))
        }
        tvStatusView = status
        root.addView(status)
        val controls = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        controls.addView(button("⏪ -15s", 12f, Color.rgb(225, 235, 245)) { seekTv(-15000) }, LinearLayout.LayoutParams(0, dp(44), 1f))
        controls.addView(button("Play / Pause", 12f, Color.rgb(255, 224, 100)) { toggleTvPlayback() }, LinearLayout.LayoutParams(0, dp(44), 1f))
        controls.addView(button("+15s ⏩", 12f, Color.rgb(225, 235, 245)) { seekTv(15000) }, LinearLayout.LayoutParams(0, dp(44), 1f))
        root.addView(controls)
        val recordRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        recordRow.addView(button("● Record", 12f, Color.rgb(255, 170, 170)) { startTvRecording() }, LinearLayout.LayoutParams(0, dp(48), 1f))
        recordRow.addView(button("Play Recording", 11f, Color.rgb(190, 220, 245)) { playTvRecording() }, LinearLayout.LayoutParams(0, dp(48), 1f))
        recordRow.addView(button("■ Save / Stop", 12f, Color.rgb(190, 230, 190)) { stopTvRecording() }, LinearLayout.LayoutParams(0, dp(48), 1f))
        root.addView(recordRow)
        val search = WebView(this).apply {
            visibility = View.GONE
            settings.javaScriptEnabled = true
            settings.domStorageEnabled = true
            settings.loadsImagesAutomatically = !internetSavingEnabled() && !lowPowerImagesDisabled()
            settings.blockNetworkImage = internetSavingEnabled() || lowPowerImagesDisabled()
            settings.cacheMode = if (internetSavingEnabled()) WebSettings.LOAD_CACHE_ELSE_NETWORK else WebSettings.LOAD_DEFAULT
            webViewClient = WebViewClient()
        }
        root.addView(search, LinearLayout.LayoutParams(-1, dp(280)))
        root.tag = search
        val dialog = AlertDialog.Builder(this).setTitle("Tv_Rd | TV & Radio")
            .setView(ScrollView(this).apply { addView(root) })
            .setNegativeButton("Close", null).create()
        dialog.setOnDismissListener {
            stopTvRecording()
            stopTvPlayback()
            try { search.destroy() } catch (_: Exception) {}
            tvStatusView = null
            tvVideoView = null
        }
        dialog.show()
    }

    private fun openTvRadio(value: String, container: LinearLayout) {
        val text = value.trim()
        if (text.isBlank()) { toast("نام شبکه یا نشانی پخش را وارد کنید"); return }
        val search = container.tag as? WebView
        val candidate = if (text.startsWith("http://", true) || text.startsWith("https://", true)) text else ""
        if (candidate.isBlank()) {
            stopTvPlayback()
            val q = Uri.encode("$text پخش زنده تلویزیون رادیو")
            search?.visibility = View.VISIBLE
            search?.loadUrl("https://www.google.com/search?q=$q")
            tvStatusView?.text = "نتایج جستجو نمایش داده شد؛ نشانی مستقیم پخش را از منبع رسمی وارد کنید. جستجو به‌تنهایی شبکه را پخش نمی‌کند."
            updateProjectReport("Tv_Rd: جستجوی نام شبکه انجام شد")
            return
        }
        tvCurrentUrl = candidate
        stopTvPlayback()
        val video = tvVideoView ?: return
        val lower = candidate.lowercase()
        if (lower.contains(".mp4") || lower.contains(".m3u8") || lower.contains(".webm") || lower.contains(".mpd")) {
            video.visibility = View.VISIBLE
            try {
                video.setVideoURI(Uri.parse(candidate))
                video.setMediaController(MediaController(this).also { it.setAnchorView(video) })
                video.setOnPreparedListener { it.start(); tvStatusView?.text = "در حال پخش ویدئو" }
                video.setOnErrorListener { _, what, extra -> tvStatusView?.text = "پخش ویدئو ناموفق بود ($what/$extra)"; true }
                tvStatusView?.text = "در حال اتصال به تلویزیون…"
            } catch (e: Exception) { tvStatusView?.text = "خطای پخش: ${e.message}" }
        } else {
            video.visibility = View.GONE
            try {
                val player = android.media.MediaPlayer()
                tvMediaPlayer = player
                player.setOnPreparedListener { it.start(); tvStatusView?.text = "رادیو در حال پخش است" }
                player.setOnCompletionListener { tvStatusView?.text = "پخش پایان یافت" }
                player.setOnErrorListener { _, what, extra -> tvStatusView?.text = "خطای پخش رادیو ($what/$extra)"; true }
                player.setDataSource(candidate)
                player.prepareAsync()
                tvStatusView?.text = "در حال اتصال به رادیو…"
            } catch (e: Exception) { tvStatusView?.text = "خطای پخش: ${e.message}" }
        }
        updateProjectReport("Tv_Rd: درخواست پخش رسانه ارسال شد")
    }

    private fun toggleTvPlayback() {
        val video = tvVideoView
        if (video?.visibility == View.VISIBLE) {
            if (video.isPlaying) video.pause() else video.start()
            return
        }
        val player = tvMediaPlayer ?: return
        if (player.isPlaying) player.pause() else try { player.start() } catch (_: Exception) {}
    }

    private fun stopTvPlayback() {
        try { tvVideoView?.stopPlayback() } catch (_: Exception) {}
        try { tvMediaPlayer?.stop(); tvMediaPlayer?.release() } catch (_: Exception) {}
        tvMediaPlayer = null
    }

    private fun seekTv(deltaMs: Int) {
        try {
            val video = tvVideoView
            if (video?.visibility == View.VISIBLE) {
                val duration = video.duration
                if (duration > 0) video.seekTo((video.currentPosition + deltaMs).coerceIn(0, duration))
                else toast("این پخش زنده امکان عقب/جلو رفتن ندارد")
                return
            }
            val player = tvMediaPlayer ?: run { toast("ابتدا یک رسانه پخش کنید"); return }
            if (player.duration > 0) player.seekTo((player.currentPosition + deltaMs).coerceIn(0, player.duration))
            else toast("این جریان زنده قابلیت عقب/جلو رفتن ندارد؛ فقط پخش‌های دارای زمان‌بندی یا فایل ضبط‌شده قابل جابه‌جایی‌اند")
        } catch (_: Exception) { toast("این منبع از جابه‌جایی زمانی پشتیبانی نمی‌کند") }
    }

    private fun startTvRecording() {
        val source = tvCurrentUrl
        if (source.isBlank()) { toast("ابتدا نشانی مستقیم پخش را باز کنید"); return }
        if (source.contains(".m3u8", true) || source.contains(".mpd", true)) {
            toast("ضبط مستقیم HLS/DASH در این نسخه پشتیبانی نمی‌شود؛ یک جریان مستقیم MP3/AAC/MP4 وارد کنید")
            return
        }
        if (tvRecording) { toast("ضبط از قبل فعال است"); return }
        tvRecording = true
        tvRecordThread = Thread {
            var connection: HttpURLConnection? = null
            var uri: Uri? = null
            try {
                val url = URL(source)
                val activeConnection = (url.openConnection() as HttpURLConnection).apply {
                    connectTimeout = 15000; readTimeout = 0
                    setRequestProperty("User-Agent", "InWorking Android")
                }
                connection = activeConnection
                tvRecordConnection = activeConnection
                activeConnection.connect()
                val mime = activeConnection.contentType?.substringBefore(';')?.trim().orEmpty()
                val ext = when {
                    mime.contains("mpeg") || source.contains(".mp3", true) -> "mp3"
                    mime.contains("aac") || source.contains(".aac", true) -> "aac"
                    mime.contains("mp4") || source.contains(".mp4", true) -> "mp4"
                    mime.contains("ogg") -> "ogg"
                    else -> "stream"
                }
                if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) throw IllegalStateException("ذخیره مستقیم در Downloads در این نسخه به Android 10 یا بالاتر نیاز دارد")
                val values = ContentValues().apply {
                    put(MediaStore.MediaColumns.DISPLAY_NAME, "InWorking_Record_${System.currentTimeMillis()}.$ext")
                    put(MediaStore.MediaColumns.MIME_TYPE, mime.ifBlank { "application/octet-stream" })
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                        put(MediaStore.MediaColumns.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS + "/InWorking")
                        put(MediaStore.MediaColumns.IS_PENDING, 1)
                    }
                }
                val outputUri = contentResolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
                    ?: throw IllegalStateException("ساخت فایل در پوشه Downloads ناموفق بود")
                uri = outputUri
                tvRecordUri = outputUri
                tvRecordMime = mime
                val out = contentResolver.openOutputStream(outputUri, "w") ?: throw IllegalStateException("باز کردن فایل ضبط ناموفق بود")
                out.use { output ->
                    val inputStream = activeConnection.inputStream
                    val buffer = ByteArray(32 * 1024)
                    while (tvRecording) {
                        val count = inputStream.read(buffer)
                        if (count < 0) break
                        if (count > 0) output.write(buffer, 0, count)
                    }
                    output.flush()
                    inputStream.close()
                }
                runOnUiThread { tvStatusView?.text = "ضبط در Downloads/InWorking ذخیره شد" }
            } catch (e: Exception) {
                if (tvRecording) runOnUiThread { tvStatusView?.text = "خطای ضبط: ${e.message}" }
            } finally {
                try { connection?.disconnect() } catch (_: Exception) {}
                tvRecordConnection = null
                tvRecording = false
                if (uri != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    try { contentResolver.update(uri, ContentValues().apply { put(MediaStore.MediaColumns.IS_PENDING, 0) }, null, null) } catch (_: Exception) {}
                }
                runOnUiThread { if (tvRecordUri != null) tvStatusView?.text = "فایل ضبط‌شده در پوشه Downloads/InWorking قرار گرفت" }
            }
        }.apply { name = "InWorking-TV-Recorder"; start() }
        tvStatusView?.text = "ضبط آغاز شد؛ برای پایان و ذخیره، Save / Stop را بزنید."
        updateProjectReport("Tv_Rd: ضبط جریان رسانه آغاز شد")
    }

    private fun playTvRecording() {
        val uri = tvRecordUri
        if (uri == null) { toast("هنوز فایل ضبط‌شده‌ای در این نشست وجود ندارد"); return }
        stopTvPlayback()
        if (tvRecordMime.startsWith("video/")) {
            val video = tvVideoView ?: return
            video.visibility = View.VISIBLE
            video.setVideoURI(uri)
            video.setMediaController(MediaController(this).also { it.setAnchorView(video) })
            video.setOnPreparedListener { it.start(); tvStatusView?.text = "در حال پخش فایل ضبط‌شده؛ عقب/جلو با دکمه‌های ۱۵ ثانیه‌ای" }
            video.setOnErrorListener { _, what, extra -> tvStatusView?.text = "پخش فایل ضبط‌شده ناموفق بود ($what/$extra)"; true }
        } else {
            tvVideoView?.visibility = View.GONE
            try {
                val player = android.media.MediaPlayer()
                tvMediaPlayer = player
                player.setOnPreparedListener { it.start(); tvStatusView?.text = "در حال پخش فایل ضبط‌شده؛ عقب/جلو با دکمه‌های ۱۵ ثانیه‌ای" }
                player.setOnErrorListener { _, what, extra -> tvStatusView?.text = "پخش فایل ضبط‌شده ناموفق بود ($what/$extra)"; true }
                player.setDataSource(this, uri)
                player.prepareAsync()
            } catch (e: Exception) { tvStatusView?.text = "خطای بازکردن فایل ضبط‌شده: ${e.message}" }
        }
    }

    private fun stopTvRecording() {
        if (!tvRecording) return
        tvRecording = false
        try { tvRecordConnection?.disconnect() } catch (_: Exception) {}
        tvStatusView?.text = "در حال نهایی‌کردن فایل ضبط‌شده…"
    }

    /** All Cloudflare-related entry points are grouped under this single hub. */
    private fun showCloudflareHub() {
        val sections = arrayOf("Settings | تنظیمات Cloudflare", "Features | امکانات و دکمه‌های Cloudflare")
        AlertDialog.Builder(this).setTitle("Cloudflare")
            .setItems(sections) { _, which ->
                if (which == 0) showCloudflareSettings() else showCloudflareFeatures()
            }.setNegativeButton("بستن", null).show()
    }

    private fun showCloudflareSettings() {
        val options = arrayOf(
            "Worker Connection | تنظیم اتصال و درخواست",
            "Worker & Secrets Management | مدیریت Worker و Secretها",
            "Sct | بررسی یک‌دقیقه‌ای اتصال"
        )
        AlertDialog.Builder(this).setTitle("Cloudflare | Settings")
            .setItems(options) { _, which ->
                when (which) {
                    0 -> configureAiBridge()
                    1 -> showCloudflareManager()
                    2 -> toggleSctConnection()
                }
            }.setNegativeButton("بازگشت", null).show()
    }

    private fun showCloudflareFeatures() {
        val options = arrayOf(
            "Last News | آخرین اخبار",
            "Tv_Rd | تلویزیون و رادیو",
            "Build It | ساخت ابزار",
            "AI Assistant & Image Analysis | دستیار و تحلیل تصویر",
            "Last Index / Replace Index / Index Editor | دریافت، جایگزینی و ویرایش کد Worker",
            "Text Editor | ویرایشگر فایل‌های متنی",
            "Sender | ارسال چندتایی به Google Drive",
            "File Creator | ساخت فایل از روی مشخصات"
        )
        AlertDialog.Builder(this).setTitle("Cloudflare | Features")
            .setItems(options) { _, which ->
                when (which) {
                    0 -> showLastNews()
                    1 -> showTvRadio()
                    2 -> showBuildIt()
                    3 -> showAiAssistant()
                    4 -> showCloudflareIndexManager()
                    5 -> showTextEditorLauncher()
                    6 -> showSenderHub()
                    7 -> showFileCreator()
                }
            }.setNegativeButton("بازگشت", null).show()
    }

    /** Creates text-based files from a user specification using the configured Cloudflare Worker AI. */
    private fun showFileCreator() {
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16), dp(8), dp(16), dp(8))
        }
        fun field(hintText: String, single: Boolean = true) = EditText(this).apply {
            hint = hintText
            textSize = 14f
            setTextColor(Color.BLACK)
            setHintTextColor(Color.GRAY)
            if (single) setSingleLine(true) else minLines = 4
        }
        val fileName = field("نام فایل (مثلاً my_file)")
        val formats = arrayOf("TXT", "MD", "JSON", "HTML", "CSS", "JS", "XML", "CSV", "Kotlin", "Java", "Python", "YAML", "SQL", "SVG", "RTF")
        val format = Spinner(this).apply {
            adapter = ArrayAdapter(this@MainActivity, android.R.layout.simple_spinner_dropdown_item, formats)
        }
        val purpose = field("مشخصات، محتوا و کار فایل را دقیق توضیح دهید...", false)
        val output = TextView(this).apply {
            text = "خروجی ساخته‌شده در این قسمت نمایش داده می‌شود."
            textSize = 12f
            setTextColor(Color.DKGRAY)
            setTextIsSelectable(true)
            setPadding(dp(8), dp(10), dp(8), dp(10))
            setBackgroundColor(Color.rgb(245, 247, 250))
        }
        val status = TextView(this).apply { text = "ساخت فایل با Workers AI انجام می‌شود و به سهمیه رایگان Cloudflare وابسته است."; textSize = 11f; setTextColor(Color.GRAY) }
        root.addView(TextView(this).apply { text = "File name"; textSize = 12f })
        root.addView(fileName, LinearLayout.LayoutParams(-1, dp(48)))
        root.addView(TextView(this).apply { text = "File format"; textSize = 12f })
        root.addView(format, LinearLayout.LayoutParams(-1, dp(48)))
        root.addView(TextView(this).apply { text = "File purpose and specifications"; textSize = 12f })
        root.addView(purpose, LinearLayout.LayoutParams(-1, dp(112)))
        root.addView(status)
        root.addView(TextView(this).apply { text = "Generated file content / لینک دریافت"; textSize = 12f; setPadding(0, dp(8), 0, dp(4)) })
        val outputScroll = ScrollView(this).apply { addView(output) }
        root.addView(outputScroll, LinearLayout.LayoutParams(-1, dp(145)))
        val downloadLink = TextView(this).apply {
            text = "⬇ Download / ذخیره فایل در دستگاه"
            textSize = 14f
            setTextColor(Color.rgb(20, 95, 170))
            setPadding(dp(6), dp(8), dp(6), dp(8))
            visibility = View.GONE
            paint.isUnderlineText = true
        }
        root.addView(downloadLink)

        fun launchFileSave() {
            val content = pendingFileCreatorContent
            if (content.isNullOrBlank()) {
                toast("ابتدا فایل را با Create File بسازید")
                return
            }
            val ext = pendingFileCreatorName.substringAfterLast('.', "txt").lowercase(java.util.Locale.ROOT)
            val mime = when (ext) {
                "html", "htm" -> "text/html"; "json" -> "application/json"; "xml" -> "application/xml"
                "csv" -> "text/csv"; "css" -> "text/css"; "js" -> "text/javascript"; "svg" -> "image/svg+xml"
                "md" -> "text/markdown"; "yaml", "yml" -> "text/yaml"; "rtf" -> "application/rtf"
                else -> "text/plain"
            }
            val intent = Intent(Intent.ACTION_CREATE_DOCUMENT).apply {
                addCategory(Intent.CATEGORY_OPENABLE); type = mime
                putExtra(Intent.EXTRA_TITLE, pendingFileCreatorName)
            }
            try { startActivityForResult(intent, fileCreatorSaveRequest) }
            catch (e: Exception) { toast("بازکردن محل ذخیره ممکن نشد: ${e.message}") }
        }
        downloadLink.setOnClickListener { launchFileSave() }

        val dialog = AlertDialog.Builder(this).setTitle("Cloudflare | File Creator")
            .setView(ScrollView(this).apply { addView(root) })
            .setNegativeButton("بستن", null).create()
        val actions = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; setPadding(dp(12), dp(4), dp(12), dp(8)) }
        lateinit var generate: Button
        generate = button("Create File", 13f, Color.rgb(255, 220, 120)) {
            val rawName = fileName.text.toString().trim()
            val description = purpose.text.toString().trim()
            if (rawName.isBlank() || description.isBlank()) {
                toast("نام فایل و مشخصات آن را وارد کنید")
                return@button
            }
            if (prefs.getString("ai_worker_url", "").isNullOrBlank() || aiAccessTokenForSession.isNullOrBlank()) {
                status.text = "ابتدا اتصال Cloudflare را از بخش Settings برقرار کنید."
                toast("ابتدا اتصال Cloudflare را تنظیم کنید")
                return@button
            }
            val ext = formats[format.selectedItemPosition].lowercase(java.util.Locale.ROOT)
            val safeBase = rawName.substringAfterLast('/').substringBeforeLast('.', rawName).replace(Regex("[^A-Za-z0-9_.-]"), "_").ifBlank { "created_file" }
            val finalName = if (rawName.substringAfterLast('.', "").equals(ext, true)) rawName else "$safeBase.$ext"
            status.text = "در حال ساخت فایل با Cloudflare Workers AI..."
            generate.isEnabled = false
            val prompt = "Create the complete contents of a file. Return ONLY the file contents, without Markdown fences, explanations, or commentary. File name: $finalName. Required format: $ext. Purpose and exact specifications: $description. Ensure the result is valid for the requested format. Do not claim to create binary data; if this format requires a binary container, return a clear text-based alternative only when valid."
            val payload = org.json.JSONObject().put("message", prompt)
            performCloudflareRequest("/v1/assistant", "POST", payload) { code, result ->
                generate.isEnabled = true
                val content = if (code in 200..299 && result.optBoolean("ok", false)) result.optString("answer", "") else ""
                if (content.isBlank()) {
                    status.text = "ساخت فایل انجام نشد: ${result.optString("error", "خطای ارتباط یا سهمیه رایگان")}" 
                    output.text = status.text
                } else {
                    val cleaned = content.trim().removePrefix("```$ext").removePrefix("```").removeSuffix("```").trimEnd()
                    pendingFileCreatorContent = cleaned
                    pendingFileCreatorName = finalName
                    output.text = cleaned
                    downloadLink.text = "⬇ Download $finalName | ذخیره در حافظه دستگاه"
                    downloadLink.visibility = View.VISIBLE
                    status.text = "فایل آماده است: $finalName — لینک ذخیره در همین کادر فعال شد."
                    updateProjectReport("File Creator: محتوای فایل $finalName ساخته شد؛ آماده ذخیره در دستگاه")
                }
            }
        }
        val save = button("Save to Device", 13f, Color.rgb(185, 225, 190)) { launchFileSave() }
        actions.addView(generate, LinearLayout.LayoutParams(0, dp(46), 1f))
        actions.addView(save, LinearLayout.LayoutParams(0, dp(46), 1f))
        root.addView(actions)
        dialog.show()
    }

    /** A local, SAF-based editor for text files. It never requests broad storage access. */
    private fun showTextEditorLauncher() {
        AlertDialog.Builder(this).setTitle("Text Editor")
            .setItems(arrayOf("Open Text File | بازکردن فایل", "New Text File | ساخت فایل جدید")) { _, which ->
                if (which == 0) {
                    val intent = Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
                        addCategory(Intent.CATEGORY_OPENABLE)
                        type = "*/*"
                    }
                    try { startActivityForResult(intent, textEditorOpenRequest) }
                    catch (e: Exception) { toast("بازکردن انتخاب‌گر فایل ممکن نشد: ${e.message}") }
                } else showGeneralTextEditor("document.txt", "")
            }.setNegativeButton("بستن", null).show()
    }

    private fun showGeneralTextEditor(fileName: String, source: String) {
        val extension = fileName.substringAfterLast('.', "txt").lowercase(java.util.Locale.ROOT)
        val mode = when (extension) {
            "json" -> "JSON"
            "xml" -> "XML"
            "html", "htm" -> "HTML"
            "css" -> "CSS"
            "js", "mjs", "cjs" -> "JavaScript"
            "kt", "kts" -> "Kotlin"
            "java" -> "Java"
            "py" -> "Python"
            "md", "markdown" -> "Markdown"
            "yml", "yaml" -> "YAML"
            "sh", "bat" -> "Shell / Batch"
            "gradle" -> "Gradle"
            "txt", "log", "csv", "ini", "properties", "toml" -> extension.uppercase(java.util.Locale.ROOT)
            else -> "متن عمومی (${extension.uppercase(java.util.Locale.ROOT)})"
        }
        val editor = EditText(this).apply {
            setText(source)
            textSize = 13f
            typeface = android.graphics.Typeface.MONOSPACE
            gravity = Gravity.TOP or Gravity.START
            minLines = 18
            setHorizontallyScrolling(true)
            isVerticalScrollBarEnabled = true
            setPadding(dp(10), dp(8), dp(10), dp(8))
            setTextColor(Color.rgb(35, 45, 55))
            setBackgroundColor(Color.rgb(248, 249, 250))
        }
        val info = TextView(this).apply {
            text = "File: $fileName   |   Editor mode: $mode\nUTF-8 text editing · Local device storage"
            textSize = 11f
            setTextColor(Color.DKGRAY)
            setPadding(dp(6), dp(6), dp(6), dp(8))
        }
        val scroll = ScrollView(this).apply { isFillViewport = true; addView(editor) }
        val panel = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(8), dp(4), dp(8), dp(4))
            addView(info)
            addView(scroll, LinearLayout.LayoutParams(-1, dp(390)))
        }
        val dialog = AlertDialog.Builder(this).setTitle("Text Editor | $mode")
            .setView(panel).setNeutralButton("Open", null)
            .setNegativeButton("Save", null).setPositiveButton("Close", null).create()
        dialog.setOnShowListener {
            dialog.getButton(AlertDialog.BUTTON_NEUTRAL).setOnClickListener {
                pendingTextEditorContent = null
                val intent = Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
                    addCategory(Intent.CATEGORY_OPENABLE); type = "*/*"
                }
                try { startActivityForResult(intent, textEditorOpenRequest); dialog.dismiss() }
                catch (e: Exception) { info.text = "خطا در بازکردن فایل: ${e.message}" }
            }
            dialog.getButton(AlertDialog.BUTTON_NEGATIVE).setOnClickListener {
                val content = editor.text.toString()
                if (content.length > 10_000_000) {
                    info.text = "فایل بیش از ۱۰ مگابایت متن دارد؛ ذخیره متوقف شد."
                    return@setOnClickListener
                }
                pendingTextEditorContent = content
                pendingTextEditorName = fileName.ifBlank { "document.txt" }
                val mime = when (extension) {
                    "json" -> "application/json"
                    "xml" -> "application/xml"
                    "html", "htm" -> "text/html"
                    "js", "mjs", "cjs" -> "text/javascript"
                    "css" -> "text/css"
                    else -> "text/plain"
                }
                val intent = Intent(Intent.ACTION_CREATE_DOCUMENT).apply {
                    addCategory(Intent.CATEGORY_OPENABLE); type = mime
                    putExtra(Intent.EXTRA_TITLE, pendingTextEditorName)
                }
                try { startActivityForResult(intent, textEditorSaveRequest) }
                catch (e: Exception) { pendingTextEditorContent = null; info.text = "انتخاب محل ذخیره ممکن نشد: ${e.message}" }
            }
            dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener { dialog.dismiss() }
        }
        dialog.show()
    }

    private fun readTextDocument(uri: Uri) {
        try {
            val name = queryDisplayName(uri) ?: "document.txt"
            val bytes = contentResolver.openInputStream(uri)?.use { it.readBytes() }
                ?: throw IllegalStateException("فایل قابل خواندن نیست")
            if (bytes.size > 10_000_000) throw IllegalArgumentException("فایل بیش از ۱۰ مگابایت است")
            if (bytes.any { it == 0.toByte() }) throw IllegalArgumentException("این فایل باینری است؛ Text Editor فقط فایل‌های متنی را باز می‌کند")
            val content = String(bytes, Charsets.UTF_8)
            showGeneralTextEditor(name, content)
            updateProjectReport("فایل متنی $name برای ویرایش باز شد")
        } catch (e: Exception) { toast("بازکردن فایل متنی ناموفق بود: ${e.message}") }
    }

    private fun queryDisplayName(uri: Uri): String? {
        return try {
            contentResolver.query(uri, arrayOf(android.provider.OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
                if (c.moveToFirst()) c.getString(0) else null
            }
        } catch (_: Exception) { null }
    }


    // Google Drive Sender: Android system picker + Google consent + Drive REST API.
    private fun showSenderHub() {
        AlertDialog.Builder(this).setTitle("Sender | Google Drive")
            .setMessage("فایل‌ها یا یک پوشه را از حافظه دستگاه انتخاب کنید. سپس صفحه رسمی Google برای اجازه دسترسی به Drive نمایش داده می‌شود.")
            .setItems(arrayOf("Select multiple files | انتخاب چند فایل", "Select folder | انتخاب پوشه")) { _, which ->
                if (which == 0) {
                    val intent = Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
                        addCategory(Intent.CATEGORY_OPENABLE); type = "*/*"
                        putExtra(Intent.EXTRA_ALLOW_MULTIPLE, true)
                    }
                    try { startActivityForResult(intent, senderFilesRequest) }
                    catch (e: Exception) { toast("انتخاب فایل ممکن نشد: ${e.message}") }
                } else {
                    try { startActivityForResult(Intent(Intent.ACTION_OPEN_DOCUMENT_TREE), senderFolderRequest) }
                    catch (e: Exception) { toast("انتخاب پوشه ممکن نشد: ${e.message}") }
                }
            }.setNegativeButton("Close", null).show()
    }

    private fun requestSenderAuthorization() {
        val request = AuthorizationRequest.builder()
            .setRequestedScopes(listOf(Scope("https://www.googleapis.com/auth/drive.file")))
            .build()
        Identity.getAuthorizationClient(this).authorize(request)
            .addOnSuccessListener { result ->
                if (result.hasResolution()) {
                    try { startIntentSenderForResult(result.pendingIntent!!.intentSender, senderAuthorizationRequest, null, 0, 0, 0) }
                    catch (e: Exception) { toast("نمایش صفحه اجازه Google ممکن نشد: ${e.message}") }
                } else {
                    senderAccessToken = result.accessToken
                    startSenderUpload()
                }
            }
            .addOnFailureListener { e -> toast("دریافت اجازه Google ناموفق بود: ${e.message}") }
    }

    private fun startSenderUpload() {
        val token = senderAccessToken ?: run { toast("اجازه Google دریافت نشده است"); return }
        val tree = senderPendingTree
        val uris = senderPendingUris.toList()
        senderPendingTree = null
        senderPendingUris.clear()
        senderUploadDone = 0; senderUploadFailed = 0
        val progress = ProgressBar(this).apply { isIndeterminate = true }
        val status = TextView(this).apply { text = "در حال آماده‌سازی ارسال…"; setPadding(dp(8), dp(8), dp(8), dp(8)) }
        val box = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; addView(progress); addView(status) }
        val dlg = AlertDialog.Builder(this).setTitle("Sender | Upload").setView(box).setCancelable(false).setNegativeButton("بستن", null).create()
        dlg.show()
        senderExecutor.execute {
            try {
                if (tree != null) {
                    val rootName = queryDisplayName(tree) ?: "Uploaded folder"
                    val driveFolder = createDriveFolder(token, rootName, "root")
                    uploadTreeContents(tree, driveFolder, token) { done, total, name ->
                        runOnUiThread { status.text = "ارسال: $done\n$name" }
                    }
                } else {
                    val pool = Executors.newFixedThreadPool(3)
                    val tasks = ArrayList<java.util.concurrent.Future<*>>()
                    for (uri in uris) {
                        tasks.add(pool.submit(Runnable {
                            try {
                                val name = queryDisplayName(uri) ?: "upload_${System.currentTimeMillis()}"
                                uploadDriveFile(token, uri, name, queryMimeType(uri), "root")
                                synchronized(this) { senderUploadDone++ }
                                runOnUiThread { status.text = "ارسال: $senderUploadDone / ${uris.size}\n$name" }
                            } catch (e: Exception) {
                                synchronized(this) { senderUploadFailed++ }
                                runOnUiThread { status.text = "خطا: ${e.message}\nموفق: $senderUploadDone از ${uris.size}" }
                            }
                        }))
                    }
                    for (task in tasks) task.get()
                    pool.shutdown()
                }
                runOnUiThread {
                    progress.visibility = View.GONE
                    status.text = "ارسال به پایان رسید. موفق: $senderUploadDone  | ناموفق: $senderUploadFailed"
                    dlg.setCancelable(true); updateProjectReport("Sender: عملیات ارسال به Google Drive پایان یافت")
                }
            } catch (e: Exception) {
                runOnUiThread { progress.visibility = View.GONE; status.text = "ارسال ناموفق: ${e.message}"; dlg.setCancelable(true) }
            }
        }
    }

    private fun queryMimeType(uri: Uri): String = contentResolver.getType(uri) ?: "application/octet-stream"

    private fun createDriveFolder(token: String, name: String, parentId: String): String {
        val metadata = org.json.JSONObject().put("name", name).put("mimeType", "application/vnd.google-apps.folder")
            .put("parents", org.json.JSONArray().put(parentId))
        val conn = URL("https://www.googleapis.com/drive/v3/files?fields=id,name").openConnection() as HttpURLConnection
        conn.requestMethod = "POST"; conn.setRequestProperty("Authorization", "Bearer $token")
        conn.setRequestProperty("Content-Type", "application/json; charset=UTF-8"); conn.doOutput = true
        conn.outputStream.use { it.write(metadata.toString().toByteArray(Charsets.UTF_8)) }
        val code = conn.responseCode
        val body = (if (code in 200..299) conn.inputStream else conn.errorStream)?.bufferedReader()?.use { it.readText() } ?: ""
        conn.disconnect()
        if (code !in 200..299) throw IllegalStateException("Google Drive folder API $code: $body")
        return org.json.JSONObject(body).getString("id")
    }

    private fun uploadDriveFile(token: String, uri: Uri, name: String, mime: String, parentId: String) {
        val size = contentResolver.openAssetFileDescriptor(uri, "r")?.use { it.length } ?: -1L
        val metadata = org.json.JSONObject().put("name", name).put("mimeType", mime).put("parents", org.json.JSONArray().put(parentId))
        val init = URL("https://www.googleapis.com/upload/drive/v3/files?uploadType=resumable&fields=id,name").openConnection() as HttpURLConnection
        init.requestMethod = "POST"; init.setRequestProperty("Authorization", "Bearer $token")
        init.setRequestProperty("Content-Type", "application/json; charset=UTF-8"); init.setRequestProperty("X-Upload-Content-Type", mime)
        if (size >= 0) init.setRequestProperty("X-Upload-Content-Length", size.toString())
        init.doOutput = true; init.outputStream.use { it.write(metadata.toString().toByteArray(Charsets.UTF_8)) }
        val code = init.responseCode; val session = init.getHeaderField("Location")
        val error = if (code !in 200..299) init.errorStream?.bufferedReader()?.use { it.readText() } else null
        init.disconnect()
        if (code !in 200..299 || session.isNullOrBlank()) throw IllegalStateException("شروع آپلود ناموفق ($code): $error")
        val upload = URL(session).openConnection() as HttpURLConnection
        upload.requestMethod = "PUT"; upload.setRequestProperty("Authorization", "Bearer $token")
        upload.setRequestProperty("Content-Type", mime); upload.connectTimeout = 30000; upload.readTimeout = 180000; upload.doOutput = true
        if (size >= 0) upload.setFixedLengthStreamingMode(size)
        else upload.setChunkedStreamingMode(256 * 1024)
        contentResolver.openInputStream(uri)?.use { input ->
            upload.outputStream.use { output ->
                val buffer = ByteArray(256 * 1024)
                while (true) { val n = input.read(buffer); if (n < 0) break; output.write(buffer, 0, n) }
                output.flush()
            }
        } ?: throw IllegalStateException("خواندن فایل ممکن نیست: $name")
        val resultCode = upload.responseCode
        val body = (if (resultCode in 200..299) upload.inputStream else upload.errorStream)?.bufferedReader()?.use { it.readText() } ?: ""
        upload.disconnect()
        if (resultCode !in 200..299) throw IllegalStateException("آپلود $name ناموفق ($resultCode): $body")
    }

    private fun uploadTreeContents(treeUri: Uri, driveParentId: String, token: String, report: (Int, Int, String) -> Unit) {
        val items = mutableListOf<Triple<Uri, String, String>>()
        itemParentIds.clear()
        val rootId = DocumentsContract.getTreeDocumentId(treeUri)
        collectTreeFiles(treeUri, rootId, driveParentId, token, items)
        val pool = Executors.newFixedThreadPool(3)
        val tasks = ArrayList<java.util.concurrent.Future<*>>()
        for (item in items) {
            tasks.add(pool.submit(Runnable {
                try {
                    uploadDriveFile(token, item.first, item.second, item.third, itemParentIds[item.first] ?: driveParentId)
                    synchronized(this) { senderUploadDone++ }
                    report(senderUploadDone, items.size, item.second)
                } catch (e: Exception) {
                    synchronized(this) { senderUploadFailed++ }
                    report(senderUploadDone, items.size, "خطا در ${item.second}: ${e.message}")
                }
            }))
        }
        for (task in tasks) task.get()
        pool.shutdown()
    }

    private val itemParentIds = java.util.concurrent.ConcurrentHashMap<Uri, String>()

    private fun collectTreeFiles(treeUri: Uri, documentId: String, driveParentId: String, token: String,
                                 output: MutableList<Triple<Uri, String, String>>) {
        val childrenUri = DocumentsContract.buildChildDocumentsUriUsingTree(treeUri, documentId)
        val projection = arrayOf(DocumentsContract.Document.COLUMN_DOCUMENT_ID,
            DocumentsContract.Document.COLUMN_DISPLAY_NAME, DocumentsContract.Document.COLUMN_MIME_TYPE)
        val cursor = contentResolver.query(childrenUri, projection, null, null, null) ?: return
        cursor.use {
            while (it.moveToNext()) {
                val childId = it.getString(0)
                val name = it.getString(1) ?: "item"
                val mime = it.getString(2) ?: "application/octet-stream"
                if (mime == DocumentsContract.Document.MIME_TYPE_DIR) {
                    val folderId = createDriveFolder(token, name, driveParentId)
                    collectTreeFiles(treeUri, childId, folderId, token, output)
                } else {
                    val childUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, childId)
                    itemParentIds[childUri] = driveParentId
                    output.add(Triple(childUri, name, mime))
                }
            }
        }
    }

    private fun showCloudflareIndexManager() {
        performCloudflareRequest("/v1/cloudflare/workers") { code, result ->
            if (code !in 200..299 || !result.optBoolean("ok")) {
                showIndexResult(false, "فهرست Workerها دریافت نشد: ${result.optString("error", "HTTP $code")}")
                return@performCloudflareRequest
            }
            val workers = result.optJSONArray("workers") ?: org.json.JSONArray()
            if (workers.length() == 0) {
                showIndexResult(false, "هیچ Workerای در حساب پیدا نشد.")
                return@performCloudflareRequest
            }
            val names = Array(workers.length()) { i -> workers.optJSONObject(i)?.optString("id", "") ?: "" }
            AlertDialog.Builder(this).setTitle("انتخاب Worker برای Index")
                .setItems(names) { _, which -> showCloudflareIndexActions(names[which]) }
                .setNegativeButton("بستن", null).show()
        }
    }

    private fun showCloudflareIndexActions(script: String) {
        AlertDialog.Builder(this).setTitle("$script | Index")
            .setItems(arrayOf(
                "Last Index | دانلود آخرین کد کامل",
                "Replace Index | انتخاب فایل و Deploy خودکار",
                "Index Editor | ویرایش، کپی، Save و Deploy"
            )) { _, which ->
                when (which) {
                    0 -> downloadLatestCloudflareIndex(script)
                    1 -> chooseCloudflareIndexFile(script)
                    2 -> loadCloudflareIndexEditor(script)
                }
            }.setNegativeButton("بازگشت", null).show()
    }

    private fun downloadLatestCloudflareIndex(script: String) {
        updateProjectReport("در حال دریافت آخرین Index از Cloudflare برای $script")
        performCloudflareRequest("/v1/cloudflare/index?script=${Uri.encode(script)}") { code, result ->
            if (code !in 200..299 || !result.optBoolean("ok")) {
                showIndexResult(false, "دانلود Index ناموفق بود: ${result.optString("error", "HTTP $code")}")
                return@performCloudflareRequest
            }
            val source = result.optString("source", "")
            if (source.isBlank()) {
                showIndexResult(false, "Cloudflare فایل خالی برگرداند؛ چیزی ذخیره نشد.")
                return@performCloudflareRequest
            }
            pendingCloudflareIndexScript = script
            pendingCloudflareIndexSource = source
            val intent = Intent(Intent.ACTION_CREATE_DOCUMENT).apply {
                addCategory(Intent.CATEGORY_OPENABLE)
                type = "text/javascript"
                putExtra(Intent.EXTRA_TITLE, "${script}-index.js")
            }
            try { startActivityForResult(intent, cloudflareIndexSaveRequest) }
            catch (e: Exception) { pendingCloudflareIndexSource = null; showIndexResult(false, "بازکردن محل ذخیره ناموفق بود: ${e.message}") }
        }
    }

    /** Fetch the current complete Worker source and open the built-in editor. */
    private fun loadCloudflareIndexEditor(script: String) {
        updateProjectReport("در حال دریافت Index برای ویرایش: $script")
        performCloudflareRequest("/v1/cloudflare/index?script=${Uri.encode(script)}") { code, result ->
            if (code !in 200..299 || !result.optBoolean("ok")) {
                showIndexResult(false, "بازکردن Index Editor ناموفق بود: ${result.optString("error", "HTTP $code")}")
                updateProjectReport("شکست بازکردن Index Editor برای $script")
                return@performCloudflareRequest
            }
            val remoteSource = result.optString("source", "")
            if (remoteSource.isBlank()) {
                showIndexResult(false, "Cloudflare کد خالی برگرداند؛ ویرایشگر باز نشد.")
                return@performCloudflareRequest
            }
            val savedDraft = prefs.getString("cloudflare_index_draft_$script", null)
            showCloudflareIndexEditor(script, savedDraft ?: remoteSource, remoteSource)
        }
    }

    private fun showCloudflareIndexEditor(script: String, initialSource: String, remoteSource: String) {
        val editor = EditText(this).apply {
            setText(initialSource)
            textSize = 12f
            typeface = android.graphics.Typeface.MONOSPACE
            gravity = Gravity.TOP or Gravity.START
            minLines = 16
            maxLines = 30
            setHorizontallyScrolling(true)
            isVerticalScrollBarEnabled = true
            setPadding(dp(10), dp(8), dp(10), dp(8))
            setBackgroundColor(Color.rgb(248, 248, 248))
        }
        val status = TextView(this).apply {
            text = if (initialSource == remoteSource) "نسخه دریافت‌شده از Cloudflare" else "پیش‌نویس ذخیره‌شده محلی؛ هنوز Deploy نشده است"
            textSize = 12f
            setTextColor(Color.DKGRAY)
            setPadding(dp(4), dp(6), dp(4), dp(6))
        }
        val content = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(8), dp(4), dp(8), dp(4))
            addView(status)
            addView(editor, LinearLayout.LayoutParams(-1, dp(360)))
        }
        val dialog = AlertDialog.Builder(this)
            .setTitle("Index Editor | $script")
            .setView(content)
            .setNeutralButton("Copy", null)
            .setNegativeButton("Save", null)
            .setPositiveButton("Deploy", null)
            .create()
        dialog.setOnShowListener {
            dialog.getButton(AlertDialog.BUTTON_NEUTRAL).setOnClickListener {
                val clipboard = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                clipboard.setPrimaryClip(ClipData.newPlainText("$script index.js", editor.text.toString()))
                status.text = "متن کامل در حافظه موقت کپی شد."
            }
            dialog.getButton(AlertDialog.BUTTON_NEGATIVE).setOnClickListener {
                val source = editor.text.toString()
                if (source.isBlank() || source.length > 5_000_000) {
                    status.text = "ذخیره نشد: متن خالی است یا بیش از ۵ مگابایت است."
                    return@setOnClickListener
                }
                prefs.edit().putString("cloudflare_index_draft_$script", source).apply()
                status.text = "Save موفق: پیش‌نویس روی دستگاه ذخیره شد. برای انتشار، Deploy را بزنید."
                updateProjectReport("پیش‌نویس Index برای $script ذخیره شد؛ هنوز Deploy نشده است")
            }
            dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener {
                val source = editor.text.toString()
                if (source.isBlank() || source.length > 5_000_000) {
                    status.text = "Deploy انجام نشد: متن خالی است یا بیش از ۵ مگابایت است."
                    return@setOnClickListener
                }
                AlertDialog.Builder(this)
                    .setTitle("تأیید Deploy")
                    .setMessage("نسخه ویرایش‌شده برای Worker «$script» ارسال و منتشر شود؟ تنظیمات و Bindingهای Worker حفظ می‌شوند.")
                    .setNegativeButton("انصراف", null)
                    .setPositiveButton("Deploy") { _, _ ->
                        prefs.edit().putString("cloudflare_index_draft_$script", source).apply()
                        status.text = "در حال ارسال و Deploy…"
                        updateProjectReport("در حال Deploy نسخه ویرایش‌شده Index برای $script")
                        val payload = org.json.JSONObject().put("script", script).put("filename", "index.js").put("source", source)
                        performCloudflareRequest("/v1/cloudflare/index", "POST", payload) { deployCode, deployResult ->
                            if (deployCode in 200..299 && deployResult.optBoolean("ok")) {
                                status.text = "Deploy موفق شد؛ نسخه جدید روی Cloudflare منتشر شد."
                                prefs.edit().remove("cloudflare_index_draft_$script").apply()
                                showIndexResult(true, "Index ویرایش‌شده با موفقیت Save و Deploy شد.\nWorker: $script")
                                updateProjectReport("موفقیت: Index ویرایش‌شده $script منتشر شد")
                                dialog.dismiss()
                            } else {
                                val reason = deployResult.optString("error", "Cloudflare HTTP $deployCode")
                                status.text = "Deploy ناموفق: $reason"
                                showIndexResult(false, "Deploy ناموفق بود.\nدلیل: $reason\nکد HTTP: $deployCode\nپیش‌نویس روی دستگاه حفظ شد.")
                                updateProjectReport("شکست Deploy ویرایش Index برای $script: $reason")
                            }
                        }
                    }.show()
            }
        }
        dialog.show()
    }

    private fun chooseCloudflareIndexFile(script: String) {
        pendingCloudflareIndexScript = script
        val intent = Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
            addCategory(Intent.CATEGORY_OPENABLE)
            type = "*/*"
            putExtra(Intent.EXTRA_MIME_TYPES, arrayOf("text/javascript", "application/javascript", "text/plain", "application/octet-stream"))
        }
        try { startActivityForResult(intent, cloudflareIndexOpenRequest) }
        catch (e: Exception) { showIndexResult(false, "بازکردن انتخاب‌گر فایل ممکن نشد: ${e.message}") }
    }

    private fun deploySelectedCloudflareIndex(uri: Uri) {
        val script = pendingCloudflareIndexScript
        updateProjectReport("در حال خواندن فایل انتخاب‌شده برای $script")
        aiExecutor.execute {
            val source = try { contentResolver.openInputStream(uri)?.bufferedReader(Charsets.UTF_8)?.use { it.readText() } ?: throw Exception("خواندن فایل ممکن نشد") }
            catch (e: Exception) { runOnUiThread { showIndexResult(false, "خواندن فایل شکست خورد: ${e.message}") }; return@execute }
            if (source.isBlank() || source.length > 5_000_000) {
                runOnUiThread { showIndexResult(false, "فایل خالی است یا از حد مجاز ۵ مگابایت بزرگ‌تر است.") }
                return@execute
            }
            val payload = org.json.JSONObject().put("script", script).put("filename", "index.js").put("source", source)
            runOnUiThread {
                AlertDialog.Builder(this).setTitle("تأیید Deploy")
                    .setMessage("فایل انتخاب‌شده برای Worker «$script» ارسال و منتشر شود؟ تنظیمات و Bindingهای Worker حفظ می‌شوند.")
                    .setPositiveButton("Deploy") { _, _ ->
                        updateProjectReport("در حال ارسال Index و انتشار نسخه جدید $script")
                        performCloudflareRequest("/v1/cloudflare/index", "POST", payload) { code, result ->
                            if (code in 200..299 && result.optBoolean("ok")) {
                                showIndexResult(true, "Index با موفقیت جایگزین و نسخه جدید Worker منتشر شد.\nWorker: $script")
                                updateProjectReport("موفقیت: Index مربوط به $script جایگزین و Deploy شد")
                            } else {
                                val reason = result.optString("error", "Cloudflare HTTP $code")
                                showIndexResult(false, "جایگزینی یا Deploy ناموفق بود.\nدلیل: $reason\nکد HTTP: $code")
                                updateProjectReport("شکست Deploy برای $script: $reason")
                            }
                        }
                    }.setNegativeButton("انصراف", null).show()
            }
        }
    }

    private fun showIndexResult(success: Boolean, message: String) {
        val dot = TextView(this).apply {
            text = "●"
            textSize = 25f
            setTextColor(if (success) Color.rgb(0, 170, 70) else Color.RED)
            startAnimation(android.view.animation.AlphaAnimation(0.2f, 1f).apply { duration = 650; repeatMode = android.view.animation.Animation.REVERSE; repeatCount = android.view.animation.Animation.INFINITE })
        }
        val detail = TextView(this).apply { text = message; textSize = 14f; setTextColor(Color.DKGRAY); setPadding(dp(12), dp(8), dp(12), dp(8)) }
        val box = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL; setPadding(dp(12), dp(8), dp(12), dp(8)); addView(dot); addView(detail, LinearLayout.LayoutParams(0, -2, 1f)) }
        AlertDialog.Builder(this).setTitle(if (success) "گزارش موفقیت" else "گزارش شکست")
            .setView(box).setPositiveButton("باشه", null).show()
    }

    /** Build a small, self-contained HTML tool with Workers AI and run it inside InWorking. */
    private fun showBuildIt() {
        val request = EditText(this).apply {
            hint = "مثلاً: یک ماشین‌حساب ساده با جمع، تفریق، ضرب و تقسیم بساز"
            minLines = 3
            maxLines = 5
            gravity = Gravity.TOP or Gravity.START
            textSize = 16f
            setPadding(dp(12), dp(10), dp(12), dp(10))
        }
        val help = TextView(this).apply {
            text = "نام ابزار یا توضیح کار آن را بنویسید. ابزار ساخته‌شده در کادر قابل استفاده باز می‌شود. نمونه: ماشین‌حساب، مبدل واحد، تایمر، دفتر یادداشت."
            textSize = 13f
            setTextColor(Color.DKGRAY)
            setPadding(0, dp(8), 0, dp(8))
        }
        val layout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16), dp(8), dp(16), dp(8))
            addView(help)
            addView(request, LinearLayout.LayoutParams(-1, dp(116)))
        }
        AlertDialog.Builder(this).setTitle("Build It | ساخت ابزار")
            .setView(layout)
            .setPositiveButton("Build It", null)
            .setNegativeButton("بستن", null)
            .create().also { dialog ->
                dialog.setOnShowListener {
                    dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener {
                        val userRequest = request.text.toString().trim()
                        if (userRequest.isBlank()) {
                            request.error = "نام ابزار یا درخواست ساخت را بنویسید"
                            return@setOnClickListener
                        }
                        dialog.dismiss()
                        generateAndShowTool(userRequest)
                    }
                }
            }.show()
    }

    private fun generateAndShowTool(userRequest: String) {
        val base = prefs.getString("ai_worker_url", "").orEmpty().trimEnd('/')
        val token = aiAccessTokenForSession
        if (base.isBlank() || token.isNullOrBlank()) {
            AlertDialog.Builder(this).setTitle("اتصال لازم است")
                .setMessage("ابتدا در Setup اتصال Cloudflare و APP_ACCESS_TOKEN را تنظیم و آزمایش کنید.")
                .setPositiveButton("تنظیم اتصال") { _, _ -> configureAiBridge() }
                .setNegativeButton("بستن", null).show()
            return
        }
        if (aiRequestRunning) {
            toast("درخواست هوش مصنوعی دیگری در حال اجراست؛ کمی صبر کنید")
            return
        }
        val progressDialog = AlertDialog.Builder(this).setTitle("Build It")
            .setMessage("در حال ساخت ابزار «$userRequest» با Workers AI رایگان…")
            .setCancelable(false).create()
        progressDialog.show()
        aiRequestRunning = true
        updateProjectReport("Build It: ساخت ابزار «$userRequest» آغاز شد")
        val prompt = """
            Create a complete, polished, usable mini-tool as ONE self-contained HTML document.
            User's requested tool: $userRequest
            Requirements:
            - Return ONLY raw HTML starting with <!doctype html> or <html>. No markdown fences, no explanation.
            - All CSS and JavaScript must be inline. Do not use external libraries, fonts, images, APIs, CDNs, or network calls.
            - Must work offline inside Android WebView, be responsive for a phone screen, and use Persian UI labels unless the requested tool clearly needs another language.
            - Implement the actual requested functionality, not a mockup. Include clear input labels, usable controls, validation, and helpful result messages.
            - Use accessible large touch targets, readable contrast, and a simple attractive layout.
            - Do not include dangerous, illegal, deceptive, financial-trading, credential-stealing, or device-control functionality.
            - Keep the code reasonably compact and ensure all tags and scripts are complete.
        """.trimIndent()
        aiExecutor.execute {
            var connection: HttpURLConnection? = null
            var html = ""
            var error = ""
            try {
                val payload = org.json.JSONObject().put("message", prompt)
                connection = (URL("$base/v1/assistant").openConnection() as HttpURLConnection).apply {
                    requestMethod = "POST"
                    connectTimeout = 20000
                    readTimeout = 120000
                    doOutput = true
                    setRequestProperty("Authorization", "Bearer $token")
                    setRequestProperty("Content-Type", "application/json; charset=utf-8")
                    setRequestProperty("Accept", "application/json")
                }
                connection.outputStream.use { it.write(payload.toString().toByteArray(Charsets.UTF_8)) }
                val code = connection.responseCode
                val body = (if (code in 200..299) connection.inputStream else connection.errorStream)
                    ?.bufferedReader()?.use { it.readText() }.orEmpty()
                val result = org.json.JSONObject(body)
                if (code !in 200..299 || !result.optBoolean("ok", false)) {
                    error = result.optString("error", "ساخت ابزار ناموفق بود (HTTP $code)")
                } else {
                    val answer = result.optString("answer", "")
                    val cleaned = answer.replace(Regex("^```(?:html)?\\s*", RegexOption.IGNORE_CASE), "")
                        .replace(Regex("\\s*```\\s*$"), "").trim()
                    val start = cleaned.indexOf("<html", ignoreCase = true).let { a ->
                        val d = cleaned.indexOf("<!doctype", ignoreCase = true)
                        if (d >= 0 && (a < 0 || d < a)) d else a
                    }
                    if (start < 0) error = "هوش مصنوعی کد HTML قابل اجرا برنگرداند. دوباره با توضیح ساده‌تر تلاش کنید."
                    else html = cleaned.substring(start)
                }
            } catch (e: Exception) {
                error = e.message ?: "خطای ارتباط با Cloudflare"
            } finally {
                connection?.disconnect()
                aiRequestRunning = false
            }
            runOnUiThread {
                progressDialog.dismiss()
                if (error.isNotBlank()) {
                    updateProjectReport("Build It ناموفق بود: $error")
                    AlertDialog.Builder(this).setTitle("ساخت ابزار ناموفق بود").setMessage(error)
                        .setPositiveButton("تلاش دوباره") { _, _ -> showBuildIt() }
                        .setNegativeButton("بستن", null).show()
                } else {
                    updateProjectReport("Build It: ابزار «$userRequest» ساخته شد و آماده استفاده است")
                    showGeneratedTool(userRequest, html)
                }
            }
        }
    }

    private fun showGeneratedTool(toolName: String, html: String) {
        val toolView = WebView(this).apply {
            settings.javaScriptEnabled = true
            settings.domStorageEnabled = true
            settings.allowFileAccess = false
            settings.allowContentAccess = false
            settings.setSupportZoom(true)
            settings.builtInZoomControls = true
            settings.displayZoomControls = false
            webViewClient = object : WebViewClient() {
                override fun shouldOverrideUrlLoading(view: WebView?, request: WebResourceRequest?): Boolean = true
                override fun shouldInterceptRequest(view: WebView?, request: WebResourceRequest?): WebResourceResponse? {
                    val uri = request?.url ?: return null
                    return if (uri.host == "inworking.local" || uri.scheme == "data" || uri.scheme == "about") null
                    else WebResourceResponse("text/plain", "UTF-8", 403, "Blocked", emptyMap(), java.io.ByteArrayInputStream(ByteArray(0)))
                }
            }
            loadDataWithBaseURL("https://inworking.local/", html, "text/html", "UTF-8", null)
        }
        val height = (resources.displayMetrics.heightPixels * 0.68f).toInt().coerceAtLeast(dp(320))
        val container = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            addView(TextView(this@MainActivity).apply {
                text = "ابزار ساخته‌شده: $toolName"
                textSize = 14f
                setTextColor(Color.rgb(20, 52, 76))
                setPadding(dp(10), dp(8), dp(10), dp(8))
            })
            addView(toolView, LinearLayout.LayoutParams(-1, height))
        }
        AlertDialog.Builder(this).setTitle("Build It | ابزار آماده استفاده")
            .setView(container)
            .setPositiveButton("بستن", null)
            .setNeutralButton("کپی کد HTML", null)
            .create().also { dialog ->
                dialog.setOnShowListener {
                    dialog.getButton(AlertDialog.BUTTON_NEUTRAL).setOnClickListener {
                        val clipboard = getSystemService(CLIPBOARD_SERVICE) as ClipboardManager
                        clipboard.setPrimaryClip(ClipData.newPlainText("$toolName.html", html))
                        toast("کد HTML ابزار کپی شد")
                    }
                }
            }.show()
    }

    private fun showLastNews() {
        val categories = arrayOf("سیاسی", "حوادث")
        val lists = arrayOf(mutableListOf<org.json.JSONObject>(), mutableListOf<org.json.JSONObject>())
        val rootContent = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        val contents = Array(2) { LinearLayout(this).apply { orientation = LinearLayout.VERTICAL } }
        val statuses = Array(2) { index -> TextView(this).apply {
            text = "در حال آماده‌سازی ردیف ${categories[index]}…"
            textSize = 13f
            setPadding(dp(8), dp(5), dp(8), dp(5))
        } }
        for (i in 0..1) {
            val header = TextView(this).apply {
                text = "${categories[i]}"
                textSize = 18f
                setTypeface(null, android.graphics.Typeface.BOLD)
                setPadding(dp(10), dp(12), dp(10), dp(5))
                setBackgroundColor(Color.rgb(225, 235, 245))
            }
            rootContent.addView(header)
            rootContent.addView(statuses[i])
            rootContent.addView(contents[i])
        }
        val scroll = ScrollView(this).apply {
            addView(rootContent)
            isFillViewport = true
        }
        val dialog = AlertDialog.Builder(this).setTitle("Last News | Cloudflare")
            .setView(scroll)
            .setPositiveButton("به‌روزرسانی", null)
            .setNegativeButton("بستن", null).create()
        dialog.setOnShowListener {
            dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener {
                loadLastNews(0, lists, contents, statuses, categories)
                loadLastNews(1, lists, contents, statuses, categories)
            }
        }
        dialog.show()
        loadLastNews(0, lists, contents, statuses, categories)
        loadLastNews(1, lists, contents, statuses, categories)
    }

    private fun loadLastNews(
        category: Int,
        lists: Array<MutableList<org.json.JSONObject>>,
        contents: Array<LinearLayout>,
        statuses: Array<TextView>,
        categories: Array<String>
    ) {
        statuses[category].text = "در حال دریافت خبرهای ${categories[category]} از Cloudflare Worker…"
        performCloudflareRequest("/v1/news?category=${if (category == 0) "politics" else "incidents"}") { code, result ->
            if (code !in 200..299 || !result.optBoolean("ok", false)) {
                statuses[category].text = "دریافت ناموفق بود: ${result.optString("error", "خطای ارتباط") }"
                updateProjectReport("Last News: دریافت دسته ${categories[category]} ناموفق بود")
                return@performCloudflareRequest
            }
            val array = result.optJSONArray("articles") ?: org.json.JSONArray()
            val parsed = mutableListOf<org.json.JSONObject>()
            for (i in 0 until array.length()) array.optJSONObject(i)?.let { parsed.add(it) }
            lists[category].clear(); lists[category].addAll(parsed)
            renderNewsCategory(lists, category, contents[category], statuses[category], categories)
            updateProjectReport("Last News: ${parsed.size} خبر در دسته ${categories[category]} دریافت شد")
        }
    }

    private fun renderNewsCategory(
        lists: Array<MutableList<org.json.JSONObject>>,
        category: Int,
        content: LinearLayout,
        status: TextView,
        categories: Array<String>
    ) {
        content.removeAllViews()
        val articles = lists[category]
        if (articles.isEmpty()) {
            val empty = TextView(this).apply {
                text = "برای این ردیف خبری دریافت نشد؛ اتصال یا منبع RSS را بررسی و به‌روزرسانی کنید."
                setPadding(dp(12), dp(12), dp(12), dp(12))
            }
            content.addView(empty)
            status.text = "${categories[category]} — بدون نتیجه"
            return
        }
        articles.forEachIndexed { index, article ->
            val title = article.optString("title", "بدون عنوان")
            val source = article.optString("source", "منبع نامشخص")
            val date = article.optString("published", "")
            val item = TextView(this).apply {
                text = "${index + 1}. $title\n$source${if (date.isNotBlank()) " • $date" else ""}\nبرای بازکردن خبر لمس کنید"
                textSize = 14f
                setPadding(dp(10), dp(11), dp(10), dp(11))
                setBackgroundColor(if (index % 2 == 0) Color.rgb(247, 249, 251) else Color.WHITE)
                setOnClickListener {
                    val link = article.optString("url", "")
                    if (link.startsWith("https://") || link.startsWith("http://")) {
                        try { startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(link))) }
                        catch (_: Exception) { toast("بازکردن لینک خبر ممکن نشد") }
                    } else toast("لینک معتبر برای این خبر موجود نیست")
                }
            }
            content.addView(item)
            content.addView(View(this).apply { setBackgroundColor(Color.LTGRAY) }, LinearLayout.LayoutParams(-1, dp(1)))
        }
        status.text = "${categories[category]} — ${articles.size} خبر از Google News RSS"
    }

    private fun showCloudflareManager() {
        performCloudflareRequest("/v1/cloudflare/workers") { code, result ->
            if (code !in 200..299 || !result.optBoolean("ok", false)) {
                AlertDialog.Builder(this).setTitle("مدیریت Cloudflare")
                    .setMessage(result.optString("error", "دریافت فهرست Workerها ناموفق بود"))
                    .setPositiveButton("راهنما") { _, _ -> configureAiBridge() }
                    .setNegativeButton("بستن", null).show()
                return@performCloudflareRequest
            }
            val workers = result.optJSONArray("workers") ?: org.json.JSONArray()
            if (workers.length() == 0) {
                AlertDialog.Builder(this).setTitle("Workerهای حساب")
                    .setMessage("Workerای پیدا نشد. ابتدا با Creat Action یک Worker بسازید.")
                    .setPositiveButton("Creat Action") { _, _ ->
                        openCloudflarePage("https://dash.cloudflare.com/?to=/:account/workers-and-pages")
                    }.setNegativeButton("بستن", null).show()
                return@performCloudflareRequest
            }
            val names = Array(workers.length()) { i -> workers.optJSONObject(i)?.optString("id", "") ?: "" }
            AlertDialog.Builder(this).setTitle("انتخاب Worker برای مدیریت Secretها")
                .setItems(names) { _, which -> showWorkerSecrets(names[which]) }
                .setNegativeButton("بستن", null).show()
        }
    }

    private fun showWorkerSecrets(script: String) {
        performCloudflareRequest("/v1/cloudflare/secrets?script=${Uri.encode(script)}") { code, result ->
            if (code !in 200..299 || !result.optBoolean("ok", false)) {
                AlertDialog.Builder(this).setTitle(script).setMessage(result.optString("error", "دریافت Secretها ناموفق بود"))
                    .setPositiveButton("باشه", null).show()
                return@performCloudflareRequest
            }
            val array = result.optJSONArray("secrets") ?: org.json.JSONArray()
            val names = ArrayList<String>()
            for (i in 0 until array.length()) names.add(array.optJSONObject(i)?.optString("name", "") ?: "")
            val options = names.toMutableList().apply { add("＋ افزودن Secret جدید") }.toTypedArray()
            AlertDialog.Builder(this).setTitle("Secretهای $script")
                .setItems(options) { _, which ->
                    if (which == options.lastIndex) addWorkerSecret(script)
                    else confirmDeleteWorkerSecret(script, names[which])
                }
                .setNegativeButton("بستن", null).show()
        }
    }

    private fun addWorkerSecret(script: String) {
        val name = EditText(this).apply { hint = "SECRET_NAME"; setSingleLine(true) }
        val value = EditText(this).apply {
            hint = "Secret value"
            setSingleLine(true)
            inputType = android.text.InputType.TYPE_CLASS_TEXT or android.text.InputType.TYPE_TEXT_VARIATION_PASSWORD
        }
        val box = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(18), dp(8), dp(18), 0)
            addView(name); addView(value)
        }
        AlertDialog.Builder(this).setTitle("افزودن Secret به $script").setView(box)
            .setMessage("مقدار Secret نمایش داده نمی‌شود و به مدل هوش مصنوعی فرستاده نمی‌شود.")
            .setPositiveButton("افزودن") { _, _ ->
                val n = name.text.toString().trim()
                val v = value.text.toString()
                if (!n.matches(Regex("[A-Z][A-Z0-9_]{1,63}")) || v.isBlank()) {
                    toast("نام بزرگ انگلیسی و مقدار Secret را وارد کنید")
                    return@setPositiveButton
                }
                val payload = org.json.JSONObject().put("script", script).put("name", n).put("value", v)
                performCloudflareRequest("/v1/cloudflare/secrets", "POST", payload) { code, result ->
                    toast(if (code in 200..299 && result.optBoolean("ok")) "Secret اضافه شد" else result.optString("error", "افزودن ناموفق بود"))
                    if (code in 200..299) showWorkerSecrets(script)
                }
            }.setNegativeButton("انصراف", null).show()
    }

    private fun confirmDeleteWorkerSecret(script: String, name: String) {
        AlertDialog.Builder(this).setTitle("حذف Secret")
            .setMessage("آیا Secret با نام $name از Worker $script حذف شود؟ مقدار آن قابل مشاهده نیست.")
            .setPositiveButton("حذف") { _, _ ->
                performCloudflareRequest("/v1/cloudflare/secrets?script=${Uri.encode(script)}&name=${Uri.encode(name)}", "DELETE") { code, result ->
                    toast(if (code in 200..299 && result.optBoolean("ok")) "Secret حذف شد" else result.optString("error", "حذف ناموفق بود"))
                    if (code in 200..299) showWorkerSecrets(script)
                }
            }.setNegativeButton("انصراف", null).show()
    }

    private fun sendAiRequest(userPrompt: String) {
        val base = prefs.getString("ai_worker_url", "").orEmpty().trimEnd('/')
        val token = aiAccessTokenForSession ?: return
        val owner = prefs.getString("github_owner", "").orEmpty()
        val repo = prefs.getString("github_repo", "").orEmpty()
        val page = current()?.url.orEmpty()
        val context = """
            اطلاعات محیط InWorking:
            مخزن GitHub تنظیم‌شده: ${if (owner.isBlank() || repo.isBlank()) "تنظیم نشده" else "$owner/$repo"}
            خلاصه آخرین وضعیت Build دریافت‌شده در برنامه: $latestBuildSummary
            صفحه فعال مرورگر: $page
            توجه: این اطلاعات فقط زمینه کمکی هستند؛ اگر گزارش کامل خطا لازم است از کاربر بخواه آن را ارسال کند.
            درخواست کاربر:
            $userPrompt
        """.trimIndent()
        aiRequestRunning = true
        updateProjectReport("درخواست برای تحلیل متنی Cloudflare Workers AI ارسال شد")
        val progressDialog = AlertDialog.Builder(this).setTitle("دستیار هوشمند")
            .setMessage("در حال تحلیل با مدل رایگان Cloudflare...")
            .setCancelable(false).create()
        progressDialog.show()
        aiExecutor.execute {
            var connection: HttpURLConnection? = null
            var answer = ""
            var error = ""
            try {
                val payload = org.json.JSONObject().put("message", context)
                connection = (URL("$base/v1/assistant").openConnection() as HttpURLConnection).apply {
                    requestMethod = "POST"
                    connectTimeout = 20000
                    readTimeout = 90000
                    doOutput = true
                    setRequestProperty("Authorization", "Bearer $token")
                    setRequestProperty("Content-Type", "application/json; charset=utf-8")
                    setRequestProperty("Accept", "application/json")
                }
                connection.outputStream.use { it.write(payload.toString().toByteArray(Charsets.UTF_8)) }
                val code = connection.responseCode
                val body = (if (code in 200..299) connection.inputStream else connection.errorStream)
                    ?.bufferedReader()?.use { it.readText() }.orEmpty()
                val result = org.json.JSONObject(body)
                if (code !in 200..299 || !result.optBoolean("ok", false)) error = result.optString("error", "پاسخ ناموفق از Worker (HTTP $code)")
                else answer = result.optString("answer", "پاسخ متنی دریافت نشد")
            } catch (e: Exception) { error = e.message ?: "خطای ارتباطی نامشخص" }
            finally { connection?.disconnect(); aiRequestRunning = false }
            runOnUiThread {
                progressDialog.dismiss()
                if (error.isNotBlank()) {
                    updateProjectReport("تحلیل متنی ناموفق بود: $error")
                    AlertDialog.Builder(this).setTitle("خطا در دستیار هوشمند").setMessage(error)
                        .setPositiveButton("تنظیم اتصال") { _, _ -> configureAiBridge() }
                        .setNegativeButton("بستن", null).show()
                } else {
                    updateProjectReport("پاسخ دستیار متنی Cloudflare دریافت شد")
                    AlertDialog.Builder(this).setTitle("گزارش دستیار هوشمند").setMessage(answer)
                        .setPositiveButton("کپی پاسخ") { _, _ ->
                            val clipboard = getSystemService(CLIPBOARD_SERVICE) as ClipboardManager
                            clipboard.setPrimaryClip(ClipData.newPlainText("InWorking AI", answer))
                            toast("پاسخ کپی شد")
                        }.setNegativeButton("بستن", null).show()
                }
            }
        }
    }

    private data class WebFileResult(val title: String, val url: String, val snippet: String)

    /** Internet file finder. Uses DuckDuckGo HTML search over HTTPS; results are links,
     * not proof that a remote file is safe or downloadable. */
    private fun showWebFileFinder() {
        val input = EditText(this).apply {
            hint = "مثلاً: راهنمای Kotlin یا نام فایل"
            setSingleLine(true)
            textSize = 16f
        }
        val formats = arrayOf("همه فرمت‌ها", "PDF", "DOC/DOCX", "XLS/XLSX", "PPT/PPTX", "ZIP/RAR", "TXT/CSV", "APK", "تصویر", "صوت", "ویدئو", "کد برنامه‌نویسی", "سایر فرمت‌ها (پسوند دلخواه)")
        val spinner = Spinner(this).apply {
            adapter = ArrayAdapter(this@MainActivity, android.R.layout.simple_spinner_dropdown_item, formats)
        }
        val box = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), dp(8), dp(20), dp(4))
            addView(input, LinearLayout.LayoutParams(-1, dp(52)))
            addView(spinner, LinearLayout.LayoutParams(-1, dp(48)))
        }
        AlertDialog.Builder(this)
            .setTitle("Web Finder | جستجوی فایل در اینترنت")
            .setMessage("نام یا موضوع فایل را وارد کنید و در صورت تمایل نوع فایل را مشخص کنید.")
            .setView(box)
            .setPositiveButton("جستجو", null)
            .setNeutralButton("راهنما", null)
            .setNegativeButton("بستن", null)
            .create().also { dialog ->
                dialog.setOnShowListener {
                    dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener {
                        val query = input.text.toString().trim()
                        if (query.isBlank()) { input.error = "عبارت جستجو را وارد کنید"; return@setOnClickListener }
                        val type = spinner.selectedItemPosition
                        dialog.dismiss()
                        if (type == 12) {
                            val extensionInput = EditText(this).apply { hint = "مثلاً epub یا 3mf"; setSingleLine(true) }
                            AlertDialog.Builder(this).setTitle("پسوند فایل دلخواه").setView(extensionInput)
                                .setPositiveButton("ادامه جستجو") { _, _ ->
                                    val ext = extensionInput.text.toString().trim().removePrefix(".").filter { it.isLetterOrDigit() || it == '_' || it == '-' }
                                    if (ext.isBlank()) toast("پسوند معتبر وارد کنید") else searchWebFiles(query, 12, ".$ext", ext)
                                }.setNegativeButton("لغو", null).show()
                        } else searchWebFiles(query, type, formats[type])
                    }
                    dialog.getButton(AlertDialog.BUTTON_NEUTRAL).setOnClickListener {
                        AlertDialog.Builder(this)
                            .setTitle("راهنمای Web Finder")
                            .setMessage("جستجو از طریق موتور جستجوی اینترنتی انجام می‌شود. لینک‌ها ممکن است تغییر کنند یا محدود باشند. پیش از دانلود، منبع و فایل را بررسی کنید. اگر نتیجه‌ای پیدا نشود، گزارش جستجو و لینک جستجوی جایگزین نمایش داده می‌شود.")
                            .setPositiveButton("متوجه شدم", null).show()
                    }
                }
                dialog.show()
            }
    }

    private fun searchWebFiles(query: String, type: Int, typeLabel: String, customExtension: String = "") {
        val extensions = when (type) {
            1 -> "pdf"
            2 -> "doc OR docx"
            3 -> "xls OR xlsx"
            4 -> "ppt OR pptx"
            5 -> "zip OR rar"
            6 -> "txt OR csv"
            7 -> "apk"
            8 -> "jpg OR jpeg OR png OR webp OR gif"
            9 -> "mp3 OR wav OR ogg OR m4a"
            10 -> "mp4 OR webm OR mkv OR avi"
            11 -> "kt OR java OR py OR js OR html OR css OR c OR cpp"
            12 -> customExtension
            else -> ""
        }
        val searchTerms = if (extensions.isBlank()) query else "$query ($extensions)"
        val encoded = Uri.encode(searchTerms)
        val ddgUrl = "https://html.duckduckgo.com/html/?q=$encoded"
        val googleUrl = "https://www.google.com/search?q=${Uri.encode(if (extensions.isBlank()) query else "$query filetype:${extensions.split(" OR ").first()}")}"
        updateProjectReport("Web Finder: جستجوی اینترنتی «$query»؛ نوع $typeLabel")
        val progressDialog = AlertDialog.Builder(this).setTitle("Web Finder")
            .setMessage("در حال جستجو در اینترنت…").setNegativeButton("لغو", null).create()
        progressDialog.show()
        val cancelled = java.util.concurrent.atomic.AtomicBoolean(false)
        progressDialog.setOnDismissListener { cancelled.set(true) }
        aiExecutor.execute {
            val results = mutableListOf<WebFileResult>()
            var failure = ""
            try {
                val connection = (URL(ddgUrl).openConnection() as HttpURLConnection).apply {
                    requestMethod = "GET"
                    connectTimeout = 12000
                    readTimeout = 15000
                    setRequestProperty("User-Agent", "Mozilla/5.0 (Linux; Android 10) AppleWebKit/537.36 Chrome/120 Mobile Safari/537.36")
                    setRequestProperty("Accept", "text/html,application/xhtml+xml")
                }
                try {
                    val code = connection.responseCode
                    if (code !in 200..299) throw java.io.IOException("موتور جستجو پاسخ HTTP $code داد")
                    val html = connection.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
                    val anchorRegex = Regex("(?is)<a[^>]*class=[\"'][^\"']*result__a[^\"']*[\"'][^>]*href=[\"']([^\"']+)[\"'][^>]*>(.*?)</a>")
                    val snippetRegex = Regex("(?is)<a[^>]*class=[\"'][^\"']*result__snippet[^\"']*[\"'][^>]*>(.*?)</a>|<div[^>]*class=[\"'][^\"']*result__snippet[^\"']*[\"'][^>]*>(.*?)</div>")
                    val snippets = snippetRegex.findAll(html).map { cleanSearchHtml(it.groupValues[1].ifBlank { it.groupValues[2] }) }.toList()
                    anchorRegex.findAll(html).take(15).forEachIndexed { index, match ->
                        var target = decodeSearchUrl(match.groupValues[1])
                        if (target.startsWith("//")) target = "https:$target"
                        if (target.startsWith("http://") || target.startsWith("https://")) {
                            val title = cleanSearchHtml(match.groupValues[2]).ifBlank { target }
                            results.add(WebFileResult(title, target, snippets.getOrNull(index).orEmpty()))
                        }
                    }
                    if (results.isEmpty()) failure = "موتور جستجو نتیجه قابل استخراجی برنگرداند؛ ممکن است دسترسی محدود یا قالب صفحه تغییر کرده باشد."
                } finally { connection.disconnect() }
            } catch (e: Exception) {
                failure = e.message ?: "خطای ناشناخته در جستجو"
            }
            runOnUiThread {
                if (cancelled.get() || isFinishing) return@runOnUiThread
                progressDialog.dismiss()
                showWebFileSearchReport(query, typeLabel, results, failure, googleUrl)
            }
        }
    }

    private fun cleanSearchHtml(value: String): String = android.text.Html.fromHtml(value).toString().replace(Regex("\\s+"), " ").trim()

    private fun decodeSearchUrl(raw: String): String {
        val decoded = raw.replace("&amp;", "&")
        return try {
            val uri = Uri.parse(decoded)
            val redirect = uri.getQueryParameter("uddg")
            redirect ?: decoded
        } catch (_: Exception) { decoded }
    }

    private fun showWebFileSearchReport(query: String, typeLabel: String, results: List<WebFileResult>, failure: String, fallbackUrl: String) {
        if (results.isEmpty()) {
            updateProjectReport("Web Finder: نتیجه مستقیمی پیدا نشد؛ گزارش جستجو آماده است")
            AlertDialog.Builder(this)
                .setTitle("گزارش جستجوی Web Finder")
                .setMessage("عبارت: $query\nنوع فایل: $typeLabel\nموتور بررسی‌شده: DuckDuckGo HTML\nنتیجه: لینک قابل‌استخراجی پیدا نشد.\nجزئیات: ${failure.ifBlank { "نتیجه‌ای بازگردانده نشد." }}\n\nاین به معنی نبودن فایل در کل اینترنت نیست. می‌توانید جستجو را با عبارت کوتاه‌تر یا موتور جایگزین ادامه دهید.")
                .setPositiveButton("جستجو در Google") { _, _ -> current()?.loadUrl(fallbackUrl) }
                .setNeutralButton("کپی گزارش") { _, _ ->
                    val report = "Web Finder\nQuery: $query\nType: $typeLabel\nEngine: DuckDuckGo HTML\nResult: No extractable links\nDetails: $failure\nFallback: $fallbackUrl"
                    (getSystemService(CLIPBOARD_SERVICE) as ClipboardManager).setPrimaryClip(ClipData.newPlainText("Web Finder report", report))
                    toast("گزارش جستجو کپی شد")
                }.setNegativeButton("بستن", null).show()
            return
        }
        updateProjectReport("Web Finder: ${results.size} لینک برای «$query» پیدا شد")
        val labels = results.mapIndexed { i, r -> "${i + 1}. ${r.title}\n${r.url}" }.toTypedArray()
        AlertDialog.Builder(this).setTitle("نتایج Web Finder (${results.size})")
            .setItems(labels) { _, which ->
                val item = results[which]
                AlertDialog.Builder(this).setTitle(item.title)
                    .setMessage(item.url + if (item.snippet.isBlank()) "" else "\n\n${item.snippet}")
                    .setPositiveButton("بازکردن لینک") { _, _ -> current()?.loadUrl(item.url) }
                    .setNeutralButton("کپی لینک") { _, _ ->
                        (getSystemService(CLIPBOARD_SERVICE) as ClipboardManager).setPrimaryClip(ClipData.newPlainText("File link", item.url))
                        toast("لینک کپی شد")
                    }.setNegativeButton("بازگشت", null).show()
            }
            .setNeutralButton("جستجو در Google") { _, _ -> current()?.loadUrl(fallbackUrl) }
            .setNegativeButton("بستن", null).show()
    }


    private data class GameSearchResult(val title: String, val url: String, val snippet: String)
    private var pendingGameHtml: String? = null
    private val gameHtmlExportRequest = 709

    /** Games hub: online discovery, a local human-vs-AI game, and a lightweight game prototype exporter. */
    private fun showGamesOnline() {
        val options = arrayOf("جستجوی بازی آنلاین", "بازی دونفره با InWorking", "ساخت بازی از روی مشخصات و خروجی HTML", "راهنمای خروجی APK")
        AlertDialog.Builder(this).setTitle("Games Online")
            .setItems(options) { _, which ->
                when (which) {
                    0 -> showOnlineGameSearch()
                    1 -> startTicTacToe()
                    2 -> showGameCreator()
                    3 -> AlertDialog.Builder(this).setTitle("خروجی اندروید")
                        .setMessage("در این نسخه می‌توان نمونهٔ قابل‌بازی HTML ساخت و ذخیره کرد. تولید APK واقعی به پروژهٔ اندروید و فرایند کامپایل Gradle (محلی یا GitHub Actions) نیاز دارد؛ فایل HTML به‌تنهایی APK نیست. این مسیر در مرحلهٔ بعد به خروجی پروژهٔ اندروید و ساخت APK متصل می‌شود.")
                        .setPositiveButton("متوجه شدم", null).show()
                }
            }.setNegativeButton("بستن", null).show()
    }

    private fun showOnlineGameSearch() {
        val query = EditText(this).apply { hint = "نام بازی یا سبک؛ مثلاً شطرنج آنلاین"; textSize = 16f }
        val box = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(18), dp(8), dp(18), dp(4)); addView(query, LinearLayout.LayoutParams(-1, dp(54))) }
        AlertDialog.Builder(this).setTitle("جستجوی بازی در اینترنت").setMessage("نام بازی یا سبک موردنظر را وارد کنید.")
            .setView(box).setPositiveButton("جستجو", null).setNegativeButton("لغو", null).create().also { dialog ->
                dialog.setOnShowListener { dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener {
                    val q = query.text.toString().trim()
                    if (q.isBlank()) { query.error = "نام بازی را وارد کنید"; return@setOnClickListener }
                    dialog.dismiss(); searchOnlineGames(q)
                } }
                dialog.show()
            }
    }

    private fun searchOnlineGames(query: String) {
        val searchUrl = "https://html.duckduckgo.com/html/?q=${Uri.encode("$query online game play")}" 
        val fallback = "https://www.google.com/search?q=${Uri.encode("$query online game play")}" 
        val progressDialog = AlertDialog.Builder(this).setTitle("Games Online").setMessage("در حال جستجوی بازی‌ها…").setNegativeButton("لغو", null).create()
        progressDialog.show()
        val cancelled = java.util.concurrent.atomic.AtomicBoolean(false)
        progressDialog.setOnDismissListener { cancelled.set(true) }
        aiExecutor.execute {
            val found = mutableListOf<GameSearchResult>(); var problem = ""
            try {
                val c = (URL(searchUrl).openConnection() as HttpURLConnection).apply {
                    connectTimeout = 12000; readTimeout = 15000
                    setRequestProperty("User-Agent", "Mozilla/5.0 (Linux; Android 10) AppleWebKit/537.36 Chrome/120 Mobile Safari/537.36")
                }
                try {
                    val code = c.responseCode
                    if (code !in 200..299) throw java.io.IOException("HTTP $code")
                    val html = c.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
                    val links = Regex("(?is)<a[^>]*class=[\"'][^\"']*result__a[^\"']*[\"'][^>]*href=[\"']([^\"']+)[\"'][^>]*>(.*?)</a>")
                    val snippets = Regex("(?is)<(?:a|div)[^>]*class=[\"'][^\"']*result__snippet[^\"']*[\"'][^>]*>(.*?)</(?:a|div)>").findAll(html).map { cleanSearchHtml(it.groupValues[1]) }.toList()
                    links.findAll(html).take(15).forEachIndexed { i, m ->
                        val u = decodeSearchUrl(m.groupValues[1]); if (u.startsWith("https://") || u.startsWith("http://"))
                            found.add(GameSearchResult(cleanSearchHtml(m.groupValues[2]).ifBlank { u }, u, snippets.getOrNull(i).orEmpty()))
                    }
                    if (found.isEmpty()) problem = "نتیجه‌ای از صفحهٔ جستجو قابل استخراج نبود؛ ممکن است موتور جستجو دسترسی را محدود کرده باشد."
                } finally { c.disconnect() }
            } catch (e: Exception) { problem = e.message ?: "خطای جستجو" }
            runOnUiThread {
                if (cancelled.get() || isFinishing) return@runOnUiThread
                progressDialog.dismiss()
                if (found.isEmpty()) {
                    AlertDialog.Builder(this).setTitle("گزارش جستجوی بازی")
                        .setMessage("عبارت: $query\nمنبع بررسی‌شده: DuckDuckGo\nنتیجه: لینک قابل استخراج پیدا نشد.\nجزئیات: $problem\nجستجوی جایگزین:")
                        .setPositiveButton("بازکردن جستجوی جایگزین") { _, _ -> current()?.loadUrl(fallback) }.setNegativeButton("بستن", null).show()
                } else {
                    val labels = found.mapIndexed { i, r -> "${i + 1}. ${r.title}\n${r.snippet.take(130)}\n${r.url}" }.toTypedArray()
                    AlertDialog.Builder(this).setTitle("نتایج بازی (${found.size})").setItems(labels) { _, i -> current()?.loadUrl(found[i].url) }
                        .setNeutralButton("جستجوی وب کامل") { _, _ -> current()?.loadUrl(fallback) }.setNegativeButton("بستن", null).show()
                }
            }
        }
    }

    private fun startTicTacToe() {
        val board = Array(9) { "" }
        val cells = Array(9) { Button(this).apply { text = " "; textSize = 28f; isAllCaps = false } }
        val status = TextView(this).apply { text = "شما X هستید؛ نوبت شماست"; textSize = 17f; gravity = Gravity.CENTER; setPadding(0, dp(8), 0, dp(8)) }
        val grid = GridLayout(this).apply { columnCount = 3; rowCount = 3 }
        cells.forEachIndexed { i, b ->
            b.setOnClickListener {
                if (board[i].isNotEmpty() || winner(board) != null) return@setOnClickListener
                board[i] = "X"; b.text = "X"
                var w = winner(board)
                if (w == null && board.any { it.isEmpty() }) {
                    val move = bestO(board); if (move >= 0) { board[move] = "O"; cells[move].text = "O" }
                    w = winner(board)
                }
                status.text = when (w) { "X" -> "آفرین! شما برنده شدید."; "O" -> "InWorking برنده شد!"; "draw" -> "مساوی شد!"; else -> "نوبت شماست؛ X" }
            }
            grid.addView(b, GridLayout.LayoutParams().apply { width = 0; height = dp(76); columnSpec = GridLayout.spec(i % 3, 1f); rowSpec = GridLayout.spec(i / 3, 1f); setMargins(dp(3), dp(3), dp(3), dp(3)) })
        }
        val layout = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(12), dp(8), dp(12), dp(8)); addView(status); addView(grid) }
        AlertDialog.Builder(this).setTitle("بازی دوز | شما در برابر InWorking").setView(layout)
            .setPositiveButton("شروع دوباره") { _, _ -> startTicTacToe() }.setNegativeButton("پایان", null).show()
    }

    private fun winner(b: Array<String>): String? {
        val lines = arrayOf(intArrayOf(0,1,2), intArrayOf(3,4,5), intArrayOf(6,7,8), intArrayOf(0,3,6), intArrayOf(1,4,7), intArrayOf(2,5,8), intArrayOf(0,4,8), intArrayOf(2,4,6))
        for (line in lines) if (b[line[0]].isNotEmpty() && b[line[0]] == b[line[1]] && b[line[1]] == b[line[2]]) return b[line[0]]
        return if (b.all { it.isNotEmpty() }) "draw" else null
    }

    private fun bestO(board: Array<String>): Int {
        var bestScore = Int.MIN_VALUE; var best = -1
        for (i in board.indices) if (board[i].isEmpty()) {
            board[i] = "O"; val score = minimax(board, false, 0); board[i] = ""
            if (score > bestScore) { bestScore = score; best = i }
        }
        return best
    }
    private fun minimax(b: Array<String>, maximizing: Boolean, depth: Int): Int {
        when (winner(b)) { "O" -> return 10 - depth; "X" -> return depth - 10; "draw" -> return 0 }
        var best = if (maximizing) Int.MIN_VALUE else Int.MAX_VALUE
        for (i in b.indices) if (b[i].isEmpty()) {
            b[i] = if (maximizing) "O" else "X"; val score = minimax(b, !maximizing, depth + 1); b[i] = ""
            best = if (maximizing) maxOf(best, score) else minOf(best, score)
        }
        return best
    }

    private fun showGameCreator() {
        val title = EditText(this).apply { hint = "نام بازی؛ مثلاً شکار ستاره‌ها"; textSize = 16f }
        val details = EditText(this).apply { hint = "قوانین، هدف، شخصیت‌ها، امتیازدهی و کنترل‌ها را شرح دهید"; minLines = 4; gravity = Gravity.TOP; textSize = 15f }
        val box = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(18), dp(8), dp(18), dp(4)); addView(title, LinearLayout.LayoutParams(-1, dp(52))); addView(details, LinearLayout.LayoutParams(-1, dp(130))) }
        AlertDialog.Builder(this).setTitle("ساخت بازی با InWorking").setMessage("مشخصات بازی را بنویسید. در این نسخه یک نمونهٔ HTML مستقل و قابل اجرا ساخته می‌شود.")
            .setView(box).setPositiveButton("ساخت نمونه", null).setNegativeButton("لغو", null).create().also { d ->
                d.setOnShowListener { d.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener {
                    val name = title.text.toString().trim(); val spec = details.text.toString().trim()
                    if (name.isBlank() || spec.isBlank()) { title.error = if (name.isBlank()) "نام بازی را وارد کنید" else null; details.error = if (spec.isBlank()) "مشخصات بازی را وارد کنید" else null; return@setOnClickListener }
                    d.dismiss()
                    val worker = prefs.getString("ai_worker_url", "").orEmpty().trim().trimEnd('/')
                    val token = aiAccessTokenForSession.orEmpty()
                    if (worker.startsWith("https://") && token.isNotBlank()) requestAiGameHtml(worker, token, name, spec)
                    else {
                        val html = buildGamePrototypeHtml(name, spec)
                        saveGameHtml(name, html)
                        AlertDialog.Builder(this).setTitle("نمونهٔ اولیه آماده شد")
                            .setMessage("اتصال معتبر Cloudflare در این نشست در دسترس نبود؛ یک نمونهٔ سادهٔ محلی ساخته شد. برای طراحی واقعی بازی توسط AI، ابتدا اتصال Cloudflare را در Setup آزمایش کنید. خروجی APK در این نسخه تولید نمی‌شود.")
                            .setPositiveButton("باشه", null).show()
                    }
                } }; d.show()
            }
    }

    private fun requestAiGameHtml(worker: String, token: String, name: String, spec: String) {
        val progressDialog = AlertDialog.Builder(this).setTitle("طراحی بازی با Cloudflare AI")
            .setMessage("در حال تبدیل مشخصات شما به یک بازی HTML قابل اجرا…").setCancelable(false).create()
        progressDialog.show()
        aiExecutor.execute {
            var html = ""; var error = ""; var connection: HttpURLConnection? = null
            try {
                val prompt = "Create a complete, self-contained, playable HTML5 game from this specification. Return ONLY the complete HTML document, no markdown fences or explanations. Must work offline in Android WebView, include responsive touch controls, clear rules, scoring, restart, and all CSS/JS inline. Game title: $name. User specification: $spec"
                val payload = org.json.JSONObject().put("message", prompt)
                connection = (URL("$worker/v1/assistant").openConnection() as HttpURLConnection).apply {
                    requestMethod = "POST"; connectTimeout = 20000; readTimeout = 90000; doOutput = true
                    setRequestProperty("Authorization", "Bearer $token"); setRequestProperty("Content-Type", "application/json; charset=utf-8")
                }
                connection.outputStream.use { it.write(payload.toString().toByteArray(Charsets.UTF_8)) }
                val code = connection.responseCode
                val body = (if (code in 200..299) connection.inputStream else connection.errorStream)?.bufferedReader()?.use { it.readText() }.orEmpty()
                val json = org.json.JSONObject(body)
                if (code !in 200..299 || !json.optBoolean("ok", false)) error = json.optString("error", "پاسخ ناموفق Worker؛ HTTP $code")
                else {
                    html = json.optString("answer", "").trim().replace(Regex("(?is)^```(?:html)?\\s*"), "").replace(Regex("```\\s*$"), "").trim()
                    if (!html.contains("<html", true) || !html.contains("</html>", true)) error = "پاسخ AI سند HTML کامل نبود."
                }
            } catch (e: Exception) { error = e.message ?: "خطای ارتباط با Cloudflare" } finally { connection?.disconnect() }
            runOnUiThread {
                progressDialog.dismiss()
                if (error.isNotBlank()) {
                    updateProjectReport("Games Online: تولید بازی با AI ناموفق بود: $error")
                    AlertDialog.Builder(this).setTitle("ساخت بازی ناموفق بود").setMessage(error)
                        .setPositiveButton("ساخت نمونهٔ ساده") { _, _ -> saveGameHtml(name, buildGamePrototypeHtml(name, spec)) }
                        .setNegativeButton("بستن", null).show()
                } else {
                    updateProjectReport("Games Online: بازی «$name» با Cloudflare AI تولید شد؛ منتظر ذخیره فایل")
                    saveGameHtml(name, html)
                }
            }
        }
    }

    private fun saveGameHtml(name: String, html: String) {
        pendingGameHtml = html
        val safeName = name.replace(Regex("[^A-Za-z0-9آ-ی_-]"), "_").ifBlank { "InWorking_Game" }
        val intent = Intent(Intent.ACTION_CREATE_DOCUMENT).apply { addCategory(Intent.CATEGORY_OPENABLE); type = "text/html"; putExtra(Intent.EXTRA_TITLE, "$safeName.html") }
        startActivityForResult(intent, gameHtmlExportRequest)
    }

    private fun buildGamePrototypeHtml(name: String, spec: String): String {
        val safeName = android.text.TextUtils.htmlEncode(name)
        val safeSpec = android.text.TextUtils.htmlEncode(spec).replace("\n", "<br>")
        return """<!doctype html><html lang="fa" dir="rtl"><meta charset="utf-8"><meta name="viewport" content="width=device-width,initial-scale=1"><title>$safeName</title><style>body{font-family:sans-serif;background:#172033;color:white;text-align:center;padding:20px}main{max-width:620px;margin:auto;background:#26344f;padding:22px;border-radius:18px}button{padding:14px 24px;border:0;border-radius:12px;font-size:18px;background:#ffd166}#target{font-size:30px;margin:24px auto;padding:26px;display:inline-block;background:#287b65;border-radius:50%;cursor:pointer}small{color:#cbd5e1}</style><main><h1>$safeName</h1><p>$safeSpec</p><h2>بازی واکنش سریع</h2><p>روی هدف بزن و امتیاز بگیر!</p><div id="target" onclick="hit()">★</div><p>امتیاز: <b id="score">0</b></p><p id="time">زمان: 30</p><button onclick="start()">شروع بازی</button><small><p>نمونهٔ اولیهٔ تولیدشده توسط InWorking</p></small></main><script>let score=0,left=30,timer=null;function hit(){if(left<=0)return;score++;document.getElementById('score').textContent=score;let t=document.getElementById('target');t.style.transform='translate('+((Math.random()*100)-50)+'px,'+((Math.random()*50)-25)+'px)'}function start(){clearInterval(timer);score=0;left=30;document.getElementById('score').textContent=0;document.getElementById('time').textContent='زمان: '+left;timer=setInterval(()=>{left--;document.getElementById('time').textContent='زمان: '+left;if(left<=0)clearInterval(timer)},1000)}</script></html>"""
    }

    private fun setup() {
        val options = arrayOf("ذخیره صفحه فعلی در نشانک‌ها", "نمایش / مدیریت نشانک‌ها", "Export نشانک‌ها (JSON)",
            "انتخاب فونت صفحه‌ها", "بازنشانی اندازه متن", "تغییر حالت موبایل / دسکتاپ", "روشن / خاموش کردن Low Power", "تنظیمات Low Power", "صفحه اصلی ChatGPT", "اطلاعات InWorking", "تنظیم GitHub و گزارش Build", "Web Finder | جستجوی اینترنتی فایل‌ها", "Games Online | بازی آنلاین، بازی با هوش مصنوعی و ساخت بازی", "Decrease Internet")
        AlertDialog.Builder(this).setTitle("Setup").setItems(options) { _, i ->
            when (i) {
                0 -> addFavorite()
                1 -> showFavorites()
                2 -> exportFavorites()
                3 -> chooseFont()
                4 -> current()?.evaluateJavascript("document.body.style.zoom='1'", null)
                5 -> {
                    val desktop = !prefs.getBoolean("desktop_mode", false)
                    prefs.edit().putBoolean("desktop_mode", desktop).apply()
                    tabs.forEach { tab ->
                        tab.web.settings.userAgentString = if (desktop) desktopUserAgent else mobileChromeUserAgent()
                        tab.web.reload()
                    }
                    toast(if (desktop) "حالت دسکتاپ فعال شد" else "حالت موبایل فعال شد")
                }
                6 -> toggleLowPower()
                7 -> lowPowerSetup()
                8 -> { address.setText("https://chatgpt.com/"); navigate() }
                9 -> AlertDialog.Builder(this).setMessage("InWorking Android Browser").setPositiveButton("باشه", null).show()
                10 -> configureGitHubBuild()
                11 -> showWebFileFinder()
                12 -> showGamesOnline()
                13 -> decreaseInternetSetup()
            }
        }.setNegativeButton("بستن", null).show()
    }
    override fun onActivityResult(requestCode:Int,resultCode:Int,data:Intent?){
        super.onActivityResult(requestCode,resultCode,data)
        if (requestCode == senderFilesRequest) {
            if (resultCode == RESULT_OK && data != null) {
                senderPendingUris.clear()
                val clip = data.clipData
                if (clip != null) for (i in 0 until clip.itemCount) senderPendingUris.add(clip.getItemAt(i).uri)
                else data.data?.let { senderPendingUris.add(it) }
                senderPendingUris.forEach { uri -> try { contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION) } catch (_: Exception) {} }
                if (senderPendingUris.isEmpty()) toast("فایلی انتخاب نشد") else requestSenderAuthorization()
            } else toast("انتخاب فایل لغو شد")
            return
        }
        if (requestCode == senderFolderRequest) {
            if (resultCode == RESULT_OK && data?.data != null) {
                senderPendingTree = data.data
                try { contentResolver.takePersistableUriPermission(data.data!!, Intent.FLAG_GRANT_READ_URI_PERMISSION) } catch (_: Exception) {}
                requestSenderAuthorization()
            } else toast("انتخاب پوشه لغو شد")
            return
        }
        if (requestCode == senderAuthorizationRequest) {
            if (resultCode == RESULT_OK && data != null) {
                try {
                    val result = Identity.getAuthorizationClient(this).getAuthorizationResultFromIntent(data)
                    senderAccessToken = result.accessToken
                    if (!senderAccessToken.isNullOrBlank()) startSenderUpload() else toast("Google اجازه دسترسی صادر نکرد")
                } catch (e: Exception) { toast("تأیید Google ناموفق بود: ${e.message}") }
            } else toast("اجازه دسترسی Google رد یا لغو شد")
            return
        }
        if (requestCode == textEditorOpenRequest) {
            if (resultCode == RESULT_OK && data?.data != null) readTextDocument(data.data!!)
            else toast("انتخاب فایل لغو شد")
            return
        }
        if (requestCode == fileCreatorSaveRequest) {
            val content = pendingFileCreatorContent
            if (resultCode == RESULT_OK && data?.data != null && content != null) {
                try {
                    contentResolver.openOutputStream(data.data!!, "wt")?.bufferedWriter(Charsets.UTF_8)?.use { it.write(content) }
                        ?: throw IllegalStateException("مسیر ذخیره قابل نوشتن نیست")
                    toast("فایل ${pendingFileCreatorName} ذخیره شد")
                    updateProjectReport("File Creator: فایل ${pendingFileCreatorName} در حافظه دستگاه ذخیره شد")
                } catch (e: Exception) { toast("ذخیره فایل ناموفق بود: ${e.message}") }
            } else toast("ذخیره فایل لغو شد")
            return
        }
        if (requestCode == textEditorSaveRequest) {
            val content = pendingTextEditorContent
            pendingTextEditorContent = null
            if (resultCode == RESULT_OK && data?.data != null && content != null) {
                try {
                    contentResolver.openOutputStream(data.data!!, "wt")?.bufferedWriter(Charsets.UTF_8)?.use { it.write(content) }
                        ?: throw IllegalStateException("مسیر ذخیره قابل نوشتن نیست")
                    toast("فایل با موفقیت ذخیره شد")
                    updateProjectReport("فایل متنی ${pendingTextEditorName} در حافظه دستگاه ذخیره شد")
                } catch (e: Exception) { toast("ذخیره فایل ناموفق بود: ${e.message}") }
            } else toast("ذخیره فایل لغو شد")
            return
        }
        if (requestCode == cloudflareIndexSaveRequest) {
            val source = pendingCloudflareIndexSource
            pendingCloudflareIndexSource = null
            if (resultCode == RESULT_OK && data?.data != null && source != null) {
                try {
                    contentResolver.openOutputStream(data.data!!)?.bufferedWriter(Charsets.UTF_8)?.use { it.write(source) }
                    showIndexResult(true, "آخرین کد کامل Worker «$pendingCloudflareIndexScript» ذخیره شد.")
                    updateProjectReport("آخرین Index مربوط به $pendingCloudflareIndexScript دانلود و ذخیره شد")
                } catch (e: Exception) { showIndexResult(false, "ذخیره Index ناموفق بود: ${e.message}") }
            } else showIndexResult(false, "ذخیره فایل لغو شد.")
        }
        if (requestCode == cloudflareIndexOpenRequest) {
            if (resultCode == RESULT_OK && data?.data != null) deploySelectedCloudflareIndex(data.data!!)
            else showIndexResult(false, "انتخاب فایل لغو شد.")
        }
        if(requestCode==fileRequest){fileCallback?.onReceiveValue(WebChromeClient.FileChooserParams.parseResult(resultCode,data));fileCallback=null}
        if (requestCode == visionImageRequest && resultCode == RESULT_OK && data?.data != null) {
            selectedVisionImage = data.data
            try { contentResolver.takePersistableUriPermission(data.data!!, Intent.FLAG_GRANT_READ_URI_PERMISSION) } catch (_: Exception) {}
            toast("تصویر انتخاب شد؛ اکنون دکمه ارسال را بزنید")
        }
        if(requestCode==saveAsRequest){
            val item = pendingSaveAs; pendingSaveAs = null
            if(resultCode==RESULT_OK && data?.data!=null && item!=null) saveAsToUri(item,data.data!!)
            else if(item!=null) toast("ذخیره لغو شد")
        }
        if(requestCode==pageSaveRequest){
            val item=pendingPageSave; pendingPageSave=null
            if(resultCode==RESULT_OK && data?.data!=null && item!=null) writePageToUri(item,data.data!!)
            else if(item!=null) toast("ذخیره صفحه لغو شد")
        }
        if (requestCode == smsConsentRequest) {
            if (resultCode == RESULT_OK) acceptSmsCode(data?.getStringExtra(SmsRetriever.EXTRA_SMS_MESSAGE))
            else { pendingOtpHost = null; toast("تأیید دریافت پیامک لغو شد") }
        }
        if(requestCode==blobSaveAsRequest){
            val file=pendingBlobFile; pendingBlobFile=null
            if(resultCode==RESULT_OK && data?.data!=null && file!=null) copyBlobToUri(file,data.data!!)
            else { file?.delete(); if(file!=null) toast("ذخیره دانلود لغو شد") }
        }
        if (requestCode == gameHtmlExportRequest) {
            val html = pendingGameHtml; pendingGameHtml = null
            if (resultCode == RESULT_OK && data?.data != null && html != null) {
                try { contentResolver.openOutputStream(data.data!!)?.bufferedWriter(Charsets.UTF_8)?.use { it.write(html) }; toast("نمونهٔ بازی ذخیره شد") }
                catch (e: Exception) { toast("ذخیرهٔ بازی ناموفق بود: ${e.message}") }
            } else toast("ذخیرهٔ بازی لغو شد")
        }
        if(requestCode==documentExportRequest) {
            val json = pendingExportJson
            pendingExportJson = null
            if(resultCode == RESULT_OK && data?.data != null && json != null) {
                try {
                    contentResolver.openOutputStream(data.data!!)?.bufferedWriter(Charsets.UTF_8)?.use { it.write(json) }
                    toast("فایل نشانک‌ها ذخیره شد")
                } catch (e: Exception) { toast("ذخیره خروجی ناموفق بود: ${e.message}") }
            }
        }
    }
    override fun onRequestPermissionsResult(requestCode: Int, permissions: Array<out String>, grantResults: IntArray) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode == webMediaPermissionRequest) {
            val request = pendingWebPermission
            pendingWebPermission = null
            if (request != null) {
                val allGranted = grantResults.isNotEmpty() && grantResults.all { it == PackageManager.PERMISSION_GRANTED }
                if (allGranted) request.grant(request.resources) else request.deny()
            }
        }
    }

    override fun onPause() {
        appInBackground = true
        tabs.forEach { it.web.onPause() }
        super.onPause()
    }
    override fun onResume() {
        super.onResume()
        appInBackground = false
        refreshGitHubBuildStatus()
        tabs.forEachIndexed { index, tab ->
            if (index == active) tab.web.onResume()
            else if (lowPowerEnabled() && prefs.getBoolean("low_power_pause_tabs", true)) tab.web.onPause()
        }
    }
    override fun onBackPressed(){val w=current();if(w?.canGoBack()==true)w.goBack()else if(tabs.size>1)closeTab()else super.onBackPressed()}
    override fun onDestroy(){
        downloadHandler.removeCallbacksAndMessages(null)
        internetMeterHandler.removeCallbacksAndMessages(null)
        internetMeterText = null
        newsHandler.removeCallbacksAndMessages(null)
        githubHandler.removeCallbacksAndMessages(null)
        sctRunning = false
        sctSessionId++
        sctHandler.removeCallbacksAndMessages(null)
        githubExecutor.shutdownNow()
        sctExecutor.shutdownNow()
        newsExecutor.shutdownNow()
        if (smsReceiverRegistered) try { unregisterReceiver(smsConsentReceiver) } catch (_: Exception) {}
        tabs.forEach{it.web.destroy()}
        downloadExecutor.shutdown()
        super.onDestroy()
    }
    private fun button(label:String,size:Float,bg:Int,action:()->Unit)=Button(this).apply{text=label;textSize=size;isAllCaps=false;setTextColor(Color.rgb(20,52,76));setPadding(dp(1),0,dp(1),0);minWidth=0;minimumWidth=0;minHeight=0;minimumHeight=0;setBackgroundColor(bg);setOnClickListener{action()}}
    private fun weight(w:Float,h:Int)=LinearLayout.LayoutParams(0,dp(h),w)
    private fun dp(v:Int)=(v*resources.displayMetrics.density).toInt()
    private fun toast(s:String)=Toast.makeText(this,s,Toast.LENGTH_SHORT).show()
}
