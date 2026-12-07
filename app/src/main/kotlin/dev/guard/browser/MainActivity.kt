package dev.guard.browser

import android.annotation.SuppressLint
import android.app.Activity
import android.app.AlertDialog
import android.content.Context
import android.content.Intent
import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Bundle
import android.text.TextUtils
import android.util.TypedValue
import android.view.Gravity
import android.view.KeyEvent
import android.view.View
import android.view.ViewGroup
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputMethodManager
import android.webkit.CookieManager
import android.webkit.JsResult
import android.webkit.ValueCallback
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast

class MainActivity : Activity() {

    companion object {
        private const val FILE_CHOOSER_REQUEST_CODE = 1001

        private val CATEGORIES: LinkedHashMap<String, List<String>> = linkedMapOf(
            "UNIVERSITY" to listOf(
                "riphah.edu.pk",
                "moellim.riphah.edu.pk",
                "portal.riphahfsd.edu.pk",
                "saylaniit.com",
                "saylanimit.com"
            ),
            "PROGRAMMING" to listOf(
                "github.com",
                "stackoverflow.com",
                "developer.mozilla.org",
                "roadmap.sh",
                "freecodecamp.org",
                "leetcode.com",
                "codeforces.com",
                "cses.fi",
            ),
            "DOCUMENTATION" to listOf(
                "docs.python.org",
                "fastapi.tiangolo.com",
                "nextjs.org",
                "react.dev",
                "typescriptlang.org",
                "postgresql.org",
                "prisma.io",
                "docs.docker.com",
                "git-scm.com"
            ),
            "AI & ML" to listOf(
                "huggingface.co",
                "kaggle.com",
                "arxiv.org",
                "pytorch.org",
                "scikit-learn.org",
                "numpy.org",
                "deeplearning.ai",
                "ai.google.dev"
            ),
            "MATHEMATICS" to listOf(
                "wolframalpha.com",
                "3blue1brown.com",
                "desmos.com",
                "geogebra.org",
                "mathworld.wolfram.com",
                "math.stackexchange.com",
                "projecteuler.net",
                "khanacademy.org"
            ),
            "SCIENCE & BIO" to listOf(
                "britannica.com",
                "bio.libretexts.org",
                "ncbi.nlm.nih.gov",
                "chem.libretexts.org"
            ),
            "RESEARCH" to listOf(
                "scholar.google.com",
                "semanticscholar.org",
                "ocw.mit.edu",
                "edx.org"
            ),
            "PRODUCTIVITY" to listOf(
                "notion.so",
                "obsidian.md",
                "ankiweb.net",
                "excalidraw.com"
            ),
            "GERMAN" to listOf(
                "dw.com",
                "learngerman.dw.com",
                "goethe.de",
                "daad.de",
                "make-it-in-germany.com"
            ),
            "ISLAMIC KNOWLEDGE" to listOf(
                "quran.com",
                "sunnah.com"
            )
        )

        private val ALLOWED_DOMAINS: Set<String> = CATEGORIES.values.flatten().toSet()
    }

    private lateinit var webView: WebView
    private lateinit var urlInput: EditText
    private lateinit var progressBar: ProgressBar
    private lateinit var hubScroll: ScrollView
    private lateinit var hubToggleBtn: TextView
    private var filePathCallback: ValueCallback<Array<Uri>>? = null
    private var currentFullUrl: String = ""
    private var hasActivePage: Boolean = false

