package com.example.safeexambrowser

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.OpenableColumns
import android.text.method.HideReturnsTransformationMethod
import android.text.method.PasswordTransformationMethod
import android.view.LayoutInflater
import android.view.View
import android.widget.Button
import android.widget.EditText
import android.widget.ImageView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import org.json.JSONObject

class MainActivity : AppCompatActivity() {
    private val stateManager by lazy { ExamStateManager(this) }
    private var isEditRequest = false

    private val pickFileLauncher = registerForActivityResult(ActivityResultContracts.GetContent()) { uri: Uri? ->
        uri?.let { readConfig(it) }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        if (stateManager.isInExam) {
            val intent = if (stateManager.isPenalized) {
                Intent(this, PenaltyActivity::class.java)
            } else {
                Intent(this, ExamActivity::class.java).apply {
                    putExtra("FROM_PENALTY", true)
                }
            }
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
            startActivity(intent)
            finish()
            return
        }

        setContentView(R.layout.activity_main)

        findViewById<View>(R.id.btnBukaConfigCard).setOnClickListener {
            isEditRequest = false
            handleStoragePermission()
        }

        findViewById<View>(R.id.btnBuatConfigCard).setOnClickListener {
            showAdminLoginDialog(isForEdit = false)
        }

        findViewById<View>(R.id.btnEditConfigCard).setOnClickListener {
            showAdminLoginDialog(isForEdit = true)
        }
    }

    private fun showAdminLoginDialog(isForEdit: Boolean) {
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
            val password = etPassword.text.toString()
            if (password == "gurusukawati123") {
                dialog.dismiss()
                if (isForEdit) {
                    isEditRequest = true
                    handleStoragePermission()
                } else {
                    stateManager.isInExam = false
                    startActivity(Intent(this, ConfigActivity::class.java))
                }
            } else {
                Toast.makeText(this, "Password Salah!", Toast.LENGTH_SHORT).show()
                etPassword.text.clear()
            }
        }

        btnCancel.setOnClickListener {
            dialog.dismiss()
        }

        dialog.show()
    }

    private fun getFileNameFromUri(uri: Uri): String {
        var name = "config"
        val cursor = contentResolver.query(uri, null, null, null, null)
        cursor?.use {
            if (it.moveToFirst()) {
                val nameIndex = it.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                if (nameIndex != -1) {
                    name = it.getString(nameIndex).removeSuffix(".json")
                }
            }
        }
        return name
    }

    private fun readConfig(uri: Uri) {
        try {
            val content = contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
            val json = JSONObject(content ?: "{}")

            if (json.has("url") && json.has("token")) {
                stateManager.examUrl = json.optString("url")
                stateManager.exitToken = json.optString("token")
                stateManager.configData = content

                val minStay = if (json.has("min_stay")) {
                    json.optInt("min_stay", 0)
                } else {
                    json.optInt("min_stay_time", 0)
                }
                stateManager.minStayTime = minStay

                val fileName = getFileNameFromUri(uri)
                val targetActivity = if (isEditRequest) ConfigActivity::class.java else PreviewActivity::class.java

                val intent = Intent(this, targetActivity)
                intent.putExtra("CONFIG_DATA", content)
                intent.putExtra("FILE_NAME", fileName)
                intent.putExtra("DURASI_MENIT", minStay)
                startActivity(intent)
            } else {
                Toast.makeText(this, "Format File Bukan Config Ujian!", Toast.LENGTH_SHORT).show()
            }
        } catch (e: Exception) {
            Toast.makeText(this, "Gagal membaca file: ${e.message}", Toast.LENGTH_SHORT).show()
        }
    }

    private fun handleStoragePermission() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            openFilePicker()
        } else {
            val permission = Manifest.permission.READ_EXTERNAL_STORAGE
            if (ContextCompat.checkSelfPermission(this, permission) == PackageManager.PERMISSION_GRANTED) {
                openFilePicker()
            } else {
                requestPermissionLauncher.launch(permission)
            }
        }
    }

    private val requestPermissionLauncher = registerForActivityResult(ActivityResultContracts.RequestPermission()) { isGranted ->
        if (isGranted) openFilePicker() else Toast.makeText(this, "Izin diperlukan!", Toast.LENGTH_SHORT).show()
    }

    private fun openFilePicker() {
        try {
            pickFileLauncher.launch("application/json")
        } catch (e: Exception) {
            pickFileLauncher.launch("*/*")
        }
    }
}