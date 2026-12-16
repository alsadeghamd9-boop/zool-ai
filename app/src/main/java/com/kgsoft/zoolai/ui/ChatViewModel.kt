package com.kgsoft.zoolai.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.kgsoft.zoolai.data.AiProvider
import com.kgsoft.zoolai.data.AppSettings
import com.kgsoft.zoolai.data.ConversationEntity
import com.kgsoft.zoolai.data.MessageEntity
import com.kgsoft.zoolai.data.SettingsRepository
import com.kgsoft.zoolai.data.ThemeMode
import com.kgsoft.zoolai.data.ZoolDatabase
import com.kgsoft.zoolai.network.ApiMessage
import com.kgsoft.zoolai.network.ChatApi
import com.kgsoft.zoolai.network.ChatApiException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import java.util.UUID

@OptIn(ExperimentalCoroutinesApi::class)
class ChatViewModel(app: Application) : AndroidViewModel(app) {

    private val dao = ZoolDatabase.get(app).chatDao()
    private val settingsRepo = SettingsRepository(app)
    private val api = ChatApi(app)

    val settings: StateFlow<AppSettings> =
        settingsRepo.settings.stateIn(viewModelScope, SharingStarted.Eagerly, AppSettings())

    val conversations: StateFlow<List<ConversationEntity>> =
        dao.observeConversations().stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    private val _activeId = MutableStateFlow<String?>(null)
    val activeId: StateFlow<String?> = _activeId.asStateFlow()

    val messages: StateFlow<List<MessageEntity>> = _activeId
        .flatMapLatest { id -> if (id == null) flowOf(emptyList()) else dao.observeMessages(id) }
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    private val _streamingText = MutableStateFlow<String?>(null)
    val streamingText: StateFlow<String?> = _streamingText.asStateFlow()

    private val _isGenerating = MutableStateFlow(false)
    val isGenerating: StateFlow<Boolean> = _isGenerating.asStateFlow()

    private val _error = MutableStateFlow<String?>(null)
    val error: StateFlow<String?> = _error.asStateFlow()

    private var generationJob: kotlinx.coroutines.Job? = null

    fun dismissError() {
        _error.value = null
    }

    fun selectConversation(id: String) {
        if (_activeId.value == id) return
        generationJob?.cancel()
        _activeId.value = id
    }

    fun newChat() {
        generationJob?.cancel()
        _activeId.value = null
    }

    fun deleteConversation(id: String) {
        if (_activeId.value == id) {
            generationJob?.cancel()
            _activeId.value = null
        }
        viewModelScope.launch {
            runCatching { dao.deleteConversation(id) }
                .onFailure { _error.value = "تعذر حذف المحادثة." }
        }
    }

    fun stopGeneration() {
        generationJob?.cancel()
    }

