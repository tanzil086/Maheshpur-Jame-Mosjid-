package com.example.util

import android.content.Context
import android.content.Intent
import android.graphics.*
import android.graphics.pdf.PdfDocument
import android.os.Bundle
import android.os.CancellationSignal
import android.os.ParcelFileDescriptor
import android.print.PageRange
import android.print.PrintAttributes
import android.print.PrintDocumentAdapter
import android.print.PrintDocumentInfo
import android.print.PrintManager
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import androidx.core.content.FileProvider
import androidx.core.content.res.ResourcesCompat
import com.example.R
import com.example.data.model.*
import com.example.data.repository.FinancialSummary
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream

object PdfReceiptGenerator {

    private fun bengaliTypeface(context: Context, bold: Boolean = false): Typeface {
        val base = try {
            ResourcesCompat.getFont(context, R.font.hind_siliguri) ?: Typeface.DEFAULT
        } catch (_: Exception) {
            Typeface.DEFAULT
        }
        return if (bold) Typeface.create(base, Typeface.BOLD) else base
    }

    private fun handwritingTypeface(context: Context, bold: Boolean = false): Typeface {
        val base = try {
            ResourcesCompat.getFont(context, R.font.atma) ?: Typeface.DEFAULT
        } catch (_: Exception) {
            Typeface.DEFAULT
        }
        return if (bold) Typeface.create(base, Typeface.BOLD_ITALIC) else Typeface.create(base, Typeface.ITALIC)
    }

    private fun scriptTypeface(context: Context): Typeface {
        val base = try {
            ResourcesCompat.getFont(context, R.font.galada) ?: Typeface.DEFAULT
        } catch (_: Exception) {
            Typeface.DEFAULT
        }
        return Typeface.create(base, Typeface.ITALIC)
    }

    private fun loadBitmapSafe(context: Context, localPath: String?, fallbackRes: Int? = null): Bitmap? {
        if (!localPath.isNullOrBlank()) {
            val f = File(localPath)
            if (f.exists()) {
                return BitmapFactory.decodeFile(f.absolutePath)
            }
        }
        return if (fallbackRes != null) {
            BitmapFactory.decodeResource(context.resources, fallbackRes)
        } else null
    }

    /**
     * Fits a template bitmap inside a PDF page rectangle preserving aspect ratio (no stretching).
     */
    private fun fitRectPreserveAspect(bmp: Bitmap, pageW: Float, pageH: Float, margin: Float = 8f): RectF {
        val availW = pageW - margin * 2f
        val availH = pageH - margin * 2f
        val bmpAspect = bmp.width.toFloat() / bmp.height.toFloat().coerceAtLeast(1f)
        val availAspect = availW / availH.coerceAtLeast(1f)
        return if (bmpAspect > availAspect) {
            val h = availW / bmpAspect
            val top = margin + (availH - h) / 2f
            RectF(margin, top, margin + availW, top + h)
        } else {
            val w = availH * bmpAspect
            val left = margin + (availW - w) / 2f
            RectF(left, margin, left + w, margin + availH)
        }
    }

    private fun ellipsizeText(text: String, paint: Paint, maxWidth: Float): String {
        if (text.isEmpty() || paint.measureText(text) <= maxWidth) return text
        val ellipsis = "…"
        var end = text.length
        while (end > 1 && paint.measureText(text.substring(0, end) + ellipsis) > maxWidth) {
            end--
        }
        return text.substring(0, end).trimEnd() + ellipsis
    }

