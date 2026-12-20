package com.example.focusapp

import android.app.AlertDialog
import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.graphics.Color
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.Switch
import android.widget.TextView
import android.widget.Toast

class MainActivity : BaseActivity() {

    private lateinit var prefs: SharedPreferences
    private val handler = Handler(Looper.getMainLooper())

    private lateinit var ring: CircleTimerView
    private lateinit var startBtn: Button
    private lateinit var stopBtn: Button
    private lateinit var appsBtn: Button
    private lateinit var appsInfo: TextView
    private lateinit var accStatus: TextView
    private lateinit var accBtn: Button
    private lateinit var statsText: TextView
    private lateinit var chart: BarChartView
    private lateinit var chartInfo: TextView
    private lateinit var shortsSwitch: Switch
    private val presetBtns = mutableListOf<Button>()
    private val presets = listOf(15, 25, 45, 60)
    private var selectedMin = 25

    private val ticker = object : Runnable {
        override fun run() {
            refresh()
            handler.postDelayed(this, 1000)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.statusBarColor = BG
        window.navigationBarColor = BG
        prefs = getSharedPreferences("focus", Context.MODE_PRIVATE)
        selectedMin = prefs.getInt("lastMin", 25)

        val scroll = ScrollView(this).apply { setBackgroundColor(BG); isFillViewport = true }
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(px(20), px(48), px(20), px(32))
        }
        scroll.addView(root)

        root.addView(label("Dhyan", 30f, Color.WHITE, true), lp())
        root.addView(label("Padhai par dhyan, baaki sab baad me", 14f, MUTED), lp(2))

        ring = CircleTimerView(this)
        root.addView(ring, LinearLayout.LayoutParams(px(260), px(260)).apply {
            gravity = Gravity.CENTER_HORIZONTAL; topMargin = px(24)
        })

        val row = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        presets.forEach { m ->
            val b = styledButton("$m min", CARD, Color.WHITE) {
                if (!sessionActive()) {
                    selectedMin = m
                    prefs.edit().putInt("lastMin", m).apply()
                    refresh()
                }
            }
            presetBtns.add(b)
            row.addView(b, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply {
                marginStart = px(4); marginEnd = px(4)
            })
        }
        root.addView(row, lp(20))

        startBtn = styledButton("Focus shuru karein", TEAL, DARK_TEXT) { startSession() }
        root.addView(startBtn, lp(16))

        stopBtn = styledButton("Emergency stop", Color.parseColor("#2A1517"), DANGER) { emergencyStop() }
        root.addView(stopBtn, lp(10))

        // Reels / Shorts card
        val shortsCard = card()
        val shortsRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        shortsRow.addView(
            label("Reels / Shorts block", 16f, Color.WHITE, true),
            LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        )
        shortsSwitch = Switch(this).apply {
            isChecked = prefs.getBoolean("blockShorts", true)
            setOnCheckedChangeListener { _, checked ->
                prefs.edit().putBoolean("blockShorts", checked).apply()
            }
        }
        shortsRow.addView(shortsSwitch)
        shortsCard.addView(shortsRow, lp())
        shortsCard.addView(
            label("Session ke dauran Instagram Reels aur YouTube Shorts apne aap band ho jayenge", 13f, MUTED),
            lp(4)
        )
        root.addView(shortsCard, lp(24))

        // Apps card
        val appsCard = card()
        appsInfo = label("", 16f, Color.WHITE, true)
        appsCard.addView(appsInfo, lp())
        appsCard.addView(label("Ye apps session me khulte hi band ho jayenge", 13f, MUTED), lp(4))
        appsBtn = styledButton("Apps chunein", TRACK, Color.WHITE) { pickApps() }
        appsCard.addView(appsBtn, lp(12))
        root.addView(appsCard, lp(12))

        // Permission card
        val accCard = card()
        accStatus = label("", 16f, Color.WHITE, true)
        accCard.addView(accStatus, lp())
        accBtn = styledButton("Permission dein", TRACK, Color.WHITE) {
            startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
        }
        accCard.addView(accBtn, lp(12))
        root.addView(accCard, lp(12))

        // Weekly chart card
        val chartCard = card()
        chartCard.addView(label("Pichhle 7 din (minute)", 13f, MUTED), lp())
        chart = BarChartView(this)
        chartCard.addView(chart, LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, px(170)
        ).apply { topMargin = px(8) })
        chartInfo = label("", 16f, Color.WHITE, true)
        chartCard.addView(chartInfo, lp(8))
        root.addView(chartCard, lp(12))

