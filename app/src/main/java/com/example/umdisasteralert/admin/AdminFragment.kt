package com.example.umdisasteralert.admin

import android.os.Bundle
import android.view.View
import androidx.fragment.app.Fragment
import com.example.umdisasteralert.R
import com.google.android.material.dialog.MaterialAlertDialogBuilder

class AdminFragment : Fragment(R.layout.fragment_admin) {
    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        view.findViewById<View>(R.id.adminAccessButton).setOnClickListener {
            MaterialAlertDialogBuilder(requireContext())
                .setTitle(R.string.admin_access_details)
                .setMessage(R.string.admin_access_body)
                .setPositiveButton(R.string.dialog_close, null)
                .show()
        }
    }
}