    /**
     * Generates an A5 Landscape (595 x 420 pt) Dual-Copy Receipt PDF on top of the official
     * mosque receipt template (LEFT: মসজিদ কপি | RIGHT: দানকারী কপি).
     */
    fun generateDonationReceiptPdf(
        context: Context,
        profile: MosqueProfileEntity,
        donation: DonationEntity,
        signatures: List<SignatureAssetEntity>
    ): File {
        val doc = PdfDocument()
        val pageWidth = 595
        val pageHeight = 420
        val pageInfo = PdfDocument.PageInfo.Builder(pageWidth, pageHeight, 1).create()
        val page = doc.startPage(pageInfo)
        val canvas = page.canvas
        canvas.drawColor(Color.WHITE)

        val templateBmp = loadBitmapSafe(context, null, R.drawable.img_receipt_template_bg)
        val docType = if (donation.category.contains("নির্মাণ")) "CONSTRUCTION_RECEIPT" else "GENERAL_RECEIPT"
        val receiverSig = signatures.firstOrNull { it.assignedDocType == docType && it.roleSlot == "RECEIVER" }
            ?: signatures.firstOrNull { it.roleSlot == "RECEIVER" }
        val receiverBmp = loadBitmapSafe(context, receiverSig?.localPath)

        val rect = if (templateBmp != null) {
            val r = fitRectPreserveAspect(templateBmp, pageWidth.toFloat(), pageHeight.toFloat(), margin = 6f)
            canvas.drawBitmap(templateBmp, null, r, Paint(Paint.FILTER_BITMAP_FLAG))
            r
        } else {
            RectF(6f, 6f, pageWidth - 6f, pageHeight - 6f)
        }

        // Fill BOTH halves matching exact pixel-measured template positions (1493x640):
        // Left half: মসজিদ কপি | Right half: দানকারী কপি
        val penInk = Color.parseColor("#0E3B76")
        val sigInk = Color.parseColor("#0B3568")
        val mutedInk = Color.parseColor("#2E4A6B")
        val bookNoPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
            textSkewX = 0f
            letterSpacing = 0.05f
            color = Color.parseColor("#A81D1D")
        }
        val boldPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = handwritingTypeface(context, true)
            textSkewX = -0.18f
            color = penInk
        }
        val regPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = handwritingTypeface(context, false)
            textSkewX = -0.18f
            color = penInk
        }
        val sigPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = scriptTypeface(context)
            textSkewX = -0.20f
            color = sigInk
        }
        val metaPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = bengaliTypeface(context, false)
            color = mutedInk
        }

        val rw = rect.width()
        val rh = rect.height()
        fun px(frac: Float) = rect.left + rw * frac
        fun py(frac: Float) = rect.top + rh * frac

        val bookNo = BanglaUtils.formatReceiptBookNo(donation.receiptNumber)
        val cal = BanglaUtils.currentCalendarBD(donation.epochMillis)
        val dayBn = BanglaUtils.toBanglaDigits(cal.get(java.util.Calendar.DAY_OF_MONTH).toString().padStart(2, '0'))
        val monthBn = BanglaUtils.toBanglaDigits((cal.get(java.util.Calendar.MONTH) + 1).toString().padStart(2, '0'))
        val yearSuffixBn = BanglaUtils.toBanglaDigits((cal.get(java.util.Calendar.YEAR) % 100).toString().padStart(2, '0'))
        val amountStr = "${BanglaUtils.formatTakaPlain(donation.amount).replace("৳", "").trim()} (${donation.category})"
        val wordsStr = BanglaUtils.amountToBanglaWords(donation.amount)
        val extraPhone = if (donation.phone.isNotBlank()) "মোবাইল: ${BanglaUtils.toBanglaDigits(donation.phone)}" else ""
        val extraFather = if (donation.fatherName.isNotBlank()) "পিতা: ${donation.fatherName}" else ""
        val extraLine = listOf(extraFather, extraPhone).filter { it.isNotBlank() }.joinToString(" | ")

        data class HalfCoords(
            val bookCenter: Float, val bookMaxW: Float,
            val dayCenter: Float, val monthCenter: Float, val yearX: Float,
            val nameX: Float, val nameMaxW: Float,
            val addrX: Float, val addrMaxW: Float,
            val amtX: Float, val amtMaxW: Float,
            val wordsX: Float, val wordsMaxW: Float,
            val metaX: Float, val metaMaxW: Float,
            val sigLeft: Float, val sigRight: Float
        )

        val halves = listOf(
            // Left half: মসজিদ কপি
            HalfCoords(
                bookCenter = 0.112f, bookMaxW = 0.062f,
                dayCenter = 0.379f, monthCenter = 0.405f, yearX = 0.433f,
                nameX = 0.086f, nameMaxW = 0.356f,
                addrX = 0.094f, addrMaxW = 0.348f,
                amtX = 0.129f, amtMaxW = 0.275f,
                wordsX = 0.098f, wordsMaxW = 0.344f,
                metaX = 0.056f, metaMaxW = 0.275f,
                sigLeft = 0.338f, sigRight = 0.434f
            ),
            // Right half: দানকারী কপি
            HalfCoords(
                bookCenter = 0.610f, bookMaxW = 0.064f,
                dayCenter = 0.879f, monthCenter = 0.905f, yearX = 0.934f,
                nameX = 0.589f, nameMaxW = 0.354f,
                addrX = 0.602f, addrMaxW = 0.341f,
                amtX = 0.631f, amtMaxW = 0.280f,
                wordsX = 0.602f, wordsMaxW = 0.341f,
                metaX = 0.562f, metaMaxW = 0.275f,
                sigLeft = 0.838f, sigRight = 0.934f
            )
        )

        halves.forEach { h ->
            // 1. বহি নং — authentic printed receipt-book stamp font (dotted line y = 0.440)
            bookNoPaint.textSize = 7.8f
            bookNoPaint.textAlign = Paint.Align.CENTER
            canvas.drawText(ellipsizeText(bookNo, bookNoPaint, rw * h.bookMaxW), px(h.bookCenter), py(0.431f), bookNoPaint)

            // 2. Date slots aligned inside pre-printed ....../....../২০.....
            boldPaint.color = penInk
            boldPaint.textAlign = Paint.Align.CENTER
            boldPaint.textSize = 7.6f
            canvas.drawText(dayBn, px(h.dayCenter), py(0.431f), boldPaint)
            canvas.drawText(monthBn, px(h.monthCenter), py(0.431f), boldPaint)
            boldPaint.textAlign = Paint.Align.LEFT
            canvas.drawText(yearSuffixBn, px(h.yearX), py(0.431f), boldPaint)

            // 3. নামঃ (dotted line y = 0.533)
            boldPaint.textSize = 9.4f
            canvas.drawText(ellipsizeText(donation.donorName, boldPaint, rw * h.nameMaxW), px(h.nameX), py(0.522f), boldPaint)

            // 4. ঠিকানাঃ (dotted line y = 0.598)
            regPaint.textSize = 8.6f
            canvas.drawText(ellipsizeText(donation.address.ifBlank { "—" }, regPaint, rw * h.addrMaxW), px(h.addrX), py(0.588f), regPaint)

            // 5. দানের পরিমানঃ (dotted line y = 0.663)
            boldPaint.textSize = 9.2f
            canvas.drawText(ellipsizeText(amountStr, boldPaint, rw * h.amtMaxW), px(h.amtX), py(0.652f), boldPaint)

            // 6. কথায়ঃ (dotted line y = 0.728)
            regPaint.textSize = 8.2f
            canvas.drawText(ellipsizeText(wordsStr, regPaint, rw * h.wordsMaxW), px(h.wordsX), py(0.718f), regPaint)

            if (extraLine.isNotBlank()) {
                metaPaint.textSize = 6.0f
                canvas.drawText(ellipsizeText(extraLine, metaPaint, rw * h.metaMaxW), px(h.metaX), py(0.778f), metaPaint)
            }
            if (donation.note.isNotBlank()) {
                metaPaint.textSize = 5.8f
                canvas.drawText(ellipsizeText("মন্তব্য: ${donation.note}", metaPaint, rw * h.metaMaxW), px(h.metaX), py(0.812f), metaPaint)
            }

            // 7. Receiver signature image or calligraphic name above dotted signature line (y = 0.815)
            if (receiverBmp != null) {
                canvas.drawBitmap(
                    receiverBmp,
                    null,
                    RectF(px(h.sigLeft), py(0.742f), px(h.sigRight), py(0.810f)),
                    Paint(Paint.FILTER_BITMAP_FLAG)
                )
            } else if (donation.receiverName.isNotBlank()) {
                sigPaint.textSize = 7.4f
                sigPaint.textAlign = Paint.Align.CENTER
                canvas.drawText(
                    ellipsizeText(donation.receiverName, sigPaint, rw * (h.sigRight - h.sigLeft)),
                    px((h.sigLeft + h.sigRight) / 2f),
                    py(0.806f),
                    sigPaint
                )
            }

            // Red watermark on each half if cancelled
            if (donation.receiptStatus == ReceiptStatus.CANCELLED.name) {
                val cx = px(if (h.bookCenter < 0.5f) 0.25f else 0.75f)
                val cy = py(0.56f)
                canvas.save()
                canvas.rotate(-22f, cx, cy)
                val wmPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    typeface = bengaliTypeface(context, true)
                    color = Color.argb(140, 179, 38, 30)
                    textSize = 20f
                    textAlign = Paint.Align.CENTER
                }
                canvas.drawText("বাতিলকৃত / CANCELLED", cx, cy, wmPaint)
                canvas.restore()
            }
        }

        // Small receipt reference caption below template frame for audit trace
        regPaint.color = mutedInk
        regPaint.textSize = 6.8f
        regPaint.textAlign = Paint.Align.CENTER
        canvas.drawText(
            "${profile.name} • পূর্ণ রসিদ নং: ${donation.receiptNumber} • হিজরি: ${BanglaUtils.formatHijriDateBn(donation.epochMillis)}",
            pageWidth / 2f,
            (rect.bottom + 14f).coerceAtMost(pageHeight - 8f),
            regPaint
        )

        doc.finishPage(page)
        val safeNo = donation.receiptNumber.replace(Regex("[^a-zA-Z0-9_-]"), "_")
        val file = MediaStorageHelper.getExportCacheFile(context, "receipt_$safeNo.pdf")
        FileOutputStream(file).use { doc.writeTo(it) }
        doc.close()
        return file
    }

    /**
     * Generates an A4 Portrait (595 x 842 pt) Income-Expense Report PDF using the official
     * mosque letterhead template (12 rows per page + মোট row, with automatic pagination).
     */
    fun generateFinancialReportPdf(
        context: Context,
        profile: MosqueProfileEntity,
        summary: FinancialSummary,
        donations: List<DonationEntity>,
        expenses: List<ExpenseRecordEntity>
    ): File {
        val doc = PdfDocument()
        val pageWidth = 595
        val pageHeight = 842
        val templateBmp = loadBitmapSafe(context, null, R.drawable.img_report_template_bg)

        data class LedgerRow(
            val dateText: String,
            val description: String,
            val incomeAmount: Double?,
            val expenseAmount: Double?,
            val note: String
        )

        val entries = mutableListOf<LedgerRow>()
        donations.filter { it.receiptStatus == ReceiptStatus.ACTIVE.name }.forEach { d ->
            entries.add(LedgerRow(d.dateText, "${d.donorName} (${d.category})", d.amount, null, d.receiptNumber.takeLast(8)))
        }
        expenses.filter { it.approvalStatus != ExpenseStatus.REJECTED.name }.forEach { e ->
            entries.add(
                LedgerRow(
                    e.dateText,
                    "${e.description} (${e.category})",
                    null,
                    e.amount,
                    ExpenseStatus.fromRaw(e.approvalStatus).labelBn
                )
            )
        }
        // Fallback summary rows if no individual entries exist yet
        val chunks = if (entries.isEmpty()) listOf(emptyList()) else entries.chunked(12)

        val darkInk = Color.parseColor("#0B2B1E")
        val greenInk = Color.parseColor("#0D6A43")
        val redInk = Color.parseColor("#9C2A23")
        val bold = Paint(Paint.ANTI_ALIAS_FLAG).apply { typeface = bengaliTypeface(context, true); color = darkInk }
        val reg = Paint(Paint.ANTI_ALIAS_FLAG).apply { typeface = bengaliTypeface(context, false); color = darkInk }

        chunks.forEachIndexed { pageIdx, rows ->
            val page = doc.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageIdx + 1).create())
            val canvas = page.canvas
            canvas.drawColor(Color.WHITE)

            val rect = if (templateBmp != null) {
                val r = fitRectPreserveAspect(templateBmp, pageWidth.toFloat(), pageHeight.toFloat(), margin = 4f)
                canvas.drawBitmap(templateBmp, null, r, Paint(Paint.FILTER_BITMAP_FLAG))
                r
            } else {
                RectF(4f, 4f, pageWidth - 4f, pageHeight - 4f)
            }

            val rw = rect.width()
            val rh = rect.height()
            fun px(f: Float) = rect.left + rw * f
            fun py(f: Float) = rect.top + rh * f

            // Official table grid fractions measured from img_report_template_bg.jpg
            val colSerialCenter = 0.136f
            val colDateCenter = 0.233f
            val colDescLeft = 0.300f
            val colDescMaxW = 0.268f
            val colIncomeRight = 0.676f
            val colExpenseRight = 0.782f
            val colNoteLeft = 0.798f
            val colNoteMaxW = 0.098f
            val tableTop = 0.463f
            val rowHeight = (0.770f - 0.463f) / 12f

            rows.forEachIndexed { idx, row ->
                val baseline = py(tableTop + idx * rowHeight + rowHeight * 0.68f)
                val serial = pageIdx * 12 + idx + 1

                reg.color = darkInk
                reg.textSize = 8.2f
                reg.textAlign = Paint.Align.CENTER
                canvas.drawText(BanglaUtils.toBanglaDigits(serial), px(colSerialCenter), baseline, reg)
                canvas.drawText(ellipsizeText(row.dateText, reg, rw * 0.105f), px(colDateCenter), baseline, reg)

                reg.textAlign = Paint.Align.LEFT
                canvas.drawText(ellipsizeText(row.description, reg, rw * colDescMaxW), px(colDescLeft), baseline, reg)

                reg.textAlign = Paint.Align.RIGHT
                row.incomeAmount?.let { amt ->
                    reg.color = greenInk
                    canvas.drawText(BanglaUtils.formatTakaPlain(amt), px(colIncomeRight), baseline, reg)
                }
                row.expenseAmount?.let { amt ->
                    reg.color = redInk
                    canvas.drawText(BanglaUtils.formatTakaPlain(amt), px(colExpenseRight), baseline, reg)
                }

                reg.textAlign = Paint.Align.LEFT
                reg.color = darkInk
                reg.textSize = 7.4f
                canvas.drawText(ellipsizeText(row.note, reg, rw * colNoteMaxW), px(colNoteLeft), baseline, reg)
            }

            // মোট (Total) row
            val totalBaseline = py(0.770f + (0.801f - 0.770f) * 0.68f)
            bold.textSize = 8.5f
            bold.textAlign = Paint.Align.RIGHT
            bold.color = greenInk
            canvas.drawText(BanglaUtils.formatTakaPlain(summary.totalIncome), px(colIncomeRight), totalBaseline, bold)
            bold.color = redInk
            canvas.drawText(BanglaUtils.formatTakaPlain(summary.totalExpense), px(colExpenseRight), totalBaseline, bold)
            bold.textAlign = Paint.Align.LEFT
            bold.color = darkInk
            bold.textSize = 6.8f
            canvas.drawText(
                ellipsizeText("ব্যালেন্স: ${BanglaUtils.formatTakaPlain(summary.balance)}", bold, rw * colNoteMaxW),
                px(colNoteLeft),
                totalBaseline,
                bold
            )

            // Center footer summary between President & Cashier pre-printed signatures
            reg.textAlign = Paint.Align.CENTER
            reg.color = darkInk
            reg.textSize = 7.5f
            canvas.drawText(
                "তারিখ: ${BanglaUtils.formatShortDateBn()} • পাতা ${BanglaUtils.toBanglaDigits(pageIdx + 1)}/${BanglaUtils.toBanglaDigits(chunks.size)}",
                px(0.50f),
                py(0.840f),
                reg
            )
            bold.textAlign = Paint.Align.CENTER
            bold.color = Color.parseColor("#0D4A34")
            bold.textSize = 7.8f
            canvas.drawText(
                "অবশিষ্ট তহবিল: ${BanglaUtils.formatTaka(summary.balance)}",
                px(0.50f),
                py(0.865f),
                bold
            )

            bold.textAlign = Paint.Align.LEFT
            reg.textAlign = Paint.Align.LEFT
            doc.finishPage(page)
        }

        val file = MediaStorageHelper.getExportCacheFile(context, "financial_report_${BanglaUtils.formatDateTimeStampFile()}.pdf")
        FileOutputStream(file).use { doc.writeTo(it) }
        doc.close()
        return file
    }

    /**
     * Generates an official Notice PDF using the uploaded mosque notice letterhead pad
     * with President's pre-printed signature at bottom right.
     */
    fun generateNoticePdf(
        context: Context,
        notice: NoticeEntity
    ): File {
        val doc = PdfDocument()
        val pageWidth = 595
        val pageHeight = 842
        val page = doc.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, 1).create())
        val canvas = page.canvas
        canvas.drawColor(Color.WHITE)

        val templateBmp = loadBitmapSafe(context, null, R.drawable.img_notice_template_bg)
        val rect = if (templateBmp != null) {
            val r = fitRectPreserveAspect(templateBmp, pageWidth.toFloat(), pageHeight.toFloat(), margin = 4f)
            canvas.drawBitmap(templateBmp, null, r, Paint(Paint.FILTER_BITMAP_FLAG))
            r
        } else {
            RectF(4f, 4f, pageWidth - 4f, pageHeight - 4f)
        }

        val rw = rect.width()
        val rh = rect.height()
        fun px(f: Float) = rect.left + rw * f
        fun py(f: Float) = rect.top + rh * f

        val emerald = Color.parseColor("#0D4A34")
        val darkInk = Color.parseColor("#11261D")
        val mutedInk = Color.parseColor("#475F53")

        val metaPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = bengaliTypeface(context, true)
            color = emerald
            textSize = 11f
        }
        canvas.drawText("বিষয়/ধরন: ${notice.category}", px(0.11f), py(0.320f), metaPaint)
        metaPaint.textAlign = Paint.Align.RIGHT
        metaPaint.color = mutedInk
        metaPaint.textSize = 10.5f
        canvas.drawText("তারিখ: ${notice.dateText} • ${notice.timeText}", px(0.89f), py(0.320f), metaPaint)

        // Centered bold notice title
        val titlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = bengaliTypeface(context, true)
            color = emerald
            textSize = 17f
        }
        val contentWidth = (rw * 0.78f).toInt().coerceAtLeast(100)
        val titleLayout = StaticLayout.Builder
            .obtain(notice.title, 0, notice.title.length, titlePaint, contentWidth)
            .setAlignment(Layout.Alignment.ALIGN_CENTER)
            .setLineSpacing(4f, 1.15f)
            .build()
        canvas.save()
        canvas.translate(px(0.11f), py(0.345f))
        titleLayout.draw(canvas)
        canvas.restore()

        val afterTitleY = py(0.345f) + titleLayout.height + 12f
        val dividerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#C6973F")
            strokeWidth = 1.2f
        }
        canvas.drawLine(px(0.22f), afterTitleY, px(0.78f), afterTitleY, dividerPaint)

        // Notice body text cleanly above President's pre-printed signature (y <= 0.785)
        val bodyPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = bengaliTypeface(context, false)
            color = darkInk
            textSize = 13.5f
        }
        val bodyLayout = StaticLayout.Builder
            .obtain(notice.description, 0, notice.description.length, bodyPaint, contentWidth)
            .setAlignment(Layout.Alignment.ALIGN_NORMAL)
            .setLineSpacing(6f, 1.25f)
            .build()
        val bodyTop = afterTitleY + 18f
        val maxBodyBottom = py(0.785f)
        canvas.save()
        canvas.clipRect(px(0.105f), bodyTop, px(0.895f), maxBodyBottom)
        canvas.translate(px(0.11f), bodyTop)
        bodyLayout.draw(canvas)
        canvas.restore()

        // Optional attached poster image below body if space permits
        if (!notice.posterLocalPath.isNullOrBlank()) {
            val posterBottom = bodyTop + bodyLayout.height + 14f
            val remainH = maxBodyBottom - posterBottom
            if (remainH > 90f) {
                loadBitmapSafe(context, notice.posterLocalPath)?.let { bmp ->
                    val maxW = rw * 0.65f
                    val aspect = bmp.width.toFloat() / bmp.height.toFloat().coerceAtLeast(1f)
                    val targetW: Float
                    val targetH: Float
                    if (maxW / aspect <= remainH) {
                        targetW = maxW
                        targetH = maxW / aspect
                    } else {
                        targetH = remainH
                        targetW = remainH * aspect
                    }
                    val left = px(0.50f) - targetW / 2f
                    canvas.drawBitmap(bmp, null, RectF(left, posterBottom, left + targetW, posterBottom + targetH), Paint(Paint.FILTER_BITMAP_FLAG))
                }
            }
        }

        doc.finishPage(page)
        val safeTitle = notice.title.take(18).replace(Regex("[^a-zA-Z0-9_-]"), "_").ifBlank { "notice" }
        val file = MediaStorageHelper.getExportCacheFile(context, "notice_${safeTitle}_${System.currentTimeMillis()}.pdf")
        FileOutputStream(file).use { doc.writeTo(it) }
        doc.close()
        return file
    }

    fun generateMusalliDirectoryPdf(
        context: Context,
        profile: MosqueProfileEntity,
        musallis: List<MusalliEntity>
    ): File {
        val doc = PdfDocument()
        val pageWidth = 595
        val pageHeight = 842
        val perPage = 32
        val chunks = if (musallis.isEmpty()) listOf(emptyList()) else musallis.chunked(perPage)
        val emerald = Color.parseColor("#0D4A34")
        val bold = Paint(Paint.ANTI_ALIAS_FLAG).apply { typeface = bengaliTypeface(context, true); color = Color.WHITE }
        val reg = Paint(Paint.ANTI_ALIAS_FLAG).apply { typeface = bengaliTypeface(context, false); color = Color.parseColor("#0F2119") }
        val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
        val logoBmp = loadBitmapSafe(context, profile.logoLocalPath, R.drawable.img_mosque_official_logo)
        val watermarkBmp = loadBitmapSafe(context, null, R.drawable.img_mosque_01)
        val wmPaint = Paint(Paint.FILTER_BITMAP_FLAG).apply { alpha = 18 }

        chunks.forEachIndexed { pageIdx, rows ->
            val page = doc.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageIdx + 1).create())
            val canvas = page.canvas
            watermarkBmp?.let { wm ->
                val wmRect = fitRectPreserveAspect(wm, pageWidth.toFloat(), pageHeight.toFloat(), margin = 36f)
                canvas.drawBitmap(wm, null, wmRect, wmPaint)
            }
            fill.color = emerald
            canvas.drawRect(0f, 0f, pageWidth.toFloat(), 68f, fill)
            logoBmp?.let {
                canvas.drawBitmap(it, null, RectF(22f, 11f, 68f, 57f), Paint(Paint.FILTER_BITMAP_FLAG))
            }
            bold.color = Color.WHITE; bold.textSize = 14f
            canvas.drawText("${profile.name} — মুসল্লি তালিকা", 78f, 32f, bold)
            reg.color = Color.parseColor("#DCECE3"); reg.textSize = 9.5f
            canvas.drawText("মোট মুসল্লি: ${BanglaUtils.toBanglaDigits(musallis.size)} জন | পাতা ${BanglaUtils.toBanglaDigits(pageIdx + 1)}", 78f, 50f, reg)

            var y = 94f
            reg.color = emerald; reg.textSize = 9.5f
            canvas.drawText("নাম", 28f, y, reg)
            canvas.drawText("পিতার নাম", 170f, y, reg)
            canvas.drawText("ঠিকানা", 310f, y, reg)
            canvas.drawText("মোবাইল", 468f, y, reg)
            y += 16f
            reg.color = Color.parseColor("#0F2119"); reg.textSize = 9f
            rows.forEachIndexed { i, m ->
                if (i % 2 == 0) {
                    fill.color = Color.parseColor("#F3F8F5")
                    canvas.drawRect(24f, y - 11f, pageWidth - 24f, y + 6f, fill)
                }
                canvas.drawText(m.name.take(22), 28f, y, reg)
                canvas.drawText(m.fatherName.take(20), 170f, y, reg)
                canvas.drawText(m.address.take(24), 310f, y, reg)
                canvas.drawText(BanglaUtils.toBanglaDigits(m.phone), 468f, y, reg)
                y += 20f
            }
            doc.finishPage(page)
        }
        val file = MediaStorageHelper.getExportCacheFile(context, "musalli_list_${BanglaUtils.formatDateTimeStampFile()}.pdf")
        FileOutputStream(file).use { doc.writeTo(it) }
        doc.close()
        return file
    }

    fun printPdfFile(context: Context, file: File, jobName: String) {
        val printManager = context.getSystemService(Context.PRINT_SERVICE) as? PrintManager ?: return
        val adapter = object : PrintDocumentAdapter() {
            override fun onLayout(
                oldAttributes: PrintAttributes?,
                newAttributes: PrintAttributes,
                cancellationSignal: CancellationSignal?,
                callback: LayoutResultCallback,
                extras: Bundle?
            ) {
                if (cancellationSignal?.isCanceled == true) {
                    callback.onLayoutCancelled()
                    return
                }
                val info = PrintDocumentInfo.Builder(file.name)
                    .setContentType(PrintDocumentInfo.CONTENT_TYPE_DOCUMENT)
                    .build()
                callback.onLayoutFinished(info, true)
            }

            override fun onWrite(
                pages: Array<out PageRange>?,
                destination: ParcelFileDescriptor,
                cancellationSignal: CancellationSignal?,
                callback: WriteResultCallback
            ) {
                try {
                    FileInputStream(file).use { input ->
                        FileOutputStream(destination.fileDescriptor).use { output ->
                            input.copyTo(output)
                        }
                    }
                    callback.onWriteFinished(arrayOf(PageRange.ALL_PAGES))
                } catch (e: Exception) {
                    callback.onWriteFailed(e.message)
                }
            }
        }
        printManager.print(jobName, adapter, null)
    }

    fun shareFile(context: Context, file: File, mimeType: String, chooserTitle: String) {
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = mimeType
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(intent, chooserTitle))
    }
}
