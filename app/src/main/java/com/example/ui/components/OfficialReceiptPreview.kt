package com.example.ui.components

import android.graphics.BitmapFactory
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.model.DonationEntity
import com.example.data.model.ReceiptStatus
import com.example.data.model.SignatureAssetEntity
import com.example.ui.theme.HandwritingFontFamily
import com.example.ui.theme.ScriptFontFamily
import com.example.util.BanglaUtils
import java.io.File
import java.util.Calendar

/**
 * Exact 1:1 in-app visual replica of the official dual-copy mosque receipt template
 * (LEFT: মসজিদ কপি | RIGHT: দানকারী কপি).
 *
 * Every field coordinate is pixel-measured directly from img_receipt_template_bg.jpg (1493x640)
 * so text sits flush on top of every dotted line, rendered in authentic handwriting-style ink.
 */
@Composable
fun OfficialReceiptPreviewCard(
    donation: DonationEntity,
    signatures: List<SignatureAssetEntity> = emptyList(),
    modifier: Modifier = Modifier
) {
    val docType = if (donation.category.contains("নির্মাণ")) "CONSTRUCTION_RECEIPT" else "GENERAL_RECEIPT"
    val receiverSig = remember(signatures, docType) {
        signatures.firstOrNull { it.assignedDocType == docType && it.roleSlot == "RECEIVER" }
            ?: signatures.firstOrNull { it.roleSlot == "RECEIVER" }
    }
    val receiverBmp = remember(receiverSig?.localPath) {
        val path = receiverSig?.localPath
        if (!path.isNullOrBlank()) {
            val f = File(path)
            if (f.exists()) BitmapFactory.decodeFile(f.absolutePath)?.asImageBitmap() else null
        } else null
    }

    val bookNo = remember(donation.receiptNumber) { BanglaUtils.formatReceiptBookNo(donation.receiptNumber) }
    val dateParts = remember(donation.epochMillis) {
        val cal = BanglaUtils.currentCalendarBD(donation.epochMillis)
        val dd = BanglaUtils.toBanglaDigits(cal.get(Calendar.DAY_OF_MONTH).toString().padStart(2, '0'))
        val mm = BanglaUtils.toBanglaDigits((cal.get(Calendar.MONTH) + 1).toString().padStart(2, '0'))
        val yy = BanglaUtils.toBanglaDigits((cal.get(Calendar.YEAR) % 100).toString().padStart(2, '0'))
        Triple(dd, mm, yy)
    }
    val amountStr = remember(donation.amount, donation.category) {
        "${BanglaUtils.formatTakaPlain(donation.amount).replace("৳", "").trim()} (${donation.category})"
    }
    val wordsStr = remember(donation.amount) { BanglaUtils.amountToBanglaWords(donation.amount) }
    val isCancelled = donation.receiptStatus == ReceiptStatus.CANCELLED.name

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(10.dp),
        color = Color.White,
        border = BorderStroke(1.dp, Color(0xFFC8D6CD)),
        shadowElevation = 2.dp
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(1493f / 640f)
        ) {
            val w = maxWidth
            val h = maxHeight
            val scale = (w / 320.dp).coerceIn(0.62f, 2.2f)

            Image(
                painter = painterResource(R.drawable.img_receipt_template_bg),
                contentDescription = "অফিসিয়াল আদায় রশিদ",
                contentScale = ContentScale.FillBounds,
                modifier = Modifier.fillMaxSize()
            )

            ReceiptHalfOverlay(
                isRightCopy = false,
                w = w, h = h, scale = scale,
                bookNo = bookNo,
                dayBn = dateParts.first,
                monthBn = dateParts.second,
                yearSuffixBn = dateParts.third,
                donorName = donation.donorName,
                address = donation.address,
                amountStr = amountStr,
                wordsStr = wordsStr,
                receiverName = donation.receiverName,
                receiverBmp = receiverBmp,
                isCancelled = isCancelled
            )
            ReceiptHalfOverlay(
                isRightCopy = true,
                w = w, h = h, scale = scale,
                bookNo = bookNo,
                dayBn = dateParts.first,
                monthBn = dateParts.second,
                yearSuffixBn = dateParts.third,
                donorName = donation.donorName,
                address = donation.address,
                amountStr = amountStr,
                wordsStr = wordsStr,
                receiverName = donation.receiverName,
                receiverBmp = receiverBmp,
                isCancelled = isCancelled
            )
        }
    }
}

