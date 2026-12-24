package com.example.ui.screens

import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.collectIsDraggedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.model.RamadanDaySchedule
import com.example.data.model.computeRamadanCountdown
import com.example.ui.MosqueUiState
import com.example.ui.components.GlassCard
import com.example.ui.components.IslamicSectionHeader
import com.example.ui.components.IslamicStatusHeader
import com.example.ui.components.MosqueWatermarkBackground
import com.example.ui.components.StatusBadge
import com.example.ui.theme.*
import com.example.util.BanglaUtils
import kotlinx.coroutines.delay

private data class RamadanVerse(
    val topicBn: String,
    val arabic: String,
    val translationBn: String,
    val referenceBn: String
)

private val verifiedRamadanQuranAndHadith = listOf(
    RamadanVerse(
        topicBn = "রোজার ফরজিয়াত",
        arabic = "يَا أَيُّهَا الَّذِينَ آمَنُوا كُتِبَ عَلَيْكُمُ الصِّيَامُ كَمَا كُتِبَ عَلَى الَّذِينَ مِن قَبْلِكُمْ لَعَلَّكُمْ تَتَّقُونَ",
        translationBn = "হে মুমিনগণ! তোমাদের ওপর সিয়াম (রোজা) ফরজ করা হয়েছে, যেমন ফরজ করা হয়েছিল তোমাদের পূর্ববর্তীদের ওপর; যাতে তোমরা তাকওয়া (আল্লাহভীতি) অর্জন করতে পারো।",
        referenceBn = "সূরা আল-বাকারা: ১৮৩"
    ),
    RamadanVerse(
        topicBn = "মাহে রমজান ও কুরআন",
        arabic = "شَهْرُ رَمَضَانَ الَّذِي أُنزِلَ فِيهِ الْقُرْآنُ هُدًى لِّلنَّاسِ وَبَيِّنَاتٍ مِّنَ الْهُدَىٰ وَالْفُرْقَانِ ۚ فَمَن شَهِدَ مِنكُمُ الشَّهْرَ فَلْيَصُمْهُ",
        translationBn = "রমজান মাসই হলো সেই মাস, যাতে নাজিল করা হয়েছে কুরআন—মানুষের জন্য হিদায়াত, সৎপথের স্পষ্ট নিদর্শন এবং সত্য-মিথ্যার পার্থক্যকারী রূপে। কাজেই তোমাদের মধ্যে যে ব্যক্তি এ মাস পাবে, সে যেন এ মাসে রোজা রাখে।",
        referenceBn = "সূরা আল-বাকারা: ১৮৫"
    ),
    RamadanVerse(
        topicBn = "সেহরি ও ইফতারের সীমা",
        arabic = "وَكُلُوا وَاشْرَبُوا حَتَّىٰ يَتَبَيَّنَ لَكُمُ الْخَيْطُ الْأَبْيَضُ مِنَ الْخَيْطِ الْأَسْوَدِ مِنَ الْفَجْرِ ۖ ثُمَّ أَتِمُّوا الصِّيَامَ إِلَى اللَّيْلِ",
        translationBn = "আর তোমরা পানাহার করো যতক্ষণ না রাতের কালো রেখা হতে ফজরের সাদা রেখা তোমাদের কাছে স্পষ্ট হয়। অতঃপর রাত পর্যন্ত রোজা পূর্ণ করো।",
        referenceBn = "সূরা আল-বাকারা: ১৮৭"
    ),
    RamadanVerse(
        topicBn = "সেহরির বরকত",
        arabic = "تَسَحَّرُوا فَإِنَّ فِي السَّحُورِ بَرَكَةً",
        translationBn = "তোমরা সেহরি খাও; কেননা সেহরিতে বরকত (কল্যাণ) রয়েছে।",
        referenceBn = "সহীহ বুখারী: ১৯২৩ • সহীহ মুসলিম: ১০৯৫"
    ),
    RamadanVerse(
        topicBn = "দ্রুত ইফতারের ফজিলত",
        arabic = "لَا يَزَالُ النَّاسُ بِخَيْرٍ مَا عَجَّلُوا الْفِطْرَ",
        translationBn = "মানুষ ততদিন কল্যাণের মধ্যে থাকবে, যতদিন তারা ইফতার করতে বিলম্ব করবে না (সূর্যাস্তের পরপরই দ্রুত ইফতার করবে)।",
        referenceBn = "সহীহ বুখারী: ১৯৫৭ • সহীহ মুসলিম: ১০৯৮"
    ),
    RamadanVerse(
        topicBn = "রোজার প্রতিদান",
        arabic = "كُلُّ عَمَلِ ابْنِ آدَمَ لَهُ إِلَّا الصِّيَامَ فَإِنَّهُ لِي وَأَنَا أَجْزِي بِهِ",
        translationBn = "আল্লাহ তাআলা বলেন: আদম সন্তানের প্রতিটি আমল তার নিজের জন্য, তবে রোজা ব্যতীত; কেননা তা একান্তই আমার জন্য এবং আমি নিজেই এর প্রতিদান দেব।",
        referenceBn = "সহীহ বুখারী: ১৯০৪ • সহীহ মুসলিম: ১১৫১"
    ),
    RamadanVerse(
        topicBn = "গুনাহ ক্ষমা",
        arabic = "مَنْ صَامَ رَمَضَانَ إِيمَانًا وَاحْتِسَابًا غُفِرَ لَهُ مَا تَقَدَّمَ مِنْ ذَنْبِهِ",
        translationBn = "যে ব্যক্তি ঈমানের সাথে ও সওয়াবের আশায় রমজানের রোজা রাখে, তার পূর্ববর্তী গুনাহসমূহ ক্ষমা করে দেওয়া হয়।",
        referenceBn = "সহীহ বুখারী: ৩৮, ২০১৪ • সহীহ মুসলিম: ৭৬০"
    ),
    RamadanVerse(
        topicBn = "ইফতারের সময় দোয়া কবুল",
        arabic = "ثَلَاثَةٌ لَا تُرَدُّ دَعْوَتُهُمْ: الصَّائِمُ حِينَ يُفْطِرُ، وَالْإِمَامُ الْعَادِلُ، وَدَعْوَةُ الْمَظْلُومِ",
        translationBn = "তিন ব্যক্তির দোয়া ফিরিয়ে দেওয়া হয় না: রোজাদারের দোয়া ইফতারের সময়, ন্যায়পরায়ণ শাসকের দোয়া এবং মজলুম (অত্যাচারিত) ব্যক্তির দোয়া।",
        referenceBn = "জামে তিরমিযী: ২৫২৬ • ইবনে মাজাহ: ১৭৫২"
    )
)

