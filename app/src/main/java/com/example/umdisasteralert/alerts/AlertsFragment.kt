package com.example.umdisasteralert.alerts

import android.content.Context
import android.os.Bundle
import android.view.View
import android.widget.CompoundButton
import android.widget.TextView
import androidx.fragment.app.Fragment
import androidx.fragment.app.activityViewModels
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.example.umdisasteralert.R
import com.example.umdisasteralert.utils.EnvironmentPresentation
import com.example.umdisasteralert.viewmodel.EnvironmentViewModel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

class AlertsFragment : Fragment(R.layout.fragment_alerts) {
    private val environment: EnvironmentViewModel by activityViewModels()

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        val preferences = requireContext().getSharedPreferences("alert_preferences", Context.MODE_PRIVATE)
        val controls = mapOf(
            R.id.prefFlood to "flooding",
            R.id.prefRain to "heavy_rain",
            R.id.prefHaze to "haze",
            R.id.prefMainGate to "main_gate",
            R.id.prefDtc to "dtc"
        )

        for ((id, key) in controls) {
            val control = view.findViewById<CompoundButton>(id)
            control.isChecked = preferences.getBoolean(key, true)
            control.setOnCheckedChangeListener { _, enabled ->
                val editor = preferences.edit()
                editor.putBoolean(key, enabled)
                editor.apply()
            }
        }

        view.findViewById<View>(R.id.readNationalNoticesButton).setOnClickListener {
            EnvironmentPresentation.showWarnings(requireContext(), environment.state.value.warnings)
        }
        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                launch {
                    environment.state.collect { state ->
                        view.findViewById<TextView>(R.id.alertFeedValue).text =
                            EnvironmentPresentation.warningsStatus(requireContext(), state.warnings, state.refreshing)
                        view.findViewById<TextView>(R.id.alertFeedDetails).text =
                            EnvironmentPresentation.warningsDetails(requireContext(), state.warnings)
                    }
                }
                while (true) {
                    environment.refresh()
                    delay(EnvironmentViewModel.REFRESH_INTERVAL_MILLIS)
                }
            }
        }
    }
}
