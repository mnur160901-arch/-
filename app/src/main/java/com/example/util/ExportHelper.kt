package com.example.util

import android.content.Context
import android.content.Intent
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.pdf.PdfDocument
import android.net.Uri
import android.widget.Toast
import java.io.OutputStream

object ExportHelper {

    fun shareTextWhatsAppOrChooser(context: Context, text: String, subject: String = "MY RIMUT - Riyadlul Muttaqien") {
        val sendIntent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, subject)
            putExtra(Intent.EXTRA_TEXT, text)
        }
        val chooser = Intent.createChooser(sendIntent, "Bagikan melalui")
        chooser.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        try {
            context.startActivity(chooser)
        } catch (_: Exception) {
            Toast.makeText(context, "Tidak ada aplikasi berbagi yang tersedia", Toast.LENGTH_SHORT).show()
        }
    }

    fun writeCsv(context: Context, uri: Uri, headers: List<String>, rows: List<List<String>>): Boolean {
        return try {
            context.contentResolver.openOutputStream(uri)?.use { out ->
                val sb = StringBuilder()
                sb.append(headers.joinToString(",") { escapeCsv(it) }).append("\n")
                rows.forEach { row ->
                    sb.append(row.joinToString(",") { escapeCsv(it) }).append("\n")
                }
                out.write(sb.toString().toByteArray(Charsets.UTF_8))
            }
            true
        } catch (_: Exception) {
            false
        }
    }

    private fun escapeCsv(value: String): String {
        val clean = value.replace("\"", "\"\"")
        return if (clean.contains(",") || clean.contains("\n") || clean.contains("\"")) "\"$clean\"" else clean
    }

    /**
     * Generates an official A4 PDF report with Pondok Pesantren Riyadlul Muttaqien header
     * and Bendahara / Pimpinan signature blocks.
     */
    fun writeReportPdf(
        context: Context,
        uri: Uri,
        reportTitle: String,
        periodLabel: String,
        officerName: String,
        rows: List<Pair<String, String>>
    ): Boolean {
        return try {
            val document = PdfDocument()
            val pageInfo = PdfDocument.PageInfo.Builder(595, 842, 1).create()
            val page = document.startPage(pageInfo)
            val canvas: Canvas = page.canvas

            val headerBg = Paint().apply { color = Color.parseColor("#0B4F3A") }
            val goldLine = Paint().apply { color = Color.parseColor("#D4AF37"); strokeWidth = 3f }
            val whiteTitle = Paint().apply { color = Color.WHITE; textSize = 18f; isFakeBoldText = true; isAntiAlias = true }
            val whiteSub = Paint().apply { color = Color.parseColor("#E6F4EE"); textSize = 11f; isAntiAlias = true }
            val darkTitle = Paint().apply { color = Color.parseColor("#16211C"); textSize = 15f; isFakeBoldText = true; isAntiAlias = true }
            val mutedPaint = Paint().apply { color = Color.parseColor("#53635B"); textSize = 10f; isAntiAlias = true }
            val bodyPaint = Paint().apply { color = Color.parseColor("#16211C"); textSize = 10.5f; isAntiAlias = true }
            val boldBody = Paint().apply { color = Color.parseColor("#16211C"); textSize = 10.5f; isFakeBoldText = true; isAntiAlias = true }
            val linePaint = Paint().apply { color = Color.parseColor("#DDD8CB"); strokeWidth = 1f }

            // Header Kop Lembaga
            canvas.drawRect(0f, 0f, 595f, 92f, headerBg)
            canvas.drawLine(0f, 92f, 595f, 92f, goldLine)
            canvas.drawText("PONDOK PESANTREN RIYADLUL MUTTAQIEN", 36f, 40f, whiteTitle)
            canvas.drawText("MY RIMUT — Manajemen Informasi Riyadlul Muttaqien (id.riyadlulmuttaqien.myrimut)", 36f, 60f, whiteSub)
            canvas.drawText("Dokumen Resmi • Format Laporan Indonesia", 36f, 77f, whiteSub)

            var y = 126f
            canvas.drawText(reportTitle, 36f, y, darkTitle)
            y += 18f
            canvas.drawText("Periode: $periodLabel   |   Dicetak: ${Formatters.nowTimestampLabel()}   |   Petugas: $officerName", 36f, y, mutedPaint)
            y += 14f
            canvas.drawLine(36f, y, 559f, y, linePaint)
            y += 22f

            rows.take(26).forEach { (label, value) ->
                canvas.drawText(label.take(46), 36f, y, boldBody)
                canvas.drawText(value.take(54), 260f, y, bodyPaint)
                y += 18f
                canvas.drawLine(36f, y - 6f, 559f, y - 6f, linePaint)
            }

            // Signature area
            val sigY = (y + 52f).coerceAtLeast(660f)
            canvas.drawText("Bendahara / Petugas,", 60f, sigY, mutedPaint)
            canvas.drawText("Mengetahui, Pimpinan Pesantren,", 360f, sigY, mutedPaint)
            canvas.drawText("( $officerName )", 60f, sigY + 62f, boldBody)
            canvas.drawText("( KH. M. Zainuddin )", 360f, sigY + 62f, boldBody)

            document.finishPage(page)
            context.contentResolver.openOutputStream(uri)?.use { out: OutputStream ->
                document.writeTo(out)
            }
            document.close()
            true
        } catch (_: Exception) {
            false
        }
    }
}
