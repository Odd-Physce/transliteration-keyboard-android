package com.nani.transkey

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.*
import androidx.fragment.app.Fragment
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.nani.transkey.data.api.TransKeyApiProvider
import com.nani.transkey.data.model.ChatMessage
import com.nani.transkey.data.model.ChatRequest
import kotlinx.coroutines.launch
import com.nani.transkey.util.NetworkErrorMapper

class ChatFragment : Fragment() {

    private lateinit var settingsViewModel: TransKeySettingsViewModel
    private lateinit var backendStatusViewModel: BackendStatusViewModel

    private val api by lazy { TransKeyApiProvider.api }
    private val messages = mutableListOf<ChatMessage>()
    private lateinit var adapter: ChatAdapter

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View? {
        return inflater.inflate(R.layout.fragment_chat, container, false)
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        settingsViewModel =
            ViewModelProvider(requireActivity())[TransKeySettingsViewModel::class.java]
        backendStatusViewModel =
            ViewModelProvider(requireActivity())[BackendStatusViewModel::class.java]

        val recycler = view.findViewById<RecyclerView>(R.id.recyclerChat)
        val editInput = view.findViewById<EditText>(R.id.editChatInput)
        val btnSend = view.findViewById<Button>(R.id.buttonSend)
        val progress = view.findViewById<ProgressBar>(R.id.chatProgress)
        val textError = view.findViewById<TextView>(R.id.textChatError)
        val backendBanner = view.findViewById<TextView>(R.id.textChatBackendStatus)

        // Observe backend status
        backendStatusViewModel.isOnline.observe(viewLifecycleOwner) { online ->
            backendBanner.visibility = if (online) View.GONE else View.VISIBLE
        }
        backendStatusViewModel.checkHealthIfNeeded()

        adapter = ChatAdapter(messages)
        recycler.layoutManager = LinearLayoutManager(requireContext()).apply {
            stackFromEnd = true
        }
        recycler.adapter = adapter

        // Initial assistant message
        addMessage(
            ChatMessage(
                role = "assistant",
                content = "Hi! I’m your TransKey assistant. Ask me something about languages, transliteration, or ML."
            ),
            recycler
        )

        btnSend.setOnClickListener {
            val userText = editInput.text.toString().trim()
            if (userText.isEmpty()) return@setOnClickListener

            editInput.text.clear()
            textError.visibility = View.GONE

            addMessage(ChatMessage("user", userText), recycler)

            viewLifecycleOwner.lifecycleScope.launch {
                progress.visibility = View.VISIBLE
                btnSend.isEnabled = false

                try {
                    // Use the same selected language as keyboard
                    val lang = settingsViewModel.targetLang.value ?: "te"

                    val req = ChatRequest(
                        messages = messages,
                        language = lang
                    )
                    val res = api.chat(req)

                    backendStatusViewModel.markOnline()
                    addMessage(ChatMessage("assistant", res.reply), recycler)
                } catch (e: Exception) {
                    backendStatusViewModel.markOffline()
                    textError.text = NetworkErrorMapper.toUserMessage(e)
                    textError.visibility = View.VISIBLE
                } finally {
                    progress.visibility = View.GONE
                    btnSend.isEnabled = true
                }
            }
        }
    }

    private fun addMessage(msg: ChatMessage, recycler: RecyclerView) {
        messages.add(msg)
        adapter.notifyItemInserted(messages.size - 1)
        recycler.scrollToPosition(messages.size - 1)
    }
}
