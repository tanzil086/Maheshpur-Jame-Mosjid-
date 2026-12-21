package com.example.ui.components

import android.graphics.BitmapFactory
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.PrayerTimeEntity
import com.example.ui.theme.*
import com.example.util.BanglaUtils
import java.io.File
import java.util.Calendar

@Composable
fun MosqueLogoBadge(
    logoLocalPath: String?,
    size: Dp = 56.dp,
    modifier: Modifier = Modifier
) {
    val customBitmap = remember(logoLocalPath) {
        if (!logoLocalPath.isNullOrBlank()) {
            val f = File(logoLocalPath)
            if (f.exists()) BitmapFactory.decodeFile(f.absolutePath)?.asImageBitmap() else null
        } else null
    }
    Box(
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .background(Color.White)
            .border(2.dp, GoldPrimary, CircleShape)
            .padding(3.dp),
        contentAlignment = Alignment.Center
    ) {
        if (customBitmap != null) {
            Image(
                bitmap = customBitmap,
                contentDescription = "মসজিদের লোগো",
                modifier = Modifier.fillMaxSize().clip(CircleShape),
                contentScale = ContentScale.Crop
            )
        } else {
            Image(
                painter = painterResource(R.drawable.img_mosque_official_logo),
                contentDescription = "মসজিদের লোগো",
                modifier = Modifier.fillMaxSize().clip(CircleShape),
                contentScale = ContentScale.Crop
            )
        }
    }
}