    private fun dp(value: Int): Int =
        TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, value.toFloat(), resources.displayMetrics).toInt()

    private fun pillBg(fillHex: String, strokeHex: String, radiusDp: Int = 6): GradientDrawable =
        GradientDrawable().apply {
            setColor(Color.parseColor(fillHex))
            setStroke(dp(1), Color.parseColor(strokeHex))
            cornerRadius = dp(radiusDp).toFloat()
        }

    @SuppressLint("SetJavaScriptEnabled")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.statusBarColor = Color.parseColor("#090D16")
        window.navigationBarColor = Color.parseColor("#090D16")

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Color.parseColor("#090D16"))
        }

        // 1. Ultra-slim 38dp terminal top bar
        val topBar = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setBackgroundColor(Color.parseColor("#090D16"))
            setPadding(dp(6), dp(4), dp(6), dp(4))
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(38))
        }

        hubToggleBtn = TextView(this).apply {
            text = "0x"
            typeface = Typeface.MONOSPACE
            setTypeface(typeface, Typeface.BOLD)
            textSize = 12f
            gravity = Gravity.CENTER
            setTextColor(Color.parseColor("#10B981"))
            background = pillBg("#0F172A", "#10B981", 6)
            layoutParams = LinearLayout.LayoutParams(dp(34), dp(28)).apply {
                marginEnd = dp(6)
            }
            setOnClickListener { toggleHub() }
        }

        urlInput = EditText(this).apply {
            hint = "rm0x://domain..."
            typeface = Typeface.MONOSPACE
            textSize = 12f
            setTextColor(Color.parseColor("#E2E8F0"))
            setHintTextColor(Color.parseColor("#64748B"))
            setSingleLine(true)
            ellipsize = TextUtils.TruncateAt.END
            background = pillBg("#111827", "#1E293B", 6)
            setPadding(dp(10), 0, dp(10), 0)
            imeOptions = EditorInfo.IME_ACTION_GO
            layoutParams = LinearLayout.LayoutParams(0, dp(28), 1f)

            setOnFocusChangeListener { _, hasFocus ->
                if (hasFocus) {
                    background = pillBg("#111827", "#10B981", 6)
                    if (currentFullUrl.isNotEmpty()) {
                        setText(currentFullUrl)
                        selectAll()
                    }
                } else {
                    background = pillBg("#111827", "#1E293B", 6)
                    if (currentFullUrl.isNotEmpty()) {
                        setText(compactDisplayUrl(currentFullUrl))
                    }
                }
            }

            setOnEditorActionListener { _, actionId, event ->
                if (actionId == EditorInfo.IME_ACTION_GO ||
                    (event?.keyCode == KeyEvent.KEYCODE_ENTER && event.action == KeyEvent.ACTION_DOWN)
                ) {
                    loadAllowedUrl(text.toString())
                    true
                } else false
            }
        }

        val reloadBtn = TextView(this).apply {
            text = "↻"
            textSize = 15f
            gravity = Gravity.CENTER
            setTextColor(Color.parseColor("#94A3B8"))
            layoutParams = LinearLayout.LayoutParams(dp(30), dp(28)).apply {
                marginStart = dp(4)
            }
            setOnClickListener {
                if (hasActivePage) webView.reload() else loadAllowedUrl(urlInput.text.toString())
            }
        }

        topBar.addView(hubToggleBtn)
        topBar.addView(urlInput)
        topBar.addView(reloadBtn)

        // 2. Slim 2dp progress indicator
        progressBar = ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal).apply {
            max = 100
            progress = 0
            visibility = View.GONE
            progressTintList = ColorStateList.valueOf(Color.parseColor("#10B981"))
            progressBackgroundTintList = ColorStateList.valueOf(Color.parseColor("#090D16"))
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(2))
        }

        // 3. Content container: WebView + Auto-Hiding Categorized Hub
        val contentFrame = FrameLayout(this).apply {
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f)
        }

        webView = WebView(this).apply {
            layoutParams = FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
            settings.javaScriptEnabled = true
            settings.domStorageEnabled = true
            settings.databaseEnabled = true
            settings.setSupportMultipleWindows(false)
            settings.javaScriptCanOpenWindowsAutomatically = false
            settings.allowFileAccess = false
            settings.allowContentAccess = true // Required for assignment PDF picker
            settings.mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
            CookieManager.getInstance().setAcceptCookie(true)

            webViewClient = object : WebViewClient() {
                override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean {
                    val uri = request.url
                    if (!isUrlAllowed(uri)) {
                        showBlockedPage(uri.toString())
                        return true
                    }
                    updateBarAfterReach(uri.toString())
                    return false
                }

                override fun onPageFinished(view: WebView, url: String) {
                    updateBarAfterReach(url)
                }
            }

            webChromeClient = object : WebChromeClient() {
                override fun onProgressChanged(view: WebView?, newProgress: Int) {
                    if (newProgress in 1..99) {
                        progressBar.visibility = View.VISIBLE
                        progressBar.progress = newProgress
                    } else {
                        progressBar.visibility = View.GONE
                    }
                }

                override fun onShowFileChooser(
                    webView: WebView?,
                    filePathCallback: ValueCallback<Array<Uri>>?,
                    fileChooserParams: FileChooserParams?
                ): Boolean {
                    this@MainActivity.filePathCallback?.onReceiveValue(null)
                    this@MainActivity.filePathCallback = filePathCallback

                    val intent = try {
                        fileChooserParams?.createIntent()
                    } catch (e: Exception) {
                        null
                    } ?: Intent(Intent.ACTION_GET_CONTENT).apply {
                        addCategory(Intent.CATEGORY_OPENABLE)
                        type = "application/pdf"
                    }

                    return try {
                        startActivityForResult(intent, FILE_CHOOSER_REQUEST_CODE)
                        true
                    } catch (e: Exception) {
                        this@MainActivity.filePathCallback = null
                        Toast.makeText(this@MainActivity, "Unable to open file picker", Toast.LENGTH_SHORT).show()
                        false
                    }
                }

                override fun onJsAlert(view: WebView?, url: String?, message: String?, result: JsResult?): Boolean {
                    AlertDialog.Builder(this@MainActivity)
                        .setMessage(message)
                        .setPositiveButton("OK") { _, _ -> result?.confirm() }
                        .setOnCancelListener { result?.cancel() }
                        .show()
                    return true
                }
            }
        }

        hubScroll = buildCategorizedHub()

        contentFrame.addView(webView)
        contentFrame.addView(hubScroll)

        root.addView(topBar)
        root.addView(progressBar)
        root.addView(contentFrame)
        setContentView(root)

        val incoming = intent?.data?.toString()
        if (!incoming.isNullOrBlank()) {
            loadAllowedUrl(incoming)
        } else {
            showHub(true)
        }
    }

    private fun buildCategorizedHub(): ScrollView {
        val scroll = ScrollView(this).apply {
            setBackgroundColor(Color.parseColor("#090D16"))
            layoutParams = FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
        }

        val container = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(12), dp(8), dp(12), dp(24))
        }

        for ((category, domains) in CATEGORIES) {
            val header = TextView(this).apply {
                text = "// $category"
                typeface = Typeface.MONOSPACE
                setTypeface(typeface, Typeface.BOLD)
                textSize = 11f
                setTextColor(Color.parseColor("#10B981"))
                setPadding(dp(2), dp(10), 0, dp(6))
            }
            container.addView(header)

            // 2-column compact chip grid per category
            var row: LinearLayout? = null
            domains.forEachIndexed { index, domain ->
                if (index % 2 == 0) {
                    row = LinearLayout(this).apply {
                        orientation = LinearLayout.HORIZONTAL
                        layoutParams = LinearLayout.LayoutParams(
                            ViewGroup.LayoutParams.MATCH_PARENT,
                            ViewGroup.LayoutParams.WRAP_CONTENT
                        ).apply { bottomMargin = dp(6) }
                    }
                    container.addView(row)
                }

                val chip = TextView(this).apply {
                    text = domain
                    typeface = Typeface.MONOSPACE
                    textSize = 11.5f
                    maxLines = 1
                    ellipsize = TextUtils.TruncateAt.END
                    setTextColor(Color.parseColor("#E2E8F0"))
                    background = pillBg("#0F172A", "#1E293B", 6)
                    setPadding(dp(10), dp(8), dp(10), dp(8))
                    layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply {
                        if (index % 2 == 0) marginEnd = dp(6)
                    }
                    setOnClickListener { loadAllowedUrl("https://$domain") }
                }
                row?.addView(chip)

                // Balance odd last item
                if (index == domains.lastIndex && index % 2 == 0) {
                    val spacer = View(this).apply {
                        layoutParams = LinearLayout.LayoutParams(0, 1, 1f)
                    }
                    row?.addView(spacer)
                }
            }
        }

        scroll.addView(container)
        return scroll
    }

    private fun showHub(visible: Boolean) {
        hubScroll.visibility = if (visible) View.VISIBLE else View.GONE
        hubToggleBtn.background = if (visible) {
            pillBg("#10B981", "#10B981", 6)
        } else {
            pillBg("#0F172A", "#10B981", 6)
        }
        hubToggleBtn.setTextColor(
            if (visible) Color.parseColor("#090D16") else Color.parseColor("#10B981")
        )
    }

    private fun toggleHub() {
        val next = hubScroll.visibility != View.VISIBLE
        if (!next && !hasActivePage) return
        showHub(next)
    }

    private fun compactDisplayUrl(fullUrl: String): String {
        val uri = Uri.parse(fullUrl)
        val host = uri.host?.removePrefix("www.") ?: return fullUrl
        val path = uri.path?.takeIf { it != "/" } ?: ""
        return host + path
    }

    private fun updateBarAfterReach(url: String) {
        if (url.startsWith("about:")) return
        currentFullUrl = url
        hasActivePage = true
        showHub(false) // Auto-hide quick links once site is reached
        if (!urlInput.hasFocus()) {
            urlInput.setText(compactDisplayUrl(url))
        }
    }

    private fun hideKeyboard() {
        val imm = getSystemService(Context.INPUT_METHOD_SERVICE) as? InputMethodManager
        imm?.hideSoftInputFromWindow(urlInput.windowToken, 0)
        urlInput.clearFocus()
    }

    @Deprecated("Deprecated in Java")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == FILE_CHOOSER_REQUEST_CODE) {
            val results: Array<Uri>? = when {
                resultCode != RESULT_OK || data == null -> null
                data.data != null -> arrayOf(data.data!!)
                data.clipData != null -> Array(data.clipData!!.itemCount) { i ->
                    data.clipData!!.getItemAt(i).uri
                }
                else -> WebChromeClient.FileChooserParams.parseResult(resultCode, data)
            }
            filePathCallback?.onReceiveValue(results)
            filePathCallback = null
        }
    }

    override fun onNewIntent(intent: Intent?) {
        super.onNewIntent(intent)
        intent?.data?.toString()?.let { loadAllowedUrl(it) }
    }

