package com.ewfgit.app

import android.app.Activity
import android.app.AlertDialog
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.DocumentsContract
import android.graphics.Color
import android.graphics.Typeface
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import android.view.Gravity
import android.view.View
import android.view.inputmethod.InputMethodManager
import android.widget.*
import android.graphics.drawable.GradientDrawable
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedReader
import java.io.ByteArrayOutputStream
import java.io.InputStreamReader
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.security.KeyStore
import java.util.concurrent.Executors
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

class MainActivity : Activity() {
    private val pink = Color.rgb(249, 224, 237)
    private val panel = Color.rgb(255, 250, 253)
    private val blue = Color.rgb(25, 91, 220)
    private val purple = Color.rgb(112, 35, 190)
    private val red = Color.rgb(205, 35, 55)
    private val green = Color.rgb(25, 145, 65)
    private val orange = Color.rgb(225, 120, 10)
    private val teal = Color.rgb(0, 135, 135)
    private val textColor = Color.rgb(35, 32, 42)
    private val worker = Executors.newSingleThreadExecutor()
    private val main = Handler(Looper.getMainLooper())
    private lateinit var root: LinearLayout
    private lateinit var repoList: LinearLayout
    private lateinit var fileList: LinearLayout
    private lateinit var statusLabel: TextView
    private lateinit var repoSearch: EditText
    private lateinit var fileSearch: EditText
    private lateinit var repoHeader: TextView
    private lateinit var fileHeader: TextView
    private var allRepos = mutableListOf<Repo>()
    private var visibleRepos = mutableListOf<Repo>()
    private var selectedRepo: Repo? = null
    private var currentPath = ""
    private var currentEntries = mutableListOf<RepoEntry>()
    private val selectedRepos = mutableSetOf<String>()
    private val selectedItems = mutableSetOf<String>()
    private var connectedUser = ""
    private val importRequestCode = 7314
    private val exportRequestCode = 7315
    private var pendingExportText = ""
    private var pendingImportRepo: Repo? = null

    data class LocalFile(val path: String, val uri: Uri, val size: Long)
    data class RemoteNode(val type: String, val sha: String)
    data class ImportPlan(
        val filesToAdd: List<LocalFile>,
        val filesToReplace: List<Pair<LocalFile, String>>,
        val folderMatches: List<String>,
        val conflicts: List<String>,
        val skippedLarge: List<String>
    )

