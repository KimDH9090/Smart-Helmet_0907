package com.example.myapplication.smarthelmet

import android.content.Intent
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.Toast
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import androidx.navigation.fragment.findNavController
import com.example.myapplication.R
import kotlinx.coroutines.launch

/**
 * 앱의 시작 화면.
 * '사용' 또는 '반납' 버튼을 누르면 Wi-Fi를 통해 라즈베리파이와 통신하고,
 * 서버의 응답을 확인한 후 UI를 업데이트합니다.
 */
class InitFragment : Fragment() {

    private lateinit var btnUse: Button
    private lateinit var btnReturn: Button
    private lateinit var wifiClient: WifiCommandClient

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View = inflater.inflate(R.layout.fragment_init, container, false)

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        btnUse = view.findViewById(R.id.btnUse)
        btnReturn = view.findViewById(R.id.btnReturn)

        // WifiCommandClient 인스턴스를 생성합니다.
        wifiClient = WifiCommandClient()

        btnUse.setOnClickListener {
            viewLifecycleOwner.lifecycleScope.launch {
                toast("잠금 해제 신호를 보냅니다...")
                // "UNLOCK" 명령을 보내고 서버의 응답을 기다립니다.
                val result = wifiClient.sendCommand("UNLOCK")

                if (result.success) {
                    // 성공 시, 서버가 보낸 메시지("잠금이 해제되었습니다")를 표시합니다.
                    toast(result.detailMessage ?: "잠금이 해제되었습니다")
                    kotlinx.coroutines.delay(1000) // 1초 대기
                    findNavController().navigate(R.id.action_to_guide)
                } else {
                    // 실패 시, 에러 메시지를 표시합니다.
                    toast("명령 전송에 실패했습니다: ${result.detailMessage}")
                }
            }
        }

        // [수정] '반납' 버튼 클릭 시, 서버의 응답을 기다리도록 로직을 변경했습니다.
        btnReturn.setOnClickListener {
            viewLifecycleOwner.lifecycleScope.launch {
                toast("잠금 신호를 보냅니다...")
                // "LOCK" 명령을 보내고 서버의 응답을 기다립니다.
                val result = wifiClient.sendCommand("LOCK")

                if (result.success) {
                    // 성공 시, 서버가 보낸 메시지("잠금되었습니다")를 표시합니다.
                    toast(result.detailMessage ?: "잠금되었습니다")
                } else {
                    // 실패 시, 에러 메시지를 표시합니다.
                    toast("명령 전송에 실패했습니다: ${result.detailMessage}")
                }
            }
        }
    }

    private fun toast(msg: String) {
        if (!isAdded) return
        Toast.makeText(requireContext(), msg, Toast.LENGTH_SHORT).show()
    }
}

