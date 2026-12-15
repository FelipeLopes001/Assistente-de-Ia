package br.com.meuassistenteia

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(tableName = "conversations")
data class ConversationEntity(@PrimaryKey val id: String, val title: String, val createdAt: Long, val updatedAt: Long)

@Entity(
    tableName = "messages",
    indices = [Index("conversationId"), Index("createdAt")],
    foreignKeys = [ForeignKey(
        entity = ConversationEntity::class, parentColumns = ["id"],
        childColumns = ["conversationId"], onDelete = ForeignKey.CASCADE
    )]
)
data class MessageEntity(
    @PrimaryKey val id: String,
    val conversationId: String,
    val role: String,
    val content: String,
    val createdAt: Long,
    val sourcesJson: String = "[]",
    val toolCallsJson: String = "[]",
    val toolCallId: String? = null,
    val name: String? = null
)

@Entity(tableName = "mcp_servers")
data class McpServerEntity(
    @PrimaryKey val id: String, val name: String, val endpoint: String,
    val enabled: Boolean, val createdAt: Long
)

@Entity(tableName = "memories")
data class MemoryEntity(
    @PrimaryKey val id: String, val content: String,
    val enabled: Boolean, val createdAt: Long
)
