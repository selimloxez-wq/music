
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

    private lateinit var audioManager: AudioManager
    private var recognizer: SpeechRecognizer? = null

    private val handler = Handler(Looper.getMainLooper())

    private var listening = false
    private var sessionActive = false
    private var restartScheduled = false

    private var lastCommand = ""
    private var lastCommandTime = 0L

    companion object {
        const val CHANNEL_ID = "voice_control_channel"
        const val NOTIFICATION_ID = 101

        private const val RESTART_DELAY = 1000L
        private const val COMMAND_COOLDOWN = 3000L
    }

    override fun onCreate() {
        super.onCreate()

        audioManager =
            getSystemService(AUDIO_SERVICE) as AudioManager

        createNotificationChannel()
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
            scheduleListening()
        }

        return START_NOT_STICKY
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "VoiceControl AI",
                NotificationManager.IMPORTANCE_LOW
            )

            channel.description = "Голосовое управление музыкой"

            val manager =
                getSystemService(NOTIFICATION_SERVICE) as NotificationManager

            manager.createNotificationChannel(channel)
        }
    }

    private fun buildNotification(): Notification {
        return if (Build.VERSION.SDK_INT >= 26) {
            Notification.Builder(this, CHANNEL_ID)
                .setContentTitle("VoiceControl AI")
                .setContentText("Ожидание голосовой команды")
                .setSmallIcon(android.R.drawable.ic_btn_speak_now)
                .setOngoing(true)
                .build()
        } else {
            @Suppress("DEPRECATION")
            Notification.Builder(this)
                .setContentTitle("VoiceControl AI")
                .setContentText("Ожидание голосовой команды")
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

    private fun createRecognizer() {
        recognizer?.destroy()

        recognizer = SpeechRecognizer.createSpeechRecognizer(this)

        recognizer?.setRecognitionListener(
            object : RecognitionListener {

                override fun onReadyForSpeech(params: Bundle?) {
                    sessionActive = true
                }

                override fun onBeginningOfSpeech() {}

                override fun onRmsChanged(rmsdB: Float) {}

                override fun onBufferReceived(buffer: ByteArray?) {}

                override fun onEndOfSpeech() {
                    sessionActive = false
                }

                override fun onError(error: Int) {
                    sessionActive = false
                    scheduleListening()
                }

                override fun onResults(results: Bundle?) {
                    sessionActive = false

                    val phrases = results?.getStringArrayList(
                        SpeechRecognizer.RESULTS_RECOGNITION
                    )

                    val command = phrases
                        ?.firstOrNull()
                        ?.lowercase(Locale.ROOT)
                        ?.trim()
                        ?: ""

                    if (command.isNotBlank()) {
                        handleCommand(command)
                    }

                    scheduleListening()
                }

                override fun onPartialResults(partialResults: Bundle?) {}

                override fun onEvent(
                    eventType: Int,
                    params: Bundle?
                ) {}
            }
        )
    }

    private fun scheduleListening() {
        if (!listening || restartScheduled) return

        restartScheduled = true

        handler.postDelayed({
            restartScheduled = false

            if (listening && !sessionActive) {
                startListening()
            }
        }, RESTART_DELAY)
    }

    private fun startListening() {
        if (!listening || sessionActive) return

        val intent = Intent(
            RecognizerIntent.ACTION_RECOGNIZE_SPEECH
        ).apply {
            putExtra(
                RecognizerIntent.EXTRA_LANGUAGE_MODEL,
                RecognizerIntent.LANGUAGE_MODEL_FREE_FORM
            )

            putExtra(
                RecognizerIntent.EXTRA_LANGUAGE,
                "ru-RU"
            )

            putExtra(
                RecognizerIntent.EXTRA_MAX_RESULTS,
                1
            )

            putExtra(
                RecognizerIntent.EXTRA_PARTIAL_RESULTS,
                false
            )
        }

        try {
            recognizer?.startListening(intent)
        } catch (e: Exception) {
            sessionActive = false
            scheduleListening()
        }
    }

    private fun handleCommand(raw: String) {
        val command = raw
            .lowercase(Locale.ROOT)
            .replace(Regex("[^\\p{L}\\p{N}\\s]"), " ")
            .replace(Regex("\\s+"), " ")
            .trim()

        val now = System.currentTimeMillis()

        if (now - lastCommandTime < COMMAND_COOLDOWN) {
            return
        }

        if (command == lastCommand) {
            return
        }

        val action = when {
            listOf(
                "останови", "остановить", "стоп",
                "пауза", "поставь на паузу",
                "durdur", "duraklat"
            ).any { command.contains(it) } -> "PAUSE"

            listOf(
                "продолжи", "продолжить",
                "возобнови", "играй",
                "запусти", "воспроизводи",
                "devam", "oynat"
            ).any { command.contains(it) } -> "PLAY"

            listOf("громче", "увеличь громкость").any {
                command.contains(it)
            } -> "VOLUME_UP"

            listOf("тише", "уменьши громкость").any {
                command.contains(it)
            } -> "VOLUME_DOWN"

            listOf("следующий", "дальше").any {
                command.contains(it)
            } -> "NEXT"

            listOf("предыдущий", "назад").any {
                command.contains(it)
            } -> "PREVIOUS"

            else -> null
        }

        if (action == null) return

        lastCommand = command
        lastCommandTime = now

        when (action) {
            "PLAY" -> mediaKey(KeyEvent.KEYCODE_MEDIA_PLAY)

            "PAUSE" -> mediaKey(KeyEvent.KEYCODE_MEDIA_PAUSE)

            "NEXT" -> mediaKey(KeyEvent.KEYCODE_MEDIA_NEXT)

            "PREVIOUS" -> mediaKey(KeyEvent.KEYCODE_MEDIA_PREVIOUS)

            "VOLUME_UP" -> audioManager.adjustStreamVolume(
                AudioManager.STREAM_MUSIC,
                AudioManager.ADJUST_RAISE,
                AudioManager.FLAG_SHOW_UI
            )

            "VOLUME_DOWN" -> audioManager.adjustStreamVolume(
                AudioManager.STREAM_MUSIC,
                AudioManager.ADJUST_LOWER,
                AudioManager.FLAG_SHOW_UI
            )
        }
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
        sessionActive = false
        restartScheduled = false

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
