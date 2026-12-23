package com.example.whatsappchatexporter

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.widget.Button
import android.widget.TextView
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.FileProvider
import java.io.File

class MainActivity : AppCompatActivity() {

    private lateinit var statusText: TextView

    private val pickChatFileLauncher =
        registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
            if (uri == null) {
                statusText.text = "No file selected"
                return@registerForActivityResult
            }
            try {
                val text = contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }.orEmpty()
                val exportsDir = File(cacheDir, "exports").apply { mkdirs() }
                val outFile = File(exportsDir, "filtered_chat.txt")
                outFile.writeText(text)
                statusText.text = "Ready: "

                val outUri = FileProvider.getUriForFile(this, ".fileprovider", outFile)
                val shareIntent = Intent(Intent.ACTION_SEND).apply {
                    type = "text/plain"
                    putExtra(Intent.EXTRA_STREAM, outUri)
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                }
                startActivity(Intent.createChooser(shareIntent, "Share chat"))
            } catch (e: Exception) {
                statusText.text = "Error: "
            }
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        statusText = findViewById(R.id.status_text)
        findViewById<Button>(R.id.pick_button).setOnClickListener {
            pickChatFileLauncher.launch(arrayOf("text/plain"))
        }
    }
}