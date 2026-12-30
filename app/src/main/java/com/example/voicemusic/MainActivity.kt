
package com.example.voicemusic

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.graphics.Color
import android.view.Gravity
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView

class MainActivity : Activity() {

    private lateinit var status: TextView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        createInterface()
    }

    private fun createInterface() {

        val layout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(35, 35, 35, 35)
            setBackgroundColor(Color.rgb(15, 18, 30))
        }

        val title = TextView(this).apply {
            text = "VOICE CONTROL AI"
            textSize = 27f
            gravity = Gravity.CENTER
            setTextColor(Color.CYAN)
        }

        status = TextView(this).apply {
            text = "Голосовое управление выключено"
            textSize = 16f
            gravity = Gravity.CENTER
            setTextColor(Color.WHITE)
            setPadding(0, 35, 0, 35)
        }

        val start = Button(this).apply {
            text = "АКТИВИРОВАТЬ"
            setOnClickListener {
                checkPermissionAndStart()
            }
        }

        val stop = Button(this).apply {
            text = "ОСТАНОВИТЬ"
            setOnClickListener {
                stopVoiceService()
            }
        }

        val commands = TextView(this).apply {
            text = """
                ГОЛОСОВЫЕ КОМАНДЫ

                Стоп
                Продолжить
                Громче
                Тише
                Следующий трек
                Предыдущий трек

                Dur
                Devam
                Ses aç
                Ses kıs
                Sonraki
                Önceki
            """.trimIndent()

            textSize = 16f
            setTextColor(Color.LTGRAY)
            setPadding(0, 30, 0, 0)
        }

        layout.addView(title)
        layout.addView(status)
        layout.addView(start)
        layout.addView(stop)
        layout.addView(commands)

        setContentView(layout)
    }

    private fun checkPermissionAndStart() {

        if (Build.VERSION.SDK_INT >= 23 &&
            checkSelfPermission(Manifest.permission.RECORD_AUDIO)
            != PackageManager.PERMISSION_GRANTED
        ) {
            requestPermissions(
                arrayOf(Manifest.permission.RECORD_AUDIO),
                100
            )
            return
        }

        startVoiceService()
    }

    private fun startVoiceService() {

        try {
            val intent = Intent(this, VoiceService::class.java)

            if (Build.VERSION.SDK_INT >= 26) {
                startForegroundService(intent)
            } else {
                startService(intent)
            }

            status.text = "Голосовое управление активно"

        } catch (e: Exception) {
            status.text = "Ошибка запуска: ${e.message}"
        }
    }

    private fun stopVoiceService() {

        stopService(
            Intent(this, VoiceService::class.java)
        )

        status.text = "Голосовое управление выключено"
    }

    override fun onRequestPermissionsResult(
        requestCode: Int,
        permissions: Array<out String>,
        grantResults: IntArray
    ) {
        super.onRequestPermissionsResult(
            requestCode,
            permissions,
            grantResults
        )

        if (requestCode == 100 &&
            grantResults.isNotEmpty() &&
            grantResults[0] == PackageManager.PERMISSION_GRANTED
        ) {
            startVoiceService()
        } else {
            status.text = "Необходимо разрешение микрофона"
        }
    }
}
