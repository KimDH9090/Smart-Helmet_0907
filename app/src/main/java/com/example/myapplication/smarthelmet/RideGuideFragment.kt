package com.example.myapplication.smarthelmet

import android.os.Bundle
import android.view.View
import android.widget.TextView
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import com.example.myapplication.R
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

// Media3
import androidx.media3.common.MediaItem
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView

@OptIn(UnstableApi::class)
class RideGuideFragment : Fragment(R.layout.fragment_ride_guide) {

    // Pi=AP(예: 192.168.4.1) 또는 NSD/BLE로 동적 주입 권장
    private val PI_RTSP_URL = "rtsp://10.42.0.1:5000/unicast"

    private lateinit var bleManager: BleManager
    private lateinit var txtAccelOrStatus: TextView

    private var player: ExoPlayer? = null
    private var playerView: PlayerView? = null
    private lateinit var loadingIndicator: View

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        bleManager = BleManager(requireContext())

        txtAccelOrStatus = view.findViewById(R.id.txtAccel)
        playerView = view.findViewById(R.id.playerView)
        loadingIndicator = view.findViewById(R.id.loadingIndicator)

        initPlayer()

        viewLifecycleOwner.lifecycleScope.launch {
            bleManager.sensorFlow.collectLatest { payload ->
                val s = payload.toString(Charsets.UTF_8).trim()
                txtAccelOrStatus.text = when (s) {
                    "MAGNET_ON"  -> "잠금 상태: ON"
                    "MAGNET_OFF" -> "잠금 상태: OFF"
                    else         -> "센서: $s"
                }
            }
        }
        viewLifecycleOwner.lifecycleScope.launch {
            bleManager.ackFlow.collectLatest { ack ->
                // 필요 시 ACK UI 반영
                // txtAccelOrStatus.text = "ACK: $ack"
            }
        }
    }

    private fun initPlayer() {
        player = ExoPlayer.Builder(requireContext()).build().also { exoPlayer ->
            playerView?.player = exoPlayer
            val mediaItem = MediaItem.fromUri(PI_RTSP_URL)
            exoPlayer.setMediaItem(mediaItem)
            exoPlayer.addListener(object : androidx.media3.common.Player.Listener {
                override fun onPlaybackStateChanged(playbackState: Int) {
                    when (playbackState) {
                        ExoPlayer.STATE_BUFFERING -> {
                            loadingIndicator.visibility = View.VISIBLE
                        }
                        ExoPlayer.STATE_READY -> {
                            loadingIndicator.visibility = View.GONE
                        }
                        else -> {
                            loadingIndicator.visibility = View.GONE
                        }
                    }
                }
            })
            exoPlayer.prepare()
            exoPlayer.playWhenReady = true
        }
    }

    override fun onStart() {
        super.onStart()
        player?.playWhenReady = true
    }

    override fun onStop() {
        super.onStop()
        player?.playWhenReady = false
    }

    override fun onDestroyView() {
        super.onDestroyView()
        player?.release()
        player = null
    }
}

