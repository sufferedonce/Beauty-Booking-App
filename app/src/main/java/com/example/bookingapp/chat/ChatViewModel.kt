package com.example.bookingapp.chat

import androidx.lifecycle.*
import com.example.bookingapp.model.Message
import com.example.bookingapp.repository.Chat
import com.example.bookingapp.repository.ChatRepository
import com.google.firebase.firestore.ListenerRegistration
import kotlinx.coroutines.launch

class ChatViewModel : ViewModel() {

    private val repo = ChatRepository()

    // Список диалогов
    private val _chats = MutableLiveData<List<Chat>>(emptyList())
    val chats: LiveData<List<Chat>> = _chats

    // Сообщения текущего чата
    private val _messages = MutableLiveData<List<Message>>(emptyList())
    val messages: LiveData<List<Message>> = _messages

    // Состояние отправки
    sealed class SendState {
        object Idle    : SendState()
        object Loading : SendState()
        object Success : SendState()
        data class Error(val msg: String) : SendState()
    }

    private val _sendState = MutableLiveData<SendState>(SendState.Idle)
    val sendState: LiveData<SendState> = _sendState

    // Регистрации Firestore-слушателей — отменяем в onCleared()
    private var chatsListener:    ListenerRegistration? = null
    private var messagesListener: ListenerRegistration? = null

    val currentUid = repo.currentUid

    /** Подписаться на список чатов в реальном времени */
    fun listenChats() {
        chatsListener?.remove()   // отменяем предыдущий слушатель если есть
        chatsListener = repo.listenChats { list ->
            // Резолвим имя и фото собеседника асинхронно
            viewModelScope.launch {
                val enriched = list.map { chat ->
                    val otherUid = chat.participants.firstOrNull { it != currentUid } ?: ""
                    if (otherUid.isNotBlank()) {
                        val (name, photoUrl) = repo.getDisplayNameAndPhoto(otherUid)
                        chat.copy(otherUserName = name, otherPhotoUrl = photoUrl)
                    } else {
                        chat.copy(otherUserName = "Пользователь")
                    }
                }
                _chats.postValue(enriched)
            }
        }
    }

    /** Подписаться на сообщения конкретного чата */
    fun listenMessages(chatId: String) {
        if (chatId.isBlank()) return
        messagesListener?.remove()   // отменяем предыдущий
        messagesListener = repo.listenMessages(chatId) { msgs ->
            _messages.postValue(msgs)
        }
        // Помечаем входящие как прочитанные — ошибка не должна крашить экран
        viewModelScope.launch {
            try { repo.markAsRead(chatId) } catch (_: Exception) {}
        }
    }

    /** Открыть или создать чат с другим пользователем */
    suspend fun getOrCreateChat(otherUid: String): String {
        val chatId = repo.getChatId(currentUid, otherUid)
        repo.ensureChatExists(chatId, currentUid, otherUid)
        return chatId
    }

    /** Отправить сообщение */
    fun sendMessage(chatId: String, text: String) {
        if (text.isBlank()) return
        _sendState.value = SendState.Loading
        viewModelScope.launch {
            val result = repo.sendMessage(chatId, text)
            _sendState.value = if (result.isSuccess)
                SendState.Success
            else
                SendState.Error(result.exceptionOrNull()?.message ?: "Ошибка отправки")
        }
    }

    /** Убедиться что документ чата существует — вызывать при открытии ChatActivity */
    suspend fun ensureChat(chatId: String, otherUid: String) {
        try { repo.ensureChatExists(chatId, currentUid, otherUid) } catch (_: Exception) {}
    }

    suspend fun getUserName(uid: String)     = repo.getUserName(uid)
    suspend fun getUserPhone(uid: String)    = repo.getUserPhone(uid)
    suspend fun getUserPhotoUrl(uid: String) = repo.getUserPhotoUrl(uid)

    fun resetSendState() { _sendState.value = SendState.Idle }

    override fun onCleared() {
        super.onCleared()
        chatsListener?.remove()
        messagesListener?.remove()
    }
}