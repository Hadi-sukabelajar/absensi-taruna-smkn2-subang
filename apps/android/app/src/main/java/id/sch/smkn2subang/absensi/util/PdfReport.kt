package id.sch.smkn2subang.absensi.util

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import java.io.File
import java.io.FileOutputStream
import java.io.OutputStream

/**
 * Pembuat PDF rekap sederhana memakai android.graphics.pdf.PdfDocument
 * bawaan Android (tanpa library tambahan), disimpan ke folder Downloads
 * lewat MediaStore agar bisa dibuka/dibagikan dari aplikasi lain.
 *
 * Tabel digambar sebagai teks berkolom dengan lebar tetap per kolom;
 * baris yang tidak muat satu halaman dilanjutkan ke halaman berikutnya.
 */
object PdfReport {

    // A4 pada 72 dpi.
    private const val PAGE_WIDTH = 595
    private const val PAGE_HEIGHT = 842
    private const val MARGIN = 40f
    private const val ROW_HEIGHT = 18f

    /**
     * Buat PDF tabel dan simpan ke Downloads.
     *
     * @param fileName nama berkas, mis. "rekap-X-RPL-1.pdf"
     * @param title judul besar di halaman pertama
     * @param subtitle baris keterangan di bawah judul (rentang, kelas, dst.)
     * @param headers judul kolom
     * @param columnWeights bobot lebar relatif tiap kolom
     * @param rows isi tabel; jumlah sel mengikuti headers
     * @param footerLines baris ringkasan di bawah tabel (opsional)
     * @return Uri berkas tersimpan, atau null bila gagal
     */
    fun createTablePdf(
        context: Context,
        fileName: String,
        title: String,
        subtitle: String,
        headers: List<String>,
        columnWeights: List<Float>,
        rows: List<List<String>>,
        footerLines: List<String> = emptyList(),
    ): Uri? {
        val document = PdfDocument()
        try {
            drawPages(document, title, subtitle, headers, columnWeights, rows, footerLines)
            return saveToDownloads(context, fileName) { out -> document.writeTo(out) }
        } catch (e: Exception) {
            return null
        } finally {
            document.close()
        }
    }

    private fun drawPages(
        document: PdfDocument,
        title: String,
        subtitle: String,
        headers: List<String>,
        columnWeights: List<Float>,
        rows: List<List<String>>,
        footerLines: List<String>,
    ) {
        val titlePaint = Paint().apply {
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textSize = 17f
            color = 0xFF0A2A4A.toInt()
        }
        val subtitlePaint = Paint().apply {
            textSize = 11f
            color = 0xFF5B6B7A.toInt()
        }
        val headerPaint = Paint().apply {
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textSize = 10f
            color = 0xFFFFFFFF.toInt()
        }
        val cellPaint = Paint().apply {
            textSize = 10f
            color = 0xFF12212F.toInt()
        }
        val headerBg = Paint().apply { color = 0xFF0A2A4A.toInt() }
        val zebraBg = Paint().apply { color = 0xFFF4F7FA.toInt() }
        val linePaint = Paint().apply {
            color = 0xFFD7E0E8.toInt()
            strokeWidth = 0.7f
        }

        val usableWidth = PAGE_WIDTH - MARGIN * 2
        val totalWeight = columnWeights.sum().takeIf { it > 0f } ?: 1f
        val columnWidths = headers.indices.map { index ->
            usableWidth * (columnWeights.getOrElse(index) { 1f } / totalWeight)
        }
        val columnX = mutableListOf<Float>()
        var cursorX = MARGIN
        columnWidths.forEach { width ->
            columnX.add(cursorX)
            cursorX += width
        }

        var pageNumber = 1
        var page = document.startPage(
            PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageNumber).create(),
        )
        var canvas = page.canvas
        var y = MARGIN + 6f

        fun drawHeaderRow() {
            canvas.drawRect(MARGIN, y, PAGE_WIDTH - MARGIN, y + ROW_HEIGHT + 4f, headerBg)
            headers.forEachIndexed { index, header ->
                canvas.drawText(
                    ellipsize(header, headerPaint, columnWidths[index] - 8f),
                    columnX[index] + 4f,
                    y + ROW_HEIGHT - 3f,
                    headerPaint,
                )
            }
            y += ROW_HEIGHT + 4f
        }

