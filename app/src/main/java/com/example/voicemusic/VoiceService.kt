
package com.example.voicemusic

import android.app.*
import android.content.Intent
import android.media.AudioManager
import android.os.*
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.view.KeyEvent

class VoiceService : Service() {

    private var recognizer: SpeechRecognizer? = null
    private lateinit var audioManager: AudioManager

    private var listening = false
    private var restarting = false

    private val handler = Handler(Looper.getMainLooper())

    companion object {
        const val CHANNEL_ID = "voice_control_channel"
        const val NOTIFICATION_ID = 101
        const val ACTION_STOP = "STOP_VOICE_SERVICE"
    }

    override fun onCreate() {
        super.onCreate()

        audioManager =
            getSystemService(AUDIO_SERVICE) as AudioManager

        createNotificationChannel()
        createRecognizer()
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= 26) {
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

    private fun createNotification() {
        val notification = Notification.Builder(this, CHANNEL_ID)
            .setContentTitle("VoiceControl AI")
            .setContentText("Слушаю голосовые команды")
            .setSmallIcon(android.R.drawable.ic_btn_speak_now)
            .setOngoing(true)
            .build()

        startForeground(NOTIFICATION_ID, notification)
    }

    private fun createRecognizer() {
        if (!SpeechRecognizer.isRecognitionAvailable(this)) return

        recognizer = SpeechRecognizer.createSpeechRecognizer(this)

        recognizer?.setRecognitionListener(object : RecognitionListener {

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
                    ?.lowercase()
                    ?: ""

                handleCommand(command)
                scheduleRestart()
            }

            override fun onPartialResults(partialResults: Bundle?) {}

            override fun onEvent(eventType: Int, params: Bundle?) {}
        })
    }

    private fun startListening() {
        if (!listening || restarting) return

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
                RecognizerIntent.EXTRA_PARTIAL_RESULTS,
                false
            )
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
            startListening()
        }, 700)
    }

    private fun handleCommand(command: String) {

        when {
            command.contains("стоп") ||
            command.contains("пауза") ||
            command.contains("durdur") ||
            command.contains("dur") -> {
                mediaKey(KeyEvent.KEYCODE_MEDIA_PAUSE)
            }

            command.contains("продолжи") ||
            command.contains("играй") ||
            command.contains("devam") ||
            command.contains("oynat") -> {
                mediaKey(KeyEvent.KEYCODE_MEDIA_PLAY)
            }

            command.contains("следующий") ||
            command.contains("дальше") ||
            command.contains("sonraki") -> {
                mediaKey(KeyEvent.KEYCODE_MEDIA_NEXT)
            }

            command.contains("предыдущий") ||
            command.contains("назад") ||
            command.contains("önceki") -> {
                mediaKey(KeyEvent.KEYCODE_MEDIA_PREVIOUS)
            }

            command.contains("громче") ||
            command.contains("ses aç") -> {
                audioManager.adjustStreamVolume(
                    AudioManager.STREAM_MUSIC,
                    AudioManager.ADJUST_RAISE,
                    AudioManager.FLAG_SHOW_UI
                )
            }

            command.contains("тише") ||
            command.contains("ses kıs") -> {
                audioManager.adjustStreamVolume(
                    AudioManager.STREAM_MUSIC,
                    AudioManager.ADJUST_LOWER,
                    AudioManager.FLAG_SHOW_UI
                )
            }

            command.contains("выключи") ||
            command.contains("kapat") -> {
                stopSelf()
            }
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

    override fun onStartCommand(
        intent: Intent?,
        flags: Int,
        startId: Int
    ): Int {

        if (intent?.action == ACTION_STOP) {
            stopSelf()
            return START_NOT_STICKY
        }

        if (Build.VERSION.SDK_INT >= 34) {
            startForeground(
                NOTIFICATION_ID,
                buildNotification(),
                android.content.pm.ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE
            )
        } else {
            startForeground(
                NOTIFICATION_ID,
                buildNotification()
            )
        }

        listening = true
        startListening()

        return START_STICKY
    }

    private fun buildNotification(): Notification {
        return Notification.Builder(this, CHANNEL_ID)
            .setContentTitle("VoiceControl AI")
            .setContentText("Голосовое управление активно")
            .setSmallIcon(android.R.drawable.ic_btn_speak_now)
            .setOngoing(true)
            .build()
    }

    override fun onDestroy() {
        listening = false
        restarting = false

        handler.removeCallbacksAndMessages(null)

        recognizer?.cancel()
        recognizer?.destroy()
        recognizer = null

        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null
}
