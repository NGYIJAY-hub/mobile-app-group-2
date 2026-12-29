package com.example.umdisasteralert.reports

import android.graphics.BitmapFactory
import android.view.View
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.appcompat.app.AlertDialog
import androidx.core.view.isVisible
import androidx.fragment.app.Fragment
import com.example.umdisasteralert.R
import com.example.umdisasteralert.data.local.ReportEntity
import com.example.umdisasteralert.data.local.ReportSummary
import com.example.umdisasteralert.utils.CampusTime

internal fun Fragment.showReportRows(
    view: View,
    reports: List<ReportSummary>,
    emptyMessage: Int,
    onSelect: (String) -> Unit
) {
    val message = view.findViewById<TextView>(R.id.localReportsMessage)
    message.setText(emptyMessage)
    message.isVisible = reports.isEmpty()
    val list = view.findViewById<LinearLayout>(R.id.localReportsList)
    list.removeAllViews()

    for (report in reports) {
        val row = layoutInflater.inflate(R.layout.item_local_report, list, false)
        row.findViewById<TextView>(R.id.localReportTitle).text =
            getString(R.string.report_list_title, getString(ReportCategory.labelFor(report.category)), report.location)
        row.findViewById<TextView>(R.id.localReportStatus).text =
            getString(R.string.report_list_metadata, getString(ReportStatus.labelFor(report.status)),
                CampusTime.dateTime(report.createdAt))
        row.setOnClickListener { onSelect(report.id) }
        list.addView(row)
    }
}

internal fun Fragment.reportDetailsDialog(report: ReportEntity): AlertDialog.Builder {
    val detail = layoutInflater.inflate(R.layout.dialog_local_report, null)
    detail.findViewById<TextView>(R.id.localReportDetail).text = buildString {
        appendLine(getString(R.string.report_details_location, report.location))
        appendLine(getString(R.string.report_details_status, getString(ReportStatus.labelFor(report.status))))
        appendLine(getString(R.string.report_details_date, CampusTime.dateTime(report.createdAt)))
        report.reviewedAt?.let { appendLine(getString(R.string.report_details_review_date, CampusTime.dateTime(it))) }
        appendLine()
        append(report.description)
    }
    report.photo?.let { bytes ->
        val image = detail.findViewById<ImageView>(R.id.localReportPhoto)
        val bitmap = BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
        image.setImageBitmap(bitmap)
        image.isVisible = bitmap != null
    }
    return AlertDialog.Builder(requireContext())
        .setTitle(ReportCategory.labelFor(report.category))
        .setView(detail)
}
