package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.model.MosqueConstants
import com.example.ui.MosqueUiState
import com.example.ui.components.IslamicSectionHeader
import com.example.ui.components.MosqueLogoBadge
import com.example.ui.components.MosqueWatermarkBackground
import com.example.ui.components.StatusBadge
import com.example.ui.theme.*

@Composable
fun InfoAndGuideScreen(
    state: MosqueUiState,
    onToggleTheme: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var expandedSection by remember { mutableStateOf("firebase") }

    MosqueWatermarkBackground(modifier = modifier.fillMaxSize(), alpha = 0.055f) {
    LazyColumn(
        modifier = Modifier.fillMaxSize().statusBarsPadding(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(22.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Column(Modifier.padding(18.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    MosqueLogoBadge(logoLocalPath = state.profile.logoLocalPath, size = 72.dp)
                    Spacer(Modifier.height(10.dp))
                    Text(state.profile.name, style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold))
                    Spacer(Modifier.height(3.dp))
                    Text(state.profile.address, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(Modifier.height(6.dp))
                    StatusBadge(state.profile.rebuiltYear, GoldSoft, GoldDeep)
                    Spacer(Modifier.height(12.dp))
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Button(
                            onClick = {
                                if (state.profile.contactPhone.isNotBlank()) {
                                    context.startActivity(Intent(Intent.ACTION_DIAL, Uri.parse("tel:${state.profile.contactPhone}")))
                                }
                            },
                            enabled = state.profile.contactPhone.isNotBlank(),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Rounded.Call, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("কল")
                        }
                        OutlinedButton(
                            onClick = {
                                val url = state.profile.mapsUrl.ifBlank { MosqueConstants.DEFAULT_MAPS_QUERY }
                                runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))) }
                            },
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Rounded.Map, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Google Maps")
                        }
                    }
                    if (state.profile.contactEmail.isNotBlank()) {
                        Spacer(Modifier.height(8.dp))
                        Text("ইমেইল: ${state.profile.contactEmail}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
                    }
                }
            }
        }

        // Theme switch & App developer card
        item {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Row(
                    modifier = Modifier.padding(16.dp).fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.Contrast, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Spacer(Modifier.width(12.dp))
                        Column {
                            Text("ডার্ক মোড / লাইট মোড", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold))
                            Text("চোখের আরামের জন্য থিম পরিবর্তন করুন", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                    Switch(checked = state.darkModeOverride == true, onCheckedChange = { onToggleTheme() })
                }
            }
        }

        item {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(18.dp),
                color = EmeraldMist,
                border = BorderStroke(1.dp, EmeraldDeep.copy(alpha = 0.2f))
            ) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.AdminPanelSettings, contentDescription = null, tint = EmeraldDeep)
                        Spacer(Modifier.width(8.dp))
                        Text("অ্যাপ পরিচালনাকারী ও নির্মাতা", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold), color = EmeraldDeep)
                    }
                    Text("নাম: ${MosqueConstants.MAIN_ADMIN_NAME}", style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold), color = EmeraldInk)
                    Text("কমিটির পদ: ${MosqueConstants.MAIN_ADMIN_DESIGNATION}", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                    Text("অ্যাপের ভূমিকা: ${MosqueConstants.MAIN_ADMIN_APP_ROLE}", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                }
            }
        }

        item {
            IslamicSectionHeader(title = "বাংলা গাইড ও নির্দেশিকা", icon = Icons.Rounded.MenuBook)
        }

        item {
            ExpandableGuideCard(
                title = "Firebase Free Spark Plan সেটআপ গাইড (১০ ধাপ)",
                expanded = expandedSection == "firebase",
                onToggle = { expandedSection = if (expandedSection == "firebase") "" else "firebase" },
                steps = listOf(
                    "১. console.firebase.google.com-এ Google অ্যাকাউন্ট দিয়ে প্রবেশ করুন।",
                    "২. 'Add project' ক্লিক করে মসজিদের নামে একটি Firebase Project তৈরি করুন।",
                    "৩. Android আইকনে ক্লিক করে প্যাকেজ নাম (com.aistudio.maheshpurmosque.krtmxb) ও SHA-1/SHA-256 যুক্ত করুন।",
                    "৪. প্রদত্ত google-services.json ফাইলটি Android Studio-এর app/ ফোল্ডারে রাখুন।",
                    "৫. Build → Authentication → Sign-in method থেকে Google Sign-In চালু করুন।",
                    "৬. Build → Firestore Database → Create database (Free Spark Plan) নির্বাচন করুন।",
                    "৭. প্রজেক্টের firestore.rules ফাইলটি Rules ট্যাবে পেস্ট করে Publish করুন।",
                    "৮. এই অ্যাপে Room Offline Database ও Firestore Online Sync আগে থেকেই যুক্ত আছে।",
                    "৯. Main Admin (tanzilhasan086@gmail.com) Google দিয়ে লগইন করে অন্য ৩ জন অ্যাডমিনের Google ইমেইল যুক্ত করুন।",
                    "১০. সীমা (Spark Plan Free Tier): একটি মসজিদের দৈনন্দিন ব্যবহারের জন্য ফ্রি প্ল্যান সাধারণত যথেষ্ট (সীমিত দৈনিক Read/Write ও স্টোরেজ কোটা, যা প্রতিদিন রিসেট হয়)।"
                )
            )
        }

        item {
            ExpandableGuideCard(
                title = "অ্যাডমিন ব্যবহারকারী ও অনুমতি নির্দেশিকা",
                expanded = expandedSection == "roles",
                onToggle = { expandedSection = if (expandedSection == "roles") "" else "roles" },
                steps = listOf(
                    "• Main Admin (${MosqueConstants.MAIN_ADMIN_NAME}): সকল মডিউল, অ্যাকাউন্ট তৈরি/নিষ্ক্রিয়, ব্যয় অনুমোদন, রসিদ বাতিল অনুমোদন, স্বাক্ষর, ব্যাকআপ ও অডিট লগ।",
                    "• সভাপতি: ড্যাশবোর্ড, আয়-ব্যয় ও রিপোর্ট দেখা, ব্যয় অনুমোদন/প্রত্যাখ্যান, গুরুত্বপূর্ণ নোটিশ প্রকাশ।",
                    "• সাধারণ সম্পাদক (সেক্রেটারি): মুসল্লি তালিকা (Excel/CSV ইমপোর্টসহ), কমিটি/উপদেষ্টা/খতিব-মোয়াজ্জেম, নোটিশ, জানাজা ও মাহফিল।",
                    "• অর্থ সম্পাদক (ক্যাশিয়ার): অনুদান এন্ট্রি, অটো A5 রসিদ তৈরি/প্রিন্ট, আয় ও ব্যয় এন্ট্রি (ভাউচারসহ), ভুল রসিদ বাতিলের আবেদন।",
                    "• নিরাপত্তা নিয়ম: ক্যাশিয়ার একা ব্যয় অনুমোদন বা রসিদ ডিলিট করতে পারবেন না। ব্যয়ের জন্য সভাপতি/Main Admin এবং রসিদ বাতিলের জন্য Main Admin-এর অনুমোদন বাধ্যতামূলক।"
                )
            )
        }

        item {
            ExpandableGuideCard(
                title = "APK তৈরি ও পরীক্ষা করার নিয়ম",
                expanded = expandedSection == "apk",
                onToggle = { expandedSection = if (expandedSection == "apk") "" else "apk" },
                steps = listOf(
                    "১. Android Studio-তে প্রজেক্ট খুলে Gradle Sync সম্পন্ন করুন।",
                    "২. Build → Build Bundle(s)/APK(s) → Build APK(s) ক্লিক করে Debug APK তৈরি করুন।",
                    "৩. Release APK/AAB বানাতে Build → Generate Signed Bundle/APK ব্যবহার করুন ও তার SHA-1 Firebase-এ যুক্ত করুন।",
                    "৪. পরীক্ষা করুন: (ক) ৪টি আলাদা Google অ্যাকাউন্টের Role অনুমতি, (খ) অফলাইনে অনুদান এন্ট্রি ও পরে সিঙ্ক, (গ) A5 ডুয়াল-কপি রসিদ PDF/প্রিন্ট, (ঘ) Excel (.xlsx) / CSV ইমপোর্টে ডুপ্লিকেট মোবাইল শনাক্তকরণ, (ঙ) JSON ব্যাকআপ ও রিস্টোর।"
                )
            )
        }
    }
    }
}

@Composable
private fun ExpandableGuideCard(
    title: String,
    expanded: Boolean,
    onToggle: () -> Unit,
    steps: List<String>
) {
    Surface(
        modifier = Modifier.fillMaxWidth().clickable { onToggle() },
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(Modifier.padding(16.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                Text(title, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold), modifier = Modifier.weight(1f))
                Icon(
                    if (expanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary
                )
            }
            AnimatedVisibility(visible = expanded) {
                Column(Modifier.padding(top = 12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    steps.forEach { step ->
                        Text(step, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
    }
}
