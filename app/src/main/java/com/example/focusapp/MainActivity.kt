package com.example.focusapp

import android.app.Activity
import android.app.AlertDialog
import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.text.InputType
import android.view.Gravity
import android.view.ViewGroup
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast

class MainActivity : Activity() {

    private lateinit var prefs: SharedPreferences
    private val handler = Handler(Looper.getMainLooper())
    private lateinit var timerText: TextView
    private lateinit var infoText: TextView
    private lateinit var minutesInput: EditText
    private lateinit var startBtn: Button
    private lateinit var stopBtn: Button
    private lateinit var appsBtn: Button

    private val ticker = object : Runnable {
        override fun run() {
            refresh()
            handler.postDelayed(this, 1000)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        prefs = getSharedPreferences("focus", Context.MODE_PRIVATE)

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            setPadding(48, 96, 48, 48)
        }
        val wide = ViewGroup.LayoutParams.MATCH_PARENT
        val wrap = ViewGroup.LayoutParams.WRAP_CONTENT

        timerText = TextView(this).apply { textSize = 64f; gravity = Gravity.CENTER }
        root.addView(timerText, LinearLayout.LayoutParams(wide, wrap))

        minutesInput = EditText(this).apply {
            inputType = InputType.TYPE_CLASS_NUMBER
            setText("25")
            hint = "Kitne minute?"
            gravity = Gravity.CENTER
        }
        root.addView(minutesInput, LinearLayout.LayoutParams(wide, wrap))

        appsBtn = Button(this).apply { setOnClickListener { pickApps() } }
        root.addView(appsBtn, LinearLayout.LayoutParams(wide, wrap))

        startBtn = Button(this).apply { text = "Focus Start"; setOnClickListener { startSession() } }
        root.addView(startBtn, LinearLayout.LayoutParams(wide, wrap))

        stopBtn = Button(this).apply { text = "Emergency Stop"; setOnClickListener { emergencyStop() } }
        root.addView(stopBtn, LinearLayout.LayoutParams(wide, wrap))

        val accBtn = Button(this).apply {
            text = "Accessibility Settings kholein"
            setOnClickListener { startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)) }
        }
        root.addView(accBtn, LinearLayout.LayoutParams(wide, wrap))

        infoText = TextView(this).apply { textSize = 16f; gravity = Gravity.CENTER; setPadding(0, 32, 0, 0) }
        root.addView(infoText, LinearLayout.LayoutParams(wide, wrap))

        setContentView(root)
    }

    override fun onResume() {
        super.onResume()
        handler.post(ticker)
    }

    override fun onPause() {
        super.onPause()
        handler.removeCallbacks(ticker)
    }

    private fun isServiceOn(): Boolean {
        val enabled = Settings.Secure.getString(
            contentResolver, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES
        ) ?: return false
        return enabled.contains(packageName)
    }

    private fun refresh() {
        val end = prefs.getLong("endTime", 0L)
        val left = end - System.currentTimeMillis()
        val blockedCount = (prefs.getStringSet("blocked", emptySet()) ?: emptySet()).size
        if (left > 0) {
            val s = left / 1000
            timerText.text = "%02d:%02d".format(s / 60, s % 60)
            startBtn.isEnabled = false
            stopBtn.isEnabled = true
            appsBtn.isEnabled = false
        } else {
            if (end > 0) {
                prefs.edit().putLong("endTime", 0L)
                    .putInt("sessions", prefs.getInt("sessions", 0) + 1).apply()
            }
            timerText.text = "00:00"
            startBtn.isEnabled = true
            stopBtn.isEnabled = false
            appsBtn.isEnabled = true
        }
        appsBtn.text = "Block karne wale apps chunein ($blockedCount)"
        infoText.text = "Total sessions: ${prefs.getInt("sessions", 0)}\n" +
            "Accessibility: " + if (isServiceOn()) "ON" else "OFF (pehle ON karein)"
    }

    private fun startSession() {
        val min = minutesInput.text.toString().toIntOrNull() ?: 25
        if (min < 1) return
        if (!isServiceOn()) {
            Toast.makeText(this, "Pehle Accessibility me Focus App ON karein", Toast.LENGTH_LONG).show()
            return
        }
        prefs.edit().putLong("endTime", System.currentTimeMillis() + min * 60_000L).apply()
        refresh()
    }

    private fun emergencyStop() {
        val input = EditText(this).apply { hint = "UNLOCK likhein" }
        AlertDialog.Builder(this)
            .setTitle("Emergency Stop")
            .setMessage("Sach me session rokna hai? Neeche UNLOCK likhein.")
            .setView(input)
            .setPositiveButton("Stop") { _, _ ->
                if (input.text.toString() == "UNLOCK") {
                    prefs.edit().putLong("endTime", 0L).apply()
                    refresh()
                }
            }
            .setNegativeButton("Cancel", null)
            .show()
    }

    private fun pickApps() {
        val pm = packageManager
        val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        val apps = pm.queryIntentActivities(intent, 0)
            .map { it.activityInfo.packageName to it.loadLabel(pm).toString() }
            .filter { it.first != packageName }
            .distinctBy { it.first }
            .sortedBy { it.second.lowercase() }
        val selected = (prefs.getStringSet("blocked", emptySet()) ?: emptySet()).toMutableSet()
        val checked = BooleanArray(apps.size) { apps[it].first in selected }
        AlertDialog.Builder(this)
            .setTitle("Kaun se apps block karne hain?")
            .setMultiChoiceItems(apps.map { it.second }.toTypedArray(), checked) { _, i, isChecked ->
                if (isChecked) selected.add(apps[i].first) else selected.remove(apps[i].first)
            }
            .setPositiveButton("Save") { _, _ ->
                prefs.edit().putStringSet("blocked", selected).apply()
                refresh()
            }
            .setNegativeButton("Cancel", null)
            .show()
    }
}