@Composable
private fun BoxScope.ReceiptHalfOverlay(
    isRightCopy: Boolean,
    w: Dp,
    h: Dp,
    scale: Float,
    bookNo: String,
    dayBn: String,
    monthBn: String,
    yearSuffixBn: String,
    donorName: String,
    address: String,
    amountStr: String,
    wordsStr: String,
    receiverName: String,
    receiverBmp: androidx.compose.ui.graphics.ImageBitmap?,
    isCancelled: Boolean
) {
    // Classic fountain-pen ink blue so entries clearly read like authentic handwriting on paper
    val penInk = Color(0xFF0E3B76)
    val sigInk = Color(0xFF0B3568)
    val handwritingStyle = TextStyle(
        fontFamily = HandwritingFontFamily,
        fontStyle = FontStyle.Italic,
        fontWeight = FontWeight.Medium,
        color = penInk,
        platformStyle = PlatformTextStyle(includeFontPadding = false)
    )
    // Authentic printed receipt-book serial/numbering-machine stamp font (NOT handwriting)
    val bookStampStyle = TextStyle(
        fontFamily = FontFamily.Monospace,
        fontStyle = FontStyle.Normal,
        fontWeight = FontWeight.ExtraBold,
        letterSpacing = (0.35f * scale).sp,
        color = Color(0xFFA81D1D),
        platformStyle = PlatformTextStyle(includeFontPadding = false)
    )
    val baseSize = (5.4f * scale).sp
    val smallSize = (4.5f * scale).sp
    val bookNoSize = (4.4f * scale).sp
    val dateSize = (4.1f * scale).sp
    val lineBoxH = 0.058f

    // Exact pixel-measured dotted line positions (fraction of 1493x640 template)
    val bookX = if (isRightCopy) 0.576f else 0.080f
    val bookW = if (isRightCopy) 0.068f else 0.064f

    val dayX = if (isRightCopy) 0.869f else 0.369f
    val monthX = if (isRightCopy) 0.894f else 0.394f
    val yearX = if (isRightCopy) 0.933f else 0.432f

    val nameX = if (isRightCopy) 0.587f else 0.085f
    val nameW = if (isRightCopy) 0.358f else 0.360f

    val addrX = if (isRightCopy) 0.600f else 0.092f
    val addrW = if (isRightCopy) 0.345f else 0.353f

    val amtX = if (isRightCopy) 0.629f else 0.128f
    val amtW = if (isRightCopy) 0.282f else 0.277f

    val wordsX = if (isRightCopy) 0.600f else 0.096f
    val wordsW = if (isRightCopy) 0.345f else 0.349f

    val sigX = if (isRightCopy) 0.838f else 0.338f
    val sigW = 0.096f

    // 1. Auto বহি নং — authentic printed receipt-book stamp font (dotted line y = 0.440)
    LineAlignedText(
        text = bookNo,
        xStart = bookX, yLineBottom = 0.434f, widthFrac = bookW, heightFrac = 0.050f,
        w = w, h = h,
        style = bookStampStyle.copy(fontSize = bookNoSize),
        alignment = Alignment.BottomCenter,
        textAlign = TextAlign.Center
    )

    // 2. Date slots aligned inside pre-printed ....../....../২০..... (dotted line y = 0.440)
    LineAlignedText(
        text = dayBn,
        xStart = dayX, yLineBottom = 0.434f, widthFrac = 0.020f, heightFrac = 0.046f,
        w = w, h = h,
        style = handwritingStyle.copy(fontSize = dateSize, fontWeight = FontWeight.Bold),
        alignment = Alignment.BottomCenter,
        textAlign = TextAlign.Center
    )
    LineAlignedText(
        text = monthBn,
        xStart = monthX, yLineBottom = 0.434f, widthFrac = 0.022f, heightFrac = 0.046f,
        w = w, h = h,
        style = handwritingStyle.copy(fontSize = dateSize, fontWeight = FontWeight.Bold),
        alignment = Alignment.BottomCenter,
        textAlign = TextAlign.Center
    )
    LineAlignedText(
        text = yearSuffixBn,
        xStart = yearX, yLineBottom = 0.434f, widthFrac = 0.018f, heightFrac = 0.046f,
        w = w, h = h,
        style = handwritingStyle.copy(fontSize = dateSize, fontWeight = FontWeight.Bold),
        alignment = Alignment.BottomStart,
        textAlign = TextAlign.Start
    )

    // 3. নামঃ (dotted line y = 0.533)
    LineAlignedText(
        text = donorName,
        xStart = nameX, yLineBottom = 0.525f, widthFrac = nameW, heightFrac = lineBoxH,
        w = w, h = h,
        style = handwritingStyle.copy(fontSize = baseSize, fontWeight = FontWeight.SemiBold)
    )

    // 4. ঠিকানাঃ (dotted line y = 0.598)
    LineAlignedText(
        text = address.ifBlank { "—" },
        xStart = addrX, yLineBottom = 0.591f, widthFrac = addrW, heightFrac = lineBoxH,
        w = w, h = h,
        style = handwritingStyle.copy(fontSize = smallSize)
    )

    // 5. দানের পরিমানঃ (dotted line y = 0.663)
    LineAlignedText(
        text = amountStr,
        xStart = amtX, yLineBottom = 0.655f, widthFrac = amtW, heightFrac = lineBoxH,
        w = w, h = h,
        style = handwritingStyle.copy(fontSize = baseSize, fontWeight = FontWeight.Bold)
    )

    // 6. কথায়ঃ (dotted line y = 0.728)
    LineAlignedText(
        text = wordsStr,
        xStart = wordsX, yLineBottom = 0.721f, widthFrac = wordsW, heightFrac = lineBoxH,
        w = w, h = h,
        style = handwritingStyle.copy(fontSize = smallSize)
    )

    // 7. Receiver signature image or handwritten-script name above dotted signature line (y = 0.815)
    Box(
        modifier = Modifier
            .offset(x = w * sigX, y = h * 0.746f)
            .size(width = w * sigW, height = h * 0.066f),
        contentAlignment = Alignment.BottomCenter
    ) {
        if (receiverBmp != null) {
            Image(
                bitmap = receiverBmp,
                contentDescription = "আদায়কারীর স্বাক্ষর",
                contentScale = ContentScale.Fit,
                modifier = Modifier.fillMaxSize()
            )
        } else if (receiverName.isNotBlank()) {
            Text(
                text = receiverName,
                style = TextStyle(
                    fontFamily = ScriptFontFamily,
                    fontStyle = FontStyle.Italic,
                    fontSize = (4.0f * scale).sp,
                    color = sigInk,
                    platformStyle = PlatformTextStyle(includeFontPadding = false)
                ),
                maxLines = 1,
                textAlign = TextAlign.Center,
                overflow = TextOverflow.Ellipsis
            )
        }
    }

    if (isCancelled) {
        Text(
            text = "বাতিলকৃত",
            color = Color(0xFFB3261E).copy(alpha = 0.78f),
            fontSize = (11f * scale).sp,
            fontWeight = FontWeight.ExtraBold,
            modifier = Modifier
                .align(Alignment.TopStart)
                .offset(x = w * (if (isRightCopy) 0.64f else 0.14f), y = h * 0.48f)
                .rotate(-22f)
                .background(Color.White.copy(alpha = 0.58f), RoundedCornerShape(4.dp))
                .padding(horizontal = 6.dp, vertical = 2.dp)
        )
    }
}

@Composable
private fun BoxScope.LineAlignedText(
    text: String,
    xStart: Float,
    yLineBottom: Float,
    widthFrac: Float,
    heightFrac: Float,
    w: Dp,
    h: Dp,
    style: TextStyle,
    alignment: Alignment = Alignment.BottomStart,
    textAlign: TextAlign = TextAlign.Start
) {
    Box(
        modifier = Modifier
            .offset(x = w * xStart, y = h * (yLineBottom - heightFrac))
            .size(width = w * widthFrac, height = h * heightFrac),
        contentAlignment = alignment
    ) {
        Text(
            text = text,
            style = style,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = textAlign
        )
    }
}
