package com.example.safeexambrowser

import android.content.Context
import android.content.Intent
import android.os.*
import android.view.View
import android.widget.*
import androidx.activity.OnBackPressedCallback
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import org.json.JSONObject
import java.util.Locale
import android.view.LayoutInflater

class PenaltyActivity : AppCompatActivity() {
    private val stateManager by lazy { ExamStateManager(this) }
    private var countDownTimer: CountDownTimer? = null
    private var tapCount = 0
    private var isFocusReady = false
    private var isBypassing = false
    private var isExiting = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_penalty)

        stateManager.isPenalized = true

        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                Toast.makeText(this@PenaltyActivity, "Selesaikan penalti!", Toast.LENGTH_SHORT).show()
            }
        })

        val isNew = intent.getBooleanExtra("IS_NEW_VIOLATION", false)
        if (isNew) {
            stateManager.violationCount += 1
            intent.removeExtra("IS_NEW_VIOLATION")
        }

        setupPenaltyLogic(isNewViolation = isNew)

        findViewById<TextView>(R.id.tvViolation).setOnClickListener {
            tapCount++
            if (tapCount >= 5) {
                isBypassing = true
                showTeacherBypassDialog()
                tapCount = 0
            }
        }

        Handler(Looper.getMainLooper()).postDelayed({
            isFocusReady = true
        }, 2000)

        findViewById<Button>(R.id.btnBackToExam).setOnClickListener {
            exitPenaltyNormal()
        }
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (isExiting) return

        val pm = getSystemService(Context.POWER_SERVICE) as PowerManager
        if (!hasFocus && pm.isInteractive && !isBypassing && isFocusReady && stateManager.isInExam) {
            stateManager.violationCount += 1
            Toast.makeText(this, "Mencoba kabur? Hukuman bertambah!", Toast.LENGTH_LONG).show()
            setupPenaltyLogic(isNewViolation = true)
        }
    }

    private fun setupPenaltyLogic(isNewViolation: Boolean) {
        val count = stateManager.violationCount
        val tvViolation = findViewById<TextView>(R.id.tvViolation)
        val btnBack = findViewById<Button>(R.id.btnBackToExam)
        val tvSelesai = findViewById<TextView>(R.id.tvStatusSelesai)
        val ivBubble = findViewById<ImageView>(R.id.ivBubbleConverted)
        val groupCatatan = findViewById<LinearLayout>(R.id.groupCatatan)

        tvViolation.text = "Jumlah Pelanggaran: ${count}x"

        val now = System.currentTimeMillis()
        val durationToAdd = if (count <= 1) 3 * 60 * 1000L else 10 * 60 * 1000L

        if (isNewViolation) {
            val sisa = if (stateManager.penaltyEndTime > now) stateManager.penaltyEndTime - now else 0L
            stateManager.penaltyEndTime = now + sisa + durationToAdd
        } else if (stateManager.penaltyEndTime <= now) {
            stateManager.penaltyEndTime = now + durationToAdd
        }

        val finalDuration = stateManager.penaltyEndTime - now

        if (finalDuration > 0) {
            tvViolation.visibility = View.VISIBLE
            ivBubble?.visibility = View.VISIBLE
            groupCatatan?.visibility = View.VISIBLE
            btnBack.visibility = View.GONE
            tvSelesai.visibility = View.GONE
            startTimer(finalDuration)
        } else {
            showFinishUI()
        }
    }

    private fun startTimer(duration: Long) {
        countDownTimer?.cancel()
        countDownTimer = object : CountDownTimer(duration, 1000) {
            override fun onTick(ms: Long) {
                val sec = ms / 1000
                findViewById<TextView>(R.id.tvTimer).text = String.format(Locale.getDefault(), "00:%02d:%02d", sec / 60, sec % 60)
            }
            override fun onFinish() { showFinishUI() }
        }.start()
    }

    private fun showFinishUI() {
        findViewById<TextView>(R.id.tvTimer).text = "00:00:00"
        findViewById<TextView>(R.id.tvViolation).visibility = View.GONE
        findViewById<ImageView>(R.id.ivBubbleConverted)?.visibility = View.GONE
        findViewById<LinearLayout>(R.id.groupCatatan)?.visibility = View.GONE
        findViewById<TextView>(R.id.tvStatusSelesai).visibility = View.VISIBLE
        findViewById<Button>(R.id.btnBackToExam).visibility = View.VISIBLE
    }

    private fun showTeacherBypassDialog() {
        val inflater = LayoutInflater.from(this)
        val dialogView: View = inflater.inflate(R.layout.layout_dialog_token, null)
        val dialog = AlertDialog.Builder(this).setCancelable(false).setView(dialogView).create()
        val etInput = dialogView.findViewById<EditText>(R.id.etTokenInput)

        dialogView.findViewById<Button>(R.id.btnOk).setOnClickListener {
            val passInput = etInput.text.toString().trim()
            val json = try { JSONObject(stateManager.configData ?: "{}") } catch (e: Exception) { JSONObject() }
            val passGuru = json.optString("teacher_password", "gurusukawati123")

            if (passInput == "RESET99" || passInput == passGuru) {
                isExiting = true
                stateManager.resetViolation()
                dialog.dismiss()
                goToExam()
            } else {
                Toast.makeText(this, "Password Salah!", Toast.LENGTH_SHORT).show()
            }
        }

        dialogView.findViewById<Button>(R.id.btnCancel).setOnClickListener {
            isBypassing = false
            dialog.dismiss()
        }
        dialog.show()
    }

    private fun exitPenaltyNormal() {
        isExiting = true
        stateManager.isPenalized = false
        stateManager.penaltyEndTime = 0L

        try { stopLockTask() } catch (e: Exception) {}

        val intent = Intent(this, ExamActivity::class.java)
        intent.putExtra("FROM_PENALTY", true)
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        startActivity(intent)
        finish()
    }

    private fun goToExam() {
        isExiting = true
        stateManager.isPenalized = false
        stateManager.penaltyEndTime = 0L
        try { stopLockTask() } catch (e: Exception) {}

        val intent = Intent(this, ExamActivity::class.java)
        intent.putExtra("FROM_PENALTY", true)
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        startActivity(intent)
        finish()
    }

    override fun onDestroy() {
        countDownTimer?.cancel()
        super.onDestroy()
    }
}