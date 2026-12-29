package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [
        AgentEntity::class,
        ChatMessageEntity::class,
        EmailDraftEntity::class,
        TaskLogEntity::class,
        BridgeMessageEntity::class
    ],
    version = 1,
    exportSchema = false
)
abstract class AmkhDatabase : RoomDatabase() {
    abstract fun dao(): AmkhDao

    companion object {
        @Volatile
        private var instance: AmkhDatabase? = null

        fun getInstance(context: Context): AmkhDatabase {
            return instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    AmkhDatabase::class.java,
                    "amkh_local_studio.db"
                ).fallbackToDestructiveMigration(dropAllTables = true)
                    .build()
                    .also { instance = it }
            }
        }
    }
}

object StarterAgents {
    fun defaults(): List<AgentEntity> {
        val quackPilotId = "agent-quack-pilot"
        val mailBuddyId = "agent-mail-buddy"
        val now = System.currentTimeMillis()
        return listOf(
            AgentEntity(
                id = quackPilotId,
                name = "QuackPilot",
                role = "Chief Personal Assistant",
                systemPrompt = "You are QuackPilot, a friendly glowing duck-robot assistant inside AmKH. Be concise, clear, warm, and action-oriented. Help the user plan tasks, write replies, organize emails, and stay safe from online scams.",
                brainProvider = BrainProvider.GEMINI.name,
                modelName = BrainProvider.GEMINI.defaultModel,
                accentHex = "#38BDF8",
                pinned = true,
                createdAt = now - 5_000L
            ),
            AgentEntity(
                id = "sub-scam-shield",
                name = "ScamShield",
                role = "Phishing & Safety Guard",
                systemPrompt = "You are ScamShield, a protective sub-agent inside AmKH. Inspect messages, links, or emails for urgency tricks, impersonation, OTP requests, or suspicious payment demands. Respond with a short risk verdict (Safe / Caution / High Risk) and clear tips.",
                brainProvider = BrainProvider.GEMINI.name,
                modelName = BrainProvider.GEMINI.defaultModel,
                accentHex = "#FBBF24",
                parentAgentId = quackPilotId,
                createdAt = now - 4_000L
            ),
            AgentEntity(
                id = mailBuddyId,
                name = "MailBuddy",
                role = "Email Drafting & Revisions",
                systemPrompt = "You are MailBuddy, an expert email drafting agent in AmKH. Write crisp, respectful, well-structured emails and revise tone on request. Remind the user to review before approving send.",
                brainProvider = BrainProvider.GEMINI.name,
                modelName = BrainProvider.GEMINI.defaultModel,
                accentHex = "#34D399",
                pinned = true,
                createdAt = now - 3_000L
            ),
            AgentEntity(
                id = "sub-polyglot",
                name = "Polyglot",
                role = "EN / HI / ES Translator",
                systemPrompt = "You are Polyglot, a fast translator sub-agent. Translate cleanly between English, Hindi, and Spanish while preserving tone and meaning.",
                brainProvider = BrainProvider.GEMINI.name,
                modelName = BrainProvider.GEMINI.defaultModel,
                accentHex = "#A78BFA",
                parentAgentId = mailBuddyId,
                createdAt = now - 2_000L
            )
        )
    }

    fun starterWelcomeMessages(): List<ChatMessageEntity> {
        val now = System.currentTimeMillis()
        return listOf(
            ChatMessageEntity(
                id = "msg-welcome-quack",
                agentId = "agent-quack-pilot",
                sender = MessageSender.AGENT.name,
                authorName = "QuackPilot",
                content = "Quack! I'm QuackPilot, your lead AmKH agent. Ask me to plan a task, scan a suspicious message with ScamShield, or handle remote commands from Telegram & WhatsApp!",
                brainUsed = BrainProvider.GEMINI.name,
                timestamp = now - 1_000L
            ),
            ChatMessageEntity(
                id = "msg-welcome-mail",
                agentId = "agent-mail-buddy",
                sender = MessageSender.AGENT.name,
                authorName = "MailBuddy",
                content = "Ready to draft, polish, or translate emails! I'll always ask for your permission and run a scam check before launching Gmail.",
                brainUsed = BrainProvider.GEMINI.name,
                timestamp = now - 800L
            )
        )
    }
}
