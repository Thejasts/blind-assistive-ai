package com.tevish

import android.app.Application
import android.util.Log

/**
 * TEVISH Application class.
 * Initializes global state and provides application-level context.
 */
class TevishApplication : Application() {

    companion object {
        const val TAG = "TEVISH"

        @Volatile
        lateinit var instance: TevishApplication
            private set
    }

    override fun onCreate() {
        super.onCreate()
        instance = this
        com.tevish.util.CrashHandler.install(this)
        Log.i(TAG, "TEVISH Application initialized with CrashHandler")
    }
}