@Composable
fun LocalImageOrFallback(
    localPath: String?,
    contentDescription: String,
    modifier: Modifier = Modifier,
    fallbackIcon: ImageVector = Icons.Rounded.Person,
    shape: androidx.compose.ui.graphics.Shape = CircleShape
) {
    val bundledResId = remember(localPath) { resolveBundledDrawable(localPath) }
    val bmp = remember(localPath, bundledResId) {
        if (bundledResId == null && !localPath.isNullOrBlank() && !localPath.startsWith("res://")) {
            val f = File(localPath)
            if (f.exists()) BitmapFactory.decodeFile(f.absolutePath)?.asImageBitmap() else null
        } else null
    }
    Box(
        modifier = modifier
            .clip(shape)
            .background(MaterialTheme.colorScheme.primaryContainer),
        contentAlignment = Alignment.Center
    ) {
        when {
            bundledResId != null -> {
                Image(
                    painter = painterResource(bundledResId),
                    contentDescription = contentDescription,
                    modifier = Modifier.fillMaxSize(),
                    contentScale = ContentScale.Crop
                )
            }
            bmp != null -> {
                Image(bitmap = bmp, contentDescription = contentDescription, modifier = Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
            }
            else -> {
                Icon(
                    imageVector = fallbackIcon,
                    contentDescription = contentDescription,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.fillMaxSize(0.55f)
                )
            }
        }
    }
}

fun resolveBundledDrawable(localPath: String?): Int? {
    if (localPath.isNullOrBlank() || !localPath.startsWith("res://")) return null
    return when (localPath.removePrefix("res://")) {
        "img_portrait_president" -> R.drawable.img_portrait_president
        "img_portrait_vice_president" -> R.drawable.img_portrait_vice_president
        "img_portrait_organizing_secretary" -> R.drawable.img_portrait_organizing_secretary
        "img_portrait_cashier" -> R.drawable.img_portrait_cashier
        "img_portrait_khatib" -> R.drawable.img_portrait_khatib
        "img_mosque_01" -> R.drawable.img_mosque_01
        else -> null
    }
}

data class MosqueGalleryItem(val resId: Int, val captionBn: String)

val MosqueGalleryPhotos: List<MosqueGalleryItem> = listOf(
    MosqueGalleryItem(R.drawable.img_mosque_01, "মহেশপুর দক্ষিণ-পশ্চিমপাড়া জামে মসজিদ (সম্মুখ দৃশ্য - নকশা)"),
    MosqueGalleryItem(R.drawable.img_mosque_02, "মসজিদের মূল স্থাপত্য নকশা (উত্তর-পশ্চিম কোণ)"),
    MosqueGalleryItem(R.drawable.img_mosque_03, "মসজিদের প্রস্তাবিত মিনার ও সম্মুখভাগ"),
    MosqueGalleryItem(R.drawable.img_mosque_04, "পুনর্নির্মাণ ২০২৫ — আকাশ থেকে বর্তমান দৃশ্য"),
    MosqueGalleryItem(R.drawable.img_mosque_05, "প্রধান প্রবেশদ্বার ও নামফলক"),
    MosqueGalleryItem(R.drawable.img_mosque_06, "মসজিদের সম্মুখভাগের বাস্তব চিত্র"),
    MosqueGalleryItem(R.drawable.img_mosque_07, "পুনর্নির্মাণ কাজের সরাসরি দৃশ্য"),
    MosqueGalleryItem(R.drawable.img_mosque_08, "দক্ষিণ-পশ্চিম পাশের দৃশ্য ও বারান্দা"),
    MosqueGalleryItem(R.drawable.img_mosque_09, "মসজিদের ভেতরের মিহরাব ও মিম্বর"),
    MosqueGalleryItem(R.drawable.img_mosque_10, "সবুজ প্রকৃতির মাঝে জামে মসজিদ"),
    MosqueGalleryItem(R.drawable.img_mosque_11, "নামাজের কক্ষ ও অভ্যন্তরীণ সৌন্দর্য")
)

/**
 * Renders mosque_01.jpg as a gentle architectural watermark behind screens and cards.
 */
@Composable
fun MosqueWatermarkBackground(
    modifier: Modifier = Modifier,
    alpha: Float = 0.055f,
    content: @Composable BoxScope.() -> Unit
) {
    Box(modifier = modifier) {
        Image(
            painter = painterResource(R.drawable.img_mosque_01),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            alpha = alpha,
            modifier = Modifier.fillMaxSize()
        )
        content()
    }
}

@Composable
fun IslamicSectionHeader(
    title: String,
    icon: ImageVector,
    modifier: Modifier = Modifier,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(MaterialTheme.colorScheme.primaryContainer),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(19.dp))
            }
            Spacer(Modifier.width(10.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onBackground,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        if (actionLabel != null && onAction != null) {
            TextButton(onClick = onAction) {
                Text(actionLabel, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
            }
        }
    }
}

@Composable
fun MetricStatCard(
    title: String,
    value: String,
    icon: ImageVector,
    accentColor: Color,
    containerColor: Color = MaterialTheme.colorScheme.surface,
    subtitle: String? = null,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(18.dp),
        color = containerColor,
        tonalElevation = 1.dp,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier.size(30.dp).clip(RoundedCornerShape(9.dp)).background(accentColor.copy(alpha = 0.14f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(icon, contentDescription = null, tint = accentColor, modifier = Modifier.size(18.dp))
                }
                Spacer(Modifier.width(8.dp))
                Text(
                    title,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(Modifier.height(8.dp))
            Text(
                value,
                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (!subtitle.isNullOrBlank()) {
                Spacer(Modifier.height(2.dp))
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}

@Composable
fun StatusBadge(
    text: String,
    containerColor: Color,
    contentColor: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(50),
        color = containerColor
    ) {
        Text(
            text = text,
            color = contentColor,
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
fun EmptyStateCard(
    icon: ImageVector,
    title: String,
    message: String,
    modifier: Modifier = Modifier,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(
            modifier = Modifier.padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(
                modifier = Modifier.size(56.dp).clip(CircleShape).background(MaterialTheme.colorScheme.primaryContainer),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(28.dp))
            }
            Spacer(Modifier.height(12.dp))
            Text(title, style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center)
            Spacer(Modifier.height(4.dp))
            Text(
                message,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
            if (actionLabel != null && onAction != null) {
                Spacer(Modifier.height(14.dp))
                Button(onClick = onAction) {
                    Text(actionLabel)
                }
            }
        }
    }
}

@Composable
fun CategoryBarChart(
    data: Map<String, Double>,
    barColor: Color,
    modifier: Modifier = Modifier
) {
    val entries = remember(data) { data.entries.sortedByDescending { it.value }.take(6) }
    val maxVal = remember(entries) { entries.maxOfOrNull { it.value }?.coerceAtLeast(1.0) ?: 1.0 }
    if (entries.isEmpty()) {
        EmptyStateCard(
            icon = Icons.Rounded.BarChart,
            title = "চার্টের তথ্য নেই",
            message = "আয় বা ব্যয় যুক্ত হলে এখানে খাতভিত্তিক গ্রাফ দেখাবে।"
        )
        return
    }
    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        entries.forEach { (label, value) ->
            val ratio = (value / maxVal).toFloat().coerceIn(0f, 1f)
            Column {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(label, style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                    Text(BanglaUtils.formatTaka(value), style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold), color = barColor)
                }
                Spacer(Modifier.height(4.dp))
                Canvas(modifier = Modifier.fillMaxWidth().height(12.dp)) {
                    drawRoundRect(
                        color = barColor.copy(alpha = 0.14f),
                        size = Size(size.width, size.height),
                        cornerRadius = CornerRadius(size.height / 2f, size.height / 2f)
                    )
                    if (ratio > 0f) {
                        drawRoundRect(
                            brush = Brush.horizontalGradient(listOf(barColor, barColor.copy(alpha = 0.78f))),
                            size = Size(size.width * ratio, size.height),
                            cornerRadius = CornerRadius(size.height / 2f, size.height / 2f)
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun IncomeExpenseCompareDonut(
    totalIncome: Double,
    totalExpense: Double,
    modifier: Modifier = Modifier
) {
    val total = (totalIncome + totalExpense).coerceAtLeast(1.0)
    val incomeAngle = ((totalIncome / total) * 360f).toFloat()
    val expenseAngle = ((totalExpense / total) * 360f).toFloat()

    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(20.dp)
    ) {
        Box(modifier = Modifier.size(116.dp), contentAlignment = Alignment.Center) {
            Canvas(modifier = Modifier.fillMaxSize().padding(8.dp)) {
                val stroke = Stroke(width = 18.dp.toPx(), cap = StrokeCap.Butt)
                if (totalIncome <= 0 && totalExpense <= 0) {
                    drawArc(color = OutlineSage, startAngle = 0f, sweepAngle = 360f, useCenter = false, style = stroke)
                } else {
                    drawArc(color = StatusSuccess, startAngle = -90f, sweepAngle = incomeAngle, useCenter = false, style = stroke)
                    drawArc(color = StatusError, startAngle = -90f + incomeAngle, sweepAngle = expenseAngle, useCenter = false, style = stroke)
                }
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text("ব্যালেন্স", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(
                    BanglaUtils.formatTakaPlain(totalIncome - totalExpense),
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                    textAlign = TextAlign.Center
                )
            }
        }
        Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.weight(1f)) {
            LegendItem("মোট আয়", BanglaUtils.formatTaka(totalIncome), StatusSuccess)
            LegendItem("মোট ব্যয়", BanglaUtils.formatTaka(totalExpense), StatusError)
            LegendItem("অবশিষ্ট", BanglaUtils.formatTaka(totalIncome - totalExpense), GoldPrimary)
        }
    }
}

@Composable
private fun LegendItem(label: String, value: String, color: Color) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(10.dp).clip(CircleShape).background(color))
        Spacer(Modifier.width(8.dp))
        Column {
            Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(value, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold))
        }
    }
}

data class NextPrayerInfo(
    val prayerNameBn: String,
    val jamaatTimeFormatted: String,
    val remainingSeconds: Long
)

fun computeNextPrayer(prayers: List<PrayerTimeEntity>, nowMillis: Long): NextPrayerInfo {
    val daily = prayers.filter { it.prayerKey != "JUMUAH" }.sortedBy { it.sortOrder }
    if (daily.isEmpty()) return NextPrayerInfo("ফজর", "৫:৪০ AM", 0L)
    val nowCal = BanglaUtils.currentCalendarBD(nowMillis)
    val nowSeconds = nowCal.get(Calendar.HOUR_OF_DAY) * 3600L +
        nowCal.get(Calendar.MINUTE) * 60L +
        nowCal.get(Calendar.SECOND)

    for (p in daily) {
        val parts = p.jamaatTime.split(":")
        val h = parts.getOrNull(0)?.toIntOrNull() ?: continue
        val m = parts.getOrNull(1)?.toIntOrNull() ?: continue
        val pSec = h * 3600L + m * 60L
        if (pSec > nowSeconds) {
            return NextPrayerInfo(p.nameBn, BanglaUtils.formatTime24hToBn(p.jamaatTime), pSec - nowSeconds)
        }
    }
    val fajr = daily.first()
    val fParts = fajr.jamaatTime.split(":")
    val fSec = (fParts.getOrNull(0)?.toIntOrNull() ?: 5) * 3600L + (fParts.getOrNull(1)?.toIntOrNull() ?: 40) * 60L
    val remain = (86400L - nowSeconds) + fSec
    return NextPrayerInfo(fajr.nameBn, BanglaUtils.formatTime24hToBn(fajr.jamaatTime), remain)
}
