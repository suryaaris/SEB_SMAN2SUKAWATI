package com.example.safeexambrowser

import android.Manifest
import android.content.*
import android.content.pm.PackageManager
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.Uri
import android.os.*
import android.app.ActivityManager
import android.content.Context
import android.view.LayoutInflater
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.webkit.*
import android.widget.*
import androidx.activity.OnBackPressedCallback
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.*

class ExamActivity : AppCompatActivity() {

    private lateinit var webView: WebView
    private val stateManager by lazy { ExamStateManager(this) }
    private lateinit var tvTime: TextView
    private lateinit var tvBattery: TextView
    private lateinit var tvNetworkStatus: TextView
    private lateinit var layoutLoadingDummy: RelativeLayout
    private var pendingPenaltyRunnable: Runnable? = null
    private var isReturningFromPenalty = false
    private var isLegallyExiting = false
    private var isDialogOpen = false
    private val mainHandler = Handler(Looper.getMainLooper())
    private var startTimeMillis: Long = 0
    private var lastTouchY: Float = 0f
    private val thresholdSwipe = 100

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        if (stateManager.isPenalized) {
            val intent = Intent(this, PenaltyActivity::class.java)
            startActivity(intent)
            finish()
            return
        }

        isReturningFromPenalty = intent.getBooleanExtra("FROM_PENALTY", false)

        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        window.setFlags(WindowManager.LayoutParams.FLAG_SECURE, WindowManager.LayoutParams.FLAG_SECURE)
        setContentView(R.layout.activity_exam)

        if (stateManager.startTime == 0L) {
            stateManager.startTime = System.currentTimeMillis()
        }
        startTimeMillis = stateManager.startTime
        stateManager.isInExam = true
        initViews()
        updateStatusLoop()
        startNetworkUpdates()
        setupWebView()

        isReturningFromPenalty = true
        mainHandler.postDelayed({ isReturningFromPenalty = false }, 3000)

