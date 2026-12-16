package com.kgsoft.zoolai.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext

val Context.zoolDataStore: DataStore<Preferences> by preferencesDataStore(name = "zool_ai_settings")

/**
 * AI providers supported by zool-ai. Both use the OpenAI-compatible
 * /chat/completions protocol. Nothing is hardcoded: the API key always comes
 * from the user's own settings.
 */
enum class AiProvider(
    val id: String,
    val label: String,
    val endpoint: String,
    val keyHint: String,
    val suggestedModels: List<String>
) {
    HUGGING_FACE(
        id = "hf",
        label = "Hugging Face",
        endpoint = "https://router.huggingface.co/v1/chat/completions",
        keyHint = "hf_...",
        suggestedModels = listOf(
            "Qwen/Qwen2.5-72B-Instruct",
            "meta-llama/Llama-3.3-70B-Instruct",
            "deepseek-ai/DeepSeek-V3-0324",
            "openai/gpt-oss-120b"
        )
    ),
    GEMINI(
        id = "gemini",
        label = "Google Gemini",
        endpoint = "https://generativelanguage.googleapis.com/v1beta/openai/chat/completions",
        keyHint = "AIza...",
        suggestedModels = listOf(
            "gemini-2.5-flash",
            "gemini-2.5-pro",
            "gemini-2.0-flash"
        )
    );

    companion object {
        fun fromId(id: String?): AiProvider = entries.firstOrNull { it.id == id } ?: HUGGING_FACE
    }
}

enum class ThemeMode { SYSTEM, LIGHT, DARK }

data class AppSettings(
    val loaded: Boolean = false,
    val provider: AiProvider = AiProvider.HUGGING_FACE,
    val apiKey: String = "",
    val model: String = AiProvider.HUGGING_FACE.suggestedModels.first(),
    val systemPrompt: String = "",
    val theme: ThemeMode = ThemeMode.SYSTEM
) {
    val isConfigured: Boolean get() = apiKey.isNotBlank() && model.isNotBlank()
}

class SettingsRepository(context: Context) {

    private val dataStore = context.applicationContext.zoolDataStore
    private val crypto = KeyStoreCrypto()

    private object Keys {
        val PROVIDER = stringPreferencesKey("provider")
        val SYSTEM_PROMPT = stringPreferencesKey("system_prompt")
        val THEME = stringPreferencesKey("theme")
        fun apiKey(provider: AiProvider) = stringPreferencesKey("api_key_${provider.id}")
        fun model(provider: AiProvider) = stringPreferencesKey("model_${provider.id}")
    }

    val settings: Flow<AppSettings> = dataStore.data.map { prefs ->
        val provider = AiProvider.fromId(prefs[Keys.PROVIDER])
        val storedKey = prefs[Keys.apiKey(provider)].orEmpty()
        val apiKey = if (storedKey.startsWith("enc:")) {
            runCatching { crypto.decrypt(storedKey.removePrefix("enc:")) }.getOrDefault("")
        } else {
            ""
        }
        AppSettings(
            loaded = true,
            provider = provider,
            apiKey = apiKey,
            model = prefs[Keys.model(provider)] ?: provider.suggestedModels.first(),
            systemPrompt = prefs[Keys.SYSTEM_PROMPT].orEmpty(),
            theme = runCatching { ThemeMode.valueOf(prefs[Keys.THEME] ?: "SYSTEM") }
                .getOrDefault(ThemeMode.SYSTEM)
        )
    }.flowOn(Dispatchers.IO)

    suspend fun setProvider(provider: AiProvider) {
        dataStore.edit { it[Keys.PROVIDER] = provider.id }
    }

    suspend fun setApiKey(provider: AiProvider, apiKey: String) {
        val clean = apiKey.trim()
        val stored = if (clean.isEmpty()) {
            ""
        } else {
            withContext(Dispatchers.IO) { "enc:" + crypto.encrypt(clean) }
        }
        dataStore.edit { it[Keys.apiKey(provider)] = stored }
    }

    suspend fun setModel(provider: AiProvider, model: String) {
        dataStore.edit { it[Keys.model(provider)] = model.trim() }
    }

    suspend fun setSystemPrompt(text: String) {
        dataStore.edit { it[Keys.SYSTEM_PROMPT] = text }
    }

    suspend fun setTheme(mode: ThemeMode) {
        dataStore.edit { it[Keys.THEME] = mode.name }
    }
}
