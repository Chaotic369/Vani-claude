package com.example.voiceassistant.chat
import com.example.voiceassistant.data.ChatDao
import com.example.voiceassistant.data.ChatMessageEntity
import com.example.voiceassistant.data.ChatThreadEntity
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.util.UUID
class ChatRepository(private val chatDao: ChatDao) {
fun observeMessages(threadId: String): Flow<List<ChatMessageItem>> {
return chatDao.observeMessages(threadId).map { list ->
list.map { e ->
ChatMessageItem(
id = e.id,
threadId = e.threadId,
role = e.role,
text = e.text,
timestamp = e.timestamp,
isStreaming = e.isStreaming,
trace = if (e.traceTier != null && e.traceRoute != null) {
ActionTraceSummary(
tier = e.traceTier,
route = e.traceRoute,
target = e.traceTarget.orEmpty(),
latencyMs = e.traceLatencyMs ?: 0L,
success = e.traceSuccess ?: true
)
} else {
null
}
)
}
}
}
suspend fun ensureThread(threadId: String, title: String) {
if (chatDao.threadCount(threadId) == 0) {
val now = System.currentTimeMillis()
chatDao.upsertThread(ChatThreadEntity(threadId, title, now, now))
}
}
suspend fun appendUserMessage(threadId: String, text: String): String {
val id = UUID.randomUUID().toString()
chatDao.insertMessage(
ChatMessageEntity(
id = id,
threadId = threadId,
role = "user",
text = text,
timestamp = System.currentTimeMillis(),
isStreaming = false
)
)
return id
}
suspend fun createStreamingAssistantMessage(threadId: String): String {
val id = UUID.randomUUID().toString()
chatDao.insertMessage(
ChatMessageEntity(
id = id,
threadId = threadId,
role = "assistant",
text = "",
timestamp = System.currentTimeMillis(),
isStreaming = true
)
)
return id
}
suspend fun updateStreamingMessage(messageId: String, text: String) {
chatDao.updateMessageText(messageId, text, streaming = true)
}
suspend fun finalizeMessage(messageId: String, text: String) {
chatDao.updateMessageText(messageId, text, streaming = false)
}
suspend fun appendAssistantMessage(
threadId: String,
text: String,
trace: ActionTraceSummary? = null
): String {
val id = UUID.randomUUID().toString()
chatDao.insertMessage(
ChatMessageEntity(
id = id,
threadId = threadId,
role = "assistant",
text = text,
timestamp = System.currentTimeMillis(),
isStreaming = false,
traceTier = trace?.tier,
traceRoute = trace?.route,
traceTarget = trace?.target,
traceLatencyMs = trace?.latencyMs,
traceSuccess = trace?.success
)
)
return id
}
}
