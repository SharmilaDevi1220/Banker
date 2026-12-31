package com.sharmila.banker.widget

import android.app.Activity
import android.appwidget.AppWidgetManager
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sharmila.banker.data.BankerStorage
import com.sharmila.banker.model.CountdownItem
import com.sharmila.banker.model.CountdownType
import com.sharmila.banker.notifications.CountdownReminderReceiver
import com.sharmila.banker.ui.theme.BankerEmerald
import com.sharmila.banker.ui.theme.BankerTheme
import java.time.LocalDate
import java.util.UUID

/**
 * Launched when placing a new Countdown Widget OR long-pressing an existing widget -> Reconfigure/Edit.
 * 100% offline.
 */
class CountdownWidgetConfigureActivity : ComponentActivity() {

    private var appWidgetId = AppWidgetManager.INVALID_APPWIDGET_ID

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setResult(Activity.RESULT_CANCELED)

        appWidgetId = intent?.extras?.getInt(
            AppWidgetManager.EXTRA_APPWIDGET_ID,
            AppWidgetManager.INVALID_APPWIDGET_ID
        ) ?: AppWidgetManager.INVALID_APPWIDGET_ID

        if (appWidgetId == AppWidgetManager.INVALID_APPWIDGET_ID) {
            finish()
            return
        }

        val storage = BankerStorage(this)
        val persisted = storage.load()
        val currentBoundId = CountdownWidgetProvider.getWidgetCountdownId(this, appWidgetId)

        setContent {
            BankerTheme(darkTheme = persisted.profile.isDarkMode) {
                var countdowns by remember { mutableStateOf(persisted.countdowns) }
                val existingItem = countdowns.firstOrNull { it.id == currentBoundId }

                var title by remember { mutableStateOf(existingItem?.title ?: "") }
                var selectedType by remember { mutableStateOf(existingItem?.type ?: CountdownType.EXAM) }
                var dateIso by remember {
                    mutableStateOf(existingItem?.targetDateIso ?: LocalDate.now().plusDays(25).toString())
                }
                var errorMsg by remember { mutableStateOf("") }

                Surface(modifier = Modifier.fillMaxSize(), color = Color(0xFF0A1220)) {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxSize()
                            .statusBarsPadding()
                            .navigationBarsPadding()
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        item {
                            Text(
                                text = "Configure Banker Countdown Widget",
                                color = Color.White,
                                fontSize = 18.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "Pick a saved countdown or create a new one (works 100% offline).",
                                color = Color(0xFF94A3B8),
                                fontSize = 12.sp
                            )
                        }

                        if (countdowns.isNotEmpty()) {
                            item {
                                Text(
                                    text = "Saved Countdowns (Tap to Use)",
                                    color = BankerEmerald,
                                    fontSize = 12.5.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                            items(countdowns) { item ->
                                val isSelected = item.id == currentBoundId
                                Surface(
                                    color = if (isSelected) Color(0xFF102A3A) else Color(0xFF111C2D),
                                    shape = RoundedCornerShape(12.dp),
                                    border = BorderStroke(1.dp, if (isSelected) BankerEmerald else Color(0xFF26354D)),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable {
                                            applyAndFinish(item.id)
                                        }
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(12.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(Modifier.weight(1f)) {
                                            Text(item.title, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                                            Text(
                                                text = if (item.type == CountdownType.DAILY_GOAL) {
                                                    "Daily Goal · Auto-tracks today's remaining study time"
                                                } else {
                                                    "${item.type.label} · ${item.targetDateIso} (${item.daysRemaining()} days left)"
                                                },
                                                color = Color(0xFF94A3B8),
                                                fontSize = 11.5.sp
                                            )
                                        }
                                        Text("Use →", color = BankerEmerald, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                                    }
                                }
                            }
                        }

                        item {
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = if (existingItem != null) "Edit or Create New Countdown" else "Create New Countdown",
                                color = Color.White,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }

                        item {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                CountdownType.entries.forEach { t ->
                                    FilterChip(
                                        selected = selectedType == t,
                                        onClick = { selectedType = t },
                                        label = {
                                            Text(
                                                when (t) {
                                                    CountdownType.EXAM -> "Exam"
                                                    CountdownType.SUBJECT -> "Subject"
                                                    CountdownType.DAILY_GOAL -> "Daily Goal"
                                                },
                                                fontSize = 11.5.sp
                                            )
                                        }
                                    )
                                }
                            }
                        }

                        item {
                            OutlinedTextField(
                                value = title,
                                onValueChange = { title = it },
                                label = { Text("Title (e.g. OICL AO, UIIC, Quants Syllabus)") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }

                        if (selectedType != CountdownType.DAILY_GOAL) {
                            item {
                                OutlinedTextField(
                                    value = dateIso,
                                    onValueChange = { dateIso = it },
                                    label = { Text("Target Date (YYYY-MM-DD)") },
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth()
                                )
                                Spacer(Modifier.height(6.dp))
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    listOf(7L, 15L, 25L, 45L, 60L).forEach { days ->
                                        AssistChip(
                                            onClick = { dateIso = LocalDate.now().plusDays(days).toString() },
                                            label = { Text("+${days}d", fontSize = 11.sp) }
                                        )
                                    }
                                }
                            }
                        }

                        if (errorMsg.isNotBlank()) {
                            item {
                                Text(errorMsg, color = Color(0xFFEF4444), fontSize = 12.sp)
                            }
                        }

                        item {
                            Button(
                                onClick = {
                                    val cleanTitle = title.trim().ifBlank {
                                        if (selectedType == CountdownType.DAILY_GOAL) "Daily Study Target" else ""
                                    }
                                    if (cleanTitle.isBlank()) {
                                        errorMsg = "Please enter an exam or subject title."
                                        return@Button
                                    }
                                    val validDate = if (selectedType == CountdownType.DAILY_GOAL) {
                                        LocalDate.now().toString()
                                    } else {
                                        runCatching { LocalDate.parse(dateIso.trim()).toString() }.getOrNull()
                                    }
                                    if (validDate == null) {
                                        errorMsg = "Enter date in YYYY-MM-DD format (e.g. 2027-01-25)."
                                        return@Button
                                    }
                                    val newItem = CountdownItem(
                                        id = existingItem?.id ?: UUID.randomUUID().toString(),
                                        title = cleanTitle,
                                        type = selectedType,
                                        targetDateIso = validDate
                                    )
                                    val updatedList = if (existingItem != null) {
                                        countdowns.map { if (it.id == existingItem.id) newItem else it }
                                    } else {
                                        listOf(newItem) + countdowns
                                    }
                                    storage.save(persisted.copy(countdowns = updatedList))
                                    countdowns = updatedList
                                    CountdownReminderReceiver.scheduleDaily9Am(this@CountdownWidgetConfigureActivity)
                                    applyAndFinish(newItem.id)
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = BankerEmerald),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text("Save & Place Widget", color = Color(0xFF06141F), fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }
        }
    }

    private fun applyAndFinish(countdownId: String) {
        CountdownWidgetProvider.saveWidgetCountdownId(this, appWidgetId, countdownId)
        val manager = AppWidgetManager.getInstance(this)
        CountdownWidgetProvider.updateSingleWidget(this, manager, appWidgetId)
        val result = Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId)
        setResult(Activity.RESULT_OK, result)
        finish()
    }
}
