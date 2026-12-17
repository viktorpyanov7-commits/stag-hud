package com.stag.fueloverlay

import android.Manifest
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import android.text.InputType
import android.widget.*
import androidx.appcompat.app.AppCompatActivity
import androidx.core.app.ActivityCompat

class MainActivity : AppCompatActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val prefs = getSharedPreferences("stag_prefs", Context.MODE_PRIVATE)
        val scroll = ScrollView(this).apply { setBackgroundColor(Color.parseColor("#121212")) }
        val layout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(48, 48, 48, 48)
        }

        fun addButton(text: String, bgHex: String, onClick: () -> Unit) {
            layout.addView(Button(this).apply {
                this.text = text
                setBackgroundColor(Color.parseColor(bgHex))
                setTextColor(Color.WHITE)
                setOnClickListener { onClick() }
                layoutParams = LinearLayout.LayoutParams(-1, -2).apply { setMargins(0, 0, 0, 24) }
            })
        }

        fun addInput(label: String, defaultVal: Float): EditText {
            layout.addView(TextView(this).apply { text = label; setTextColor(Color.LTGRAY) })
            return EditText(this).apply {
                inputType = InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_FLAG_DECIMAL
                setText(defaultVal.toString())
                setTextColor(Color.WHITE)
                layout.addView(this)
            }
        }

        addButton("1. Дозвіл поверх вікон", "#263238") {
            if (!Settings.canDrawOverlays(this)) {
                startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:$packageName")))
            } else Toast.makeText(this, "Вже увімкнено", Toast.LENGTH_SHORT).show()
        }
        addButton("2. Дозвіл читання екрана", "#263238") {
            startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
        }
        addButton("3. Дозвіл GPS", "#263238") {
            ActivityCompat.requestPermissions(this, arrayOf(Manifest.permission.ACCESS_FINE_LOCATION), 101)
        }

        val etGas = addInput("Газові форсунки Valtek (см³/хв):", prefs.getFloat("gas_flow", 245.0f))
        val etPetrol = addInput("Бензинові форсунки (см³/хв):", prefs.getFloat("petrol_flow", 190.0f))
        val etCorr = addInput("Коефіцієнт корекції:", prefs.getFloat("correction", 1.0f))

        addButton("ЗБЕРЕГТИ НАЛАШТУВАННЯ", "#2E7D32") {
            prefs.edit()
                .putFloat("gas_flow", etGas.text.toString().toFloatOrNull() ?: 245.0f)
                .putFloat("petrol_flow", etPetrol.text.toString().toFloatOrNull() ?: 190.0f)
                .putFloat("correction", etCorr.text.toString().toFloatOrNull() ?: 1.0f)
                .apply()
            Toast.makeText(this, "Збережено!", Toast.LENGTH_SHORT).show()
        }
        scroll.addView(layout)
        setContentView(scroll)
    }
}
