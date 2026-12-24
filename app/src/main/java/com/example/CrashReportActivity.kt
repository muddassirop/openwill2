package com.example

import android.app.Activity
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.Bundle
import android.util.TypedValue
import android.view.Gravity
import android.view.ViewGroup
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import java.io.File
import java.io.PrintWriter
import java.io.StringWriter

/**
 * Pure native Android crash screen running in an isolated `:crash` process.
 * Has zero dependency on Compose, custom fonts, Room, or Firebase so it always
 * renders even if the main process fails during startup initialization.
 */
class CrashReportActivity : Activity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val reportText = intent?.getStringExtra(EXTRA_STACKTRACE)
            ?.takeIf { it.isNotBlank() }
            ?: readSavedCrash(this)
            ?: "No stacktrace captured."

        val dp: (Int) -> Int = { value ->
            TypedValue.applyDimension(
                TypedValue.COMPLEX_UNIT_DIP,
                value.toFloat(),
                resources.displayMetrics
            ).toInt()
        }

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Color.parseColor("#0B0C0F"))
            setPadding(dp(20), dp(48), dp(20), dp(28))
        }

        val badge = TextView(this).apply {
            text = "OPENWILL CRASH REPORT"
            setTextColor(Color.parseColor("#FF91AE"))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 11f)
            typeface = Typeface.MONOSPACE
            letterSpacing = 0.14f
        }
        root.addView(badge)

        val title = TextView(this).apply {
            text = "Openwill hit a startup error"
            setTextColor(Color.parseColor("#F6F7FA"))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 22f)
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            setPadding(0, dp(6), 0, dp(6))
        }
        root.addView(title)

        val subtitle = TextView(this).apply {
            text = "Copy the details below so this exact crash can be fixed immediately."
            setTextColor(Color.parseColor("#969EB0"))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 13.5f)
            setPadding(0, 0, 0, dp(14))
        }
        root.addView(subtitle)

        val cardBg = GradientDrawable().apply {
            setColor(Color.parseColor("#10131B"))
            cornerRadius = dp(14).toFloat()
            setStroke(dp(1), Color.parseColor("#262C3B"))
        }

        val scrollView = ScrollView(this).apply {
            background = cardBg
            setPadding(dp(14), dp(14), dp(14), dp(14))
        }

        val traceView = TextView(this).apply {
            text = reportText
            setTextColor(Color.parseColor("#E5E9F2"))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.5f)
            typeface = Typeface.MONOSPACE
            setTextIsSelectable(true)
            setLineSpacing(dp(2).toFloat(), 1.15f)
        }
        scrollView.addView(
            traceView,
            ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            )
        )

        root.addView(
            scrollView,
            LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                0,
                1f
            )
        )

        val buttonRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(0, dp(16), 0, 0)
        }

        val copyBtnBg = GradientDrawable().apply {
            setColor(Color.parseColor("#F6F7FA"))
            cornerRadius = dp(12).toFloat()
        }
        val copyBtn = Button(this).apply {
            text = "Copy Stacktrace"
            isAllCaps = false
            setTextColor(Color.parseColor("#0B0C0F"))
            background = copyBtnBg
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f)
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            minimumHeight = dp(48)
            setOnClickListener {
                runCatching {
                    val cm = getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                    cm?.setPrimaryClip(ClipData.newPlainText("Openwill Crash Report", reportText))
                    Toast.makeText(this@CrashReportActivity, "Stacktrace copied", Toast.LENGTH_SHORT).show()
                }.onFailure {
                    Toast.makeText(this@CrashReportActivity, "Select text above to copy", Toast.LENGTH_SHORT).show()
                }
            }
        }

        val restartBtnBg = GradientDrawable().apply {
            setColor(Color.parseColor("#181C27"))
            cornerRadius = dp(12).toFloat()
            setStroke(dp(1), Color.parseColor("#2F374A"))
        }
        val restartBtn = Button(this).apply {
            text = "Restart"
            isAllCaps = false
            setTextColor(Color.parseColor("#F6F7FA"))
            background = restartBtnBg
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f)
            minimumHeight = dp(48)
            setOnClickListener {
                val launch = Intent(this@CrashReportActivity, MainActivity::class.java).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
                }
                startActivity(launch)
                finish()
            }
        }

        buttonRow.addView(
            copyBtn,
            LinearLayout.LayoutParams(0, dp(48), 1f).apply {
                marginEnd = dp(8)
            }
        )
        buttonRow.addView(
            restartBtn,
            LinearLayout.LayoutParams(0, dp(48), 0.7f).apply {
                marginStart = dp(8)
            }
        )

        root.addView(
            buttonRow,
            LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            )
        )

        setContentView(root)
    }

    companion object {
        const val EXTRA_STACKTRACE = "extra_crash_stacktrace"
        private const val CRASH_FILE_NAME = "last_crash.txt"

        fun formatReport(context: Context?, threadName: String, throwable: Throwable): String {
            val sw = StringWriter()
            PrintWriter(sw).use { pw -> throwable.printStackTrace(pw) }
            val appVersion = try {
                "${BuildConfig.VERSION_NAME} (code ${BuildConfig.VERSION_CODE})"
            } catch (_: Throwable) {
                "unknown"
            }
            val pkg = context?.packageName ?: "unknown"
            return buildString {
                appendLine("App: Openwill $appVersion")
                appendLine("Package: $pkg")
                appendLine("Device: ${Build.MANUFACTURER} ${Build.MODEL}")
                appendLine("Android: ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})")
                appendLine("Thread: $threadName")
                appendLine("Error: ${throwable.javaClass.name}: ${throwable.message.orEmpty()}")
                appendLine()
                append(sw.toString())
            }
        }

        fun saveCrash(context: Context, report: String) {
            runCatching {
                File(context.filesDir, CRASH_FILE_NAME).writeText(report)
            }
        }

        private fun readSavedCrash(context: Context): String? =
            runCatching {
                val f = File(context.filesDir, CRASH_FILE_NAME)
                if (f.exists()) f.readText() else null
            }.getOrNull()

        fun show(context: Context, threadName: String, throwable: Throwable) {
            val report = formatReport(context, threadName, throwable)
            saveCrash(context, report)
            runCatching {
                val intent = Intent(context, CrashReportActivity::class.java).apply {
                    putExtra(EXTRA_STACKTRACE, report.take(24_000))
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
                }
                context.startActivity(intent)
            }
        }
    }
}
