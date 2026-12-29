package com.example

import com.example.data.local.AgentEntity
import com.example.data.local.AppLanguage
import com.example.data.messaging.RemoteCommand
import com.example.data.messaging.TelegramBridgeClient
import com.example.voice.VoiceAction
import com.example.voice.VoiceCommandParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AmkhCoreUnitTest {
    private val sampleAgents = listOf(
        AgentEntity(id = "a1", name = "QuackPilot", role = "Lead", systemPrompt = "Help"),
        AgentEntity(id = "a2", name = "MailBuddy", role = "Email", systemPrompt = "Draft", parentAgentId = null),
        AgentEntity(id = "a3", name = "ScamShield", role = "Safety", systemPrompt = "Check", parentAgentId = "a1")
    )

    @Test
    fun parseTelegramCommands_routesCorrectly() {
        assertEquals(RemoteCommand.Help, TelegramBridgeClient.parseRemoteCommand("/help", sampleAgents))
        assertEquals(RemoteCommand.ListAgents, TelegramBridgeClient.parseRemoteCommand("/agents", sampleAgents))
        assertEquals(RemoteCommand.Status, TelegramBridgeClient.parseRemoteCommand("/status", sampleAgents))

        val emailCmd = TelegramBridgeClient.parseRemoteCommand("/email thank professor for lecture", sampleAgents)
        assertTrue(emailCmd is RemoteCommand.DraftEmail)
        assertEquals("thank professor for lecture", (emailCmd as RemoteCommand.DraftEmail).instruction)

        val mentionCmd = TelegramBridgeClient.parseRemoteCommand("@ScamShield check this link", sampleAgents)
        assertTrue(mentionCmd is RemoteCommand.RunAgentTask)
        assertEquals("a3", (mentionCmd as RemoteCommand.RunAgentTask).targetAgent?.id)
        assertEquals("check this link", mentionCmd.prompt)

        val plainCmd = TelegramBridgeClient.parseRemoteCommand("summarize my day", sampleAgents)
        assertTrue(plainCmd is RemoteCommand.RunAgentTask)
        assertEquals(null, (plainCmd as RemoteCommand.RunAgentTask).targetAgent)
    }

    @Test
    fun parseVoiceCommands_handlesNavigationAndLanguages() {
        assertEquals(VoiceAction.Navigate("emails"), VoiceCommandParser.parse("open emails"))
        assertEquals(VoiceAction.Navigate("bridge"), VoiceCommandParser.parse("open telegram"))
        assertEquals(VoiceAction.SyncTelegram, VoiceCommandParser.parse("sync telegram"))
        assertEquals(VoiceAction.OpenCreateAgent, VoiceCommandParser.parse("create agent"))
        assertEquals(VoiceAction.SetLanguage(AppLanguage.HINDI), VoiceCommandParser.parse("switch to hindi"))
        assertEquals(VoiceAction.SetDarkMode(true), VoiceCommandParser.parse("enable dark mode"))
        assertEquals(VoiceAction.RunTask("what is the capital of India"), VoiceCommandParser.parse("what is the capital of India"))
    }
}