    data class Repo(val fullName: String, val owner: String, val name: String, val isPrivate: Boolean, val url: String, val branch: String)
    data class RepoEntry(val name: String, val path: String, val type: String, val downloadUrl: String?)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        buildUi()
        val token = readToken()
        if (!token.isNullOrBlank()) verifyToken(token, false)
    }

    override fun onDestroy() {
        worker.shutdownNow()
        super.onDestroy()
    }

    @Deprecated("Deprecated in Android API 30; retained for broad device compatibility")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (resultCode != Activity.RESULT_OK) return
        val uri = data?.data ?: return
        if (requestCode == exportRequestCode) {
            try { contentResolver.openOutputStream(uri)?.bufferedWriter(Charsets.UTF_8)?.use { it.write(pendingExportText) }; setStatus("List_Report.txt ذخیره شد", green) }
            catch (e: Exception) { setStatus("ذخیره ناموفق: ${shortError(e.message)}", red) }
            return
        }
        if (requestCode != importRequestCode) return
        try {
            contentResolver.takePersistableUriPermission(
                uri,
                Intent.FLAG_GRANT_READ_URI_PERMISSION
            )
        } catch (_: Exception) { }
        val repo = selectedRepo ?: pendingImportRepo
        if (repo == null) {
            showInfo("ابتدا مخزن مقصد را انتخاب کنید.")
            return
        }
        prepareImport(uri, repo)
    }

    private fun bg(color: Int, radius: Float = 12f, stroke: Int = Color.LTGRAY): GradientDrawable =
        GradientDrawable().apply { setColor(color); cornerRadius = radius; setStroke(1, stroke) }

    private fun buildUi() {
        val scroll = ScrollView(this).apply { setBackgroundColor(pink) }
        root = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(10, 8, 10, 14); setBackgroundColor(pink) }
        scroll.addView(root); setContentView(scroll)

        val header = TextView(this).apply {
            text = "🐙  EWFGit"; textSize = 27f; setTextColor(Color.WHITE); typeface = Typeface.DEFAULT_BOLD
            gravity = Gravity.CENTER_VERTICAL; setPadding(16, 10, 12, 10); background = bg(purple, 14f, purple)
        }
        root.addView(header, matchWrap())

        statusLabel = label("وضعیت اتصال: متصل نیست", 13f).apply {
            setTextColor(red); typeface = Typeface.DEFAULT_BOLD; background = bg(Color.WHITE, 9f); setPadding(10, 9, 10, 9)
        }
        root.addView(statusLabel, matchWrap())
        val connectionRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        connectionRow.addView(action("Connect GitHub", blue) { showTokenDialog() }, weightParams())
        connectionRow.addView(action("Refresh", teal) { refreshRepositories() }, weightParams())
        connectionRow.addView(action("Disconnect", red) { disconnect() }, weightParams())
        root.addView(connectionRow, matchWrap())
        root.addView(label("توکن فقط در حافظه خصوصی برنامه و به‌صورت رمزگذاری‌شده ذخیره می‌شود؛ آن را در گفتگو یا فایل عمومی قرار ندهید.", 11f))

        repoSearch = searchEdit("🌐  Search GitHub repositories...")
        root.addView(searchWithButton(repoSearch, "🔎") { filterRepositories() }, matchWrap())
        fileSearch = searchEdit("📁  Search in selected repository...")
        root.addView(searchWithButton(fileSearch, "🔎") { filterFiles() }, matchWrap())

        val repoActions = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        repoActions.addView(action("▦  My Projects (All)", blue) { refreshRepositories() }, weightParams())
        repoActions.addView(action("📄  List .txt", purple) { exportList() }, weightParams())
        repoActions.addView(action("🗑 Delete", red) { deleteSelectedRepos() }, weightParams())
        root.addView(repoActions, matchWrap())

        val columns = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        val left = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; background = bg(panel); setPadding(5,5,5,5) }
        repoHeader = sectionHeader("My Repositories (0)")
        left.addView(repoHeader)
        repoList = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        left.addView(repoList)
        val right = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; background = bg(panel); setPadding(5,5,5,5) }
        fileHeader = sectionHeader("Repository Files")
        right.addView(fileHeader)
        fileList = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        right.addView(fileList)
        columns.addView(left, LinearLayout.LayoutParams(0, -2, 1f).apply { marginEnd = 4 })
        columns.addView(right, LinearLayout.LayoutParams(0, -2, 1f).apply { marginStart = 4 })
        root.addView(columns, matchWrap())
        showRepoMessage("برای دریافت مخازن، ابتدا GitHub را متصل کنید.")
        showFileMessage("پس از انتخاب یک مخزن، فایل‌های آن اینجا نمایش داده می‌شوند.")

        val actions1 = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        actions1.addView(action("Delete", red) { deleteSelectedFiles() }, weightParams())
        actions1.addView(action("Replace", green) { showInfo("جایگزینی فایل در مرحله بعدی فعال می‌شود.") }, weightParams())
        actions1.addView(action("Download", blue) { downloadSelectedRepo() }, weightParams())
        actions1.addView(action("History Commits", purple) { showHistory() }, weightParams())
        root.addView(actions1, matchWrap())

        val actions2 = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        actions2.addView(action("Load Project", green) { selectedRepo?.let { loadPath(it, "") } ?: showInfo("ابتدا یک مخزن انتخاب کنید.") }, weightParams())
        actions2.addView(action("Rename", orange) { showInfo("تغییر نام مخزن در مرحله عملیات نوشتن اضافه می‌شود.") }, weightParams())
        actions2.addView(action("Add File", blue) { showInfo("افزودن فایل در مرحله عملیات نوشتن اضافه می‌شود.") }, weightParams())
        actions2.addView(action("Add Folder", teal) { showInfo("افزودن پوشه در مرحله عملیات نوشتن اضافه می‌شود.") }, weightParams())
        root.addView(actions2, matchWrap())

        addCollapsible("＋  Create Project") {
            addInput("Project name")
            addChoice("Visibility", listOf("Public", "Private"))
            addButton("Create Project", green) { showInfo("ساخت مخزن در مرحله بعدی اضافه می‌شود.") }
        }
        addCollapsible("⬇  Download Version / Build") {
            addButton("Download selected version / build", blue) { downloadSelectedRepo() }
        }
        addCollapsible("＋  Add from Device / Google Drive") {
            addButton("Import Project Folder", blue) { chooseProjectFolder() }
            addButton("Google Drive", teal) { showInfo("اتصال Drive در مرحله جداگانه اضافه می‌شود.") }
        }
        addCollapsible("☁  Add from Cloud (OneDrive / Other)") {
            addButton("OneDrive", teal) { showInfo("اتصال OneDrive در مرحله جداگانه اضافه می‌شود.") }
        }
        addCollapsible("⚙  GitHub Setup / Developer Token") {
            addButton("Create / replace token", blue) { showTokenDialog() }
            root.addView(label("Enter an existing GitHub token manually (paste or type). It is verified before being saved:", 12f), matchWrap())
            val existingTokenInput = EditText(this).apply {
                hint = "Paste or type existing token (ghp_... / github_pat_...)"
                textSize = 13f
                setSingleLine(true)
                inputType = android.text.InputType.TYPE_CLASS_TEXT or android.text.InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD
                background = bg(Color.WHITE)
                setPadding(10, 8, 10, 8)
            }
            root.addView(existingTokenInput, matchWrap())
            addButton("Verify & save existing token", green) {
                val token = existingTokenInput.text.toString().trim()
                if (token.length < 20) {
                    showInfo("Please enter the complete existing GitHub token.")
                } else {
                    (getSystemService(Context.INPUT_METHOD_SERVICE) as InputMethodManager)
                        .hideSoftInputFromWindow(existingTokenInput.windowToken, 0)
                    verifyToken(token, true)
                }
            }
            addButton("Token permissions guide", purple) { showTokenGuide() }
        }
        root.addView(label("EWFGit • GitHub manager 1.2", 11f))
    }

    private fun showTokenDialog() {
        val input = EditText(this).apply {
            hint = "ghp_... یا github_pat_..."; setSingleLine(true); textSize = 14f
            inputType = android.text.InputType.TYPE_CLASS_TEXT or android.text.InputType.TYPE_TEXT_VARIATION_PASSWORD
        }
        val box = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(22, 8, 22, 0); addView(input) }
        AlertDialog.Builder(this).setTitle("Connect to GitHub")
            .setMessage("یک Personal Access Token وارد کنید. برای مشاهده مخازن: Metadata: Read و Contents: Read. برای Import و جایگزینی فایل‌ها: Contents: Read and write لازم است. فقط مخازن موردنیاز را انتخاب کنید.")
            .setView(box).setNegativeButton("Cancel", null)
            .setPositiveButton("Verify & Connect") { _, _ ->
                val token = input.text.toString().trim()
                if (token.length < 20) showInfo("توکن واردشده معتبر به نظر نمی‌رسد.")
                else verifyToken(token, true)
            }.show()
    }

    private fun verifyToken(token: String, save: Boolean) {
        setStatus("در حال بررسی اتصال GitHub...", orange)
        worker.execute {
            try {
                val user = githubGet("https://api.github.com/user", token) as JSONObject
                val login = user.optString("login", "GitHub user")
                val repos = fetchAllRepos(token)
                if (save) saveToken(token)
                main.post {
                    connectedUser = login
                    allRepos = repos
                    setStatus("متصل: @$login  •  ${repos.size} مخزن دریافت شد", green)
                    filterRepositories()
                    Toast.makeText(this, "اتصال GitHub موفق بود", Toast.LENGTH_LONG).show()
                }
            } catch (e: Exception) {
                main.post {
                    setStatus("اتصال ناموفق: ${shortError(e.message)}", red)
                    showInfo("اتصال GitHub انجام نشد.\n${shortError(e.message)}\n\nتوکن ذخیره نشده است؛ مجوزها و اعتبار آن را بررسی کنید.")
                }
            }
        }
    }

    private fun refreshRepositories() {
        val token = readToken()
        if (token.isNullOrBlank()) { showTokenDialog(); return }
        setStatus("در حال دریافت مخازن...", orange)
        worker.execute {
            try {
                val repos = fetchAllRepos(token)
                main.post {
                    allRepos = repos
                    setStatus("متصل: @$connectedUser  •  ${repos.size} مخزن", green)
                    filterRepositories()
                }
            } catch (e: Exception) {
                main.post { setStatus("خطا در دریافت مخازن: ${shortError(e.message)}", red) }
            }
        }
    }

    private fun fetchAllRepos(token: String): MutableList<Repo> {
        val result = mutableListOf<Repo>()
        var page = 1
        while (page <= 10) {
            val url = "https://api.github.com/user/repos?visibility=all&affiliation=owner%2Ccollaborator%2Corganization&sort=updated&per_page=100&page=$page"
            val arr = githubGet(url, token) as JSONArray
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                result.add(Repo(o.optString("full_name"), o.optJSONObject("owner")?.optString("login") ?: "", o.optString("name"), o.optBoolean("private"), o.optString("html_url"), o.optString("default_branch", "main")))
            }
            if (arr.length() < 100) break
            page++
        }
        return result
    }

    private fun githubGet(address: String, token: String): Any {
        val connection = URL(address).openConnection() as HttpURLConnection
        try {
            connection.requestMethod = "GET"
            connection.connectTimeout = 20000
            connection.readTimeout = 25000
            connection.setRequestProperty("Accept", "application/vnd.github+json")
            connection.setRequestProperty("Authorization", "Bearer $token")
            connection.setRequestProperty("X-GitHub-Api-Version", "2022-11-28")
            val code = connection.responseCode
            val stream = if (code in 200..299) connection.inputStream else connection.errorStream
            val body = BufferedReader(InputStreamReader(stream, Charsets.UTF_8)).use { it.readText() }
            if (code !in 200..299) {
                val detail = try { JSONObject(body).optString("message", body) } catch (_: Exception) { body }
                throw IllegalStateException("HTTP $code: $detail")
            }
            return if (body.trimStart().startsWith("[")) JSONArray(body) else JSONObject(body)
        } finally { connection.disconnect() }
    }

    private fun loadPath(repo: Repo, path: String) {
        val token = readToken() ?: run { showTokenDialog(); return }
        setStatus("در حال بارگذاری ${repo.fullName}/${path}...", orange)
        val encodedPath = path.split('/').filter { it.isNotBlank() }.joinToString("/") { URLEncoder.encode(it, "UTF-8").replace("+", "%20") }
        val address = "https://api.github.com/repos/${repo.fullName}/contents" + if (encodedPath.isBlank()) "" else "/$encodedPath"
        worker.execute {
            try {
                val response = githubGet(address, token)
                val entries = mutableListOf<RepoEntry>()
                if (response is JSONArray) {
                    for (i in 0 until response.length()) entries.add(parseEntry(response.getJSONObject(i)))
                } else if (response is JSONObject) {
                    entries.add(parseEntry(response))
                }
                main.post {
                    selectedRepo = repo; currentPath = path; currentEntries = entries
                    fileHeader.text = "${repo.name}/${path}".trimEnd('/')
                    setStatus("@$connectedUser  •  ${repo.fullName}", green)
                    filterFiles()
                }
            } catch (e: Exception) {
                main.post { setStatus("خطا در خواندن فایل‌ها: ${shortError(e.message)}", red); showInfo("دریافت محتویات مخزن ناموفق بود.\n${shortError(e.message)}") }
            }
        }
    }

    private fun parseEntry(o: JSONObject) = RepoEntry(o.optString("name"), o.optString("path"), o.optString("type"), o.optString("download_url").takeIf { it.isNotBlank() && it != "null" })

    private fun filterRepositories() {
        val query = repoSearch.text.toString().trim().lowercase()
        visibleRepos = allRepos.filter { it.fullName.lowercase().contains(query) }.toMutableList()
        repoHeader.text = "My Repositories (${visibleRepos.size}/${allRepos.size})"
        repoList.removeAllViews()
        if (visibleRepos.isEmpty()) { repoList.addView(label(if (allRepos.isEmpty()) "مخزنی دریافت نشده است." else "نتیجه‌ای پیدا نشد.", 12f)); return }
        visibleRepos.forEach { repo ->
            val row = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL; setPadding(3, 5, 3, 5); background = bg(if (selectedRepo?.fullName == repo.fullName) Color.rgb(220,238,255) else panel, 7f) }
            val title = TextView(this).apply {
                text = "🐙  ${repo.name}\n${repo.owner}  •  ${if (repo.isPrivate) "Private" else "Public"}"
                textSize = 12f; setTextColor(textColor); setPadding(3, 3, 3, 3)
                setOnClickListener { selectedRepo = repo; currentPath = ""; loadPath(repo, "") }
                setOnLongClickListener {
                    openRepositoryInManager(repo)
                    true
                }
            }
            row.setOnLongClickListener {
                openRepositoryInManager(repo)
                true
            }
            row.addView(title, LinearLayout.LayoutParams(0, -2, 1f))
            row.addView(CheckBox(this).apply {
                isChecked = selectedRepos.contains(repo.fullName)
                setOnCheckedChangeListener { _, checked -> if (checked) selectedRepos.add(repo.fullName) else selectedRepos.remove(repo.fullName) }
            })
            repoList.addView(row)
        }
    }

    /** Opens the selected GitHub repository at its root in the built-in project manager. */
    private fun openRepositoryInManager(repo: Repo) {
        selectedRepo = repo
        currentPath = ""
        fileSearch.setText("")
        setStatus("در حال باز کردن پروژه ${repo.fullName} در مدیر مخزن...", orange)
        loadPath(repo, "")
    }

    private fun filterFiles() {
        val query = fileSearch.text.toString().trim().lowercase()
        val filtered = currentEntries.filter { it.path.lowercase().contains(query) }
        fileList.removeAllViews()
        if (filtered.isEmpty()) { fileList.addView(label("فایلی برای نمایش نیست.", 12f)); return }
        if (currentPath.isNotBlank()) {
            fileList.addView(action("⬆  .. (Parent folder)", orange) {
                val parent = currentPath.substringBeforeLast('/', "")
                selectedRepo?.let { loadPath(it, parent) }
            }, matchWrap())
        }
        filtered.forEach { entry ->
            val row = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL; setPadding(2, 4, 2, 4) }
            val title = TextView(this).apply {
                text = (if (entry.type == "dir") "📁  " else "📄  ") + entry.name
                textSize = 12f; setTextColor(textColor)
                setOnClickListener {
                    if (entry.type == "dir") selectedRepo?.let { loadPath(it, entry.path) }
                    else showFileDetails(entry)
                }
            }
            row.addView(title, LinearLayout.LayoutParams(0, -2, 1f))
            row.addView(CheckBox(this).apply {
                isChecked = selectedItems.contains(entry.path)
                setOnCheckedChangeListener { _, checked -> if (checked) selectedItems.add(entry.path) else selectedItems.remove(entry.path) }
            })
            fileList.addView(row)
        }
    }

    private fun showFileDetails(entry: RepoEntry) {
        val repo = selectedRepo ?: return
        val message = "Path: ${entry.path}\nType: ${entry.type}\nDownload URL: ${entry.downloadUrl ?: "Not available"}"
        AlertDialog.Builder(this).setTitle(entry.name).setMessage(message)
            .setPositiveButton("OK", null).show()
    }

    private fun showHistory() {
        val repo = selectedRepo ?: run { showInfo("ابتدا یک مخزن انتخاب کنید."); return }
        val token = readToken() ?: return
        setStatus("در حال دریافت تاریخچه Commit...", orange)
        worker.execute {
            try {
                val arr = githubGet("https://api.github.com/repos/${repo.fullName}/commits?per_page=20", token) as JSONArray
                val text = buildString {
                    for (i in 0 until arr.length()) {
                        val o = arr.getJSONObject(i); val commit = o.optJSONObject("commit")
                        append("• ").append(o.optString("sha").take(7)).append(" — ")
                        append(commit?.optJSONObject("author")?.optString("name") ?: "Unknown").append("\n")
                        append(commit?.optJSONObject("message")?.optString("message")?.lineSequence()?.firstOrNull() ?: "").append("\n\n")
                    }
                }
                main.post { setStatus("تاریخچه ${repo.fullName} دریافت شد", green); AlertDialog.Builder(this).setTitle("Recent commits").setMessage(text.ifBlank { "No commits found" }).setPositiveButton("OK", null).show() }
            } catch (e: Exception) { main.post { setStatus("خطای تاریخچه: ${shortError(e.message)}", red) } }
        }
    }

    private fun downloadSelectedRepo() {
        val repo = selectedRepo ?: run { showInfo("ابتدا یک مخزن انتخاب کنید."); return }
        val url = "https://github.com/${repo.fullName}/archive/refs/heads/${repo.branch}.zip"
        AlertDialog.Builder(this).setTitle("Download repository")
            .setMessage("برای دریافت فایل ZIP مخزن، نشانی زیر را در مرورگر باز کنید:\n\n$url")
            .setPositiveButton("Open") { _, _ -> startActivity(android.content.Intent(android.content.Intent.ACTION_VIEW, android.net.Uri.parse(url))) }
            .setNegativeButton("Cancel", null).show()
    }

    private fun deleteSelectedRepos() {
        if (selectedRepos.isEmpty()) { showInfo("ابتدا یک یا چند مخزن را انتخاب کنید."); return }
        val names = selectedRepos.toList()
        AlertDialog.Builder(this).setTitle("Delete ${names.size} repositories?")
            .setMessage("This permanently deletes the selected repositories from GitHub:\n\n${names.joinToString("\n")}\n\nThis cannot be undone.")
            .setNegativeButton("Cancel", null).setPositiveButton("Delete") { _, _ ->
                val token = readToken() ?: return@setPositiveButton
                worker.execute {
                    val failures = mutableListOf<String>()
                    names.forEach { name -> try { githubDelete("https://api.github.com/repos/$name", token) } catch (e: Exception) { failures.add("$name: ${shortError(e.message)}") } }
                    main.post { selectedRepos.clear(); refreshRepositories(); setStatus(if (failures.isEmpty()) "Deleted ${names.size} repositories" else "Delete finished; ${failures.size} failed", if (failures.isEmpty()) green else orange); if (failures.isNotEmpty()) showInfo(failures.joinToString("\n")) }
                }
            }.show()
    }

    private fun deleteSelectedFiles() {
        val repo = selectedRepo ?: run { showInfo("ابتدا یک مخزن انتخاب کنید."); return }
        if (selectedItems.isEmpty()) { showInfo("ابتدا یک یا چند فایل را انتخاب کنید."); return }
        val paths = selectedItems.toList()
        AlertDialog.Builder(this).setTitle("Delete ${paths.size} selected file(s)?")
            .setMessage("GitHub files will be permanently deleted:\n\n${paths.joinToString("\n")}\n\nContinue?")
            .setNegativeButton("Cancel", null).setPositiveButton("Delete") { _, _ ->
                val token = readToken() ?: return@setPositiveButton
                worker.execute {
                    val failures = mutableListOf<String>()
                    paths.forEach { path -> try {
                        val address = "https://api.github.com/repos/${repo.fullName}/contents/${encodePath(path)}?ref=${URLEncoder.encode(repo.branch, "UTF-8")}"
                        val info = githubGet(address, token) as JSONObject
                        githubDelete("https://api.github.com/repos/${repo.fullName}/contents/${encodePath(path)}", token,
                            JSONObject().put("message", "Delete $path via EWFGit").put("sha", info.getString("sha")).put("branch", repo.branch))
                    } catch (e: Exception) { failures.add("$path: ${shortError(e.message)}") }
                    main.post { selectedItems.removeAll(paths.toSet()); loadPath(repo, currentPath); setStatus(if (failures.isEmpty()) "Deleted ${paths.size} file(s)" else "Delete finished; ${failures.size} failed", if (failures.isEmpty()) green else orange); if (failures.isNotEmpty()) showInfo(failures.joinToString("\n")) }
                }
            }.show()
    }

    private fun disconnect() {
        getSharedPreferences("ewfgit_secure", Context.MODE_PRIVATE).edit().clear().apply()
        allRepos.clear(); selectedRepo = null; connectedUser = ""; selectedRepos.clear(); selectedItems.clear()
        setStatus("وضعیت اتصال: قطع شد", red); filterRepositories(); showFileMessage("برای مشاهده فایل‌ها دوباره متصل شوید.")
    }

    private fun exportList() {
        val report = buildString {
            appendLine("EWFGit - My Projects (All)"); appendLine("Repository count: ${allRepos.size}")
            allRepos.forEach { appendLine("- ${it.fullName} | ${if (it.isPrivate) "Private" else "Public"} | ${it.url}") }
        }
        pendingExportText = report
        val intent = Intent(Intent.ACTION_CREATE_DOCUMENT).apply { addCategory(Intent.CATEGORY_OPENABLE); type = "text/plain"; putExtra(Intent.EXTRA_TITLE, "List_Report.txt") }
        startActivityForResult(intent, exportRequestCode)
    }


    private fun chooseProjectFolder() {
        val repo = selectedRepo ?: run {
            showInfo("ابتدا مخزن مقصد را انتخاب کنید.")
            return
        }
        val token = readToken() ?: run { showTokenDialog(); return }
        pendingImportRepo = repo
        val intent = Intent(Intent.ACTION_OPEN_DOCUMENT_TREE).apply {
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION)
        }
        try {
            startActivityForResult(intent, importRequestCode)
        } catch (e: Exception) {
            showInfo("باز کردن انتخاب‌گر پوشه ممکن نیست: ${shortError(e.message)}")
        }
    }

    private fun prepareImport(treeUri: Uri, repo: Repo) {
        val token = readToken() ?: run { showTokenDialog(); return }
        setStatus("در حال بررسی پوشه و مقایسه با مخزن...", orange)
        worker.execute {
            try {
                val localFiles = mutableListOf<LocalFile>()
                val localFolders = mutableSetOf<String>()
                collectLocalTree(treeUri, "", localFiles, localFolders, 0)
                if (localFiles.isEmpty()) throw IllegalStateException("در پوشه انتخاب‌شده فایل قابل واردکردنی پیدا نشد.")
                val treeUrl = "https://api.github.com/repos/${repo.fullName}/git/trees/${encodePath(repo.branch)}?recursive=1"
                val treeResponse = githubGet(treeUrl, token) as JSONObject
                if (treeResponse.optBoolean("truncated")) {
                    throw IllegalStateException("فهرست فایل‌های مخزن ناقص است؛ برای جلوگیری از جایگزینی اشتباه، Import متوقف شد.")
                }
                val remote = mutableMapOf<String, RemoteNode>()
                val remoteTree = treeResponse.optJSONArray("tree") ?: JSONArray()
                for (i in 0 until remoteTree.length()) {
                    val node = remoteTree.getJSONObject(i)
                    remote[node.optString("path")] = RemoteNode(node.optString("type"), node.optString("sha"))
                }

                val folderMatches = localFolders.filter { remote[it]?.type == "tree" }.sorted()
                val blocked = localFolders.filter { remote[it]?.type == "blob" }.toSet()
                val additions = mutableListOf<LocalFile>()
                val replacements = mutableListOf<Pair<LocalFile, String>>()
                val conflicts = mutableListOf<String>()
                val tooLarge = mutableListOf<String>()
                for (folder in blocked) conflicts.add("تداخل نوع پوشه/فایل: $folder (در GitHub فایل است)")
                for (file in localFiles) {
                    if (file.size > 25L * 1024L * 1024L) {
                        tooLarge.add(file.path)
                        continue
                    }
                    val blockedParent = blocked.firstOrNull { file.path.startsWith("$it/") }
                    if (blockedParent != null) {
                        conflicts.add("نادیده گرفته شد: ${file.path} (مسیر والد در GitHub فایل است)")
                        continue
                    }
                    val existing = remote[file.path]
                    when (existing?.type) {
                        "blob" -> replacements.add(file to existing.sha)
                        "tree" -> conflicts.add("تداخل نوع فایل/پوشه: ${file.path} (در GitHub پوشه است)")
                        else -> additions.add(file)
                    }
                }
                val plan = ImportPlan(additions, replacements, folderMatches, conflicts, tooLarge)
                main.post {
                    setStatus("مقایسه انجام شد: ${additions.size} جدید، ${replacements.size} جایگزینی", green)
                    showImportPlan(repo, plan)
                }
            } catch (e: Exception) {
                main.post {
                    setStatus("Import آماده نشد: ${shortError(e.message)}", red)
                    showInfo("مقایسه پروژه با مخزن انجام نشد.\n${shortError(e.message)}")
                }
            }
        }
    }

    private fun collectLocalTree(
        treeUri: Uri,
        relativePath: String,
        files: MutableList<LocalFile>,
        folders: MutableSet<String>,
        depth: Int
    ) {
        if (depth > 30) throw IllegalStateException("عمق پوشه‌ها بیش از حد مجاز است.")
        val parentId = if (relativePath.isBlank()) {
            DocumentsContract.getTreeDocumentId(treeUri)
        } else {
            // Resolve the folder document ID from the accumulated path.
            findDocumentId(treeUri, relativePath)
        }
        val childrenUri = DocumentsContract.buildChildDocumentsUriUsingTree(treeUri, parentId)
        val projection = arrayOf(
            DocumentsContract.Document.COLUMN_DOCUMENT_ID,
            DocumentsContract.Document.COLUMN_DISPLAY_NAME,
            DocumentsContract.Document.COLUMN_MIME_TYPE,
            DocumentsContract.Document.COLUMN_SIZE
        )
        contentResolver.query(childrenUri, projection, null, null, null)?.use { cursor ->
            val idCol = cursor.getColumnIndexOrThrow(DocumentsContract.Document.COLUMN_DOCUMENT_ID)
            val nameCol = cursor.getColumnIndexOrThrow(DocumentsContract.Document.COLUMN_DISPLAY_NAME)
            val typeCol = cursor.getColumnIndexOrThrow(DocumentsContract.Document.COLUMN_MIME_TYPE)
            val sizeCol = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_SIZE)
            while (cursor.moveToNext()) {
                if (files.size >= 2000) throw IllegalStateException("تعداد فایل‌ها از سقف ۲۰۰۰ بیشتر است.")
                val id = cursor.getString(idCol)
                val name = cursor.getString(nameCol)?.trim().orEmpty()
                if (name.isBlank() || name == "." || name == ".." || name.contains("/")) continue
                val path = if (relativePath.isBlank()) name else "$relativePath/$name"
                val mime = cursor.getString(typeCol)
                if (mime == DocumentsContract.Document.MIME_TYPE_DIR) {
                    folders.add(path)
                    collectLocalTree(treeUri, path, files, folders, depth + 1)
                } else {
                    val size = if (sizeCol >= 0 && !cursor.isNull(sizeCol)) cursor.getLong(sizeCol) else -1L
                    val fileUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, id)
                    files.add(LocalFile(path, fileUri, size))
                }
            }
        } ?: throw IllegalStateException("خواندن محتویات پوشه انتخاب‌شده ممکن نیست.")
    }

    private fun findDocumentId(treeUri: Uri, relativePath: String): String {
        var currentId = DocumentsContract.getTreeDocumentId(treeUri)
        for (segment in relativePath.split('/').filter { it.isNotBlank() }) {
            val children = DocumentsContract.buildChildDocumentsUriUsingTree(treeUri, currentId)
            val projection = arrayOf(
                DocumentsContract.Document.COLUMN_DOCUMENT_ID,
                DocumentsContract.Document.COLUMN_DISPLAY_NAME,
                DocumentsContract.Document.COLUMN_MIME_TYPE
            )
            var found: String? = null
            contentResolver.query(children, projection, null, null, null)?.use { cursor ->
                val idCol = cursor.getColumnIndexOrThrow(DocumentsContract.Document.COLUMN_DOCUMENT_ID)
                val nameCol = cursor.getColumnIndexOrThrow(DocumentsContract.Document.COLUMN_DISPLAY_NAME)
                val typeCol = cursor.getColumnIndexOrThrow(DocumentsContract.Document.COLUMN_MIME_TYPE)
                while (cursor.moveToNext()) {
                    if (cursor.getString(nameCol) == segment &&
                        cursor.getString(typeCol) == DocumentsContract.Document.MIME_TYPE_DIR) {
                        found = cursor.getString(idCol)
                        break
                    }
                }
            }
            currentId = found ?: throw IllegalStateException("پوشه محلی پیدا نشد: $relativePath")
        }
        return currentId
    }

    private fun showImportPlan(repo: Repo, plan: ImportPlan) {
        val preview = buildString {
            appendLine("مخزن مقصد: ${repo.fullName}")
            appendLine("فایل‌های جدید: ${plan.filesToAdd.size}")
            appendLine("فایل‌های همنام که قرار است جایگزین شوند: ${plan.filesToReplace.size}")
            appendLine("پوشه‌های همنام که ادغام می‌شوند: ${plan.folderMatches.size}")
            appendLine("موارد ناسازگار و نادیده‌گرفته‌شده: ${plan.conflicts.size}")
            appendLine("فایل‌های بزرگ‌تر از ۲۵ مگابایت: ${plan.skippedLarge.size}")
            if (plan.filesToReplace.isNotEmpty()) {
                appendLine("\nفهرست فایل‌های جایگزین‌شونده:")
                plan.filesToReplace.forEach { appendLine("• ${it.first.path}") }
            }
            if (plan.filesToAdd.isNotEmpty()) {
                appendLine("\nنمونه فایل‌های جدید:")
                plan.filesToAdd.take(20).forEach { appendLine("+ ${it.path}") }
            }
            if (plan.folderMatches.isNotEmpty()) {
                appendLine("\nپوشه‌های موجود حفظ و با محتوای جدید ادغام می‌شوند:")
                plan.folderMatches.forEach { appendLine("📁 ${it}") }
            }
            if (plan.conflicts.isNotEmpty()) {
                appendLine("\nتداخل‌ها:")
                plan.conflicts.forEach { appendLine("! $it") }
            }
            if (plan.skippedLarge.isNotEmpty()) {
                appendLine("\nفایل‌های ردشده:")
                plan.skippedLarge.forEach { appendLine("! $it") }
            }
            appendLine("\nفایل‌های غیرهمنام موجود در GitHub حذف نمی‌شوند.")
        }
        if (plan.filesToAdd.isEmpty() && plan.filesToReplace.isEmpty()) {
            showInfo("$preview\n\nعملیات قابل اجرایی برای Import وجود ندارد.")
            return
        }
        AlertDialog.Builder(this)
            .setTitle("بررسی و تأیید Import")
            .setMessage(preview)
            .setNegativeButton("لغو", null)
            .setPositiveButton("تأیید و شروع Import") { _, _ -> executeImport(repo, plan) }
            .show()
    }

    private fun executeImport(repo: Repo, plan: ImportPlan) {
        val token = readToken() ?: run { showTokenDialog(); return }
        setStatus("در حال ارسال فایل‌ها به GitHub...", orange)
        worker.execute {
            var added = 0
            var replaced = 0
            val errors = mutableListOf<String>()
            var notAttempted = 0
            val all = plan.filesToAdd.map { Triple(it, null as String?, false) } +
                plan.filesToReplace.map { Triple(it.first, it.second, true) }
            for ((file, sha, isReplace) in all) {
                try {
                    val bytes = readFileLimited(file.uri, 25 * 1024 * 1024)

                    val encoded = Base64.encodeToString(bytes, Base64.NO_WRAP)
                    val body = JSONObject()
                        .put("message", if (isReplace) "Replace ${file.path} via EWFGit" else "Add ${file.path} via EWFGit")
                        .put("content", encoded)
                    if (!sha.isNullOrBlank()) body.put("sha", sha)
                    val address = "https://api.github.com/repos/${repo.fullName}/contents/${encodePath(file.path)}"
                    githubPut(address, token, body)
                    if (isReplace) replaced++ else added++
                } catch (e: Exception) {
                    errors.add("${file.path}: ${shortError(e.message)}")
                    val message = e.message.orEmpty()
                    if (message.contains("HTTP 401") || message.contains("HTTP 403")) {
                        notAttempted = all.size - added - replaced - errors.size
                        break
                    }
                }
            }
            main.post {
                val summary = "Import پایان یافت.\nفایل‌های جدید: $added\nفایل‌های جایگزین‌شده: $replaced\nخطاها: ${errors.size}" +
                    if (errors.isNotEmpty()) "\n\n" + errors.take(15).joinToString("\n") else ""
                val finalSummary = summary + if (notAttempted > 0) "\nفایل‌های اجرا‌نشده به‌دلیل خطای دسترسی: $notAttempted" else ""
                setStatus(if (errors.isEmpty()) "Import کامل شد: ${added + replaced} فایل" else "Import با ${errors.size} خطا پایان یافت", if (errors.isEmpty()) green else orange)
                showInfo(finalSummary)
                loadPath(repo, "")
            }
        }
    }

    private fun readFileLimited(uri: Uri, maxBytes: Int): ByteArray {
        val input = contentResolver.openInputStream(uri)
            ?: throw IllegalStateException("خواندن فایل ممکن نیست")
        input.use { stream ->
            val output = ByteArrayOutputStream()
            val buffer = ByteArray(8192)
            var total = 0
            while (true) {
                val count = stream.read(buffer)
                if (count < 0) break
                total += count
                if (total > maxBytes) throw IllegalStateException("فایل از ۲۵ مگابایت بزرگ‌تر است")
                output.write(buffer, 0, count)
            }
            return output.toByteArray()
        }
    }

    private fun encodePath(path: String): String =
        path.split('/').joinToString("/") { URLEncoder.encode(it, "UTF-8").replace("+", "%20") }

    private fun githubPut(address: String, token: String, payload: JSONObject): JSONObject {
        val connection = URL(address).openConnection() as HttpURLConnection
        try {
            connection.requestMethod = "PUT"
            connection.connectTimeout = 20000
            connection.readTimeout = 45000
            connection.doOutput = true
            connection.setRequestProperty("Accept", "application/vnd.github+json")
            connection.setRequestProperty("Authorization", "Bearer $token")
            connection.setRequestProperty("X-GitHub-Api-Version", "2022-11-28")
            connection.setRequestProperty("Content-Type", "application/json; charset=utf-8")
            connection.outputStream.use { it.write(payload.toString().toByteArray(Charsets.UTF_8)) }
            val code = connection.responseCode
            val stream = if (code in 200..299) connection.inputStream else connection.errorStream
            val response = BufferedReader(InputStreamReader(stream, Charsets.UTF_8)).use { it.readText() }
            if (code !in 200..299) {
                val detail = try { JSONObject(response).optString("message", response) } catch (_: Exception) { response }
                throw IllegalStateException("HTTP $code: $detail")
            }
            return JSONObject(response)
        } finally {
            connection.disconnect()
        }
    }

    private fun githubDelete(address: String, token: String, payload: JSONObject? = null) {
        val connection = URL(address).openConnection() as HttpURLConnection
        try {
            connection.requestMethod = "DELETE"; connection.connectTimeout = 20000; connection.readTimeout = 30000
            connection.setRequestProperty("Accept", "application/vnd.github+json")
            connection.setRequestProperty("Authorization", "Bearer $token")
            connection.setRequestProperty("X-GitHub-Api-Version", "2022-11-28")
            if (payload != null) { connection.doOutput = true; connection.setRequestProperty("Content-Type", "application/json; charset=utf-8"); connection.outputStream.use { it.write(payload.toString().toByteArray(Charsets.UTF_8)) } }
            val code = connection.responseCode
            if (code !in 200..299) { val stream = connection.errorStream; val body = stream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() } ?: ""; val detail = try { JSONObject(body).optString("message", body) } catch (_: Exception) { body }; throw IllegalStateException("HTTP $code: $detail") }
        } finally { connection.disconnect() }
    }

    private fun showTokenGuide() {
        showInfo("برای مخازن خصوصی از GitHub > Settings > Developer settings > Personal access tokens استفاده کنید.\nبرای مرور: Metadata: Read و Contents: Read.\nبرای Import و جایگزینی فایل‌ها: Contents: Read and write.\nمخازن موردنیاز را محدود انتخاب کنید و توکن را برای کسی ارسال نکنید.")
    }

    private fun saveToken(token: String) {
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, getOrCreateKey())
        val encrypted = cipher.doFinal(token.toByteArray(Charsets.UTF_8))
        val prefs = getSharedPreferences("ewfgit_secure", Context.MODE_PRIVATE)
        prefs.edit().putString("token_data", Base64.encodeToString(encrypted, Base64.NO_WRAP))
            .putString("token_iv", Base64.encodeToString(cipher.iv, Base64.NO_WRAP)).apply()
    }

    private fun readToken(): String? {
        return try {
            val prefs = getSharedPreferences("ewfgit_secure", Context.MODE_PRIVATE)
            val data = prefs.getString("token_data", null) ?: return null
            val iv = Base64.decode(prefs.getString("token_iv", ""), Base64.NO_WRAP)
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.DECRYPT_MODE, getOrCreateKey(), GCMParameterSpec(128, iv))
            String(cipher.doFinal(Base64.decode(data, Base64.NO_WRAP)), Charsets.UTF_8)
        } catch (_: Exception) { null }
    }

    private fun getOrCreateKey(): SecretKey {
        val store = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        val existing = store.getKey("EWFGitTokenKey", null) as? SecretKey
        if (existing != null) return existing
        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore")
        generator.init(KeyGenParameterSpec.Builder("EWFGitTokenKey", KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM).setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE).setRandomizedEncryptionRequired(true).build())
        return generator.generateKey()
    }

    // Shared information dialog used by the UI actions and error handlers.
    private fun showInfo(message: String) {
        AlertDialog.Builder(this)
            .setMessage(message)
            .setPositiveButton("OK", null)
            .show()
    }

    private fun setStatus(message: String, color: Int) { statusLabel.text = message; statusLabel.setTextColor(color) }
    private fun shortError(message: String?) = (message ?: "Unknown error").take(220)
    private fun showRepoMessage(message: String) { repoList.removeAllViews(); repoList.addView(label(message, 12f)) }
    private fun showFileMessage(message: String) { fileList.removeAllViews(); fileList.addView(label(message, 12f)) }

    private fun searchEdit(hintText: String) = EditText(this).apply { hint = hintText; textSize = 13f; setSingleLine(true); background = bg(Color.WHITE); setPadding(8, 2, 8, 2) }
    private fun searchWithButton(edit: EditText, buttonText: String, onClick: () -> Unit): View {
        val row = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        row.addView(edit, LinearLayout.LayoutParams(0, dp(46), 1f).apply { marginEnd = 5 })
        row.addView(action(buttonText, blue, onClick), LinearLayout.LayoutParams(dp(58), dp(46)))
        return row
    }

    private fun addCollapsible(title: String, content: () -> Unit) {
        val container = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; background = bg(panel); setPadding(7,5,7,5) }
        val body = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; visibility = View.GONE }
        val head = TextView(this).apply { text = "$title                         ▾"; textSize = 15f; typeface = Typeface.DEFAULT_BOLD; setTextColor(textColor); setPadding(10,10,10,10); setOnClickListener { body.visibility = if (body.visibility == View.GONE) View.VISIBLE else View.GONE } }
        container.addView(head); container.addView(body); root.addView(container, matchWrap())
        val savedRoot = root; root = body; content(); root = savedRoot
    }
    private fun addInput(hint: String) { root.addView(EditText(this).apply { this.hint = hint; textSize = 14f; background = bg(Color.WHITE) }, matchWrap()) }
    private fun addChoice(title: String, choices: List<String>) { val spinner = Spinner(this); spinner.adapter = ArrayAdapter(this, android.R.layout.simple_spinner_dropdown_item, choices); root.addView(label(title, 13f)); root.addView(spinner, matchWrap()) }
    private fun addButton(title: String, color: Int, onClick: () -> Unit) { root.addView(action(title, color, onClick), matchWrap()) }
    private fun action(title: String, color: Int, onClick: () -> Unit): TextView = TextView(this).apply { text = title; textSize = 12f; typeface = Typeface.DEFAULT_BOLD; setTextColor(Color.WHITE); gravity = Gravity.CENTER; setPadding(3,4,3,4); background = bg(color,9f,color); minHeight = dp(48); setOnClickListener { onClick() } }
    private fun sectionHeader(title: String) = label(title, 14f).apply { typeface = Typeface.DEFAULT_BOLD; setPadding(5,7,5,7); background = bg(blue,8f,blue); setTextColor(Color.WHITE) }
    private fun label(text: String, size: Float) = TextView(this).apply { this.text = text; textSize = size; setTextColor(textColor); setPadding(5,5,5,5) }
    private fun matchWrap() = LinearLayout.LayoutParams(-1,-2).apply { bottomMargin = dp(6) }
    private fun weightParams() = LinearLayout.LayoutParams(0,dp(48),1f).apply { marginEnd = dp(3) }
    private fun dp(value: Int) = (value * resources.displayMetrics.density).toInt()
}
