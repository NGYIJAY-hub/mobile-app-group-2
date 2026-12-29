package com.example.umdisasteralert.admin

import android.os.Bundle
import android.view.View
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import com.example.umdisasteralert.R
import com.example.umdisasteralert.data.local.ReportDatabase
import com.example.umdisasteralert.data.local.ReportEntity
import com.example.umdisasteralert.reports.ReportStatus
import com.example.umdisasteralert.reports.reportDetailsDialog
import com.example.umdisasteralert.reports.showReportRows
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class AdminFragment : Fragment(R.layout.fragment_admin) {
    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        view.findViewById<View>(R.id.adminAccessButton).setOnClickListener {
            AlertDialog.Builder(requireContext())
                .setTitle(R.string.admin_access_details)
                .setMessage(R.string.admin_access_body)
                .setPositiveButton(R.string.dialog_close, null)
                .show()
        }
        loadQueue(view)
    }

    private fun loadQueue(view: View) {
        val context = requireContext().applicationContext
        viewLifecycleOwner.lifecycleScope.launch {
            val result = withContext(Dispatchers.IO) {
                runCatching { ReportDatabase.getInstance(context).reports().listReports() }
            }
            result.onSuccess { reports ->
                val counts = reports.groupingBy { it.status }.eachCount()
                val metrics = mapOf(
                    ReportStatus.PENDING to R.id.adminPendingCount,
                    ReportStatus.VERIFIED to R.id.adminVerifiedCount,
                    ReportStatus.REJECTED to R.id.adminRejectedCount,
                    ReportStatus.RESOLVED to R.id.adminResolvedCount
                )
                metrics.forEach { (status, id) ->
                    view.findViewById<TextView>(id).text = (counts[status.name] ?: 0).toString()
                }
                val queued = reports.sortedBy { it.status != ReportStatus.PENDING.name }
                showReportRows(view, queued, R.string.admin_queue_empty) { showReport(view, it) }
            }.onFailure {
                showReportRows(view, emptyList(), R.string.reports_load_error) { showReport(view, it) }
            }
        }
    }

    private fun showReport(view: View, id: String) {
        val context = requireContext().applicationContext
        viewLifecycleOwner.lifecycleScope.launch {
            val report = withContext(Dispatchers.IO) {
                runCatching { ReportDatabase.getInstance(context).reports().findReport(id) }.getOrNull()
            }
            if (report == null) {
                Toast.makeText(requireContext(), R.string.report_detail_error, Toast.LENGTH_LONG).show()
                return@launch
            }
            val dialog = reportDetailsDialog(report).setNeutralButton(R.string.dialog_close, null)
            when (report.status) {
                ReportStatus.PENDING.name -> {
                    dialog.setPositiveButton(R.string.admin_verify) { _, _ ->
                        confirmDecision(view, report, ReportStatus.VERIFIED, R.string.admin_confirm_verify)
                    }
                    dialog.setNegativeButton(R.string.admin_reject) { _, _ ->
                        confirmDecision(view, report, ReportStatus.REJECTED, R.string.admin_confirm_reject)
                    }
                }
                ReportStatus.VERIFIED.name -> dialog.setPositiveButton(R.string.admin_resolve) { _, _ ->
                    confirmDecision(view, report, ReportStatus.RESOLVED, R.string.admin_confirm_resolve)
                }
            }
            dialog.show()
        }
    }

    private fun confirmDecision(view: View, report: ReportEntity, status: ReportStatus, title: Int) {
        AlertDialog.Builder(requireContext())
            .setTitle(title)
            .setNegativeButton(R.string.dialog_cancel, null)
            .setPositiveButton(R.string.dialog_confirm) { _, _ -> saveDecision(view, report, status) }
            .show()
    }

    private fun saveDecision(view: View, report: ReportEntity, status: ReportStatus) {
        val context = requireContext().applicationContext
        viewLifecycleOwner.lifecycleScope.launch {
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    ReportDatabase.getInstance(context).reports()
                        .updateStatus(report.id, report.status, status.name, System.currentTimeMillis())
                }
            }
            val message = when {
                result.isFailure -> R.string.admin_report_update_error
                result.getOrNull() == 0 -> R.string.admin_report_changed
                else -> R.string.admin_report_updated
            }
            Toast.makeText(requireContext(), message, Toast.LENGTH_SHORT).show()
            loadQueue(view)
        }
    }
}
