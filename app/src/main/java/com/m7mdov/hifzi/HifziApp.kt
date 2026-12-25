package com.m7mdov.hifzi

import android.app.Application
import android.content.Context
import android.util.Log
import com.m7mdov.hifzi.data.Hifz
import com.m7mdov.hifzi.widget.Widgets

class HifziApp : Application() {
    override fun onCreate() {
        super.onCreate()
        // تقرير الأعطال: بيتحفظ ويظهر للمستخدم في أول فتحة بعدها عشان يبعته
        val prev = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { t, e ->
            try {
                getSharedPreferences("crash", Context.MODE_PRIVATE).edit()
                    .putString("last", Log.getStackTraceString(e).take(6000)).commit()
            } catch (_: Throwable) {}
            prev?.uncaughtException(t, e)
        }
        Hifz.onChanged = { Widgets.updateAll(it) }
    }
}
