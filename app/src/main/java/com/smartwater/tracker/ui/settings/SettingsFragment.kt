package com.smartwater.tracker.ui.settings

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.fragment.app.Fragment
import com.google.firebase.auth.FirebaseAuth
import com.smartwater.tracker.databinding.FragmentSettingsBinding
import com.smartwater.tracker.ui.MainActivity

class SettingsFragment : Fragment() {

    private var _binding: FragmentSettingsBinding? = null
    private val binding get() = _binding!!

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        _binding = FragmentSettingsBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        val user = FirebaseAuth.getInstance().currentUser
        binding.tvEmail.text = user?.email ?: "Unknown"
        binding.tvUid.text = "UID: ${user?.uid?.take(12)}..."

        binding.btnLogout.setOnClickListener {
            (requireActivity() as MainActivity).logout()
        }

        binding.switchNotifications.isChecked = true
        binding.switchIoTSync.isChecked = true

        binding.tvMonthlyBudget.text = "10,000 L"
        binding.sliderBudget.value = 10000f
        binding.sliderBudget.addOnChangeListener { _, value, _ ->
            binding.tvMonthlyBudget.text = "${value.toInt()} L"
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
