package com.example.utils

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.net.Uri
import android.print.PrintAttributes
import android.print.PrintManager
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.core.content.FileProvider
import java.io.File
import java.io.FileOutputStream

object ShareExportUtils {

    fun dialPhone(context: Context, phone: String) {
        val intent = Intent(Intent.ACTION_DIAL, Uri.parse("tel:${phone.trim()}"))
        context.startActivity(intent)
    }

    fun openWhatsApp(context: Context, phone: String) {
        val cleaned = phone.replace(Regex("[^0-9+]"), "")
        val url = "https://wa.me/$cleaned"
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url))
        context.startActivity(intent)
    }

    fun shareText(context: Context, title: String, text: String) {
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, title)
            putExtra(Intent.EXTRA_TEXT, text)
        }
        context.startActivity(Intent.createChooser(intent, title))
    }

    fun shareResidentCardImage(
        context: Context,
        fullName: String,
        phone: String,
        groupLabel: String,
        buildingLabel: String,
        floorLabel: String,
        apartmentLabel: String
    ) {
        val width = 1080
        val height = 620
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)

        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#102D49") }
        canvas.drawRoundRect(RectF(0f, 0f, width.toFloat(), height.toFloat()), 36f, 36f, bgPaint)

        val accentPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#1267D5") }
        canvas.drawRect(0f, 0f, width.toFloat(), 125f, accentPaint)

        val redBarPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#E53945") }
        canvas.drawRect(0f, height - 22f, width.toFloat(), height.toFloat(), redBarPaint)

        val headerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 40f
            isFakeBoldText = true
        }
        canvas.drawText("RESIDENTIAL MANAGER 7 & 8", 52f, 78f, headerPaint)

        val cardSurface = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE }
        canvas.drawRoundRect(RectF(42f, 155f, width - 42f, height - 55f), 28f, 28f, cardSurface)

        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#102D49")
            textSize = 46f
            isFakeBoldText = true
        }
        val bodyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#334155")
            textSize = 34f
        }

        canvas.drawText(fullName, 84f, 240f, titlePaint)
        canvas.drawText("Phone: $phone", 84f, 310f, bodyPaint)
        canvas.drawText("$groupLabel  |  $buildingLabel", 84f, 380f, bodyPaint)
        canvas.drawText("$floorLabel  |  $apartmentLabel", 84f, 450f, bodyPaint)

        val footerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#64748B")
            textSize = 24f
        }
        canvas.drawText("RESIDENTIAL MANAGER V4 • ABDELLATIF ghiat", 84f, 525f, footerPaint)

        val file = File(context.cacheDir, "resident_card_${System.currentTimeMillis()}.png")
        FileOutputStream(file).use { out ->
            bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
        }
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        val shareIntent = Intent(Intent.ACTION_SEND).apply {
            type = "image/png"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_TEXT, "$fullName - $phone ($groupLabel / $buildingLabel / $apartmentLabel)")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(shareIntent, fullName))
    }

    fun shareFileContent(context: Context, fileName: String, mimeType: String, content: String) {
        val file = File(context.cacheDir, fileName)
        file.writeText("\uFEFF$content", Charsets.UTF_8)
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = mimeType
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(intent, fileName))
    }

    fun printHtmlAsPdf(context: Context, jobName: String, htmlContent: String) {
        val webView = WebView(context)
        webView.webViewClient = object : WebViewClient() {
            override fun onPageFinished(view: WebView?, url: String?) {
                val printManager = context.getSystemService(Context.PRINT_SERVICE) as? PrintManager ?: return
                val adapter = view?.createPrintDocumentAdapter(jobName) ?: return
                printManager.print(jobName, adapter, PrintAttributes.Builder().build())
            }
        }
        webView.loadDataWithBaseURL(null, htmlContent, "text/HTML", "UTF-8", null)
    }
}
