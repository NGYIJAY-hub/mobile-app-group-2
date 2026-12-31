package com.example.umdisasteralert.admin

import android.os.Bundle
import android.view.View
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import com.example.umdisasteralert.R
import com.example.umdisasteralert.CurrentSession
import com.example.umdisasteralert.data.local.ReportSummary
import com.example.umdisasteralert.data.remote.SupabaseClient
import com.example.umdisasteralert.data.repository.CloudReportRepository
import com.example.umdisasteralert.data.repository.ReportPhotoRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.UUID
import com.example.umdisasteralert.data.local.ReportEntity
import com.example.umdisasteralert.reports.ReportStatus
import com.example.umdisasteralert.reports.reportDetailsDialog
import com.example.umdisasteralert.reports.showReportRows
import kotlinx.coroutines.launch

class AdminFragment : Fragment(R.layout.fragment_admin) {
    private var queueJob: Job? = null
    private var detailJob: Job? = null
    private var submitting = false

    private fun timestamp(value: String): Long {
        val normalized = value.replace(Regex("""[.][0-9]+"""), "")
            .replace("Z", "+0000").replace(Regex("""([+-][0-9]{2}):([0-9]{2})$"""), "$1$2")
        return checkNotNull(SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ssZ", Locale.US)
            .apply { isLenient = false }.parse(normalized)).time
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        if (!CurrentSession.isAdmin) {
            view.visibility = View.GONE
            return
        }
        com.example.umdisasteralert.alerts.CampusAnnouncements(this, true).bind(view.findViewById(R.id.adminAnnouncement))
        com.example.umdisasteralert.safety.CampusGuides(this, true).bind(view.findViewById(R.id.adminSafetyContent))
        view.findViewById<View>(R.id.adminAccessButton).setOnClickListener {
            AlertDialog.Builder(requireContext())
                .setTitle(R.string.admin_access_details)
                .setMessage(R.string.admin_access_body)
                .setPositiveButton(R.string.dialog_close, null)
                .show()
        }
    }

    override fun onResume() {
        super.onResume()
        if (CurrentSession.isAdmin) loadQueue(requireView())
    }

    private fun loadQueue(view: View) {
        val session = CurrentSession.session?.takeIf { it.isAdmin } ?: return
        queueJob?.cancel()
        queueJob = viewLifecycleOwner.lifecycleScope.launch {
            try {
                val reports = CloudReportRepository.getAllReports(session).map {
                    ReportSummary(it.id, it.category, it.location, it.status, timestamp(it.createdAt))
                }
                if (CurrentSession.session !== session) return@launch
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
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                listOf(R.id.adminPendingCount, R.id.adminVerifiedCount, R.id.adminRejectedCount,
                    R.id.adminResolvedCount).forEach { view.findViewById<TextView>(it).text = "—" }
                showReportRows(view, emptyList(), R.string.reports_load_error) { showReport(view, it) }
            }
        }
    }

    private fun showReport(view: View, id: String) {
        val session = CurrentSession.session?.takeIf { it.isAdmin } ?: return
        if (submitting) return
        detailJob?.cancel()
        detailJob = viewLifecycleOwner.lifecycleScope.launch {
            val report = try {
                val row = checkNotNull(CloudReportRepository.getReportById(id, session.accessToken))
                val photo = ReportPhotoRepository.downloadReportPhoto(id, session)
                ReportEntity(row.id, row.category, row.location, row.description, photo,
                    row.status, timestamp(row.createdAt), null)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Toast.makeText(requireContext(), R.string.report_detail_error, Toast.LENGTH_LONG).show()
                return@launch
            }
            if (!isResumed || CurrentSession.session !== session) return@launch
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
        val session = CurrentSession.session?.takeIf { it.isAdmin } ?: return
        if (submitting || this.view !== view) return
        submitting = true
        viewLifecycleOwner.lifecycleScope.launch {
            val message = try {
                val body = JSONObject()
                    .put("p_report_id", UUID.fromString(report.id).toString())
                    .put("p_decision", status.name)
                    .put("p_remarks", "Administrator decision: " + status.name)
                SupabaseClient.post("/rest/v1/rpc/review_report", body.toString(), session.accessToken)
                val current = CloudReportRepository.getReportById(report.id, session.accessToken)
                if (current?.status == status.name) R.string.admin_report_updated
                else R.string.admin_report_changed
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                R.string.admin_report_update_error
            } finally {
                submitting = false
            }
            if (CurrentSession.session === session) {
                Toast.makeText(requireContext(), message, Toast.LENGTH_LONG).show()
                loadQueue(view)
            }
        }
    }
}

