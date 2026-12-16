package com.tevish.ui

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import android.view.Gravity
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity

/**
 * Crash reporting screen that displays uncaught exceptions.
 * Built entirely programmatically with no layout inflation to guarantee
 * it can always render even if resource inflation is broken.
 */
class CrashActivity : AppCompatActivity() {

    companion object {
        const val EXTRA_ERROR_MESSAGE = "extra_error_message"
        const val EXTRA_STACK_TRACE = "extra_stack_trace"

        fun start(context: Context, errorMessage: String, stackTrace: String) {
            val intent = Intent(context, CrashActivity::class.java).apply {
                putExtra(EXTRA_ERROR_MESSAGE, errorMessage)
                putExtra(EXTRA_STACK_TRACE, stackTrace)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
            }
            context.startActivity(intent)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val errorMessage = intent.getStringExtra(EXTRA_ERROR_MESSAGE) ?: "Unknown Error"
        val stackTrace = intent.getStringExtra(EXTRA_STACK_TRACE) ?: ""

        val rootLayout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Color.parseColor("#0F172A"))
            val pad = (20 * resources.displayMetrics.density).toInt()
            setPadding(pad, pad, pad, pad)
        }

        val titleView = TextView(this).apply {
            text = "TEVISH Error Diagnostic"
            textSize = 22f
            setTextColor(Color.parseColor("#EF4444"))
            paint.isFakeBoldText = true
            val bot = (12 * resources.displayMetrics.density).toInt()
            setPadding(0, 0, 0, bot)
        }
        rootLayout.addView(titleView)

        val subtitleView = TextView(this).apply {
            text = "The application encountered an unexpected issue on launch:\n"
            textSize = 14f
            setTextColor(Color.WHITE)
        }
        rootLayout.addView(subtitleView)

        val errorHeaderView = TextView(this).apply {
            text = errorMessage
            textSize = 16f
            setTextColor(Color.parseColor("#FDE047"))
            paint.isFakeBoldText = true
            val bot = (12 * resources.displayMetrics.density).toInt()
            setPadding(0, 0, 0, bot)
        }
        rootLayout.addView(errorHeaderView)

        val scrollView = ScrollView(this).apply {
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                0,
                1f
            )
            setBackgroundColor(Color.parseColor("#1E293B"))
            val pad = (12 * resources.displayMetrics.density).toInt()
            setPadding(pad, pad, pad, pad)
        }

        val traceView = TextView(this).apply {
            text = stackTrace
            textSize = 11f
            setTextColor(Color.parseColor("#E2E8F0"))
            typeface = android.graphics.Typeface.MONOSPACE
            setTextIsSelectable(true)
        }
        scrollView.addView(traceView)
        rootLayout.addView(scrollView)

        val buttonBar = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            val top = (16 * resources.displayMetrics.density).toInt()
            setPadding(0, top, 0, 0)
        }

        val copyButton = Button(this).apply {
            text = "Copy Error"
            setBackgroundColor(Color.parseColor("#334155"))
            setTextColor(Color.WHITE)
            setOnClickListener {
                val cm = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                cm.setPrimaryClip(ClipData.newPlainText("TEVISH Crash", "$errorMessage\n\n$stackTrace"))
                Toast.makeText(this@CrashActivity, "Error copied to clipboard", Toast.LENGTH_SHORT).show()
            }
        }
        buttonBar.addView(copyButton)

        val spacer = android.view.View(this).apply {
            layoutParams = LinearLayout.LayoutParams((16 * resources.displayMetrics.density).toInt(), 1)
        }
        buttonBar.addView(spacer)

        val restartButton = Button(this).apply {
            text = "Restart App"
            setBackgroundColor(Color.parseColor("#2563EB"))
            setTextColor(Color.WHITE)
            setOnClickListener {
                val intent = Intent(this@CrashActivity, MainActivity::class.java).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
                }
                startActivity(intent)
                finish()
            }
        }
        buttonBar.addView(restartButton)

        rootLayout.addView(buttonBar)

        setContentView(rootLayout)
    }
}
