package com.tv.tvbrowser

import android.app.Application
import android.util.Log
import com.tencent.smtt.export.external.TbsCoreSettings
import com.tencent.smtt.sdk.QbSdk

class App : Application() {
    override fun onCreate() {
        super.onCreate()

        // 允许在多进程中进行初始化
        val map = HashMap<String, Any>()
        map[TbsCoreSettings.TBS_SETTINGS_USE_SPEEDY_CLASSLOADER] = true
        map[TbsCoreSettings.TBS_SETTINGS_USE_DEXLOADER_SERVICE] = true
        QbSdk.initTbsSettings(map)

        // 初始化X5内核
        QbSdk.initX5Environment(this, object : QbSdk.PreInitCallback {
            override fun onCoreInitFinished() {
                // 内核初始化完成
            }

            override fun onViewInitFinished(isX5: Boolean) {
                // x5内核初始化完成回调，为true表示x5内核加载成功，否则表示加载的是系统内核
                Log.d("X5Init", "X5 core load success: $isX5")
            }
        })
    }
}