@Composable
fun RamadanScreen(
    state: MosqueUiState,
    onToggleTheme: () -> Unit = {},
    onNavigatePrayer: () -> Unit = {},
    onOpenAdminEditor: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val colors = mosqueColors
    val config = state.ramadanSchedule
    val todaySchedule = config.currentDaySchedule
    val countdown = remember(todaySchedule, state.nowMillis) {
        computeRamadanCountdown(todaySchedule, state.nowMillis)
    }

    var ashraFilter by remember { mutableIntStateOf(0) } // 0: সব, 1: রহমত (১-১০), 2: মাগফিরাত (১১-২০), 3: নাজাত (২১-৩০)
    val filteredDays = remember(config.days, ashraFilter) {
        when (ashraFilter) {
            1 -> config.days.filter { it.dayNumber in 1..10 }
            2 -> config.days.filter { it.dayNumber in 11..20 }
            3 -> config.days.filter { it.dayNumber in 21..30 }
            else -> config.days
        }
    }

    MosqueWatermarkBackground(modifier = modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Compact Islamic header with prayer time, date & theme toggle
            item {
                Spacer(Modifier.statusBarsPadding())
                IslamicStatusHeader(
                    prayerTimes = state.prayerTimes,
                    nowMillis = state.nowMillis,
                    sectionTitle = "রোজা • সেহরি ও ইফতার",
                    onToggleTheme = onToggleTheme,
                    onPrayerClick = onNavigatePrayer
                )
            }

            // Hero Ramadan Banner with Today's Sehri/Iftar + Live Countdown
            item {
                Surface(
                    shape = RoundedCornerShape(22.dp),
                    color = Color.Transparent,
                    border = BorderStroke(1.dp, GoldBright.copy(alpha = 0.45f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Box(
                        modifier = Modifier
                            .background(Brush.linearGradient(listOf(EmeraldDeep, EmeraldRich)))
                            .padding(16.dp)
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            Row(
                                Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.Top
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(48.dp)
                                            .clip(RoundedCornerShape(14.dp))
                                            .background(Color.White.copy(alpha = 0.92f)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Image(
                                            painter = painterResource(R.drawable.ic_nav_roja),
                                            contentDescription = "রোজা",
                                            contentScale = ContentScale.Fit,
                                            modifier = Modifier.size(42.dp)
                                        )
                                    }
                                    Column {
                                        Text(
                                            config.titleBn,
                                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                            color = Color.White
                                        )
                                        if (config.subtitleBn.isNotBlank()) {
                                            Text(
                                                config.subtitleBn,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = Color.White.copy(alpha = 0.85f),
                                                maxLines = 2,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                }
                                StatusBadge(
                                    text = "দিন ${BanglaUtils.toBanglaDigits(todaySchedule.dayNumber.toString().padStart(2, '0'))}",
                                    containerColor = GoldPrimary,
                                    contentColor = Color.White
                                )
                            }

                            // Live Countdown strip
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = Color.White.copy(alpha = 0.14f),
                                border = BorderStroke(0.8.dp, GoldBright.copy(alpha = 0.35f)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            "পরবর্তী: ${countdown.nextLabelBn}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = Color.White.copy(alpha = 0.85f)
                                        )
                                        Text(
                                            countdown.nextTimeBn,
                                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                            color = GoldBright
                                        )
                                    }
                                    Surface(
                                        shape = RoundedCornerShape(12.dp),
                                        color = if (countdown.isIftarNext) GoldPrimary else Color(0xFF0E6A47)
                                    ) {
                                        Column(
                                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                            horizontalAlignment = Alignment.CenterHorizontally
                                        ) {
                                            Text("বাকি সময়", style = MaterialTheme.typography.labelSmall, color = Color.White.copy(alpha = 0.9f))
                                            Text(
                                                BanglaUtils.formatCountdownBn(countdown.remainingSeconds),
                                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                                color = Color.White
                                            )
                                        }
                                    }
                                }
                            }

                            // Today's Sehri, Fajr, Iftar trio
                            Row(
                                Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                RamadanTimeBox(
                                    label = "সেহরির শেষ",
                                    timeBn = BanglaUtils.formatTime24hToBn(todaySchedule.sehriEnd24h),
                                    icon = Icons.Rounded.WbTwilight,
                                    accent = GoldBright,
                                    modifier = Modifier.weight(1f)
                                )
                                RamadanTimeBox(
                                    label = "ফজর আজান",
                                    timeBn = BanglaUtils.formatTime24hToBn(todaySchedule.fajrAzan24h),
                                    icon = Icons.Rounded.AccessTime,
                                    accent = Color(0xFF9DF0C4),
                                    modifier = Modifier.weight(1f)
                                )
                                RamadanTimeBox(
                                    label = "ইফতারের সময়",
                                    timeBn = BanglaUtils.formatTime24hToBn(todaySchedule.iftar24h),
                                    icon = Icons.Rounded.Brightness5,
                                    accent = Color(0xFFFFD670),
                                    modifier = Modifier.weight(1f)
                                )
                            }

                            if (onOpenAdminEditor != null) {
                                OutlinedButton(
                                    onClick = onOpenAdminEditor,
                                    border = BorderStroke(1.dp, GoldBright.copy(alpha = 0.65f)),
                                    colors = ButtonDefaults.outlinedButtonColors(contentColor = GoldBright),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = 48.dp)
                                        .testTag("ramadan_open_admin_editor_button")
                                ) {
                                    Icon(Icons.Rounded.EditCalendar, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(8.dp))
                                    Text("অ্যাডমিন প্যানেল থেকে সময়সূচি আপডেট করুন", fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                }
            }

            // Admin note / calendar disclaimer
            if (config.noticeBn.isNotBlank()) {
                item {
                    GlassCard(
                        shape = RoundedCornerShape(14.dp),
                        containerColor = colors.goldTintBg,
                        borderColor = colors.accentGold.copy(alpha = 0.35f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.Top
                        ) {
                            Icon(Icons.Rounded.Info, contentDescription = null, tint = colors.accentGold, modifier = Modifier.size(18.dp))
                            Text(
                                config.noticeBn,
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.titleText
                            )
                        }
                    }
                }
            }

            // Auto-sliding Quran & Hadith Carousel about Fasting, Sehri & Iftar
            item {
                RamadanQuranHadithCarousel()
            }

            // Sehri Niyyat & Iftar Duas Card
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    IslamicSectionHeader(
                        title = "ইফতারের মাসনুন দোয়া",
                        icon = Icons.Rounded.MenuBook
                    )
                    GlassCard(
                        shape = RoundedCornerShape(18.dp),
                        containerColor = colors.cardGlass,
                        borderColor = colors.cardGlassBorder,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            DuaEntry(
                                title = "ইফতার করার পরের মাসনুন দোয়া",
                                arabic = "ذَهَبَ الظَّمَأُ وَابْتَلَّتِ الْعُرُوقُ، وَثَبَتَ الْأَجْرُ إِنْ شَاءَ اللَّهُ",
                                pronunciation = "উচ্চারণ: যাহাবায যামাউ ওয়াবতাল্লাতিল উরূকু, ওয়া ছাবাতাল আজরু ইনশাআল্লাহ।",
                                meaning = "অর্থ: পিপাসা দূর হলো, শিরা-উপশিরা সিক্ত হলো এবং ইনশাআল্লাহ সওয়াব নির্ধারিত হলো।",
                                source = "সুনানে আবু দাউদ: ২৩৫৭"
                            )
                            HorizontalDivider(color = colors.cardGlassBorder)
                            DuaEntry(
                                title = "প্রচলিত ইফতারের দোয়া",
                                arabic = "اللَّهُمَّ لَكَ صُمْتُ وَعَلَى رِزْقِكَ أَفْطَرْتُ",
                                pronunciation = "উচ্চারণ: আল্লাহুম্মা লাকা সুমতু ওয়া আলা রিযকিকা আফতারতু।",
                                meaning = "অর্থ: হে আল্লাহ! আমি আপনার জন্যই রোজা রেখেছি এবং আপনার দেওয়া রিজিক দ্বারাই ইফতার করছি।",
                                source = "সুনানে আবু দাউদ: ২৩৫৮"
                            )
                        }
                    }
                }
            }

            // 30-Day Full Schedule Section
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    IslamicSectionHeader(
                        title = "৩০ দিনের সেহরি ও ইফতারের সময়সূচি",
                        icon = Icons.Rounded.CalendarMonth
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        listOf(
                            0 to "সব (৩০)",
                            1 to "রহমত (১-১০)",
                            2 to "মাগফিরাত (১১-২০)",
                            3 to "নাজাত (২১-৩০)"
                        ).forEach { (key, label) ->
                            val selected = ashraFilter == key
                            FilterChip(
                                selected = selected,
                                onClick = { ashraFilter = key },
                                label = {
                                    Text(
                                        label,
                                        maxLines = 1,
                                        color = if (selected) colors.accentEmerald else colors.bodyText,
                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                                    )
                                },
                                colors = FilterChipDefaults.filterChipColors(
                                    containerColor = colors.cardGlass,
                                    selectedContainerColor = colors.emeraldTintBg
                                ),
                                border = FilterChipDefaults.filterChipBorder(
                                    enabled = true,
                                    selected = selected,
                                    borderColor = colors.cardGlassBorder,
                                    selectedBorderColor = colors.accentEmerald.copy(alpha = 0.6f)
                                )
                            )
                        }
                    }
                }
            }

            // Table Header
            item {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = colors.emeraldTintBg,
                    border = BorderStroke(1.dp, colors.accentEmerald.copy(alpha = 0.25f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 9.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("দিন", style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold), color = colors.accentEmerald, modifier = Modifier.weight(0.55f))
                        Text("তারিখ ও বার", style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold), color = colors.accentEmerald, modifier = Modifier.weight(1.3f))
                        Text("সেহরি শেষ", style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold), color = colors.accentEmerald, textAlign = TextAlign.Center, modifier = Modifier.weight(0.95f))
                        Text("ফজর", style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold), color = colors.accentEmerald, textAlign = TextAlign.Center, modifier = Modifier.weight(0.85f))
                        Text("ইফতার", style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold), color = colors.accentGold, textAlign = TextAlign.End, modifier = Modifier.weight(0.95f))
                    }
                }
            }

            items(filteredDays, key = { it.dayNumber }) { day ->
                RamadanDayRow(day = day, isActive = day.dayNumber == config.activeDay)
            }

            item { Spacer(Modifier.height(16.dp)) }
        }
    }
}

