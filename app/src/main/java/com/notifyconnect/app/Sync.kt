package com.notifyconnect.app

import android.content.Context
import android.os.Build
import android.util.Base64
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest
import java.security.SecureRandom
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicInteger
import javax.crypto.Cipher
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.SecretKeySpec

/**
 * Small settings store: pairing keys, device name and the on/off switch.
 */
object Prefs {

    const val DASHBOARD_URL = "https://abhishekjakhar301.github.io/notify-connect-android/"

    private const val FILE = "notify_connect"
    private const val ALPHABET =
        "abcdefghijklmnopqrstuvwxyzABCDEFGHIJKLMNOPQRSTUVWXYZ0123456789"

    private fun store(ctx: Context) =
        ctx.applicationContext.getSharedPreferences(FILE, Context.MODE_PRIVATE)

    private fun randomText(length: Int): String {
        val random = SecureRandom()
        val sb = StringBuilder()
        for (i in 0 until length) {
            sb.append(ALPHABET[random.nextInt(ALPHABET.length)])
        }
        return sb.toString()
    }

    fun topic(ctx: Context): String {
        val saved = store(ctx).getString("topic", null)
        if (saved != null) return saved
        val created = "nc" + randomText(22)
        store(ctx).edit().putString("topic", created).apply()
        return created
    }

    fun secret(ctx: Context): String {
        val saved = store(ctx).getString("secret", null)
        if (saved != null) return saved
        val created = randomText(32)
        store(ctx).edit().putString("secret", created).apply()
        return created
    }

    fun device(ctx: Context): String {
        val saved = store(ctx).getString("device", null)
        if (saved != null && saved.isNotBlank()) return saved
        val model = Build.MODEL
        return if (model == null || model.isBlank()) "Android" else model
    }

    fun setDevice(ctx: Context, name: String) {
        store(ctx).edit().putString("device", name.trim().take(30)).apply()
    }

    fun enabled(ctx: Context): Boolean = store(ctx).getBoolean("enabled", true)

    fun setEnabled(ctx: Context, value: Boolean) {
        store(ctx).edit().putBoolean("enabled", value).apply()
    }

    /** Text that other phones paste to join the same group. */
    fun pairingCode(ctx: Context): String = "NC1:" + topic(ctx) + ":" + secret(ctx)

    /** Link that opens the laptop dashboard already paired. */
    fun dashboardLink(ctx: Context): String = DASHBOARD_URL + "#" + pairingCode(ctx)

    /** Accepts a pairing code or a full dashboard link. Returns true when valid. */
    fun applyPairing(ctx: Context, text: String): Boolean {
        val match = Regex("NC1:([A-Za-z0-9]{8,64}):([A-Za-z0-9]{16,128})").find(text)
            ?: return false
        store(ctx).edit()
            .putString("topic", match.groupValues[1])
            .putString("secret", match.groupValues[2])
            .apply()
        return true
    }
}

/**
 * Encrypts every notification on the phone and posts it to the free ntfy.sh
 * relay. The relay only ever sees scrambled text.
 */
object Sync {

    private const val SERVER = "https://ntfy.sh/"

    private val executor = Executors.newSingleThreadExecutor()
    private val waiting = AtomicInteger(0)

    @Volatile
    var lastStatus: String = "Nothing sent yet"

    @Volatile
    var sentCount: Int = 0

    fun send(ctx: Context, app: String, pkg: String, title: String, text: String) {
        if (waiting.get() >= 100) return
        val appCtx = ctx.applicationContext
        waiting.incrementAndGet()
        executor.execute {
            try {
                val body = buildBody(appCtx, app, pkg, title, text)
                deliver(Prefs.topic(appCtx), body)
                Thread.sleep(250)
            } catch (e: Exception) {
                lastStatus = "Failed: " + e.javaClass.simpleName
            } finally {
                waiting.decrementAndGet()
            }
        }
    }

    fun sendTest(ctx: Context) {
        send(
            ctx,
            "Notify Connect",
            ctx.packageName,
            "Test message",
            "Hello from " + Prefs.device(ctx) + " at " + now()
        )
    }

    private fun now(): String = SimpleDateFormat("HH:mm:ss", Locale.getDefault()).format(Date())

    private fun makeJson(
        ctx: Context,
        app: String,
        pkg: String,
        title: String,
        text: String,
        limit: Int
    ): String {
        val obj = JSONObject()
        obj.put("d", Prefs.device(ctx))
        obj.put("a", app.take(60))
        obj.put("p", pkg)
        obj.put("t", title.take(120))
        obj.put("x", text.take(limit))
        obj.put("ts", System.currentTimeMillis())
        return obj.toString()
    }

    /** Builds the encrypted message and keeps it under the 4 KB relay limit. */
    private fun buildBody(
        ctx: Context,
        app: String,
        pkg: String,
        title: String,
        text: String
    ): String {
        val secret = Prefs.secret(ctx)
        var limit = 700
        var body = ""
        for (i in 0 until 5) {
            body = encrypt(secret, makeJson(ctx, app, pkg, title, text, limit))
            if (body.length <= 3900) break
            limit /= 2
        }
        return body
    }

    private fun encrypt(secret: String, plain: String): String {
        val key = MessageDigest.getInstance("SHA-256").digest(secret.toByteArray(Charsets.UTF_8))
        val iv = ByteArray(12)
        SecureRandom().nextBytes(iv)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, SecretKeySpec(key, "AES"), GCMParameterSpec(128, iv))
        val encrypted = cipher.doFinal(plain.toByteArray(Charsets.UTF_8))
        return Base64.encodeToString(iv + encrypted, Base64.NO_WRAP)
    }

    private fun deliver(topic: String, body: String) {
        val waits = longArrayOf(0L, 2000L, 5000L, 15000L)
        var error = "unknown error"
        for (wait in waits) {
            if (wait > 0L) Thread.sleep(wait)
            try {
                val code = post(topic, body)
                if (code in 200..299) {
                    sentCount++
                    lastStatus = "Last sent " + now() + " OK"
                    return
                }
                error = "server replied $code"
                if (code in 400..499 && code != 429) break
            } catch (e: Exception) {
                error = e.javaClass.simpleName
            }
        }
        lastStatus = "Failed at " + now() + ": " + error
    }

    private fun post(topic: String, body: String): Int {
        val conn = URL(SERVER + topic).openConnection() as HttpURLConnection
        try {
            conn.requestMethod = "POST"
            conn.connectTimeout = 10000
            conn.readTimeout = 10000
            conn.doOutput = true
            conn.setRequestProperty("Content-Type", "text/plain; charset=utf-8")
            conn.outputStream.use { it.write(body.toByteArray(Charsets.UTF_8)) }
            val code = conn.responseCode
            val stream = if (code in 200..299) conn.inputStream else conn.errorStream
            stream?.close()
            return code
        } finally {
            conn.disconnect()
        }
    }
}