package com.example.music

import android.app.Activity
import android.os.Bundle
import android.content.Intent
import android.content.pm.PackageManager
import android.media.AudioManager
import android.media.session.MediaSession
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.view.KeyEvent
import android.view.Gravity
import android.widget.*
import android.graphics.Color
import android.Manifest
import android.os.Handler
import android.os.Looper

class MainActivity : Activity() {

    private lateinit var recognizer: SpeechRecognizer
    private lateinit var audioManager: AudioManager

    private lateinit var status: TextView
    private lateinit var startButton: Button

    private var listening = false
    private var restarting = false

    private val handler = Handler(Looper.getMainLooper())

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        audioManager = getSystemService(AUDIO_SERVICE) as AudioManager

        createInterface()

        if (checkSelfPermission(Manifest.permission.RECORD_AUDIO)
            != PackageManager.PERMISSION_GRANTED) {

            requestPermissions(
                arrayOf(Manifest.permission.RECORD_AUDIO), 100
            )
        } else {
            initializeRecognizer()
        }
    }

    private fun createInterface() {

        val layout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(30, 30, 30, 30)
            setBackgroundColor(Color.rgb(15, 18, 30))
        }

        val title = TextView(this).apply {
            text = "VOICE CONTROL AI"
            textSize = 27f
            setTextColor(Color.CYAN)
            gravity = Gravity.CENTER
        }

        status = TextView(this).apply {
            text = "Голосовое управление выключено"
            textSize = 16f
            setTextColor(Color.WHITE)
            gravity = Gravity.CENTER
            setPadding(0, 40, 0, 40)
        }

        startButton = Button(this).apply {
            text = "АКТИВИРОВАТЬ"
            setOnClickListener {
                if (!listening) {
                    startListening()
                } else {
                    stopListening()
                }
            }
        }

        val commands = TextView(this).apply {
            text = """
                ДОСТУПНЫЕ КОМАНДЫ:

                • Стоп
                • Продолжить
                • Громче
                • Тише
                • Следующий трек
                • Предыдущий трек
                • Выключить
            """.trimIndent()

            textSize = 16f
            setTextColor(Color.LTGRAY)
            setPadding(0, 40, 0, 0)
        }

        layout.addView(title)
        layout.addView(status)
        layout.addView(startButton)
        layout.addView(commands)

        setContentView(layout)
    }

    private fun initializeRecognizer() {

        if (!SpeechRecognizer.isRecognitionAvailable(this)) {
            status.text = "Распознавание речи недоступно"
            return
        }

        recognizer = SpeechRecognizer.createSpeechRecognizer(this)

        recognizer.setRecognitionListener(object : RecognitionListener {

            override fun onReadyForSpeech(params: Bundle?) {
                status.text = "Слушаю..."
            }

            override fun onBeginningOfSpeech() {}

            override fun onRmsChanged(rmsdB: Float) {}

            override fun onBufferReceived(buffer: ByteArray?) {}

            override fun onEndOfSpeech() {
                status.text = "Обработка команды..."
            }

            override fun onError(error: Int) {
                if (listening) restartListening()
            }

            override fun onResults(results: Bundle?) {

                val matches = results?.getStringArrayList(
                    SpeechRecognizer.RESULTS_RECOGNITION
                )

                matches?.firstOrNull()?.let {
                    processCommand(it.lowercase())
                }

                if (listening) restartListening()
            }

            override fun onPartialResults(partialResults: Bundle?) {}

            override fun onEvent(eventType: Int, params: Bundle?) {}
        })
    }

    private fun startListening() {

        if (checkSelfPermission(Manifest.permission.RECORD_AUDIO)
            != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(
                arrayOf(Manifest.permission.RECORD_AUDIO), 100
            )
            return
        }

        if (!::recognizer.isInitialized) {
            initializeRecognizer()
        }

        listening = true
        startButton.text = "ОСТАНОВИТЬ"
        restartListening()
    }

    private fun restartListening() {

        if (!listening || restarting) return

        restarting = true

        handler.postDelayed({

            restarting = false

            if (!listening) return@postDelayed

            try {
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

                recognizer.startListening(intent)

            } catch (e: Exception) {
                status.text = "Ошибка запуска микрофона"
                listening = false
            }

        }, 500)
    }

    private fun processCommand(command: String) {

        status.text = "Команда: $command"

        when {

            command.contains("стоп") ||
            command.contains("останови") ||
            command.contains("dur") -> {
                mediaKey(KeyEvent.KEYCODE_MEDIA_PAUSE)
            }

            command.contains("продолжи") ||
            command.contains("запусти") ||
            command.contains("devam") -> {
                mediaKey(KeyEvent.KEYCODE_MEDIA_PLAY)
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

            command.contains("следующий") ||
            command.contains("sonraki") -> {
                mediaKey(KeyEvent.KEYCODE_MEDIA_NEXT)
            }

            command.contains("предыдущий") ||
            command.contains("önceki") -> {
                mediaKey(KeyEvent.KEYCODE_MEDIA_PREVIOUS)
            }

            command.contains("выключи") ||
            command.contains("kapat") -> {
                stopListening()
            }
        }
    }

    private fun mediaKey(keyCode: Int) {

        val down = KeyEvent(
            KeyEvent.ACTION_DOWN,
            keyCode
        )

        val up = KeyEvent(
            KeyEvent.ACTION_UP,
            keyCode
        )

        audioManager.dispatchMediaKeyEvent(down)
        audioManager.dispatchMediaKeyEvent(up)
    }

    private fun stopListening() {

        listening = false
        restarting = false

        handler.removeCallbacksAndMessages(null)

        if (::recognizer.isInitialized) {
            recognizer.cancel()
        }

        startButton.text = "АКТИВИРОВАТЬ"
        status.text = "Голосовое управление выключено"
    }

    override fun onRequestPermissionsResult(
        requestCode: Int,
        permissions: Array<out String>,
        grantResults: IntArray
    ) {
        super.onRequestPermissionsResult(
            requestCode, permissions, grantResults
        )

        if (requestCode == 100 &&
            grantResults.isNotEmpty() &&
            grantResults[0] == PackageManager.PERMISSION_GRANTED) {

            initializeRecognizer()
            status.text = "Микрофон разрешён"
        }
    }

    override fun onDestroy() {
        listening = false
        handler.removeCallbacksAndMessages(null)

        if (::recognizer.isInitialized) {
            recognizer.destroy()
        }

        super.onDestroy()
    }
}
