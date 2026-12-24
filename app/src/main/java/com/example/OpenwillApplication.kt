package com.example

import android.app.Application
import android.os.Build
import android.os.Process
import android.util.Log
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.system.exitProcess

/**
 * Lightweight Application class that installs a global uncaught exception handler
 * before any Activity, Compose view, Room database, or Firebase SDK runs.
 */
class OpenwillApplication : Application() {

    private val handlingCrash = AtomicBoolean(false)

    override fun onCreate() {
        super.onCreate()
        if (!isCrashReporterProcess()) {
            installCrashHandler()
        }
    }

    private fun isCrashReporterProcess(): Boolean {
        return try {
            val procName = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                getProcessName()
            } else {
                ""
            }
            procName.endsWith(":crash")
        } catch (_: Throwable) {
            false
        }
    }

    private fun installCrashHandler() {
        val defaultHandler = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, throwable ->
            if (!handlingCrash.compareAndSet(false, true)) {
                defaultHandler?.uncaughtException(thread, throwable)
                return@setDefaultUncaughtExceptionHandler
            }
            try {
                Log.e("OpenwillCrash", "Uncaught exception on thread ${thread.name}", throwable)
                CrashReportActivity.show(applicationContext, thread.name, throwable)
                // Give the :crash activity intent a brief moment to dispatch before killing process
                Thread.sleep(250L)
            } catch (_: Throwable) {
                defaultHandler?.uncaughtException(thread, throwable)
                return@setDefaultUncaughtExceptionHandler
            }
            Process.killProcess(Process.myPid())
            exitProcess(10)
        }
    }
}