    fun send(text: String) {
        val trimmed = text.trim()
        if (trimmed.isEmpty() || _isGenerating.value) return

        generationJob = viewModelScope.launch {
            val current = settingsRepo.settings.first()

            var conversationId = _activeId.value
            if (conversationId == null) {
                conversationId = UUID.randomUUID().toString()
                val now = System.currentTimeMillis()
                try {
                    dao.upsertConversation(
                        ConversationEntity(
                            id = conversationId,
                            title = titleFrom(trimmed),
                            createdAt = now,
                            updatedAt = now
                        )
                    )
                } catch (t: Throwable) {
                    _error.value = "تعذر إنشاء المحادثة: ${t.message ?: "خطأ في قاعدة البيانات"}"
                    return@launch
                }
                _activeId.value = conversationId
            }
            val cid = conversationId

            try {
                dao.insertMessage(MessageEntity(conversationId = cid, role = ROLE_USER, content = trimmed))
                dao.touchConversation(cid, System.currentTimeMillis())
            } catch (t: Throwable) {
                _error.value = "تعذر حفظ الرسالة: ${t.message ?: "خطأ في قاعدة البيانات"}"
                return@launch
            }

            if (current.apiKey.isBlank()) {
                _error.value = "أضف مفتاح API أولاً من شاشة الإعدادات."
                return@launch
            }
            if (current.model.isBlank()) {
                _error.value = "أضف اسم النموذج أولاً من شاشة الإعدادات."
                return@launch
            }

            val history = dao.getMessages(cid).map { ApiMessage(it.role, it.content) }

            _error.value = null
            _isGenerating.value = true
            _streamingText.value = ""
            val buffer = StringBuilder()

            try {
                api.stream(
                    endpoint = current.provider.endpoint,
                    apiKey = current.apiKey,
                    model = current.model,
                    history = history,
                    systemPrompt = current.systemPrompt
                ).collect { piece ->
                    buffer.append(piece)
                    _streamingText.value = buffer.toString()
                }

                val result = buffer.toString()
                withContext(NonCancellable) {
                    if (result.isBlank()) {
                        dao.insertMessage(
                            MessageEntity(
                                conversationId = cid,
                                role = ROLE_ASSISTANT,
                                content = "لم يصل أي نص من النموذج. جرّب نموذجاً آخر أو تحقق من المفتاح.",
                                isError = true
                            )
                        )
                    } else {
                        dao.insertMessage(
                            MessageEntity(conversationId = cid, role = ROLE_ASSISTANT, content = result)
                        )
                    }
                    dao.touchConversation(cid, System.currentTimeMillis())
                }
            } catch (ce: CancellationException) {
                val partial = buffer.toString()
                withContext(NonCancellable) {
                    if (partial.isNotBlank()) {
                        dao.insertMessage(
                            MessageEntity(conversationId = cid, role = ROLE_ASSISTANT, content = partial)
                        )
                        dao.touchConversation(cid, System.currentTimeMillis())
                    }
                }
                throw ce
            } catch (t: Throwable) {
                val partial = buffer.toString()
                withContext(NonCancellable) {
                    if (partial.isNotBlank()) {
                        dao.insertMessage(
                            MessageEntity(conversationId = cid, role = ROLE_ASSISTANT, content = partial)
                        )
                    }
                    dao.insertMessage(
                        MessageEntity(
                            conversationId = cid,
                            role = ROLE_ASSISTANT,
                            content = friendlyError(t),
                            isError = true
                        )
                    )
                    dao.touchConversation(cid, System.currentTimeMillis())
                }
            } finally {
                _streamingText.value = null
                _isGenerating.value = false
            }
        }
    }

    fun saveProvider(provider: AiProvider) {
        viewModelScope.launch { settingsRepo.setProvider(provider) }
    }

    fun saveApiKey(provider: AiProvider, key: String) {
        viewModelScope.launch {
            runCatching { settingsRepo.setApiKey(provider, key) }
                .onFailure { _error.value = "تعذر حفظ المفتاح." }
        }
    }

    fun saveModel(provider: AiProvider, model: String) {
        val clean = model.trim()
        if (clean.isEmpty()) {
            _error.value = "اسم النموذج لا يمكن أن يكون فارغاً."
            return
        }
        viewModelScope.launch { settingsRepo.setModel(provider, clean) }
    }

    fun saveSystemPrompt(text: String) {
        viewModelScope.launch { settingsRepo.setSystemPrompt(text) }
    }

    fun saveTheme(mode: ThemeMode) {
        viewModelScope.launch { settingsRepo.setTheme(mode) }
    }

    private fun titleFrom(text: String): String {
        val single = text.replace(Regex("\\s+"), " ").trim()
        return if (single.length <= 40) single else single.take(40) + "…"
    }

    private fun friendlyError(t: Throwable): String = when (t) {
        is ChatApiException -> "فشل الطلب — ${t.message}"
        is UnknownHostException -> "تعذر الاتصال بالإنترنت. تحقق من الاتصال وحاول مرة أخرى."
        is SocketTimeoutException -> "انتهت مهلة الاتصال. حاول مرة أخرى."
        else -> "حدث خطأ: ${t.message ?: t.javaClass.simpleName}"
    }

    companion object {
        const val ROLE_USER = "user"
        const val ROLE_ASSISTANT = "assistant"

        fun factory(app: Application): ViewModelProvider.Factory = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T = ChatViewModel(app) as T
        }
    }
}
