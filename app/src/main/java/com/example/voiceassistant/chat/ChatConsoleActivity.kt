package com.example.voiceassistant.chat

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import com.example.voiceassistant.chat.ui.ChatScreen
import com.example.voiceassistant.chat.ui.theme.VoiceAssistantTheme

class ChatConsoleActivity : ComponentActivity() {

    private val viewModel: ChatConsoleViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            VoiceAssistantTheme {
                val state by viewModel.uiState.collectAsState()
                ChatScreen(
                    state = state,
                    onSend = { viewModel.sendMessage(it) },
                    onStopGeneration = viewModel::stopGeneration,
                    onSelectProvider = viewModel::selectProviderOverride,
                    onApproveConfirmation = viewModel::approveConfirmation,
                    onCancelConfirmation = viewModel::cancelConfirmation,
                    onSavePatch = viewModel::savePatch,
                    onDismissPatch = viewModel::dismissPatch,
                    onSpeakMessage = viewModel::speakMessage
                )
            }
        }
    }
}
