
package com.example.voicemusic

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Intent
import android.content.pm.ServiceInfo
import android.media.AudioManager
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.view.KeyEvent
import java.util.Locale

class VoiceService : Service() {

    private var recognizer: SpeechRecognizer? = null
    private lateinit var audioManager: AudioManager

    private var listening = false
    private var restarting = false

    private val handler = Handler(Looper.getMainLooper())

    private var lastCommand = ""
    private var lastCommandTime = 0L

    companion object {
        const val CHANNEL_ID = "voice_control_channel"
        const val NOTIFICATION_ID = 101
        private const val RESTART_DELAY = 1200L
        private const val DUPLICATE_DELAY = 1800L
    }

    override fun onCreate() {
        super.onCreate()
        audioManager = getSystemService(AUDIO_SERVICE) as AudioManager
        createNotificationChannel()
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "VoiceControl AI",
                NotificationManager.IMPORTANCE_LOW
            )

            channel.description = "Фоновое голосовое управление музыкой"

            val manager =
                getSystemService(NOTIFICATION_SERVICE) as NotificationManager

            manager.createNotificationChannel(channel)
        }
    }

    private fun buildNotification(): Notification {
        return if (Build.VERSION.SDK_INT >= 26) {
            Notification.Builder(this, CHANNEL_ID)
                .setContentTitle("VoiceControl AI")
                .setContentText("Слушаю голосовые команды")
                .setSmallIcon(android.R.drawable.ic_btn_speak_now)
                .setOngoing(true)
                .build()
        } else {
            @Suppress("DEPRECATION")
            Notification.Builder(this)
                .setContentTitle("VoiceControl AI")
                .setContentText("Слушаю голосовые команды")
                .setSmallIcon(android.R.drawable.ic_btn_speak_now)
                .setOngoing(true)
                .build()
        }
    }

    private fun startForegroundNotification() {
        val notification = buildNotification()

        if (Build.VERSION.SDK_INT >= 29) {
            startForeground(
                NOTIFICATION_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE
            )
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }
    }

    override fun onStartCommand(
        intent: Intent?,
        flags: Int,
        startId: Int
    ): Int {

        try {
            startForegroundNotification()
        } catch (e: Exception) {
            stopSelf()
            return START_NOT_STICKY
        }

        if (!SpeechRecognizer.isRecognitionAvailable(this)) {
            stopSelf()
            return START_NOT_STICKY
        }

        if (!listening) {
            listening = true
            createRecognizer()
            startListening()
        }

        return START_NOT_STICKY
    }

    private fun createRecognizer() {
        recognizer?.destroy()

        recognizer = SpeechRecognizer.createSpeechRecognizer(this)

        recognizer?.setRecognitionListener(
            object : RecognitionListener {

                override fun onReadyForSpeech(params: Bundle?) {}

                override fun onBeginningOfSpeech() {}

                override fun onRmsChanged(rmsdB: Float) {}

                override fun onBufferReceived(buffer: ByteArray?) {}

                override fun onEndOfSpeech() {}

                override fun onError(error: Int) {
                    scheduleRestart()
                }

                override fun onResults(results: Bundle?) {
                    val command = results
                        ?.getStringArrayList(
                            SpeechRecognizer.RESULTS_RECOGNITION
                        )
                        ?.firstOrNull()
                        ?.lowercase(Locale.ROOT)
                        ?.trim()
                        ?: ""

                    if (command.isNotBlank()) {
                        handleCommand(command)
                    }

                    scheduleRestart()
                }

                override fun onPartialResults(partialResults: Bundle?) {}

                override fun onEvent(eventType: Int, params: Bundle?) {}
            }
        )
    }

    private fun startListening() {
        if (!listening || restarting) return

        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(
                RecognizerIntent.EXTRA_LANGUAGE_MODEL,
                RecognizerIntent.LANGUAGE_MODEL_FREE_FORM
            )
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, "ru-RU")
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, false)
            putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 3)
        }

        try {
            recognizer?.startListening(intent)
        } catch (e: Exception) {
            scheduleRestart()
        }
    }

    private fun scheduleRestart() {
        if (!listening || restarting) return

        restarting = true

        handler.postDelayed({
            restarting = false

            if (listening) {
                startListening()
            }
        }, RESTART_DELAY)
    }

    private fun handleCommand(rawCommand: String) {
        val command = rawCommand
            .lowercase(Locale.ROOT)
            .replace(Regex("[^\\p{L}\\p{N}\\s]"), " ")
            .replace(Regex("\\s+"), " ")
            .trim()

        val now = System.currentTimeMillis()

        if (command == lastCommand &&
            now - lastCommandTime < DUPLICATE_DELAY
        ) {
            return
        }

        lastCommand = command
        lastCommandTime = now

        when {
            containsAny(
                command,
                "останови", "остановить", "стоп",
                "пауза", "поставь на паузу",
                "durdur", "duraklat"
            ) -> {
                mediaKey(KeyEvent.KEYCODE_MEDIA_PAUSE)
            }

            containsAny(
                command,
                "продолжи", "продолжить",
                "возобнови", "играй", "запусти",
                "воспроизводи", "devam", "oynat"
            ) -> {
                mediaKey(KeyEvent.KEYCODE_MEDIA_PLAY)
            }

            containsAny(command, "громче", "увеличь громкость", "ses aç") -> {
                audioManager.adjustStreamVolume(
                    AudioManager.STREAM_MUSIC,
                    AudioManager.ADJUST_RAISE,
                    AudioManager.FLAG_SHOW_UI
                )
            }

            containsAny(command, "тише", "уменьши громкость", "ses kıs") -> {
                audioManager.adjustStreamVolume(
                    AudioManager.STREAM_MUSIC,
                    AudioManager.ADJUST_LOWER,
                    AudioManager.FLAG_SHOW_UI
                )
            }

            containsAny(
                command,
                "следующий", "следующий трек",
                "дальше", "sonraki"
            ) -> {
                mediaKey(KeyEvent.KEYCODE_MEDIA_NEXT)
            }

            containsAny(
                command,
                "предыдущий", "предыдущий трек",
                "назад", "önceki"
            ) -> {
                mediaKey(KeyEvent.KEYCODE_MEDIA_PREVIOUS)
            }

            containsAny(command, "выключи", "отключи", "kapat") -> {
                stopSelf()
            }
        }
    }

    private fun containsAny(
        command: String,
        vararg phrases: String
    ): Boolean {
        return phrases.any { command.contains(it) }
    }

    private fun mediaKey(code: Int) {
        audioManager.dispatchMediaKeyEvent(
            KeyEvent(KeyEvent.ACTION_DOWN, code)
        )

        audioManager.dispatchMediaKeyEvent(
            KeyEvent(KeyEvent.ACTION_UP, code)
        )
    }

    override fun onDestroy() {
        listening = false
        restarting = false

        handler.removeCallbacksAndMessages(null)

        recognizer?.cancel()
        recognizer?.destroy()
        recognizer = null

        if (Build.VERSION.SDK_INT >= 24) {
            stopForeground(STOP_FOREGROUND_REMOVE)
        } else {
            @Suppress("DEPRECATION")
            stopForeground(true)
        }

        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null
}
