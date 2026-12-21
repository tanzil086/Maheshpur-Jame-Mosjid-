package com.example.ui.components

import android.graphics.BitmapFactory
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.model.DonationEntity
import com.example.data.model.ReceiptStatus
import com.example.data.model.SignatureAssetEntity
import com.example.util.BanglaUtils
import java.io.File

/**
 * Exact 1:1 in-app visual replica of the official dual-copy mosque receipt template
 * (LEFT: মসজিদ কপি | RIGHT: দানকারী কপি) with automatic বাংলা বহি নং.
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
    val dateStr = remember(donation.epochMillis) { BanglaUtils.formatShortDateBn(donation.epochMillis) }
    val amountStr = remember(donation.amount, donation.category) {
        "${BanglaUtils.formatTakaPlain(donation.amount)} (${donation.category})"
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
            val scale = (w / 320.dp).coerceIn(0.65f, 2.2f)

            Image(
                painter = painterResource(R.drawable.img_receipt_template_bg),
                contentDescription = "অফিসিয়াল আদায় রশিদ",
                contentScale = ContentScale.FillBounds,
                modifier = Modifier.fillMaxSize()
            )

            // Draw both halves accurately matching img_receipt_template_bg.jpg
            ReceiptHalfOverlay(
                isRightCopy = false,
                w = w, h = h, scale = scale,
                bookNo = bookNo,
                dateStr = dateStr,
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
                dateStr = dateStr,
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
    w: androidx.compose.ui.unit.Dp,
    h: androidx.compose.ui.unit.Dp,
    scale: Float,
    bookNo: String,
    dateStr: String,
    donorName: String,
    address: String,
    amountStr: String,
    wordsStr: String,
    receiverName: String,
    receiverBmp: androidx.compose.ui.graphics.ImageBitmap?,
    isCancelled: Boolean
) {
    val ink = Color(0xFF0B2B1E)
    val emerald = Color(0xFF0D4A34)
    val baseSize = (5.0f * scale).sp
    val smallSize = (4.1f * scale).sp

    val bookX = if (isRightCopy) 0.580f else 0.078f
    val dateX = if (isRightCopy) 0.862f else 0.362f
    val nameX = if (isRightCopy) 0.592f else 0.082f
    val addrX = if (isRightCopy) 0.606f else 0.095f
    val amtX = if (isRightCopy) 0.633f else 0.123f
    val wordsX = if (isRightCopy) 0.606f else 0.095f
    val sigX = if (isRightCopy) 0.840f else 0.338f

    // Auto বহি নং
    Text(
        text = bookNo,
        color = emerald,
        fontSize = smallSize,
        fontWeight = FontWeight.Bold,
        maxLines = 1,
        modifier = Modifier
            .offset(x = w * bookX, y = h * 0.398f)
            .width(w * 0.074f)
    )
    // Date
    Text(
        text = dateStr,
        color = ink,
        fontSize = smallSize,
        maxLines = 1,
        overflow = TextOverflow.Clip,
        modifier = Modifier
            .offset(x = w * dateX, y = h * 0.398f)
            .width(w * 0.098f)
    )
    // Name
    Text(
        text = donorName,
        color = ink,
        fontSize = baseSize,
        fontWeight = FontWeight.Bold,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = Modifier
            .offset(x = w * nameX, y = h * 0.484f)
            .width(w * 0.355f)
    )
    // Address
    Text(
        text = address.ifBlank { "—" },
        color = ink,
        fontSize = smallSize,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = Modifier
            .offset(x = w * addrX, y = h * 0.544f)
            .width(w * 0.340f)
    )
    // Amount
    Text(
        text = amountStr,
        color = emerald,
        fontSize = baseSize,
        fontWeight = FontWeight.Bold,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = Modifier
            .offset(x = w * amtX, y = h * 0.604f)
            .width(w * 0.278f)
    )
    // Words
    Text(
        text = wordsStr,
        color = ink,
        fontSize = smallSize,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = Modifier
            .offset(x = w * wordsX, y = h * 0.664f)
            .width(w * 0.340f)
    )
    // Receiver signature or name
    Box(
        modifier = Modifier
            .offset(x = w * sigX, y = h * 0.742f)
            .size(width = w * 0.110f, height = h * 0.074f),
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
                color = emerald,
                fontSize = (3.6f * scale).sp,
                maxLines = 1,
                textAlign = TextAlign.Center,
                overflow = TextOverflow.Ellipsis
            )
        }
    }

    if (isCancelled) {
        Text(
            text = "বাতিলকৃত",
            color = Color(0xFFB3261E).copy(alpha = 0.75f),
            fontSize = (11f * scale).sp,
            fontWeight = FontWeight.ExtraBold,
            modifier = Modifier
                .align(Alignment.TopStart)
                .offset(x = w * (if (isRightCopy) 0.64f else 0.14f), y = h * 0.48f)
                .rotate(-22f)
                .background(Color.White.copy(alpha = 0.55f), RoundedCornerShape(4.dp))
                .padding(horizontal = 6.dp, vertical = 2.dp)
        )
    }
}
