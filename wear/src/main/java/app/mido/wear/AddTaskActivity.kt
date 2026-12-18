package app.mido.wear

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Intent
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.os.VibrationEffect
import android.os.Vibrator
import android.speech.RecognizerIntent
import android.view.Gravity
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import androidx.activity.ComponentActivity
import androidx.activity.result.contract.ActivityResultContracts
import com.google.android.gms.wearable.PutDataMapRequest
import com.google.android.gms.wearable.Wearable
import java.util.UUID

/**
 * One screen: a big button. Tap it, say the task, and it goes to the phone.
 * The microphone opens by itself when the app starts, so it's one tap from the watch face.
 */
class AddTaskActivity : ComponentActivity() {
    private lateinit var status: TextView
    private lateinit var button: Button

    private val speech = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        val said = if (result.resultCode == Activity.RESULT_OK) {
            result.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.firstOrNull()?.trim()
        } else null
        if (said.isNullOrEmpty()) {
            status.text = "Nothing heard"
            button.isEnabled = true
        } else {
            send(said)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        try {
            build(savedInstanceState)
        } catch (e: Throwable) {
            // Show the problem on the watch instead of crashing, so it can be read off the screen.
            setContentView(TextView(this).apply {
                text = "Mido error:\n${e::class.java.simpleName}: ${e.message}"
                textSize = 11f
                setTextColor(Color.WHITE)
                setBackgroundColor(Color.BLACK)
                gravity = Gravity.CENTER
            })
        }
    }

    private fun build(savedInstanceState: Bundle?) {
        status = TextView(this).apply {
            text = "Add a task"
            textSize = 16f
            setTextColor(Color.WHITE)
            gravity = Gravity.CENTER
            typeface = Typeface.DEFAULT_BOLD
        }
        button = Button(this).apply {
            text = "🎤"
            textSize = 36f
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(Color.parseColor("#2E7DFF"))
            }
            setOnClickListener { listen() }
        }
        val size = (resources.displayMetrics.density * 96).toInt()
        setContentView(
            LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.CENTER
                setBackgroundColor(Color.BLACK)
                addView(button, LinearLayout.LayoutParams(size, size))
                addView(status, LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply { topMargin = 12 })
            },
        )
        if (savedInstanceState == null) listen()
    }

    private fun listen() {
        button.isEnabled = false
        status.text = "Listening…"
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
            .putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            .putExtra(RecognizerIntent.EXTRA_PROMPT, "Task")
        try {
            speech.launch(intent)
        } catch (e: ActivityNotFoundException) {
            status.text = "No voice input on this watch"
            button.isEnabled = true
        } catch (e: Exception) {
            status.text = "Voice error: ${e.message}"
            button.isEnabled = true
        }
    }

    private fun send(text: String) {
        status.text = "Sending…"
        // A data item is kept and delivered when the phone is next in reach, so nothing is lost if it's briefly out of range.
        val request = PutDataMapRequest.create("/mido/task/" + UUID.randomUUID()).apply {
            dataMap.putString("text", text)
            dataMap.putLong("ts", System.currentTimeMillis())
        }.asPutDataRequest().setUrgent()
        Wearable.getDataClient(this).putDataItem(request)
            .addOnSuccessListener {
                status.text = "Sent ✓\n$text"
                buzz()
                status.postDelayed({ finish() }, 1500)
            }
            .addOnFailureListener {
                status.text = "Couldn't send"
                button.isEnabled = true
            }
    }

    private fun buzz() {
        runCatching {
            getSystemService(Vibrator::class.java)?.vibrate(VibrationEffect.createOneShot(80, VibrationEffect.DEFAULT_AMPLITUDE))
        }
    }
}
