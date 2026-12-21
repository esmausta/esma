package com.pencere.app

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.view.View
import android.widget.RemoteViews
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import java.io.File
import java.util.concurrent.TimeUnit

/** Ana ekran widget'ı: arkadaşlardan gelen son fotoğrafı gösterir. */
class PhotoWidget : AppWidgetProvider() {
    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) {
        WidgetUpdater.render(context)
        WidgetWorker.refreshNow(context)
    }

    override fun onEnabled(context: Context) {
        WidgetWorker.schedule(context)
    }
}

object WidgetUpdater {
    private const val FILE = "widget_latest.jpg"
    private const val PREFS = "widget"

    /** Son fotoğrafı diske kaydeder ve widget'ı yeniler. null = temizle (çıkış yapınca). */
    fun save(context: Context, photo: InboxPhoto?) {
        val file = File(context.filesDir, FILE)
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        if (photo == null) {
            file.delete()
            prefs.edit().clear().apply()
        } else if (prefs.getString("id", null) != photo.id) {
            file.writeBytes(photo.bytes)
            prefs.edit()
                .putString("id", photo.id)
                .putString("from", photo.fromName)
                .putLong("at", photo.createdAt?.toDate()?.time ?: System.currentTimeMillis())
                .apply()
        }
        render(context)
    }

    fun render(context: Context) {
        val manager = AppWidgetManager.getInstance(context)
        val ids = manager.getAppWidgetIds(ComponentName(context, PhotoWidget::class.java))
        if (ids.isEmpty()) return

        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val file = File(context.filesDir, FILE)
        val bitmap = (if (file.exists()) BitmapFactory.decodeFile(file.path) else null)?.let {
            // Widget'lara gönderilen resimlerin bellek sınırı var; 480px yeterince net.
            if (it.width > 480) Bitmap.createScaledBitmap(it, 480, 480 * it.height / it.width, true) else it
        }

        val views = RemoteViews(context.packageName, R.layout.widget_photo)
        if (bitmap != null) {
            views.setImageViewBitmap(R.id.widget_image, bitmap)
            views.setViewVisibility(R.id.widget_empty, View.GONE)
            views.setViewVisibility(R.id.widget_caption, View.VISIBLE)
            views.setTextViewText(
                R.id.widget_caption,
                "@${prefs.getString("from", "")} · ${timeAgo(prefs.getLong("at", 0L))}",
            )
        } else {
            views.setImageViewResource(R.id.widget_image, android.R.color.transparent)
            views.setViewVisibility(R.id.widget_empty, View.VISIBLE)
            views.setViewVisibility(R.id.widget_caption, View.GONE)
        }
        val open = PendingIntent.getActivity(
            context, 0, Intent(context, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        views.setOnClickPendingIntent(R.id.widget_root, open)
        manager.updateAppWidget(ids, views)
    }
}

/** Arka planda en son fotoğrafı çekip widget'a koyar (Android en sık 15 dakikada bir izin veriyor). */
class WidgetWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result = try {
        if (Repo.uid == null) {
            WidgetUpdater.save(applicationContext, null)
        } else {
            val latest = Repo.inbox(1).firstOrNull()
            if (latest != null) WidgetUpdater.save(applicationContext, latest)
            else WidgetUpdater.render(applicationContext)
        }
        Result.success()
    } catch (e: Exception) {
        Result.retry()
    }

    companion object {
        private val online = Constraints.Builder()
            .setRequiredNetworkType(NetworkType.CONNECTED)
            .build()

        fun schedule(context: Context) {
            val request = PeriodicWorkRequestBuilder<WidgetWorker>(15, TimeUnit.MINUTES)
                .setConstraints(online)
                .build()
            WorkManager.getInstance(context).enqueueUniquePeriodicWork(
                "widget-refresh", ExistingPeriodicWorkPolicy.KEEP, request,
            )
        }

        fun refreshNow(context: Context) {
            val request = OneTimeWorkRequestBuilder<WidgetWorker>()
                .setConstraints(online)
                .build()
            WorkManager.getInstance(context).enqueueUniqueWork(
                "widget-now", ExistingWorkPolicy.REPLACE, request,
            )
        }
    }
}
