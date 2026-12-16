package com.kgsoft.zoolai.ui

import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.kgsoft.zoolai.data.AiProvider
import com.kgsoft.zoolai.data.ThemeMode

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(vm: ChatViewModel) {
    val settings by vm.settings.collectAsState()
    val context = LocalContext.current
    val provider = settings.provider

    var keyInput by remember(provider.id, settings.apiKey) { mutableStateOf(settings.apiKey) }
    var keyVisible by remember { mutableStateOf(false) }
    var modelInput by remember(provider.id, settings.model) { mutableStateOf(settings.model) }
    var promptInput by remember(settings.systemPrompt) { mutableStateOf(settings.systemPrompt) }

    fun toast(message: String) {
        Toast.makeText(context, message, Toast.LENGTH_SHORT).show()
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Text(
            text = "الإعدادات",
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold
        )

        // ---------------- Provider ----------------
        SettingsCard(title = "مزوّد الخدمة") {
            AiProvider.entries.forEach { option ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    RadioButton(
                        selected = provider == option,
                        onClick = { vm.saveProvider(option) }
                    )
                    Column(modifier = Modifier.padding(start = 4.dp)) {
                        Text(option.label, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
                        Text(
                            text = if (option == AiProvider.HUGGING_FACE) {
                                "نماذج مفتوحة عبر Hugging Face Router"
                            } else {
                                "نماذج Gemini عبر Google AI"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }

        // ---------------- API key ----------------
        SettingsCard(title = "مفتاح API الخاص بك") {
            Text(
                text = if (provider == AiProvider.HUGGING_FACE) {
                    "أنشئ توكن من إعدادات حسابك في Hugging Face (Settings ← Access Tokens). التوكن يبدأ عادةً بـ hf_."
                } else {
                    "أنشئ مفتاح API من Google AI Studio ثم الصقه هنا."
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(10.dp))
            OutlinedTextField(
                value = keyInput,
                onValueChange = { keyInput = it },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                label = { Text("مفتاح ${provider.label}") },
                placeholder = { Text(provider.keyHint) },
                visualTransformation = if (keyVisible) VisualTransformation.None else PasswordVisualTransformation(),
                trailingIcon = {
                    IconButton(onClick = { keyVisible = !keyVisible }) {
                        Icon(
                            if (keyVisible) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                            contentDescription = if (keyVisible) "إخفاء المفتاح" else "إظهار المفتاح"
                        )
                    }
                }
            )
            Spacer(Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = if (settings.apiKey.isNotBlank()) "المفتاح محفوظ ومشفّر على جهازك" else "لا يوجد مفتاح محفوظ",
                    style = MaterialTheme.typography.bodySmall,
                    color = if (settings.apiKey.isNotBlank()) {
                        MaterialTheme.colorScheme.secondary
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    }
                )
                Button(onClick = {
                    vm.saveApiKey(provider, keyInput)
                    toast(if (keyInput.isBlank()) "تم مسح المفتاح" else "تم حفظ المفتاح")
                }) {
                    Text(if (keyInput.isBlank()) "مسح" else "حفظ المفتاح")
                }
            }
        }

        // ---------------- Model ----------------
        SettingsCard(title = "النموذج") {
            OutlinedTextField(
                value = modelInput,
                onValueChange = { modelInput = it },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                label = { Text("اسم النموذج") },
                placeholder = { Text(provider.suggestedModels.first()) }
            )
            Spacer(Modifier.height(10.dp))
            Text(
                text = "اقتراحات (اضغط للاختيار):",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(4.dp))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                provider.suggestedModels.forEach { suggestion ->
                    FilterChip(
                        selected = modelInput.trim() == suggestion,
                        onClick = {
                            modelInput = suggestion
                            vm.saveModel(provider, suggestion)
                            toast("تم اختيار النموذج")
                        },
                        label = { Text(suggestion, style = MaterialTheme.typography.labelMedium) }
                    )
                }
            }
            Spacer(Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End
            ) {
                Button(onClick = {
                    vm.saveModel(provider, modelInput)
                    toast("تم حفظ النموذج")
                }) {
                    Text("حفظ النموذج")
                }
            }
        }

        // ---------------- System prompt ----------------
        SettingsCard(title = "تعليمات النظام (اختياري)") {
            OutlinedTextField(
                value = promptInput,
                onValueChange = { promptInput = it },
                modifier = Modifier.fillMaxWidth(),
                minLines = 3,
                maxLines = 6,
                shape = RoundedCornerShape(14.dp),
                placeholder = { Text("مثال: أجب دائماً بالعربية وباختصار.") }
            )
            Spacer(Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End
            ) {
                Button(onClick = {
                    vm.saveSystemPrompt(promptInput)
                    toast("تم حفظ التعليمات")
                }) {
                    Text("حفظ التعليمات")
                }
            }
        }

        // ---------------- Theme ----------------
        SettingsCard(title = "المظهر") {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ThemeOption("حسب النظام", settings.theme == ThemeMode.SYSTEM) { vm.saveTheme(ThemeMode.SYSTEM) }
                ThemeOption("فاتح", settings.theme == ThemeMode.LIGHT) { vm.saveTheme(ThemeMode.LIGHT) }
                ThemeOption("غامق", settings.theme == ThemeMode.DARK) { vm.saveTheme(ThemeMode.DARK) }
            }
        }

        // ---------------- About ----------------
        Card(
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.secondaryContainer
            ),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = "زول (zool-ai) · الإصدار 1.0.0",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSecondaryContainer
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    text = "تطبيق محادثة ذكاء اصطناعي عربي مع متصفح Hugging Face. مبني على مشروع OpenDroidChat مفتوح المصدر (رخصة MIT).",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                    textAlign = TextAlign.Center
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    text = "لا يحتوي التطبيق على أي مفاتيح مبرمجة. المفاتيح التي تدخلها تُخزَّن مشفّرة على جهازك فقط.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                    textAlign = TextAlign.Center
                )
            }
        }

        Spacer(Modifier.height(8.dp))
    }
}

@Composable
private fun SettingsCard(title: String, content: @Composable () -> Unit) {
    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
            Spacer(Modifier.height(10.dp))
            content()
        }
    }
}

@Composable
private fun ThemeOption(label: String, selected: Boolean, onClick: () -> Unit) {
    FilterChip(
        selected = selected,
        onClick = onClick,
        label = { Text(label) }
    )
}
