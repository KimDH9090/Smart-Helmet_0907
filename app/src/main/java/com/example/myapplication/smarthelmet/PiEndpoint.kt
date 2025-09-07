package com.example.myapplication.smarthelmet

import android.content.Context
import android.net.Uri
import androidx.preference.PreferenceManager

/**
 * 라즈베리파이 엔드포인트(호스트/포트)를 단일 원천으로 관리.
 * - 스트림 URL(rtsp/http)에서 호스트/포트를 추출해 저장
 * - /api/command 같은 HTTP 호출용 base/url 생성
 */
object PiEndpoint {
    private const val KEY_HOST = "pi_host"
    private const val KEY_HTTP_PORT = "pi_http_port"

    fun saveFromUrl(context: Context, url: String, fallbackPort: Int = 5000) {
        val u = runCatching { Uri.parse(url) }.getOrNull()
        val host = u?.host?.takeIf { it.isNotBlank() } ?: return
        val port = if ((u?.port ?: -1) > 0) u!!.port else fallbackPort
        saveHostPort(context, host, port)
    }

    fun saveHostPort(context: Context, host: String, port: Int = 5000) {
        PreferenceManager.getDefaultSharedPreferences(context).edit()
            .putString(KEY_HOST, host)
            .putInt(KEY_HTTP_PORT, port)
            .apply()
    }

    fun host(context: Context, defaultHost: String = "10.42.0.1"): String {
        val p = PreferenceManager.getDefaultSharedPreferences(context)
        return p.getString(KEY_HOST, defaultHost) ?: defaultHost
    }

    fun httpPort(context: Context, defaultPort: Int = 5000): Int {
        val p = PreferenceManager.getDefaultSharedPreferences(context)
        return p.getInt(KEY_HTTP_PORT, defaultPort)
    }

    fun httpBase(
        context: Context,
        defaultHost: String = "10.42.0.1",
        defaultPort: Int = 5000
    ): String {
        val h = host(context, defaultHost)
        val p = httpPort(context, defaultPort)
        return "http://$h:$p"
    }

    fun httpUrl(
        context: Context,
        path: String,
        defaultHost: String = "10.42.0.1",
        defaultPort: Int = 5000
    ): String {
        val base = httpBase(context, defaultHost, defaultPort)
        val normalized = if (path.startsWith("/")) path else "/$path"
        return base + normalized
    }

    fun clear(context: Context) {
        PreferenceManager.getDefaultSharedPreferences(context).edit()
            .remove(KEY_HOST)
            .remove(KEY_HTTP_PORT)
            .apply()
    }
}