        // AI planner card
        val aiCard = card()
        aiCard.addView(label("AI Study Planner", 16f, Color.WHITE, true), lp())
        aiCard.addView(label("Exam ke hisaab se study plan aur notes se quiz banwayein", 13f, MUTED), lp(4))
        aiCard.addView(
            styledButton("AI kholein", TEAL, DARK_TEXT) {
                startActivity(Intent(this, PlannerActivity::class.java))
            }, lp(12)
        )
        root.addView(aiCard, lp(12))

        // Totals card
        val statsCard = card()
        statsCard.addView(label("Kul progress", 13f, MUTED), lp())
        statsText = label("", 18f, Color.WHITE, true)
        statsCard.addView(statsText, lp(4))
        root.addView(statsCard, lp(12))

        setContentView(scroll)
    }

    override fun onResume() {
        super.onResume()
        handler.post(ticker)
    }

    override fun onPause() {
        super.onPause()
        handler.removeCallbacks(ticker)
    }

    private fun sessionActive(): Boolean = prefs.getLong("endTime", 0L) > System.currentTimeMillis()

    private fun isServiceOn(): Boolean {
        val enabled = Settings.Secure.getString(
            contentResolver, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES
        ) ?: return false
        return enabled.contains(packageName)
    }

    private fun blockedCount(): Int = (prefs.getStringSet("blocked", emptySet()) ?: emptySet()).size

    private fun refresh() {
        val end = prefs.getLong("endTime", 0L)
        val total = prefs.getLong("totalMs", 1L)
        val left = end - System.currentTimeMillis()
        val active = left > 0

        if (active) {
            val s = left / 1000
            ring.update(left.toFloat() / total, "%02d:%02d".format(s / 60, s % 60), "Focus chalu hai")
        } else {
            if (end > 0) {
                val mins = (total / 60000).toInt()
                prefs.edit()
                    .putLong("endTime", 0L)
                    .putInt("sessions", prefs.getInt("sessions", 0) + 1)
                    .putInt("totalMin", prefs.getInt("totalMin", 0) + mins)
                    .apply()
                Stats.addMinutes(prefs, mins)
                Toast.makeText(this, "Session poora hua! Shabash", Toast.LENGTH_LONG).show()
            }
            ring.update(0f, "%02d:00".format(selectedMin), "Taiyaar")
        }

        toggle(startBtn, !active)
        toggle(stopBtn, active)
        toggle(appsBtn, !active)
        shortsSwitch.isEnabled = !active
        presetBtns.forEachIndexed { i, b ->
            val sel = presets[i] == selectedMin
            b.background = rounded(if (sel) TEAL else CARD)
            b.setTextColor(if (sel) DARK_TEXT else Color.WHITE)
            b.alpha = if (active) 0.5f else 1f
        }

        appsInfo.text = "Blocked apps: ${blockedCount()}"

        val accOn = isServiceOn()
        accStatus.text = if (accOn) "Blocker ON" else "Blocker OFF - permission dein"
        accStatus.setTextColor(if (accOn) TEAL else DANGER)
        accBtn.visibility = if (accOn) View.GONE else View.VISIBLE

        val (vals, labs) = Stats.lastDays(prefs)
        chart.setData(vals, labs)
        chartInfo.text = "Aaj: ${vals.last()} min  \u2022  Streak: ${Stats.streak(prefs)} din"

        statsText.text = "${prefs.getInt("sessions", 0)} sessions  \u2022  ${prefs.getInt("totalMin", 0)} min focus"
    }

    private fun startSession() {
        if (!isServiceOn()) {
            Toast.makeText(this, "Pehle Permission dein (Accessibility ON karein)", Toast.LENGTH_LONG).show()
            return
        }
        val shortsOn = prefs.getBoolean("blockShorts", true)
        if (blockedCount() == 0 && !shortsOn) {
            Toast.makeText(this, "Apps chunein ya Reels/Shorts block ON rakhein", Toast.LENGTH_LONG).show()
            return
        }
        val total = selectedMin * 60_000L
        prefs.edit()
            .putLong("endTime", System.currentTimeMillis() + total)
            .putLong("totalMs", total)
            .apply()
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
