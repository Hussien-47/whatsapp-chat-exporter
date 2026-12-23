package com.example.whatsappchatexporter

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.widget.Button
import android.widget.TextView
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.FileProvider
import java.io.BufferedReader
import java.io.File
import java.io.InputStreamReader
import java.text.ParsePosition
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.text.Charsets

class MainActivity : AppCompatActivity() {

    private lateinit var statusText: TextView

    private val pickChatFileLauncher =
        registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
            if (uri != null) {
                processChatFile(uri)
            } else {
                statusText.text = "No file selected"
            }
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        statusText = findViewById(R.id.status_text)
        val pickButton: Button = findViewById(R.id.pick_button)
        pickButton.setOnClickListener {
            val intent = Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
                addCategory(Intent.CATEGORY_OPENABLE)
                type = "text/plain"
            }
            pickChatFileLauncher.launch(intent)
        }
    }

    private fun processChatFile(uri: Uri) {
        try {
            val content = readTextFromUri(uri)
            val filtered = filterLast90Days(content)
            val outFile = writeExportFile(filtered)
            statusText.text = "Exported: "
            shareFile(outFile)
        } catch (e: Exception) {
            statusText.text = "Error: "
        }
    }

    private fun readTextFromUri(uri: Uri): String {
        val stream = contentResolver.openInputStream(uri) ?: return ""
        return BufferedReader(InputStreamReader(stream, Charsets.UTF_8)).use { it.readText() }
    }

    private fun filterLast90Days(chatContent: String): String {
        val formats = listOf(
            SimpleDateFormat("MM/dd/yy", Locale.US),
            SimpleDateFormat("dd/MM/yyyy", Locale.getDefault()),
            SimpleDateFormat("MM/dd/yyyy", Locale.US)
        )
        val cutoffMillis = System.currentTimeMillis() - (90L * 24 * 60 * 60 * 1000)
        val kept = mutableListOf<String>()
        var lastKept = false

        for (rawLine in chatContent.lines()) {
            val datePart = rawLine.substringBefore(" - ", "").substringBefore(",", "").trim()
            val parsedDate = parseAnyDate(datePart, formats)
            if (parsedDate != null) {
                lastKept = parsedDate.time >= cutoffMillis
                if (lastKept) kept.add(rawLine)
            } else if (lastKept) {
                kept.add(rawLine)
            }
        }
        return kept.joinToString("\n")
    }

    private fun parseAnyDate(text: String, formats: List<SimpleDateFormat>): Date? {
        for (fmt in formats) {
            val pos = ParsePosition(0)
            val d = fmt.parse(text, pos)
            if (d != null && pos.index == text.length) return d
        }
        return null
    }

    private fun writeExportFile(content: String): File {
        val exportsDir = File(cacheDir, "exports").apply { mkdirs() }
        val outFile = File(exportsDir, "filtered_chat.txt")
        outFile.writeText(content, Charsets.UTF_8)
        return outFile
    }

    private fun shareFile(file: File) {
        val authority = ".fileprovider"
        val uri = FileProvider.getUriForFile(this, authority, file)
        val shareIntent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        startActivity(Intent.createChooser(shareIntent, "Share filtered chat"))
    }
}