@Composable
private fun RamadanTimeBox(
    label: String,
    timeBn: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    accent: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = Color.White.copy(alpha = 0.12f),
        border = BorderStroke(0.8.dp, accent.copy(alpha = 0.35f)),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 9.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(16.dp))
            Text(label, style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp), color = Color.White.copy(alpha = 0.85f), maxLines = 1)
            Text(
                timeBn.replace(" AM", "").replace(" PM", ""),
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                color = Color.White,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun RamadanDayRow(day: RamadanDaySchedule, isActive: Boolean) {
    val colors = mosqueColors
    GlassCard(
        shape = RoundedCornerShape(14.dp),
        containerColor = if (isActive) colors.emeraldMistBg else colors.cardGlass,
        borderColor = if (isActive) colors.accentEmerald else colors.cardGlassBorder,
        borderWidth = if (isActive) 1.5.dp else 1.dp,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier.weight(0.55f),
                contentAlignment = Alignment.CenterStart
            ) {
                Surface(
                    shape = CircleShape,
                    color = if (isActive) colors.accentEmerald else colors.emeraldTintBg,
                    modifier = Modifier.size(28.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(
                            BanglaUtils.toBanglaDigits(day.dayNumber.toString().padStart(2, '0')),
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = if (isActive) (if (colors.isDark) Color(0xFF042619) else Color.White) else colors.accentEmerald
                        )
                    }
                }
            }
            Column(modifier = Modifier.weight(1.3f)) {
                Text(
                    day.dateLabelBn,
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = if (isActive) FontWeight.Bold else FontWeight.SemiBold),
                    color = colors.titleText,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (day.dayNameBn.isNotBlank()) {
                    Text(
                        if (isActive) "${day.dayNameBn} • আজ" else day.dayNameBn,
                        style = MaterialTheme.typography.labelSmall,
                        color = if (isActive) colors.accentEmerald else colors.mutedText,
                        maxLines = 1
                    )
                }
            }
            Text(
                BanglaUtils.formatTime24hToBn(day.sehriEnd24h).replace(" AM", "").replace(" PM", ""),
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                color = colors.titleText,
                textAlign = TextAlign.Center,
                modifier = Modifier.weight(0.95f)
            )
            Text(
                BanglaUtils.formatTime24hToBn(day.fajrAzan24h).replace(" AM", "").replace(" PM", ""),
                style = MaterialTheme.typography.labelMedium,
                color = colors.bodyText,
                textAlign = TextAlign.Center,
                modifier = Modifier.weight(0.85f)
            )
            Text(
                BanglaUtils.formatTime24hToBn(day.iftar24h).replace(" AM", "").replace(" PM", ""),
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                color = colors.accentGold,
                textAlign = TextAlign.End,
                modifier = Modifier.weight(0.95f)
            )
        }
    }
}

