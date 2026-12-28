package app.silo.notes.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import app.silo.notes.MainActivity
import app.silo.notes.R

/**
 * Lightweight, strictly offline Home Screen Quick-Capture widget for Silo 2.0.
 * Provides instant one-tap New Note, Quick Checklist, and Search directly from the launcher.
 */
class SiloQuickWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray
    ) {
        for (appWidgetId in appWidgetIds) {
            updateWidget(context, appWidgetManager, appWidgetId)
        }
    }

    companion object {
        fun updateWidget(
            context: Context,
            appWidgetManager: AppWidgetManager,
            appWidgetId: Int
        ) {
            val views = RemoteViews(context.packageName, R.layout.widget_silo_quick)

            views.setOnClickPendingIntent(
                R.id.widget_root,
                launchPendingIntent(context, 100, Intent(context, MainActivity::class.java))
            )
            views.setOnClickPendingIntent(
                R.id.widget_btn_new_note,
                launchPendingIntent(
                    context,
                    101,
                    Intent(context, MainActivity::class.java).apply { action = MainActivity.ACTION_NEW_NOTE }
                )
            )
            views.setOnClickPendingIntent(
                R.id.widget_btn_checklist,
                launchPendingIntent(
                    context,
                    102,
                    Intent(context, MainActivity::class.java).apply { action = MainActivity.ACTION_NEW_CHECKLIST }
                )
            )
            views.setOnClickPendingIntent(
                R.id.widget_btn_search,
                launchPendingIntent(
                    context,
                    103,
                    Intent(context, MainActivity::class.java).apply { action = MainActivity.ACTION_SEARCH }
                )
            )

            appWidgetManager.updateAppWidget(appWidgetId, views)
        }

        private fun launchPendingIntent(context: Context, requestCode: Int, intent: Intent): PendingIntent {
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
            return PendingIntent.getActivity(
                context,
                requestCode,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
        }
    }
}
