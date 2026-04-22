package com.example.safeexambrowser

import android.content.Intent
import android.os.Bundle
import android.text.method.HideReturnsTransformationMethod
import android.text.method.PasswordTransformationMethod
import android.view.LayoutInflater
import android.widget.Button
import android.widget.EditText
import android.widget.ImageButton
import android.widget.ImageView
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import org.json.JSONObject

class PreviewActivity : AppCompatActivity() {

    private var isPasswordVisible = false
    private var actualTeacherPassword = ""
    private val stateManager by lazy { ExamStateManager(this) }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_preview)

        val btnBack = findViewById<ImageButton>(R.id.btnBackPreview)
        val tvUrl = findViewById<TextView>(R.id.tvPreviewUrl)
        val tvTimer = findViewById<TextView>(R.id.tvPreviewTimer)
        val tvToken = findViewById<TextView>(R.id.tvPreviewToken)
        val tvFileName = findViewById<TextView>(R.id.tvPreviewFileName)
        val tvTeacherPass = findViewById<TextView>(R.id.tvPreviewTeacherPass)
        val tvTeacherNote = findViewById<TextView>(R.id.tvPreviewCatatan)
        val ivShowPassword = findViewById<ImageView>(R.id.ivShowPassword)
        val btnStart = findViewById<Button>(R.id.btnStartExam)

        val configString = intent.getStringExtra("CONFIG_DATA")
        val fileName = intent.getStringExtra("FILE_NAME")

        if (configString != null) {
            val json = JSONObject(configString)

            tvUrl.text = json.optString("url")
            tvTimer.text = "${json.optInt("min_stay")} Menit"
            tvToken.text = json.optString("token")
            tvFileName.text = fileName ?: "config_exam"

            val note = json.optString("teacher_note", "-")
            tvTeacherNote.text = if (note.isNullOrBlank()) "-" else note

            actualTeacherPassword = json.optString("teacher_password", "Tidak Set")

            ivShowPassword.setOnClickListener {
                if (isPasswordVisible) {
                    tvTeacherPass.text = "••••••••"
                    ivShowPassword.setImageResource(R.drawable.ic_eye_closed)
                    isPasswordVisible = false
                } else {
                    showAdminLoginDialog {
                        tvTeacherPass.text = actualTeacherPassword
                        ivShowPassword.setImageResource(R.drawable.ic_eye_open)
                        isPasswordVisible = true
                    }
                }
            }

            btnStart.setOnClickListener {
                val configData = intent.getStringExtra("CONFIG_DATA") ?: "{}"
                val currentJson = JSONObject(configData)

                val url = currentJson.optString("url")
                val token = currentJson.optString("token")
                val durasi = currentJson.optInt("min_stay")
                val finalNote = currentJson.optString("teacher_note", "-")

                stateManager.loadNewConfig(url, token, durasi, finalNote)
                stateManager.configData = configData

                val intentExam = Intent(this, ExamActivity::class.java)
                startActivity(intentExam)
                finish()
            }
        }

        btnBack.setOnClickListener { finish() }
    }

    private fun showAdminLoginDialog(onSuccess: () -> Unit) {
        val view = LayoutInflater.from(this).inflate(R.layout.layout_dialog_admin, null)
        val etPassword = view.findViewById<EditText>(R.id.etAdminPassword)
        val ivShowAdminPass = view.findViewById<ImageView>(R.id.ivShowAdminPassword)
        val btnConfirm = view.findViewById<Button>(R.id.btnConfirmAdmin)
        val btnCancel = view.findViewById<Button>(R.id.btnCancelAdmin)

        var isAdminPassVisible = false

        ivShowAdminPass.setOnClickListener {
            if (isAdminPassVisible) {
                etPassword.transformationMethod = PasswordTransformationMethod.getInstance()
                ivShowAdminPass.setImageResource(R.drawable.ic_eye_closed)
            } else {
                etPassword.transformationMethod = HideReturnsTransformationMethod.getInstance()
                ivShowAdminPass.setImageResource(R.drawable.ic_eye_open)
            }
            isAdminPassVisible = !isAdminPassVisible
            etPassword.setSelection(etPassword.text.length)
        }

        val dialog = AlertDialog.Builder(this)
            .setView(view)
            .setCancelable(false)
            .create()

        dialog.window?.setBackgroundDrawableResource(android.R.color.transparent)

        btnConfirm.setOnClickListener {
            if (etPassword.text.toString() == "gurusukawati123") {
                dialog.dismiss()
                onSuccess()
            } else {
                Toast.makeText(this, "Password Sekolah Salah!", Toast.LENGTH_SHORT).show()
                etPassword.text.clear()
            }
        }

        btnCancel.setOnClickListener { dialog.dismiss() }
        dialog.show()
    }
}