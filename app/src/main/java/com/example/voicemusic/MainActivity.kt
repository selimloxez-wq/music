package com.example.voicemusic

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.core.app.ActivityCompat

class MainActivity : AppCompatActivity() {
    private var running = false
    private lateinit var btn: Button

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val layout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(40, 80, 40, 40)
        }
        val status = TextView(this).apply {
            text = "Нажми «Старт» — команды работают в фоне"
            textSize = 18f
        }
        btn = Button(this).apply {
            text = "Старт"
            setOnClickListener {
                if (running) {
                    stopService(Intent(this@MainActivity, VoiceService::class.java))
                    running = false
                    btn.text = "Старт"
                } else {
                    startService(Intent(this@MainActivity, VoiceService::class.java))
                    running = true
                    btn.text = "Стоп"
                }
            }
        }
        layout.addView(status)
        layout.addView(btn)
        setContentView(layout)

        val perms = mutableListOf(Manifest.permission.RECORD_AUDIO)
        if (Build.VERSION.SDK_INT >= 33) perms.add(Manifest.permission.POST_NOTIFICATIONS)
        if (ActivityCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO)
            != PackageManager.PERMISSION_GRANTED
        ) {
            ActivityCompat.requestPermissions(this, perms.toTypedArray(), 1)
        }
    }
}
