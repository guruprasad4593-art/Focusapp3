package com.example.focusapp

import android.app.AlertDialog
import android.content.Context
import android.content.SharedPreferences
import android.graphics.Color
import android.os.Bundle
import android.text.InputType
import android.view.Gravity
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

class PlannerActivity : BaseActivity() {

    private lateinit var prefs: SharedPreferences
    private lateinit var input: EditText
    private lateinit var output: TextView
    private lateinit var keyStatus: TextView
    private lateinit var planBtn: Button
    private lateinit var quizBtn: Button

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.statusBarColor = BG
        window.navigationBarColor = BG
        prefs = getSharedPreferences("focus", Context.MODE_PRIVATE)

        val scroll = ScrollView(this).apply { setBackgroundColor(BG); isFillViewport = true }
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(px(20), px(48), px(20), px(32))
        }
        scroll.addView(root)

        root.addView(label("AI Study Planner", 26f, Color.WHITE, true), lp())
        root.addView(label("Study plan banwayein ya notes se quiz", 14f, MUTED), lp(2))

        val keyCard = card()
        keyStatus = label("", 15f, Color.WHITE, true)
        keyCard.addView(keyStatus, lp())
        keyCard.addView(label("Free key: aistudio.google.com par banayein", 13f, MUTED), lp(4))
        keyCard.addView(
            styledButton("API key / model set karein", TRACK, Color.WHITE) { showKeyDialog() },
            lp(12)
        )
        root.addView(keyCard, lp(20))

        input = EditText(this).apply {
            hint = "Subjects/topics, exam kab hai, roz kitne ghante padh sakte ho...\n(ya quiz ke liye notes paste karein)"
            setHintTextColor(MUTED)
            setTextColor(Color.WHITE)
            background = rounded(CARD, 16)
            setPadding(px(16), px(14), px(16), px(14))
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_MULTI_LINE
            minLines = 6
            gravity = Gravity.TOP or Gravity.START
        }
        root.addView(input, lp(16))

        planBtn = styledButton("Study plan banao", TEAL, DARK_TEXT) {
            val t = input.text.toString().trim()
            if (t.isEmpty()) toast("Pehle apni details likhein") else ask(
                "Tum ek friendly study coach ho. Hinglish (Roman Hindi + English) me jawab do. " +
                    "Student ki details:\n$t\n\n" +
                    "Iske hisaab se practical din-wise study plan banao. Har din ke liye 25-45 minute ke " +
                    "focus blocks, chhote breaks, revision aur ek chhota target likho. Plan short aur " +
                    "follow karne layak rakho."
            )
        }
        root.addView(planBtn, lp(12))

        quizBtn = styledButton("Quiz banao (notes se)", TRACK, Color.WHITE) {
            val t = input.text.toString().trim()
            if (t.isEmpty()) toast("Pehle notes ya topic likhein") else ask(
                "Neeche diye notes/topic par 5 multiple choice questions banao (options A-D). " +
                    "Pehle sab sawaal likho, aur sabse end me 'Answers' heading ke neeche har sawaal ka " +
                    "sahi option aur ek line ki explanation do. Jis language me notes hain usi me likho " +
                    "(Hindi ho to Hinglish chalega).\n\n$t"
            )
        }
        root.addView(quizBtn, lp(10))

        output = TextView(this).apply {
            setTextColor(Color.WHITE)
            textSize = 15f
            setTextIsSelectable(true)
            background = rounded(CARD, 16)
            setPadding(px(16), px(14), px(16), px(14))
            text = "Jawab yahan dikhega."
        }
        root.addView(output, lp(16))

        setContentView(scroll)
        updateKeyStatus()
    }

    private fun toast(s: String) = Toast.makeText(this, s, Toast.LENGTH_LONG).show()

    private fun updateKeyStatus() {
        val has = !(prefs.getString("apiKey", "") ?: "").isBlank()
        keyStatus.text = if (has) "API key set hai" else "API key nahi hai - pehle set karein"
        keyStatus.setTextColor(if (has) TEAL else DANGER)
    }

    private fun showKeyDialog() {
        val box = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(px(20), px(8), px(20), px(0))
        }
        val keyInput = EditText(this).apply {
            hint = "Gemini API key"
            setText(prefs.getString("apiKey", "") ?: "")
        }
        val modelInput = EditText(this).apply {
            hint = "Model naam"
            setText(prefs.getString("model", "gemini-flash-latest") ?: "gemini-flash-latest")
        }
        box.addView(keyInput)
        box.addView(modelInput)
        AlertDialog.Builder(this)
            .setTitle("Gemini settings")
            .setMessage("Model ka naam error de toh AI Studio ki docs se naya naam daalein.")
            .setView(box)
            .setPositiveButton("Save") { _, _ ->
                prefs.edit()
                    .putString("apiKey", keyInput.text.toString().trim())
                    .putString("model", modelInput.text.toString().trim().ifEmpty { "gemini-flash-latest" })
                    .apply()
                updateKeyStatus()
            }
            .setNegativeButton("Cancel", null)
            .show()
    }

    private fun ask(prompt: String) {
        val key = prefs.getString("apiKey", "") ?: ""
        if (key.isBlank()) {
            toast("Pehle API key set karein")
            showKeyDialog()
            return
        }
        val model = prefs.getString("model", "gemini-flash-latest") ?: "gemini-flash-latest"
        output.text = "AI soch raha hai..."
        toggle(planBtn, false)
        toggle(quizBtn, false)
        Thread {
            val result = try {
                requestGemini(key, model, prompt)
            } catch (e: Exception) {
                "Error: ${e.message}\n\nInternet check karein."
            }
            runOnUiThread {
                output.text = result
                toggle(planBtn, true)
                toggle(quizBtn, true)
            }
        }.start()
    }

    private fun requestGemini(key: String, model: String, prompt: String): String {
        val url = URL("https://generativelanguage.googleapis.com/v1beta/models/$model:generateContent")
        val conn = url.openConnection() as HttpURLConnection
        conn.requestMethod = "POST"
        conn.connectTimeout = 20000
        conn.readTimeout = 60000
        conn.setRequestProperty("Content-Type", "application/json")
        conn.setRequestProperty("x-goog-api-key", key)
        conn.doOutput = true

        val body = JSONObject().put(
            "contents",
            JSONArray().put(
                JSONObject().put("parts", JSONArray().put(JSONObject().put("text", prompt)))
            )
        )
        conn.outputStream.use { it.write(body.toString().toByteArray()) }

        val code = conn.responseCode
        val stream = if (code in 200..299) conn.inputStream else conn.errorStream
        val text = stream?.bufferedReader()?.use { it.readText() } ?: ""
        if (code !in 200..299) {
            val msg = try {
                JSONObject(text).getJSONObject("error").getString("message")
            } catch (e: Exception) {
                text.take(200)
            }
            return "Error $code: $msg"
        }
        val parts = JSONObject(text)
            .getJSONArray("candidates").getJSONObject(0)
            .getJSONObject("content").getJSONArray("parts")
        val sb = StringBuilder()
        for (i in 0 until parts.length()) sb.append(parts.getJSONObject(i).optString("text"))
        return sb.toString().replace("**", "").replace("##", "").trim()
    }
}
