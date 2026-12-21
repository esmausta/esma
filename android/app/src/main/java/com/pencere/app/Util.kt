package com.pencere.app

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.net.Uri
import android.widget.Toast
import androidx.exifinterface.media.ExifInterface
import com.google.firebase.FirebaseNetworkException
import com.google.firebase.auth.FirebaseAuthInvalidCredentialsException
import com.google.firebase.auth.FirebaseAuthInvalidUserException
import com.google.firebase.auth.FirebaseAuthUserCollisionException
import com.google.firebase.auth.FirebaseAuthWeakPasswordException
import java.io.ByteArrayOutputStream

object ImageUtil {
    private const val SIDE = 640

    /** Fotoğrafı okur, doğru döndürür, kare kırpar, 640px'e küçültür ve JPEG yapar (~80-150 KB). */
    fun loadAndCompress(context: Context, uri: Uri): ByteArray {
        val resolver = context.contentResolver
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) error("Fotoğraf okunamadı")

        var sample = 1
        while (minOf(bounds.outWidth, bounds.outHeight) / (sample * 2) >= SIDE) sample *= 2
        val raw = resolver.openInputStream(uri)?.use {
            BitmapFactory.decodeStream(it, null, BitmapFactory.Options().apply { inSampleSize = sample })
        } ?: error("Fotoğraf okunamadı")

        val rotation = runCatching {
            resolver.openInputStream(uri)?.use { ExifInterface(it).rotationDegrees } ?: 0
        }.getOrDefault(0)

        val side = minOf(raw.width, raw.height)
        val scale = minOf(1f, SIDE.toFloat() / side)
        val matrix = Matrix().apply {
            postScale(scale, scale)
            if (rotation != 0) postRotate(rotation.toFloat())
        }
        val square = Bitmap.createBitmap(
            raw, (raw.width - side) / 2, (raw.height - side) / 2, side, side, matrix, true,
        )
        val out = ByteArrayOutputStream()
        square.compress(Bitmap.CompressFormat.JPEG, 78, out)
        return out.toByteArray()
    }

    fun decode(bytes: ByteArray): Bitmap? = BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
}

fun timeAgo(millis: Long?): String {
    if (millis == null || millis <= 0L) return "az önce"
    val minutes = (System.currentTimeMillis() - millis) / 60_000
    return when {
        minutes < 1 -> "az önce"
        minutes < 60 -> "$minutes dk"
        minutes < 1440 -> "${minutes / 60} sa"
        else -> "${minutes / 1440} g"
    }
}

fun toast(context: Context, message: String) {
    Toast.makeText(context, message, Toast.LENGTH_LONG).show()
}

/** Hataları kullanıcıya gösterilecek Türkçe mesaja çevirir. */
fun Throwable.userMessage(): String {
    val chain = generateSequence(this) { it.cause }.toList()
    chain.firstOrNull { it is IllegalArgumentException || it is IllegalStateException }
        ?.message?.let { return it }
    return when (chain.first()) {
        is FirebaseAuthWeakPasswordException -> "Şifre en az 6 karakter olmalı"
        is FirebaseAuthUserCollisionException -> "Bu e-posta zaten kayıtlı"
        is FirebaseAuthInvalidUserException -> "Bu e-postayla bir hesap yok"
        is FirebaseAuthInvalidCredentialsException -> "E-posta veya şifre hatalı"
        is FirebaseNetworkException -> "İnternet bağlantısı yok"
        else -> message ?: "Bir şeyler ters gitti"
    }
}