        fun newPage() {
            document.finishPage(page)
            pageNumber += 1
            page = document.startPage(
                PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageNumber).create(),
            )
            canvas = page.canvas
            y = MARGIN + 6f
            drawHeaderRow()
        }

        // Kepala halaman pertama.
        canvas.drawText(ellipsize(title, titlePaint, usableWidth), MARGIN, y + 14f, titlePaint)
        y += 26f
        subtitle.split("\n").forEach { line ->
            canvas.drawText(
                ellipsize(line, subtitlePaint, usableWidth),
                MARGIN,
                y + 10f,
                subtitlePaint,
            )
            y += 15f
        }
        y += 8f
        drawHeaderRow()

        rows.forEachIndexed { rowIndex, row ->
            if (y + ROW_HEIGHT > PAGE_HEIGHT - MARGIN) newPage()
            if (rowIndex % 2 == 1) {
                canvas.drawRect(
                    MARGIN, y, PAGE_WIDTH - MARGIN, y + ROW_HEIGHT, zebraBg,
                )
            }
            headers.indices.forEach { index ->
                val cell = row.getOrElse(index) { "" }
                canvas.drawText(
                    ellipsize(cell, cellPaint, columnWidths[index] - 8f),
                    columnX[index] + 4f,
                    y + ROW_HEIGHT - 5f,
                    cellPaint,
                )
            }
            y += ROW_HEIGHT
            canvas.drawLine(MARGIN, y, PAGE_WIDTH - MARGIN, y, linePaint)
        }

        if (footerLines.isNotEmpty()) {
            y += 14f
            footerLines.forEach { line ->
                if (y + 16f > PAGE_HEIGHT - MARGIN) {
                    document.finishPage(page)
                    pageNumber += 1
                    page = document.startPage(
                        PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageNumber)
                            .create(),
                    )
                    canvas = page.canvas
                    y = MARGIN + 6f
                }
                canvas.drawText(
                    ellipsize(line, cellPaint, usableWidth),
                    MARGIN,
                    y + 10f,
                    cellPaint,
                )
                y += 16f
            }
        }

        document.finishPage(page)
    }

    private fun ellipsize(text: String, paint: Paint, maxWidth: Float): String {
        if (paint.measureText(text) <= maxWidth) return text
        var end = text.length
        while (end > 1 && paint.measureText(text.substring(0, end) + "…") > maxWidth) {
            end -= 1
        }
        return text.substring(0, end) + "…"
    }

    /**
     * Simpan ke Downloads. Android 10+ lewat MediaStore (tanpa izin),
     * Android 9 ke bawah ke folder Downloads publik aplikasi... minSdk
     * aplikasi ini 26, jadi jalur lama memakai direktori eksternal
     * khusus aplikasi agar tetap tanpa izin penyimpanan.
     */
    private fun saveToDownloads(
        context: Context,
        fileName: String,
        write: (OutputStream) -> Unit,
    ): Uri? {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val values = ContentValues().apply {
                put(MediaStore.Downloads.DISPLAY_NAME, fileName)
                put(MediaStore.Downloads.MIME_TYPE, "application/pdf")
                put(
                    MediaStore.Downloads.RELATIVE_PATH,
                    Environment.DIRECTORY_DOWNLOADS,
                )
                put(MediaStore.Downloads.IS_PENDING, 1)
            }
            val resolver = context.contentResolver
            val uri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
                ?: return null
            try {
                resolver.openOutputStream(uri)?.use(write) ?: return null
                values.clear()
                values.put(MediaStore.Downloads.IS_PENDING, 0)
                resolver.update(uri, values, null, null)
                uri
            } catch (e: Exception) {
                resolver.delete(uri, null, null)
                null
            }
        } else {
            val dir = context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS)
                ?: context.filesDir
            val file = File(dir, fileName)
            FileOutputStream(file).use(write)
            Uri.fromFile(file)
        }
    }

    /** Buka PDF dengan aplikasi pembaca PDF pilihan pengguna. */
    fun openPdf(context: Context, uri: Uri): Boolean = try {
        val intent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, "application/pdf")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
        true
    } catch (e: Exception) {
        false
    }

    /** Bagikan PDF ke aplikasi lain (WhatsApp, Drive, dll.). */
    fun sharePdf(context: Context, uri: Uri, title: String): Boolean = try {
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "application/pdf"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, title)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(
            Intent.createChooser(intent, title)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
        )
        true
    } catch (e: Exception) {
        false
    }
}
