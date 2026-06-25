package com.example.qwennpu

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import android.util.Log
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.text.PDFTextStripper
import java.util.zip.ZipInputStream

object DocumentParser {

    private const val TAG = "DocumentParser"
    private const val MAX_TEXT_LENGTH = 100_000

    fun extractText(context: Context, uri: Uri, mimeType: String): String {
        return when {
            mimeType == "text/plain" -> extractTxt(context, uri)
            mimeType == "application/pdf" -> extractPdf(context, uri)
            mimeType.contains("wordprocessingml") -> extractDocx(context, uri)
            mimeType == "application/msword" -> extractDoc(context, uri)
            else -> {
                val name = getFileName(context, uri).lowercase()
                when {
                    name.endsWith(".txt") -> extractTxt(context, uri)
                    name.endsWith(".pdf") -> extractPdf(context, uri)
                    name.endsWith(".docx") -> extractDocx(context, uri)
                    name.endsWith(".doc") -> extractDoc(context, uri)
                    else -> "Unsupported file type. Supported: PDF, TXT, DOC, DOCX"
                }
            }
        }
    }

    fun getFileName(context: Context, uri: Uri): String {
        var name = "file"
        context.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
            if (cursor.moveToFirst()) {
                val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                if (idx >= 0) name = cursor.getString(idx)
            }
        }
        return name
    }

    private fun extractTxt(context: Context, uri: Uri): String {
        return context.contentResolver.openInputStream(uri)?.bufferedReader()?.use {
            it.readText().take(MAX_TEXT_LENGTH)
        } ?: ""
    }

    private fun extractPdf(context: Context, uri: Uri): String {
        return try {
            val stream = context.contentResolver.openInputStream(uri) ?: return ""
            val doc = PDDocument.load(stream)
            stream.close()
            val stripper = PDFTextStripper()
            val text = stripper.getText(doc)
            doc.close()
            text.take(MAX_TEXT_LENGTH)
        } catch (e: Exception) {
            Log.e(TAG, "PDF extraction failed", e)
            "Error extracting PDF: ${e.message}"
        }
    }

    private fun extractDocx(context: Context, uri: Uri): String {
        return try {
            val inputStream = context.contentResolver.openInputStream(uri) ?: return ""
            ZipInputStream(inputStream).use { zip ->
                val sb = StringBuilder()
                var entry = zip.nextEntry
                while (entry != null) {
                    if (entry.name == "word/document.xml") {
                        val xml = zip.readBytes().toString(Charsets.UTF_8)
                        sb.append(stripXml(xml))
                    }
                    entry = zip.nextEntry
                }
                sb.toString().take(MAX_TEXT_LENGTH).trim()
            }
        } catch (e: Exception) {
            Log.e(TAG, "DOCX extraction failed", e)
            "Error extracting DOCX: ${e.message}"
        }
    }

    private fun extractDoc(context: Context, uri: Uri): String {
        return try {
            context.contentResolver.openInputStream(uri)?.bufferedReader()?.use {
                it.readText().take(MAX_TEXT_LENGTH)
            } ?: ""
        } catch (e: Exception) {
            "Legacy .doc format not supported directly. Convert to .docx or .pdf."
        }
    }

    private fun stripXml(xml: String): String {
        var text = xml.replace(Regex("<[^>]*>"), " ")
        text = text.replace("&amp;", "&")
        text = text.replace("&lt;", "<")
        text = text.replace("&gt;", ">")
        text = text.replace("&quot;", "\"")
        text = text.replace("&apos;", "'")
        text = text.replace(Regex("\\s+"), " ")
        return text.trim()
    }
}