        mainHandler.postDelayed({
            if (stateManager.isInExam && !isLegallyExiting) {
                try { startLockTask() } catch (e: Exception) { }
            }
        }, 1000)

        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                Toast.makeText(this@ExamActivity, "Akses dilarang!", Toast.LENGTH_SHORT).show()
            }
        })
    }

    override fun dispatchTouchEvent(ev: MotionEvent): Boolean {
        lastTouchY = ev.y
        return super.dispatchTouchEvent(ev)
    }

    override fun onResume() {
        super.onResume()
        isLegallyExiting = false
        stateManager.isPenalized = false
        isReturningFromPenalty = true
        mainHandler.postDelayed({ isReturningFromPenalty = false }, 2000)

        if (stateManager.isInExam) {
            try { startLockTask() } catch (e: Exception) { }
        }
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        val pm = getSystemService(Context.POWER_SERVICE) as PowerManager
        val am = getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager

        if (hasFocus) {
            pendingPenaltyRunnable?.let { mainHandler.removeCallbacks(it) }
            pendingPenaltyRunnable = null
        } else {
            if (!isDialogOpen && !isLegallyExiting && stateManager.isInExam && pm.isInteractive) {
                if (isReturningFromPenalty) return

                if (am.lockTaskModeState == ActivityManager.LOCK_TASK_MODE_NONE || !isAppInForeground()) {
                    triggerPenalty()
                    return
                }

                if (lastTouchY < thresholdSwipe) {
                    triggerPenalty()
                    return
                }

                pendingPenaltyRunnable?.let { mainHandler.removeCallbacks(it) }
                pendingPenaltyRunnable = Runnable {
                    if (!this@ExamActivity.hasWindowFocus() && !isDialogOpen && !isReturningFromPenalty) {
                        triggerPenalty()
                    }
                }
                mainHandler.postDelayed(pendingPenaltyRunnable!!, 4000)
            }
        }
    }

    private fun isAppInForeground(): Boolean {
        val activityManager = getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
        val runningAppProcesses = activityManager.runningAppProcesses ?: return false
        for (processInfo in runningAppProcesses) {
            if (processInfo.importance == ActivityManager.RunningAppProcessInfo.IMPORTANCE_FOREGROUND) {
                for (activeProcess in processInfo.pkgList) {
                    if (activeProcess == packageName) return true
                }
            }
        }
        return false
    }

    private fun triggerPenalty() {
        if (stateManager.isPenalized || isLegallyExiting || isReturningFromPenalty) return
        stateManager.isPenalized = true
        val intent = Intent(this, PenaltyActivity::class.java).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
            putExtra("IS_NEW_VIOLATION", true)
        }
        startActivity(intent)
        finish()
    }

    private fun executeExit() {
        isLegallyExiting = true
        stateManager.isInExam = false
        stateManager.startTime = 0L
        stateManager.violationCount = 0
        try { stopLockTask() } catch (e: Exception) { }
        val intent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
        }
        startActivity(intent)
        finish()
    }

    private fun initViews() {
        tvTime = findViewById(R.id.tvTime)
        tvBattery = findViewById(R.id.tvBattery)
        tvNetworkStatus = findViewById(R.id.tvNetworkStatus)
        webView = findViewById(R.id.webView)
        layoutLoadingDummy = findViewById(R.id.layoutLoadingDummy)
        findViewById<ImageButton>(R.id.btnExitExam).setOnClickListener { showExitDialog() }
        findViewById<ImageButton>(R.id.btnRefresh).setOnClickListener {
            layoutLoadingDummy.visibility = View.VISIBLE
            webView.reload()
        }
    }

    private fun setupWebView() {
        webView.settings.apply {
            javaScriptEnabled = true
            domStorageEnabled = true
        }
        webView.webViewClient = object : WebViewClient() {
            override fun onPageFinished(view: WebView?, url: String?) {
                layoutLoadingDummy.visibility = View.GONE
            }
            override fun shouldOverrideUrlLoading(view: WebView?, request: WebResourceRequest?): Boolean {
                val examHost = Uri.parse(stateManager.examUrl).host
                return if (request?.url?.host == examHost) false
                else {
                    Toast.makeText(this@ExamActivity, "Link luar diblokir!", Toast.LENGTH_SHORT).show()
                    true
                }
            }
        }
        webView.loadUrl(stateManager.examUrl)
    }

    private fun showExitDialog() {
        isDialogOpen = true
        val view = LayoutInflater.from(this).inflate(R.layout.layout_dialog_token, null)
        val dialog = AlertDialog.Builder(this).setCancelable(false).setView(view).create()
        val etInput = view.findViewById<EditText>(R.id.etTokenInput)

        var durasiMenit = stateManager.minStayTime
        if (durasiMenit <= 0) {
            val json = try { JSONObject(stateManager.configData ?: "{}") } catch (e: Exception) { JSONObject() }
            durasiMenit = if (json.has("min_stay")) json.optInt("min_stay", 1) else json.optInt("min_stay_time", 1)
        }

        view.findViewById<Button>(R.id.btnOk).setOnClickListener {
            val input = etInput.text.toString().trim()
            if (input == "RESET99" || input == "gurusukawati123" || input == stateManager.exitToken) {
                val sekarang = System.currentTimeMillis()
                val selisihDetik = (sekarang - startTimeMillis) / 1000
                val syaratDetik = durasiMenit * 60

                if (input == "RESET99" || input == "gurusukawati123" || selisihDetik >= syaratDetik) {
                    executeExit()
                    dialog.dismiss()
                } else {
                    val sisa = syaratDetik - selisihDetik
                    Toast.makeText(this, "Sisa: ${sisa / 60}m ${sisa % 60}s", Toast.LENGTH_LONG).show()
                }
            } else {
                Toast.makeText(this, "Token Salah!", Toast.LENGTH_SHORT).show()
            }
        }
        view.findViewById<Button>(R.id.btnCancel).setOnClickListener {
            isDialogOpen = false
            dialog.dismiss()
        }
        dialog.show()
    }

    private fun updateStatusLoop() {
        val runnable = object : Runnable {
            override fun run() {
                if (!isLegallyExiting) {
                    tvTime.text = SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date())
                    val bm = getSystemService(Context.BATTERY_SERVICE) as BatteryManager
                    tvBattery.text = "${bm.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY)}%"
                    mainHandler.postDelayed(this, 1000)
                }
            }
        }
        mainHandler.post(runnable)
    }

    private fun startNetworkUpdates() {
        val runnable = object : Runnable {
            override fun run() {
                if (!isLegallyExiting) {
                    val cm = getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
                    val caps = cm.getNetworkCapabilities(cm.activeNetwork)
                    tvNetworkStatus.text = when {
                        caps == null -> "Offline"
                        caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) -> "WiFi"
                        caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) -> "Data"
                        else -> "Connected"
                    }
                    mainHandler.postDelayed(this, 3000)
                }
            }
        }
        mainHandler.post(runnable)
    }

    private fun checkNetworkPermission() {
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION) != PackageManager.PERMISSION_GRANTED) {
            ActivityCompat.requestPermissions(this, arrayOf(Manifest.permission.ACCESS_FINE_LOCATION), 101)
        }
    }
}