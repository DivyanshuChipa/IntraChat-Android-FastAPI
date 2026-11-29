package com.example.intraserver.lumir

import android.util.Base64
import android.util.Log
import org.json.JSONArray
import org.json.JSONObject
import java.io.DataOutputStream
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.util.UUID

/**
 * 🇮🇳 SarvamClient.kt - Sarvam AI Integration (Chat, STT saaras:v4, TTS bulbul:v4-flash)
 * Uses standard HttpURLConnection (zero extra dependencies).
 */
object SarvamClient {

    private const val TAG = "SarvamClient"
    private const val CHAT_URL = "https://api.sarvam.ai/v1/chat/completions"
    private const val TTS_URL = "https://api.sarvam.ai/text-to-speech"
    private const val STT_URL = "https://api.sarvam.ai/speech-to-text"

    /**
     * 💬 Chat Completion using sarvam-m
     */
    fun chat(
        apiKey: String,
        prompt: String,
        history: List<Pair<String, String>> = emptyList(),
        memoryContext: String? = null,
        systemPromptOverride: String? = null
    ): String? {
        if (apiKey.isBlank()) return null
        return try {
            val baseSystem = systemPromptOverride
                ?: "You are Lumir, a helpful, friendly, and witty Indo-Cyberpunk AI assistant running inside IntraLAN. Keep replies concise and natural in Hinglish, Hindi, or English matching the user."
            val finalSystem = if (!memoryContext.isNullOrBlank() && systemPromptOverride == null) {
                "$baseSystem\n\nKnown facts about this user:\n$memoryContext"
            } else baseSystem

            val messages = JSONArray().apply {
                put(JSONObject().apply {
                    put("role", "system")
                    put("content", finalSystem)
                })
                for ((role, content) in history) {
                    put(JSONObject().apply {
                        put("role", if (role == "assistant") "assistant" else "user")
                        put("content", content)
                    })
                }
                put(JSONObject().apply {
                    put("role", "user")
                    put("content", prompt)
                })
            }

            val bodyJson = JSONObject().apply {
                put("model", "sarvam-m")
                put("messages", messages)
                put("temperature", 0.7)
            }

            val conn = (URL(CHAT_URL).openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                connectTimeout = 15000
                readTimeout = 45000
                doOutput = true
                setRequestProperty("api-subscription-key", apiKey.trim())
                setRequestProperty("Content-Type", "application/json; charset=utf-8")
            }

            conn.outputStream.use { it.write(bodyJson.toString().toByteArray(Charsets.UTF_8)) }

            val code = conn.responseCode
            val stream = if (code in 200..299) conn.inputStream else conn.errorStream
            val raw = stream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }
            if (code !in 200..299 || raw.isNullOrBlank()) {
                Log.e(TAG, "Chat failed ($code): $raw")
                return null
            }

            JSONObject(raw)
                .optJSONArray("choices")
                ?.optJSONObject(0)
                ?.optJSONObject("message")
                ?.optString("content")
                ?.trim()
                ?.ifBlank { null }
        } catch (e: Exception) {
            Log.e(TAG, "Chat error", e)
            null
        }
    }

    /**
     * 🔊 Text-to-Speech using bulbul:v4-flash (speaker: ritu_hi_conversation)
     */
    fun textToSpeech(
        apiKey: String,
        text: String,
        outputFile: File,
        languageCode: String = "hi-IN",
        speaker: String = "ritu_hi_conversation"
    ): Boolean {
        if (apiKey.isBlank() || text.isBlank()) return false
        return try {
            val bodyJson = JSONObject().apply {
                put("text", text)
                put("target_language_code", languageCode)
                put("speaker", speaker)
                put("model", "bulbul:v4-flash")
                put("pace", 1.0)
                put("speech_sample_rate", 24000)
            }

            val conn = (URL(TTS_URL).openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                connectTimeout = 15000
                readTimeout = 45000
                doOutput = true
                setRequestProperty("api-subscription-key", apiKey.trim())
                setRequestProperty("Content-Type", "application/json; charset=utf-8")
            }

            conn.outputStream.use { it.write(bodyJson.toString().toByteArray(Charsets.UTF_8)) }

            val code = conn.responseCode
            if (code !in 200..299) {
                val err = conn.errorStream?.bufferedReader()?.use { it.readText() }
                Log.e(TAG, "TTS failed ($code): $err")
                return false
            }

            val contentType = conn.contentType ?: ""
            if (contentType.contains("application/json")) {
                val raw = conn.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
                val audioB64 = JSONObject(raw).optJSONArray("audios")?.optString(0)
                if (!audioB64.isNullOrBlank()) {
                    outputFile.writeBytes(Base64.decode(audioB64, Base64.DEFAULT))
                    true
                } else false
            } else {
                val bytes = conn.inputStream.use { it.readBytes() }
                outputFile.writeBytes(bytes)
                true
            }
        } catch (e: Exception) {
            Log.e(TAG, "TTS error", e)
            false
        }
    }

    /**
     * 🎙️ Speech-to-Text using saaras:v4
     */
    fun speechToText(
        apiKey: String,
        audioFile: File,
        languageCode: String = "en-IN"
    ): String? {
        if (apiKey.isBlank() || !audioFile.exists()) return null
        return try {
            val boundary = "----IntraSarvamBoundary${UUID.randomUUID()}"
            val lineEnd = "\r\n"
            val twoHyphens = "--"

            val conn = (URL(STT_URL).openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                connectTimeout = 15000
                readTimeout = 45000
                doOutput = true
                useCaches = false
                setRequestProperty("api-subscription-key", apiKey.trim())
                setRequestProperty("Content-Type", "multipart/form-data; boundary=$boundary")
            }

            DataOutputStream(conn.outputStream).use { out ->
                fun writeField(name: String, value: String) {
                    out.writeBytes("$twoHyphens$boundary$lineEnd")
                    out.writeBytes("Content-Disposition: form-data; name=\"$name\"$lineEnd$lineEnd")
                    out.writeBytes("$value$lineEnd")
                }

                writeField("model", "saaras:v4")
                writeField("language_code", languageCode)
                writeField("mode", "transcribe")
                writeField("sample_rate", "16000")

                out.writeBytes("$twoHyphens$boundary$lineEnd")
                out.writeBytes("Content-Disposition: form-data; name=\"file\"; filename=\"${audioFile.name}\"$lineEnd")
                out.writeBytes("Content-Type: audio/wav$lineEnd$lineEnd")
                out.write(audioFile.readBytes())
                out.writeBytes(lineEnd)

                out.writeBytes("$twoHyphens$boundary$twoHyphens$lineEnd")
                out.flush()
            }

            val code = conn.responseCode
            val stream = if (code in 200..299) conn.inputStream else conn.errorStream
            val raw = stream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }
            if (code !in 200..299 || raw.isNullOrBlank()) {
                Log.e(TAG, "STT failed ($code): $raw")
                return null
            }

            JSONObject(raw).optString("transcript").trim().ifBlank { null }
        } catch (e: Exception) {
            Log.e(TAG, "STT error", e)
            null
        }
    }
}
