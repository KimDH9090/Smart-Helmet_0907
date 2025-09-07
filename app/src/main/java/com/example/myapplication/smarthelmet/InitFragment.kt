package com.example.myapplication.smarthelmet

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

        // ⬇️ context 전달하도록 수정 (필수)
        wifiClient = WifiCommandClient(requireContext())

        btnUse.setOnClickListener {
            viewLifecycleOwner.lifecycleScope.launch {
                toast("잠금 해제 신호를 보냅니다...")
                val result = wifiClient.sendCommand("UNLOCK")
                if (result.success) {
                    toast(result.detailMessage ?: "잠금이 해제되었습니다")
                    kotlinx.coroutines.delay(1000)
                    findNavController().navigate(R.id.action_to_guide)
                } else {
                    toast("명령 전송에 실패했습니다: ${result.detailMessage}")
                }
            }
        }

        btnReturn.setOnClickListener {
            viewLifecycleOwner.lifecycleScope.launch {
                toast("잠금 신호를 보냅니다...")
                val result = wifiClient.sendCommand("LOCK")
                if (result.success) {
                    toast(result.detailMessage ?: "잠금되었습니다")
                } else {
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
