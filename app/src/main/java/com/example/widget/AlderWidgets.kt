package com.example.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Build
import android.widget.RemoteViews
import com.example.MainActivity
import com.example.R

object AlderWidgetContract {
    const val EXTRA_WIDGET_ACTION = "com.example.widget.EXTRA_WIDGET_ACTION"
    const val ACTION_TOGGLE_VOICE = "com.example.widget.ACTION_TOGGLE_VOICE"

    const val TARGET_NEW_CHAT = "new_chat"
    const val TARGET_CHAT_FOCUS = "chat_focus"
    const val TARGET_IMAGE_MODE = "image_mode"
    const val TARGET_VOICE_START = "voice_start"
    const val TARGET_VOICE_STOP = "voice_stop"

    private const val PREFS = "alder_widget_state"
    private const val KEY_VOICE_ACTIVE = "voice_active"

    fun isVoiceActive(context: Context): Boolean =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getBoolean(KEY_VOICE_ACTIVE, false)

    fun setVoiceActive(context: Context, active: Boolean) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit()
            .putBoolean(KEY_VOICE_ACTIVE, active)
            .apply()
        refreshAllVoiceWidgets(context)
    }

    fun refreshAllVoiceWidgets(context: Context) {
        val manager = AppWidgetManager.getInstance(context)
        val ids = manager.getAppWidgetIds(ComponentName(context, AlderVoiceWidgetProvider::class.java))
        ids.forEach { id ->
            AlderVoiceWidgetProvider.updateWidget(context, manager, id)
        }
    }

    fun launchIntent(context: Context, target: String, requestCode: Int): PendingIntent {
        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
            putExtra(EXTRA_WIDGET_ACTION, target)
        }
        return PendingIntent.getActivity(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    fun requestPinChatWidget(context: Context): Boolean =
        requestPinWidget(context, AlderChatWidgetProvider::class.java)

    fun requestPinVoiceWidget(context: Context): Boolean =
        requestPinWidget(context, AlderVoiceWidgetProvider::class.java)

    private fun requestPinWidget(context: Context, providerClass: Class<out AppWidgetProvider>): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return false
        val manager = AppWidgetManager.getInstance(context)
        if (!manager.isRequestPinAppWidgetSupported) return false
        val provider = ComponentName(context, providerClass)
        return manager.requestPinAppWidget(provider, null, null)
    }
}

class AlderChatWidgetProvider : AppWidgetProvider() {
    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray
    ) {
        appWidgetIds.forEach { widgetId ->
            updateWidget(context, appWidgetManager, widgetId)
        }
    }

    companion object {
        fun updateWidget(context: Context, manager: AppWidgetManager, widgetId: Int) {
            val views = RemoteViews(context.packageName, R.layout.widget_alder_chat)
            views.setOnClickPendingIntent(
                R.id.widget_chat_input_bar,
                AlderWidgetContract.launchIntent(context, AlderWidgetContract.TARGET_CHAT_FOCUS, 101)
            )
            views.setOnClickPendingIntent(
                R.id.widget_chat_new_btn,
                AlderWidgetContract.launchIntent(context, AlderWidgetContract.TARGET_NEW_CHAT, 102)
            )
            views.setOnClickPendingIntent(
                R.id.widget_chat_image_btn,
                AlderWidgetContract.launchIntent(context, AlderWidgetContract.TARGET_IMAGE_MODE, 103)
            )
            views.setOnClickPendingIntent(
                R.id.widget_chat_voice_shortcut,
                AlderWidgetContract.launchIntent(context, AlderWidgetContract.TARGET_VOICE_START, 104)
            )
            manager.updateAppWidget(widgetId, views)
        }
    }
}

class AlderVoiceWidgetProvider : AppWidgetProvider() {
    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray
    ) {
        appWidgetIds.forEach { widgetId ->
            updateWidget(context, appWidgetManager, widgetId)
        }
    }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        if (intent.action == AlderWidgetContract.ACTION_TOGGLE_VOICE) {
            val currentlyActive = AlderWidgetContract.isVoiceActive(context)
            val nextActive = !currentlyActive
            AlderWidgetContract.setVoiceActive(context, nextActive)
            val launch = Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
                putExtra(
                    AlderWidgetContract.EXTRA_WIDGET_ACTION,
                    if (nextActive) AlderWidgetContract.TARGET_VOICE_START else AlderWidgetContract.TARGET_VOICE_STOP
                )
            }
            context.startActivity(launch)
        }
    }

    companion object {
        fun updateWidget(context: Context, manager: AppWidgetManager, widgetId: Int) {
            val active = AlderWidgetContract.isVoiceActive(context)
            val views = RemoteViews(context.packageName, R.layout.widget_alder_voice)

            views.setInt(
                R.id.widget_voice_mic_btn,
                "setBackgroundResource",
                if (active) R.drawable.bg_widget_mic_active else R.drawable.bg_widget_mic_idle
            )
            views.setImageViewResource(
                R.id.widget_voice_mic_btn,
                if (active) R.drawable.ic_widget_stop else R.drawable.ic_widget_mic
            )
            views.setTextViewText(
                R.id.widget_voice_status,
                if (active) "O'chirish" else "Gapirish"
            )

            val toggleIntent = Intent(context, AlderVoiceWidgetProvider::class.java).apply {
                action = AlderWidgetContract.ACTION_TOGGLE_VOICE
            }
            val pending = PendingIntent.getBroadcast(
                context,
                201,
                toggleIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            views.setOnClickPendingIntent(R.id.widget_voice_root, pending)
            views.setOnClickPendingIntent(R.id.widget_voice_mic_btn, pending)
            manager.updateAppWidget(widgetId, views)
        }
    }
}
