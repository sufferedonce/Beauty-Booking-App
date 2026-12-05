package com.example.bookingapp.chat

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.view.View
import android.widget.Toast
import androidx.activity.viewModels
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.LinearLayoutManager
import coil.load
import com.example.bookingapp.databinding.ActivityChatBinding
import kotlinx.coroutines.launch

class ChatActivity : AppCompatActivity() {

    private lateinit var binding: ActivityChatBinding
    private val viewModel: ChatViewModel by viewModels()
    private lateinit var adapter: MessageAdapter

    private lateinit var chatId:    String
    private lateinit var otherUid:  String
    private lateinit var otherName: String
    private var otherPhone: String = ""

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityChatBinding.inflate(layoutInflater)
        setContentView(binding.root)

        otherUid  = intent.getStringExtra("other_uid")  ?: ""
        otherName = intent.getStringExtra("other_name") ?: "Собеседник"

        // Если chat_id не передан — строим его из двух uid (fallback)
        val passedChatId = intent.getStringExtra("chat_id") ?: ""
        chatId = if (passedChatId.isNotBlank()) {
            passedChatId
        } else if (viewModel.currentUid.isNotBlank() && otherUid.isNotBlank()) {
            listOf(viewModel.currentUid, otherUid).sorted().joinToString("_")
        } else {
            finish()   // невозможно открыть чат без участников
            return
        }

        binding.ivBack.setOnClickListener { finish() }
        setHeaderName(otherName.ifBlank { "Загрузка..." })

        setupRecycler()
        setupSendButton()
        setupCallButton()
        observeData()

        viewModel.listenMessages(chatId)

        // Гарантируем существование документа чата и подгружаем данные собеседника
        if (otherUid.isNotBlank()) {
            lifecycleScope.launch {
                // Создаём документ чата если его ещё нет (защита от NOT FOUND)
                viewModel.ensureChat(chatId, otherUid)

                if (otherName.isBlank()) {
                    val name = viewModel.getUserName(otherUid)
                    setHeaderName(name)
                }
                otherPhone = viewModel.getUserPhone(otherUid)
                val photoUrl = viewModel.getUserPhotoUrl(otherUid)
                if (photoUrl.isNotBlank()) {
                    binding.ivAvatarPhoto.load(photoUrl) { crossfade(true) }
                    binding.ivAvatarPhoto.visibility = View.VISIBLE
                    binding.tvAvatarInitial.visibility = View.GONE
                }
            }
        }
    }

    private fun setHeaderName(name: String) {
        binding.tvOtherName.text = name
        binding.tvAvatarInitial.text = name.firstOrNull()?.uppercaseChar()?.toString() ?: "?"
    }

    private fun setupRecycler() {
        adapter = MessageAdapter(currentUid = viewModel.currentUid)
        val layoutManager = LinearLayoutManager(this).apply {
            stackFromEnd = true
        }
        binding.rvMessages.layoutManager = layoutManager
        binding.rvMessages.adapter = adapter
    }

    private fun setupCallButton() {
        binding.ivCall.setOnClickListener {
            if (otherPhone.isBlank()) {
                Toast.makeText(this, "Номер телефона не указан", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }
            startActivity(Intent(Intent.ACTION_DIAL, Uri.parse("tel:$otherPhone")))
        }
    }

    private fun setupSendButton() {
        binding.btnSend.setOnClickListener {
            val text = binding.etMessage.text.toString()
            if (text.isBlank()) return@setOnClickListener
            viewModel.sendMessage(chatId, text)
            binding.etMessage.setText("")
        }
    }

    private fun observeData() {
        viewModel.messages.observe(this) { msgs ->
            adapter.submitList(msgs) {
                if (msgs.isNotEmpty())
                    binding.rvMessages.scrollToPosition(msgs.size - 1)
            }
        }

        viewModel.sendState.observe(this) { state ->
            when (state) {
                is ChatViewModel.SendState.Error -> {
                    Toast.makeText(this, state.msg, Toast.LENGTH_LONG).show()
                    viewModel.resetSendState()
                }
                else -> {}
            }
        }
    }
}
