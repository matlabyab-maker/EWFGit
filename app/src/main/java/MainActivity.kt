package com.ewfgit.app

import android.app.Activity
import android.app.AlertDialog
import android.graphics.Color
import android.graphics.Typeface
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.widget.*
import android.graphics.drawable.GradientDrawable

class MainActivity : Activity() {
    private val pink = Color.rgb(249, 224, 237)
    private val panel = Color.rgb(255, 250, 253)
    private val blue = Color.rgb(25, 91, 220)
    private val purple = Color.rgb(112, 35, 190)
    private val red = Color.rgb(235, 35, 50)
    private val green = Color.rgb(25, 170, 65)
    private val orange = Color.rgb(245, 132, 10)
    private val teal = Color.rgb(0, 155, 150)
    private val textColor = Color.rgb(35, 32, 42)
    private lateinit var root: LinearLayout
    private lateinit var repoList: LinearLayout
    private lateinit var fileList: LinearLayout
    private val repos = mutableListOf("EWFGit", "InWorking", "SBB", "InToGitHub", "AndroidTG")
    private val selectedRepos = mutableSetOf<String>()
    private val selectedItems = mutableSetOf<String>()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        buildUi()
    }

    private fun bg(color: Int, radius: Float = 12f, stroke: Int = Color.LTGRAY): GradientDrawable =
        GradientDrawable().apply {
            setColor(color); cornerRadius = radius
            setStroke(1, stroke)
        }

    private fun buildUi() {
        val scroll = ScrollView(this).apply { setBackgroundColor(pink) }
        root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(10, 8, 10, 14)
            setBackgroundColor(pink)
        }
        scroll.addView(root)
        setContentView(scroll)

        val header = TextView(this).apply {
            text = "🐙  EWFGit"
            textSize = 27f; setTextColor(Color.WHITE); typeface = Typeface.DEFAULT_BOLD
            gravity = Gravity.CENTER_VERTICAL
            setPadding(16, 10, 12, 10); background = bg(purple, 14f, purple)
        }
        root.addView(header, matchWrap())

        val projectCard = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL; background = bg(Color.rgb(239,255,235), 12f, green)
            setPadding(10, 8, 10, 8)
        }
        val projectTitle = TextView(this).apply {
            text = "پروژه بازشده: EWFGit     [Close]"
            textSize = 17f; typeface = Typeface.DEFAULT_BOLD; setTextColor(textColor)
            setOnClickListener { projectCard.visibility = View.GONE }
        }
        projectCard.addView(projectTitle)
        projectCard.addView(label("Owner: —   •   Visibility: —   •   URL: پس از اتصال نمایش داده می‌شود", 12f))
        root.addView(projectCard, matchWrap())
        projectCard.visibility = View.GONE

        root.addView(searchRow("🌐  Search GitHub...", "🔎", "جستجو در GitHub در مرحله اتصال فعال می‌شود."))
        root.addView(searchRow("📁  Search in Project...", "🔎", "جستجوی پروژه پس از اتصال به مخزن فعال می‌شود."))

        val repoActions = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        repoActions.addView(action("▦  My Projects (All)", blue) { showInfo("فهرست مخازن پس از اتصال GitHub بارگذاری می‌شود.") }, weightParams())
        repoActions.addView(action("📄  List .txt", purple) { exportList() }, weightParams())
        repoActions.addView(action("🗑 Delete", red) { deleteSelectedRepos() }, weightParams())
        root.addView(repoActions, matchWrap())

        val columns = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        val left = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL; background = bg(panel); setPadding(5,5,5,5)
        }
        left.addView(sectionHeader("My Repositories"))
        repoList = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        left.addView(repoList)
        val right = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL; background = bg(panel); setPadding(5,5,5,5)
        }
        right.addView(sectionHeader("EWFGit /"))
        fileList = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        right.addView(fileList)
        columns.addView(left, LinearLayout.LayoutParams(0, -2, 1f).apply { marginEnd = 4 })
        columns.addView(right, LinearLayout.LayoutParams(0, -2, 1f).apply { marginStart = 4 })
        root.addView(columns, matchWrap())
        refreshRepos()
        refreshFiles()

        val actions1 = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        actions1.addView(action("Delete", red) { showInfo("موارد انتخاب‌شده حذف می‌شوند؛ اتصال GitHub هنوز پیاده‌سازی نشده است.") }, weightParams())
        actions1.addView(action("Replace", green) { showInfo("جایگزینی فایل پس از اتصال GitHub فعال می‌شود.") }, weightParams())
        actions1.addView(action("Download", blue) { showInfo("دانلود مخزن پس از اتصال GitHub فعال می‌شود.") }, weightParams())
        actions1.addView(action("History Commits", purple) { showInfo("تاریخچه Commit و دانلود نسخه‌ها در مرحله اتصال فعال می‌شود.") }, weightParams())
        root.addView(actions1, matchWrap())

        val actions2 = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        actions2.addView(action("Load Project", green) { showInfo("بارگذاری پروژه از مخزن انتخاب‌شده.") }, weightParams())
        actions2.addView(action("Rename", orange) { showInfo("تغییر نام پس از اتصال GitHub فعال می‌شود.") }, weightParams())
        actions2.addView(action("Add File", blue) { showInfo("انتخاب فایل دستگاه؛ اتصال و بارگذاری GitHub در مرحله بعد.") }, weightParams())
        actions2.addView(action("Add Folder", teal) { showInfo("انتخاب پوشه دستگاه؛ بارگذاری GitHub در مرحله بعد.") }, weightParams())
        root.addView(actions2, matchWrap())

        addCollapsible("＋  Create Project") {
            addInput("Project name")
            addChoice("Visibility", listOf("Public", "Private"))
            addChoice("Initialize", listOf("README.md", ".gitignore", "License"))
            addButton("Create Project", green) { showInfo("ساخت مخزن پس از اتصال امن به GitHub فعال می‌شود.") }
        }
        addCollapsible("⬇  Download Version / Build") {
            addButton("Download selected version / build", blue) { showInfo("دریافت نسخه‌ها و خروجی Actions در مرحله اتصال فعال می‌شود.") }
        }
        addCollapsible("＋  Add from Device / Google Drive") {
            addButton("Choose from device", blue) { showInfo("انتخاب‌گر فایل دستگاه در مرحله بعد اضافه می‌شود.") }
            addButton("Google Drive", teal) { showInfo("اتصال Google Drive در مرحله بعد اضافه می‌شود.") }
        }
        addCollapsible("☁  Add from Cloud (OneDrive / Other)") {
            addButton("OneDrive", teal) { showInfo("اتصال OneDrive در مرحله بعد اضافه می‌شود.") }
            addButton("Choose second cloud service", blue) { showInfo("نام سرویس ابری دوم باید مشخص شود.") }
        }
        addCollapsible("⚙  GitHub Setup / Developer Token") {
            addInput("Personal Access Token")
            addButton("Connect / Verify", blue) { showInfo("ورود امن و ارتباط واقعی با GitHub هنوز پیاده‌سازی نشده است؛ توکن را در نسخه آزمایشی وارد نکنید.") }
        }
        root.addView(label("EWFGit • UI prototype 1.0 — GitHub API actions pending", 11f))
    }

    private fun refreshRepos() {
        repoList.removeAllViews()
        repos.forEach { name ->
            val row = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
                setPadding(4, 5, 4, 5); background = bg(if (selectedRepos.contains(name)) Color.rgb(220,238,255) else panel, 7f)
            }
            val title = TextView(this).apply {
                text = "🐙  $name\n     Repository"
                textSize = 14f; setTextColor(textColor); setOnClickListener {
                    projectCardVisible(); showInfo("مخزن $name انتخاب شد. اتصال واقعی در مرحله بعد اضافه می‌شود.")
                }
            }
            row.addView(title, LinearLayout.LayoutParams(0, -2, 1f))
            val check = CheckBox(this).apply {
                isChecked = selectedRepos.contains(name)
                setOnCheckedChangeListener { _, checked ->
                    if (checked) selectedRepos.add(name) else selectedRepos.remove(name)
                }
            }
            row.addView(check)
            repoList.addView(row)
        }
    }

    private fun refreshFiles() {
        val entries = listOf("📁  app", "📁  gradle", "📄  build.gradle.kts", "📄  settings.gradle.kts", "📄  README.md")
        entries.forEach { item ->
            val row = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL; setPadding(3,4,3,4) }
            val tv = TextView(this).apply {
                text = item; textSize = 13f; setTextColor(textColor)
                setOnClickListener { showInfo("نمایش محتوای $item پس از اتصال مخزن فعال می‌شود.") }
            }
            row.addView(tv, LinearLayout.LayoutParams(0, -2, 1f))
            row.addView(CheckBox(this).apply {
                isChecked = selectedItems.contains(item)
                setOnCheckedChangeListener { _, checked -> if (checked) selectedItems.add(item) else selectedItems.remove(item) }
            })
            fileList.addView(row)
        }
    }

    private fun projectCardVisible() {
        // Placeholder hook for expanding selected repository details.
    }

    private fun searchRow(hint: String, buttonText: String, message: String): View {
        val row = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        val edit = EditText(this).apply {
            this.hint = hint; textSize = 13f; setSingleLine(true); background = bg(Color.WHITE)
            setPadding(8, 2, 8, 2)
        }
        row.addView(edit, LinearLayout.LayoutParams(0, dp(46), 1f).apply { marginEnd = 5 })
        row.addView(action(buttonText, blue) { showInfo(message) }, LinearLayout.LayoutParams(dp(58), dp(46)))
        return row
    }

    private fun addCollapsible(title: String, content: () -> Unit) {
        val container = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; background = bg(panel); setPadding(7,5,7,5) }
        val body = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; visibility = View.GONE }
        val head = TextView(this).apply {
            text = "$title                         ▾"; textSize = 15f; typeface = Typeface.DEFAULT_BOLD
            setTextColor(textColor); setPadding(10, 10, 10, 10)
            setOnClickListener { body.visibility = if (body.visibility == View.GONE) View.VISIBLE else View.GONE }
        }
        container.addView(head); container.addView(body)
        root.addView(container, matchWrap())
        val oldRoot = root
        // Content views are added to the expandable body.
        val savedRoot = root
        root = body
        content()
        root = savedRoot
    }

    private fun addInput(hint: String) {
        val edit = EditText(this).apply { this.hint = hint; textSize = 14f; background = bg(Color.WHITE) }
        root.addView(edit, matchWrap())
    }

    private fun addChoice(title: String, choices: List<String>) {
        val spinner = Spinner(this)
        spinner.adapter = ArrayAdapter(this, android.R.layout.simple_spinner_dropdown_item, choices)
        root.addView(label(title, 13f))
        root.addView(spinner, matchWrap())
    }

    private fun addButton(title: String, color: Int, onClick: () -> Unit) {
        root.addView(action(title, color, onClick), matchWrap())
    }

    private fun action(title: String, color: Int, onClick: () -> Unit): TextView =
        TextView(this).apply {
            text = title; textSize = 12f; typeface = Typeface.DEFAULT_BOLD
            setTextColor(Color.WHITE); gravity = Gravity.CENTER
            setPadding(3, 4, 3, 4); background = bg(color, 9f, color)
            minHeight = dp(48); setOnClickListener { onClick() }
        }

    private fun sectionHeader(title: String) = label(title, 15f).apply {
        typeface = Typeface.DEFAULT_BOLD; setPadding(5, 7, 5, 7); background = bg(blue, 8f, blue); setTextColor(Color.WHITE)
    }

    private fun label(text: String, size: Float) = TextView(this).apply {
        this.text = text; textSize = size; setTextColor(textColor); setPadding(5, 5, 5, 5)
    }

    private fun exportList() {
        val report = buildString {
            appendLine("EWFGit - My Projects (All)")
            appendLine("Repository count: ${repos.size}")
            repos.forEach { appendLine("- $it | Status: not connected | Commit details: unavailable") }
        }
        AlertDialog.Builder(this).setTitle("List .txt")
            .setMessage(report)
            .setPositiveButton("OK", null)
            .show()
    }

    private fun deleteSelectedRepos() {
        if (selectedRepos.isEmpty()) {
            showInfo("ابتدا یک یا چند مخزن را انتخاب کنید.")
            return
        }
        val names = selectedRepos.toList()
        AlertDialog.Builder(this)
            .setTitle("تأیید حذف مخزن")
            .setMessage("این عملیات در GitHub دائمی و غیرقابل‌بازگشت است.\nمخازن انتخاب‌شده:\n${names.joinToString("\n")}\n\nدر نمونه فعلی هیچ مخزنی از GitHub حذف نمی‌شود.")
            .setNegativeButton("انصراف", null)
            .setPositiveButton("متوجه شدم", null)
            .show()
    }

    private fun showInfo(message: String) {
        AlertDialog.Builder(this).setMessage(message).setPositiveButton("باشه", null).show()
    }

    private fun matchWrap() = LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(6) }
    private fun weightParams() = LinearLayout.LayoutParams(0, dp(48), 1f).apply { marginEnd = dp(3) }
    private fun dp(value: Int) = (value * resources.displayMetrics.density).toInt()
}
