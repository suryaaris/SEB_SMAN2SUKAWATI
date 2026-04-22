package com.example.safeexambrowser

import android.content.ContentUris
import android.content.ContentValues
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Environment
import android.provider.MediaStore
import android.widget.Button
import android.widget.EditText
import android.widget.ImageButton
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.FileProvider
import org.json.JSONObject
import java.io.File

class ConfigActivity : AppCompatActivity() {

    private var isEditMode = false
    private var originalFileName = ""

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_config)

        val btnBack = findViewById<ImageButton>(R.id.btnBack)
        val etUrl = findViewById<EditText>(R.id.etUrl)
        val etToken = findViewById<EditText>(R.id.etToken)
        val etFileName = findViewById<EditText>(R.id.etFileName)
        val etMinStay = findViewById<EditText>(R.id.etMinStay)
        val etTeacherPassword = findViewById<EditText>(R.id.etTeacherPassword)
        val etTeacherNote = findViewById<EditText>(R.id.etTeacherNote)
        val btnFinalCreate = findViewById<Button>(R.id.btnFinalCreate)


        val existingConfig = intent.getStringExtra("CONFIG_DATA")
        if (existingConfig != null) {
            isEditMode = true
            try {
                val json = JSONObject(existingConfig)
                etUrl.setText(json.optString("url"))
                etToken.setText(json.optString("token"))
                etMinStay.setText(json.optInt("min_stay").toString())
                etTeacherPassword.setText(json.optString("teacher_password"))
                etTeacherNote.setText(json.optString("teacher_note", ""))

                originalFileName = intent.getStringExtra("FILE_NAME") ?: ""
                etFileName.setText(originalFileName)

                btnFinalCreate.text = "Update Config"
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }

        btnBack.setOnClickListener { finish() }

        btnFinalCreate.setOnClickListener {
            val url = etUrl.text.toString().trim()
            val token = etToken.text.toString().trim()
            val fileNameRaw = etFileName.text.toString().trim()
            val minStayStr = etMinStay.text.toString().trim()
            val teacherPw = etTeacherPassword.text.toString().trim()
            val teacherNote = etTeacherNote.text.toString().trim()

            if (url.isEmpty() || token.isEmpty() || fileNameRaw.isEmpty() || minStayStr.isEmpty() || teacherPw.isEmpty()) {
                Toast.makeText(this, "Lengkapi semua data!", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }

            val newFileName = fileNameRaw.replace("[^a-zA-Z0-9]".toRegex(), "_")
            val minStay = minStayStr.toIntOrNull() ?: 0

            val configJson = JSONObject().apply {
                put("url", url)
                put("token", token)
                put("min_stay", minStay)
                put("teacher_password", teacherPw)
                put("teacher_note", teacherNote)
                put("app_name", "Safe Exam Mobile")
            }


            saveConfigToPublicDownloads(configJson.toString(4), newFileName, originalFileName)
        }
    }

    private fun saveConfigToPublicDownloads(jsonContent: String, newName: String, oldName: String) {
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val resolver = contentResolver
                val collection = MediaStore.Downloads.EXTERNAL_CONTENT_URI


                if (isEditMode && oldName.isNotEmpty()) {
                    val projection = arrayOf(MediaStore.MediaColumns._ID)
                    val selection = "${MediaStore.MediaColumns.DISPLAY_NAME} = ?"
                    val selectionArgs = arrayOf("$oldName.json")

                    resolver.query(collection, projection, selection, selectionArgs, null)?.use { cursor ->
                        while (cursor.moveToNext()) {
                            val id = cursor.getLong(cursor.getColumnIndexOrThrow(MediaStore.MediaColumns._ID))
                            val deleteUri = ContentUris.withAppendedId(collection, id)
                            resolver.delete(deleteUri, null, null)
                        }
                    }
                }


                val contentValues = ContentValues().apply {
                    put(MediaStore.MediaColumns.DISPLAY_NAME, "$newName.json")
                    put(MediaStore.MediaColumns.MIME_TYPE, "application/json")
                    put(MediaStore.MediaColumns.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS)
                }

                val uri = resolver.insert(collection, contentValues)
                uri?.let {
                    resolver.openOutputStream(it)?.use { outputStream ->
                        outputStream.write(jsonContent.toByteArray())
                    }
                    Toast.makeText(this, "Berhasil dibuat!", Toast.LENGTH_SHORT).show()
                    shareViaUri(it)
                }
            } else {

                val downloadsFolder = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS)
                if (isEditMode && oldName.isNotEmpty() && oldName != newName) {
                    File(downloadsFolder, "$oldName.json").delete()
                }

                val file = File(downloadsFolder, "$newName.json")
                file.writeText(jsonContent)
                shareViaFile(file)
            }
        } catch (e: Exception) {
            Toast.makeText(this, "Gagal: ${e.message}", Toast.LENGTH_LONG).show()
        }
    }

    private fun shareViaUri(uri: Uri) {
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "application/json"
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        startActivity(Intent.createChooser(intent, "Bagikan"))
        finish()
    }

    private fun shareViaFile(file: File) {
        val uri = FileProvider.getUriForFile(this, "${packageName}.provider", file)
        shareViaUri(uri)
    }
}