private fun loadAllowedUrl(raw: String) {
    val trimmed = raw.trim()
    if (trimmed.isEmpty()) return

    val normalized = when {
        trimmed.contains(" ") || !trimmed.contains(".") ->
            "https://www.britannica.com/search?query=${Uri.encode(trimmed)}"
        trimmed.startsWith("http://") || trimmed.startsWith("https://") ->
            trimmed
        else ->
            "https://$trimmed"
    }

    val uri = Uri.parse(normalized)
    hideKeyboard()
    if (isUrlAllowed(uri)) {
        currentFullUrl = normalized
        hasActivePage = true
        showHub(false)
        urlInput.setText(compactDisplayUrl(normalized))
        webView.loadUrl(normalized)
    } else {
        showBlockedPage(normalized)
    }
}

    private fun isUrlAllowed(uri: Uri): Boolean {
        val scheme = uri.scheme?.lowercase() ?: return false
        if (scheme != "https" && scheme != "http") return false
        val host = uri.host?.lowercase()?.trimEnd('.') ?: return false
        return ALLOWED_DOMAINS.any { allowed ->
            val clean = allowed.lowercase().trim().trimEnd('.')
            host == clean || host.endsWith(".$clean")
        }
    }

    private fun showBlockedPage(blockedUrl: String) {
        showHub(false)
        hasActivePage = true
        Toast.makeText(this, "Blocked: domain not in whitelist", Toast.LENGTH_SHORT).show()
        val html = """
            <html><body style="background:#090D16;color:#ef4444;font-family:monospace;padding:28px;">
            <h3>[ACCESS DENIED]</h3>
            <p style="color:#94a3b8;">Domain not whitelisted in RM0x:</p>
            <code style="color:#10B981;word-break:break-all;">${blockedUrl.replace("<", "<")}</code>
            </body></html>
        """.trimIndent()
        webView.loadDataWithBaseURL(null, html, "text/html", "UTF-8", null)
    }

    @Deprecated("Deprecated in Java")
    override fun onBackPressed() {
        if (hubScroll.visibility == View.VISIBLE && hasActivePage) {
            showHub(false)
        } else if (webView.canGoBack()) {
            webView.goBack()
        } else if (hubScroll.visibility != View.VISIBLE) {
            showHub(true)
        } else {
            super.onBackPressed()
        }
    }
}