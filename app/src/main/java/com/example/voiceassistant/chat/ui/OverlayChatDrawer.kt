package com.example.voiceassistant.chat.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import com.example.voiceassistant.chat.ChatConsoleViewModel

/** Floating bubble (collapsed, draggable) or chat drawer (expanded) shown by ChatOverlayService. */
@Composable
fun OverlayChatDrawer(
    viewModel: ChatConsoleViewModel,
    expanded: Boolean,
    onToggle: () -> Unit,
    onDrag: (Float, Float) -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier
) {
    val state by viewModel.uiState.collectAsState()

    if (!expanded) {
        Box(
            modifier = modifier
                .size(56.dp)
                .background(Color(0xFF00FF88), CircleShape)
                .pointerInput(Unit) {
                    detectDragGestures { change, drag ->
                        change.consume()
                        onDrag(drag.x, drag.y)
                    }
                }
                .clickable(onClick = onToggle),
            contentAlignment = Alignment.Center
        ) {
            Text("V", color = Color.Black, style = MaterialTheme.typography.titleLarge)
        }
        return
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(Color(0xEE08080A), RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp))
            .padding(8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "VANI • ${state.statusLabel}",
                style = MaterialTheme.typography.labelSmall,
                color = Color(0xFF00FF88),
                modifier = Modifier
                    .weight(1f)
                    .padding(horizontal = 6.dp, vertical = 4.dp)
            )
            Text("Hide", color = Color(0xFFCCCCCC), modifier = Modifier.clickable(onClick = onToggle).padding(8.dp))
            Text("Close", color = Color(0xFFE8A33D), modifier = Modifier.clickable(onClick = onClose).padding(8.dp))
        }
        MessageList(
            messages = state.messages.takeLast(8),
            onSpeak = viewModel::speakMessage,
            modifier = Modifier.weight(1f, fill = false).heightIn(min = 120.dp, max = 260.dp)
        )
        state.pendingConfirmation?.let { conf ->
            ConfirmationCard(
                confirmation = conf,
                onApprove = viewModel::approveConfirmation,
                onCancel = viewModel::cancelConfirmation,
                modifier = Modifier.padding(vertical = 4.dp)
            )
        }
        ComposerBar(
            isStreaming = state.isStreaming,
            onSend = { viewModel.sendMessage(it) },
            onStop = viewModel::stopGeneration
        )
    }
}
