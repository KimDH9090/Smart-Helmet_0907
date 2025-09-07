package com.example.myapplication.smarthelmet

import android.util.Log
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.io.IOException

/**
 * [추가] 서버의 응답을 담을 데이터 클래스.
 * @param success 통신 성공 여부.
 * @param detailMessage 서버가 보낸 상세 메시지 (예: "잠금이 해제되었습니다").
 */
data class CommandResult(val success: Boolean, val detailMessage: String?)

/**
 * Wi-Fi를 통해 라즈베리파이와 통신하는 클라이언트 클래스.
 * 명령어 전송 및 센서 데이터 수신을 담당합니다.
 *
 * @param piIpAddress 라즈베리파이의 IP 주소.
 */
class WifiCommandClient(
    private val piIpAddress: String = "192.168.4.1" // Pi가 AP 모드일 때의 기본 IP 주소
) {

    companion object {
        private const val TAG = "WifiCommandClient"
        private const val COMMAND_URL_TEMPLATE = "http://%s:5000/api/command"
        private const val SENSOR_DATA_URL_TEMPLATE = "http://%s:5000/api/sensor_data"
        private const val JSON_KEY_COMMAND = "command"
        private const val JSON_KEY_MAGNET = "magnet"
    }

    private val client = OkHttpClient()
    private val jsonMediaType = "application/json; charset=utf-8".toMediaType()

    /**
     * [수정] 라즈베리파이로 명령을 전송하고, 성공 여부와 상세 메시지를 포함한 CommandResult를 반환합니다.
     * @param command 전송할 명령어 문자열.
     * @return 서버의 응답을 담은 CommandResult 객체.
     */
    suspend fun sendCommand(command: String): CommandResult = withContext(Dispatchers.IO) {
        try {
            val jsonObject = JSONObject().apply {
                put(JSON_KEY_COMMAND, command)
            }
            val requestBody = jsonObject.toString().toRequestBody(jsonMediaType)
            val request = Request.Builder()
                .url(String.format(COMMAND_URL_TEMPLATE, piIpAddress))
                .post(requestBody)
                .build()

            client.newCall(request).execute().use { response ->
                val responseBody = response.body?.string()
                // 서버가 보낸 JSON에서 "detail" 메시지를 파싱합니다.
                val detail = responseBody?.let { JSONObject(it).optString("detail") }
                return@withContext CommandResult(response.isSuccessful, detail)
            }
        } catch (e: IOException) {
            Log.e(TAG, "Failed to send command '$command'", e)
            return@withContext CommandResult(false, e.message)
        }
    }

    /**
     * 센서 데이터를 1초마다 주기적으로 폴링(polling)하는 Flow를 생성합니다.
     */
    val sensorFlow: Flow<String> = flow {
        while (true) {
            val sensorData = getSensorData()
            if (sensorData != null) {
                emit(sensorData)
            }
            kotlinx.coroutines.delay(1000) // 1초마다 센서 데이터 요청
        }
    }.catch { e ->
        Log.e(TAG, "Error in sensorFlow", e)
    }

    /**
     * 라즈베리파이로부터 센서 데이터를 가져옵니다.
     */
    private suspend fun getSensorData(): String? = withContext(Dispatchers.IO) {
        try {
            val request = Request.Builder()
                .url(String.format(SENSOR_DATA_URL_TEMPLATE, piIpAddress))
                .get()
                .build()

            client.newCall(request).execute().use { response ->
                if (response.isSuccessful) {
                    val jsonResponse = response.body?.string()
                    return@withContext jsonResponse?.let {
                        JSONObject(it).optString(JSON_KEY_MAGNET, "UNKNOWN")
                    }
                }
                Log.w(TAG, "getSensorData failed with code: ${response.code}")
                return@withContext null
            }
        } catch (e: IOException) {
            Log.e(TAG, "Failed to get sensor data", e)
            return@withContext null
        }
    }
}

