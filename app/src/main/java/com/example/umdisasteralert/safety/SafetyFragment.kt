package com.example.umdisasteralert.safety

import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.text.method.LinkMovementMethod
import android.text.util.Linkify
import android.view.View
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.fragment.app.Fragment
import com.example.umdisasteralert.R

class SafetyFragment : Fragment(R.layout.fragment_safety) {
    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        CampusGuides(this, false).bind(view.findViewById(R.id.campusGuides))

        val contacts = mapOf(
            R.id.securityDialButton to "0379677777",
            R.id.dialSecurity24 to "0379677070",
            R.id.dialClinic to "0379673212",
            R.id.dialNational to "999"
        )
        contacts.forEach { (button, number) ->
            view.findViewById<View>(button).setOnClickListener { openDialer(number) }
        }

        val guides = mapOf(
            R.id.guideFloodButton to (R.string.guide_flood_title to R.string.safety_flood_body),
            R.id.guideRainButton to (R.string.guide_rain_title to R.string.safety_rain_body),
            R.id.guideHazeButton to (R.string.guide_haze_title to R.string.safety_haze_body)
        )
        guides.forEach { (button, content) ->
            view.findViewById<View>(button).setOnClickListener {
                AlertDialog.Builder(requireContext())
                    .setTitle(content.first)
                    .setMessage(content.second)
                    .setPositiveButton(R.string.dialog_close, null)
                    .show()
            }
        }

        view.findViewById<View>(R.id.aboutButton).setOnClickListener {
            val dialog = AlertDialog.Builder(requireContext())
                .setTitle(R.string.safety_about)
                .setMessage(R.string.safety_about_body)
                .setPositiveButton(R.string.dialog_close, null)
                .show()
            dialog.findViewById<TextView>(android.R.id.message)?.let { message ->
                Linkify.addLinks(message, Linkify.WEB_URLS)
                message.movementMethod = LinkMovementMethod.getInstance()
            }
        }
    }

    private fun openDialer(number: String) {
        try {
            startActivity(Intent(Intent.ACTION_DIAL, Uri.parse("tel:$number")))
        } catch (_: ActivityNotFoundException) {
            Toast.makeText(requireContext(), R.string.dial_unavailable, Toast.LENGTH_LONG).show()
        }
    }
}
