package com.example.myapplication.smarthelmet.accident
import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
/**
 * 자이로 센서 값을 모니터링해서 지정 임계치(threshold)를
 * 초과할 경우 onAccident() 콜백을 호출합니다.
 */
class AccidentDetector(
    context: Context,
    private val threshold: Float = 15f,
    private val onAccident: () -> Unit
) : SensorEventListener {
    private val sensorManager =
        context.getSystemService(Context.SENSOR_SERVICE) as SensorManager
    private val gyro = sensorManager.getDefaultSensor(Sensor.TYPE_GYROSCOPE)
    /** 감지를 시작합니다. */
    fun start() = sensorManager.registerListener(this, gyro, SensorManager.SENSOR_DELAY_NORMAL)
    /** 감지를 중지합니다. */
    fun stop() = sensorManager.unregisterListener(this)
    override fun onSensorChanged(event: SensorEvent) {
        // 세 축 회전 속도의 절댓값 합이 threshold 이상이면 사고 발생
        val magnitude = event.values.map { kotlin.math.abs(it) }.sum()
        if (magnitude > threshold) {
            onAccident()
        }
    }
    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {}
}