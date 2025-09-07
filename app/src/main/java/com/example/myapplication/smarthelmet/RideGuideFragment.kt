@file:OptIn(androidx.media3.common.util.UnstableApi::class)

package com.example.myapplication.smarthelmet

import android.net.Uri
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.View
import android.view.ViewGroup
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.TextView
import android.widget.Toast
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import com.example.myapplication.R
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

// Media3
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView

class RideGuideFragment : Fragment(R.layout.fragment_ride_guide) {

    // RTSP는 5000 기본
    private fun buildRtspUrl(host: String) = "rtsp://$host:5000/unicast"

    private lateinit var bleManager: BleManager
    private lateinit var txtAccelOrStatus: TextView

    private var player: ExoPlayer? = null
    private var playerView: PlayerView? = null
    private var webView: WebView? = null
    private lateinit var loadingIndicator: View

    private val mainHandler = Handler(Looper.getMainLooper())
    private var didStartPlayback = false

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        bleManager = BleManager(requireContext())

        txtAccelOrStatus = view.findViewById(R.id.txtAccel)
        playerView = view.findViewById(R.id.playerView)
        loadingIndicator = view.findViewById(R.id.loadingIndicator)

        // 저장된 호스트/포트에서 HTTP base를 얻고, host 추출
        val httpBase = PiEndpoint.httpBase(
            context = requireContext(),
            defaultHost = "10.42.0.1",
            defaultPort = 5000
        ) // 예: http://10.42.0.1:5000
        val u = Uri.parse(httpBase)
        val host = u.host ?: "10.42.0.1"

        // RTSP 우선, 실패 시 HTTP 폴백 (저장된 포트 포함)
        val rtspUrl = buildRtspUrl(host)
        val httpFallbackUrl = "$httpBase/video_feed" // 포트 포함

        initPlayer(rtspUrl, httpFallbackUrl)
        bindBleFlows()

        // RTSP가 5초 내 READY되지 않으면 HTTP(WebView) 폴백
        mainHandler.postDelayed({
            if (!didStartPlayback) {
                switchToWebView(httpFallbackUrl)
            }
        }, 5000)
    }

    private fun bindBleFlows() {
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
            bleManager.ackFlow.collectLatest {
                // 필요시 ACK UI 반영 가능
            }
        }
    }

    private fun initPlayer(rtspUrl: String, httpFallbackUrl: String) {
        loadingIndicator.visibility = View.VISIBLE

        player = ExoPlayer.Builder(requireContext()).build().also { exoPlayer ->
            playerView?.player = exoPlayer
            playerView?.useController = false

            exoPlayer.setMediaItem(MediaItem.fromUri(rtspUrl))
            exoPlayer.addListener(object : androidx.media3.common.Player.Listener {
                override fun onPlaybackStateChanged(playbackState: Int) {
                    when (playbackState) {
                        ExoPlayer.STATE_BUFFERING -> loadingIndicator.visibility = View.VISIBLE
                        ExoPlayer.STATE_READY -> {
                            loadingIndicator.visibility = View.GONE
                            didStartPlayback = true
                        }
                        ExoPlayer.STATE_ENDED -> loadingIndicator.visibility = View.GONE
                        else -> Unit
                    }
                }

                override fun onPlayerError(error: PlaybackException) {
                    Toast.makeText(
                        requireContext(),
                        "영상 재생 오류: ${error.errorCodeName}",
                        Toast.LENGTH_SHORT
                    ).show()
                    // 바로 HTTP(WebView)로 폴백
                    switchToWebView(httpFallbackUrl)
                }
            })

            exoPlayer.prepare()
            exoPlayer.playWhenReady = true
        }
    }

    private fun switchToWebView(url: String) {
        // 플레이어 가리기
        playerView?.visibility = View.GONE
        loadingIndicator.visibility = View.VISIBLE

        val parent = playerView?.parent as? ViewGroup ?: return
        if (webView == null) {
            webView = WebView(requireContext()).apply {
                layoutParams = ViewGroup.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.MATCH_PARENT
                )
                settings.javaScriptEnabled = true
                settings.domStorageEnabled = true
                settings.mediaPlaybackRequiresUserGesture = false
                settings.mixedContentMode = WebSettings.MIXED_CONTENT_ALWAYS_ALLOW

                webViewClient = object : WebViewClient() {
                    override fun onPageCommitVisible(view: WebView, url: String) {
                        loadingIndicator.visibility = View.GONE
                    }

                    override fun onReceivedError(
                        view: WebView,
                        request: WebResourceRequest,
                        error: WebResourceError
                    ) {
                        if (request.isForMainFrame) {
                            loadingIndicator.visibility = View.GONE
                            Toast.makeText(
                                requireContext(),
                                "페이지 에러: ${error.description}",
                                Toast.LENGTH_SHORT
                            ).show()
                        }
                    }

                    override fun onReceivedHttpError(
                        view: WebView,
                        request: WebResourceRequest,
                        errorResponse: WebResourceResponse
                    ) {
                        if (request.isForMainFrame) {
                            loadingIndicator.visibility = View.GONE
                            Toast.makeText(
                                requireContext(),
                                "HTTP ${errorResponse.statusCode}",
                                Toast.LENGTH_SHORT
                            ).show()
                        }
                    }
                }
            }
            val insertIndex = parent.indexOfChild(playerView)
            parent.addView(webView, insertIndex)
        }
        webView?.visibility = View.VISIBLE
        webView?.loadUrl(url)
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
        mainHandler.removeCallbacksAndMessages(null)
        playerView?.player = null
        player?.release()
        player = null

        webView?.let {
            (it.parent as? ViewGroup)?.removeView(it)
            it.stopLoading()
            it.destroy()
        }
        webView = null
    }
}
