package com.example.bcsr_guardian

import android.content.Context
import android.content.Intent
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.nfc.NfcAdapter
import android.os.Bundle
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import com.example.bcsr_guardian.databinding.ActivityMainBinding
import kotlin.math.abs

class MainActivity : AppCompatActivity(), SensorEventListener {

    private lateinit var binding: ActivityMainBinding
    private lateinit var sensorManager: SensorManager
    private var accelerometer: Sensor? = null
    
    // 状態管理フラグ
    private var isGuardianMode = false
    
    // 終了判定用パラメータ
    private var lastSpeed = 0.0 // GPS実装まではダミー
    private var isVertical = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)

        // センサー初期化
        sensorManager = getSystemService(Context.SENSOR_SERVICE) as SensorManager
        accelerometer = sensorManager.getDefaultSensor(Sensor.TYPE_GRAVITY) // 重力センサーを使用

        // 起動時にNFCインテントがあれば処理
        handleIntent(intent)
    }

    // --- 1. NFC検知ロジック ---
    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleIntent(intent)
    }

    private fun handleIntent(intent: Intent?) {
        if (intent?.action == NfcAdapter.ACTION_NDEF_DISCOVERED) {
            startGuardianMode()
        }
    }

    // --- 2. モード切替ロジック ---
    
    // 走行開始：画面を消し、タッチを無効化し、センサー監視開始
    private fun startGuardianMode() {
        if (isGuardianMode) return
        isGuardianMode = true

        // UI: 黒画面を被せる
        binding.viewBlackout.visibility = View.VISIBLE
        binding.textStatus.text = "RIDE FINISHED\nGood Job!" // 裏で書き換えておく

        // システムUI（ナビゲーションバー等）を隠す "Immersive Mode"
        window.decorView.systemUiVisibility = (View.SYSTEM_UI_FLAG_FULLSCREEN
                or View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
                or View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY)
        
        // 画面を常時ONにする（重要：これがないとCPUが眠ってカメラが止まる）
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)

        // センサー登録
        accelerometer?.also { sensor ->
            sensorManager.registerListener(this, sensor, SensorManager.SENSOR_DELAY_NORMAL)
        }

        Toast.makeText(this, "Guardian Mode: ON", Toast.LENGTH_SHORT).show()
        // ここでカメラ起動処理やGPS計測を開始する
    }

    // 走行終了：画面を戻す
    private fun stopGuardianMode() {
        if (!isGuardianMode) return
        isGuardianMode = false

        // UI復帰
        binding.viewBlackout.visibility = View.GONE
        window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        
        // システムUIを戻す
        window.decorView.systemUiVisibility = View.SYSTEM_UI_FLAG_VISIBLE

        // センサー解除
        sensorManager.unregisterListener(this)

        Toast.makeText(this, "Ride Finished", Toast.LENGTH_LONG).show()
    }


    // --- 3. 終了判定ロジック (Q3の回答) ---
    override fun onSensorChanged(event: SensorEvent?) {
        if (event?.sensor?.type == Sensor.TYPE_GRAVITY) {
            val y = event.values[1] // Y軸の重力
            
            // Y軸に9.0m/s^2以上の重力がかかっている = ほぼ垂直に立っている
            // (自転車のステムにあるときは水平に近いのでYは小さいはず)
            isVertical = abs(y) > 8.0 

            // 【判定ロジック】
            // Guardianモード中 かつ 速度0(今回は仮) かつ スマホが縦持ち
            if (isGuardianMode && isVertical /* && speed < 1.0 */) {
                // 誤検知防止のため、本来は「この状態が3秒続いたら」等のカウンタを入れる
                stopGuardianMode() 
            }
        }
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {}

    // --- 4. タッチ無効化 (Q2の回答) ---
    // Activity全体のタッチイベントをここでフックする
    override fun dispatchTouchEvent(ev: MotionEvent?): Boolean {
        if (isGuardianMode) {
            // Guardianモード中はタッチを消費してしまい、下のViewに伝えない
            return true 
        }
        return super.dispatchTouchEvent(ev)
    }
}