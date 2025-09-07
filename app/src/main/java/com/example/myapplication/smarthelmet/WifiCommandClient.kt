package com.example.myapplication.smarthelmet

import android.content.Context
import android.util.Log
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.io.IOException
import java.util.concurrent.TimeUnit

/**
 * 서버의 명령 응답을 담는 데이터 클래스.
 * @param success 통신/처리 성공 여부
 * @param detailMessage 서버가 보낸 상세 메시지(detail) 또는 실패 사유
 */
data class CommandResult(val success: Boolean, val detailMessage: String?)

/**
 * Wi-Fi로 라즈베리파이(Flask)와 통신하는 클라이언트.
 * - 명령 전송: POST /api/command {"command":"UNLOCK"}
 * - 센서 조회: GET  /api/sensor_data  -> {"magnet":"LOCKED"|"UNLOCKED", ...}
 *
 * 호스트/포트는 PiEndpoint에 저장된 값을 사용해 "단일 원천"으로 관리합니다.
 */
class WifiCommandClient(
    private val context: Context,
    client: OkHttpClient? = null
) {

    companion object {
        private const val TAG = "WifiCommandClient"
        private const val JSON_KEY_COMMAND = "command"
        private const val JSON_KEY_MAGNET = "magnet"
        private val JSON_MEDIA = "application/json; charset=utf-8".toMediaType()
    }

    private val http: OkHttpClient = client ?: OkHttpClient.Builder()
        .connectTimeout(5, TimeUnit.SECONDS)
        .readTimeout(5, TimeUnit.SECONDS)
        .writeTimeout(5, TimeUnit.SECONDS)
        .build()

    /** http://<host>:<port>/api/command */
    private fun commandUrl(): String =
        PiEndpoint.httpUrl(context, "/api/command")

    /** http://<host>:<port>/api/sensor_data */
    private fun sensorUrl(): String =
        PiEndpoint.httpUrl(context, "/api/sensor_data")

    /**
     * 라즈베리파이로 명령을 전송하고 결과를 반환.
     * - 명령 문자열은 서버 쪽 관례에 맞게 대문자로 정규화
     * - 응답 JSON에서 "detail" 또는 "message"를 우선 추출
     */
    suspend fun sendCommand(command: String): CommandResult = withContext(Dispatchers.IO) {
        val normalized = command.trim().uppercase()
        try {
            val body = JSONObject().apply { put(JSON_KEY_COMMAND, normalized) }
                .toString()
                .toRequestBody(JSON_MEDIA)

            val req = Request.Builder()
                .url(commandUrl())
                .post(body)
                .build()

            http.newCall(req).execute().use { res ->
                val text = res.body?.string().orEmpty()
                val detail = runCatching {
                    val j = JSONObject(text)
                    // Flask 예시: {"status":"success","command":"UNLOCK","detail":"..."}
                    j.optString("detail")
                        .ifEmpty { j.optString("message") }
                        .ifEmpty { text }
                }.getOrDefault(if (text.isBlank()) null else text)

                return@withContext CommandResult(res.isSuccessful, detail)
            }
        } catch (e: IOException) {
            Log.e(TAG, "Failed to send command '$normalized'", e)
            return@withContext CommandResult(false, e.message)
        } catch (t: Throwable) {
            Log.e(TAG, "Unexpected error on command '$normalized'", t)
            return@withContext CommandResult(false, t.message)
        }
    }

    /**
     * 1초 주기로 /api/sensor_data를 폴링하여 magnet 상태 문자열을 방출.
     * - Flow 취소 시 자동 종료
     * - 실패 시 로그만 남기고 다음 주기에 재시도
     */
    val sensorFlow: Flow<String> = flow {
        while (currentCoroutineContext().isActive) {
            val s = getSensorData()
            if (s != null) emit(s)
            delay(1000)
        }
    }.catch { e ->
        Log.e(TAG, "Error in sensorFlow", e)
    }

    /**
     * /api/sensor_data에서 "magnet" 값을 파싱해 반환(실패 시 null).
     */
    private suspend fun getSensorData(): String? = withContext(Dispatchers.IO) {
        try {
            val req = Request.Builder()
                .url(sensorUrl())
                .get()
                .build()

            http.newCall(req).execute().use { res ->
                if (!res.isSuccessful) {
                    Log.w(TAG, "getSensorData failed code=${res.code}")
                    return@withContext null
                }
                val text = res.body?.string().orEmpty()
                if (text.isBlank()) return@withContext null
                return@withContext runCatching {
                    JSONObject(text).optString(JSON_KEY_MAGNET, "UNKNOWN")
                }.getOrDefault("UNKNOWN")
            }
        } catch (e: IOException) {
            Log.e(TAG, "Failed to get sensor data", e)
            return@withContext null
        } catch (t: Throwable) {
            Log.e(TAG, "Unexpected error in getSensorData", t)
            return@withContext null
        }
    }
}