@Composable
private fun DuaEntry(
    title: String,
    arabic: String,
    pronunciation: String,
    meaning: String,
    source: String
) {
    val colors = mosqueColors
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(title, style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold), color = colors.accentEmerald)
            Text(source, style = MaterialTheme.typography.labelSmall, color = colors.accentGold)
        }
        Text(
            arabic,
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold, lineHeight = 28.sp),
            color = colors.titleText,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp)
        )
        Text(pronunciation, style = MaterialTheme.typography.bodySmall, color = colors.bodyText)
        Text(meaning, style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium), color = colors.mutedText)
    }
}

@Composable
private fun RamadanQuranHadithCarousel(modifier: Modifier = Modifier) {
    val colors = mosqueColors
    val pagerState = rememberPagerState(initialPage = 0, pageCount = { verifiedRamadanQuranAndHadith.size })
    val isDragged by pagerState.interactionSource.collectIsDraggedAsState()
    val currentIsDragged by rememberUpdatedState(isDragged)

    LaunchedEffect(pagerState) {
        while (true) {
            delay(5200L)
            if (!currentIsDragged && !pagerState.isScrollInProgress && verifiedRamadanQuranAndHadith.size > 1) {
                val next = (pagerState.currentPage + 1) % verifiedRamadanQuranAndHadith.size
                pagerState.animateScrollToPage(page = next, animationSpec = tween(durationMillis = 650))
            }
        }
    }

    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        IslamicSectionHeader(
            title = "রোজা, সেহরি ও ইফতার নিয়ে কোরআন ও হাদিস",
            icon = Icons.Rounded.AutoAwesome
        )
        GlassCard(
            shape = RoundedCornerShape(20.dp),
            containerColor = colors.emeraldMistBg,
            borderColor = GoldPrimary.copy(alpha = if (colors.isDark) 0.42f else 0.48f),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(Modifier.padding(16.dp)) {
                HorizontalPager(
                    state = pagerState,
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) { page ->
                    val verse = verifiedRamadanQuranAndHadith[page]
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 2.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        StatusBadge(verse.topicBn, colors.goldTintBg, colors.accentGold)
                        Text(
                            verse.arabic,
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontWeight = FontWeight.SemiBold,
                                lineHeight = 30.sp
                            ),
                            color = colors.titleText,
                            textAlign = TextAlign.Center
                        )
                        Text(
                            verse.translationBn,
                            style = MaterialTheme.typography.bodyMedium.copy(lineHeight = 22.sp),
                            color = colors.bodyText,
                            textAlign = TextAlign.Center
                        )
                        Text(
                            "— ${verse.referenceBn}",
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                            color = colors.accentEmerald,
                            textAlign = TextAlign.Center
                        )
                    }
                }
                Spacer(Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    repeat(verifiedRamadanQuranAndHadith.size) { index ->
                        val selected = pagerState.currentPage == index
                        Box(
                            modifier = Modifier
                                .padding(horizontal = 3.dp)
                                .height(6.dp)
                                .width(if (selected) 18.dp else 6.dp)
                                .clip(CircleShape)
                                .background(if (selected) colors.accentGold else colors.mutedText.copy(alpha = 0.35f))
                        )
                    }
                }
            }
        }
    }
}
