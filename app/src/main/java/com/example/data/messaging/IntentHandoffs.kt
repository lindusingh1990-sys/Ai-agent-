package com.example.data.messaging

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.net.Uri.encode

object IntentHandoffs {
    fun launchEmailIntent(
        context: Context,
        recipient: String,
        subject: String,
        body: String
    ): Result<String> {
        return try {
            val mailtoUri = Uri.parse(
                "mailto:${encode(recipient.trim())}?subject=${encode(subject)}&body=${encode(body)}"
            )
            val gmailIntent = Intent(Intent.ACTION_SENDTO, mailtoUri).apply {
                setPackage("com.google.android.gm")
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            if (gmailIntent.resolveActivity(context.packageManager) != null) {
                context.startActivity(gmailIntent)
                Result.success("Opened in Gmail for final send.")
            } else {
                val genericIntent = Intent(Intent.ACTION_SENDTO, mailtoUri).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                val chooser = Intent.createChooser(genericIntent, "Send email via").apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(chooser)
                Result.success("Opened email app chooser for final send.")
            }
        } catch (e: Exception) {
            Result.failure(Exception("No email app found on this device. Copy the draft instead."))
        }
    }

    fun launchWhatsAppIntent(
        context: Context,
        phoneNumber: String?,
        message: String
    ): Result<String> {
        return try {
            val digits = phoneNumber.orEmpty().filter { it.isDigit() }
            if (digits.length >= 8) {
                val waUrl = Uri.parse("https://wa.me/$digits?text=${encode(message)}")
                val directIntent = Intent(Intent.ACTION_VIEW, waUrl).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(directIntent)
                return Result.success("Handed off to WhatsApp chat.")
            }

            val sendIntent = Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_TEXT, message)
                setPackage("com.whatsapp")
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            if (sendIntent.resolveActivity(context.packageManager) != null) {
                context.startActivity(sendIntent)
                Result.success("Opened WhatsApp share screen.")
            } else {
                val fallback = Intent(Intent.ACTION_SEND).apply {
                    type = "text/plain"
                    putExtra(Intent.EXTRA_TEXT, message)
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                val chooser = Intent.createChooser(fallback, "Share via WhatsApp or another app").apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(chooser)
                Result.success("WhatsApp not detected — opened share sheet.")
            }
        } catch (e: Exception) {
            Result.failure(Exception("Could not open WhatsApp: ${e.localizedMessage ?: "unknown error"}"))
        }
    }

    fun launchTelegramBot(context: Context, botUsername: String): Result<String> {
        val clean = botUsername.trim().removePrefix("@")
        if (clean.isBlank()) {
            return Result.failure(IllegalArgumentException("Save & verify your bot token first to get the username."))
        }
        return try {
            val uri = Uri.parse("https://t.me/$clean")
            val intent = Intent(Intent.ACTION_VIEW, uri).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            Result.success("Opening @$clean in Telegram.")
        } catch (e: Exception) {
            Result.failure(Exception("Could not open Telegram link."))
        }
    }

    fun launchDeveloperEmail(context: Context, email: String): Result<String> =
        launchEmailIntent(context, email, "AmKH App Feedback", "Hi Amir,\n\n")
}
