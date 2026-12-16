package com.tevish.util

import android.content.Context
import android.util.Log
import com.tevish.ui.CrashActivity
import java.io.File
import java.io.PrintWriter
import java.io.StringWriter

/**
 * Global uncaught exception handler.
 * Prevents silent crashes and directs user to a readable error screen.
 */
object CrashHandler {

    private const val TAG = "CrashHandler"
    private var defaultHandler: Thread.UncaughtExceptionHandler? = null

    fun install(context: Context) {
        if (defaultHandler != null) return
        defaultHandler = Thread.getDefaultUncaughtExceptionHandler()

        Thread.setDefaultUncaughtExceptionHandler { thread, throwable ->
            try {
                Log.e(TAG, "FATAL CRASH on thread ${thread.name}: ${throwable.message}", throwable)

                val sw = StringWriter()
                val pw = PrintWriter(sw)
                throwable.printStackTrace(pw)
                val stackTrace = sw.toString()
                val errorMessage = "${throwable.javaClass.simpleName}: ${throwable.message ?: "No message"}"

                // Save to internal storage
                try {
                    val logFile = File(context.filesDir, "crash_log.txt")
                    logFile.writeText("$errorMessage\n\n$stackTrace")
                } catch (e: Exception) {
                    Log.e(TAG, "Failed to save crash log: ${e.message}")
                }

                // Launch diagnostic screen
                CrashActivity.start(context, errorMessage, stackTrace)
            } catch (e: Exception) {
                Log.e(TAG, "CrashHandler error: ${e.message}", e)
                defaultHandler?.uncaughtException(thread, throwable)
            }
        }
    }
}
