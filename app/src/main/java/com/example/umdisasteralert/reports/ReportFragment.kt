package com.example.umdisasteralert.reports

import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Bundle
import android.view.View
import android.widget.AdapterView
import android.widget.ArrayAdapter
import android.widget.Button
import android.widget.EditText
import android.widget.ImageView
import android.widget.Spinner
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AlertDialog
import androidx.core.view.isVisible
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import androidx.navigation.fragment.findNavController
import com.example.umdisasteralert.R
import com.example.umdisasteralert.data.local.ReportDatabase
import com.example.umdisasteralert.data.local.ReportEntity
import com.example.umdisasteralert.logic.ReportClassifier
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.UUID

class ReportFragment : Fragment(R.layout.fragment_reports) {
    private val classifier = ReportClassifier()
    private var draftId = UUID.randomUUID().toString()
    private var photoUri: Uri? = null
    private var photo: ByteArray? = null
    private var photoJob: Job? = null
    private var saving = false
    private val choosePhoto = registerForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        val root = view ?: return@registerForActivityResult
        if (uri != null) preparePhoto(root, uri)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        draftId = savedInstanceState?.getString("draftId") ?: draftId
        photoUri = savedInstanceState?.getString("photoUri")?.let(Uri::parse)
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        saving = false
        val category = view.findViewById<Spinner>(R.id.reportCategory)
        val categoryError = view.findViewById<TextView>(R.id.reportCategoryError)
        val labels = listOf(getString(R.string.report_category_hint)) +
            ReportCategory.entries.map { getString(it.label) }
        val categoryAdapter = ArrayAdapter(requireContext(), android.R.layout.simple_spinner_item, labels)
        categoryAdapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item)
        category.adapter = categoryAdapter
        category.onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
            override fun onItemSelected(parent: AdapterView<*>, item: View?, position: Int, id: Long) {
                if (position > 0) categoryError.isVisible = false
            }
            override fun onNothingSelected(parent: AdapterView<*>) = Unit
        }

        val location = view.findViewById<EditText>(R.id.reportLocation)
        if (savedInstanceState == null && location.text.isNullOrBlank()) {
            val initial = arguments?.getString("initialLocation").orEmpty()
            if (initial.isNotBlank()) location.setText(initial)
        }
        parentFragmentManager.setFragmentResultListener(LOCATION_RESULT, viewLifecycleOwner) { _, result ->
            location.setText(result.getString("location"))
            location.error = null
        }
        view.findViewById<View>(R.id.chooseReportLocationButton).setOnClickListener {
            val mapArguments = Bundle()
            mapArguments.putBoolean("pickReportLocation", true)
            findNavController().navigate(R.id.mapFragment, mapArguments)
        }

        updatePhoto(view)
        val savedPhotoUri = photoUri
        if (photo == null && savedPhotoUri != null) {
            preparePhoto(view, savedPhotoUri)
        }
        view.findViewById<View>(R.id.suggestCategoryButton).setOnClickListener { suggestCategory(view) }
        view.findViewById<View>(R.id.choosePhotoButton).setOnClickListener { choosePhoto.launch("image/*") }
        view.findViewById<View>(R.id.removePhotoButton).setOnClickListener {
            photoJob?.cancel()
            photoUri = null
            photo = null
            updatePhoto(view)
        }
        view.findViewById<View>(R.id.reviewReportButton).setOnClickListener { reviewReport(view) }
        loadHistory(view, lookForSavedDraft = true)
    }

    override fun onSaveInstanceState(outState: Bundle) {
        outState.putString("draftId", draftId)
        outState.putString("photoUri", photoUri?.toString())
        super.onSaveInstanceState(outState)
    }

    private fun suggestCategory(view: View) {
        val description = view.findViewById<EditText>(R.id.reportDescription).text.toString().trim()
        val note = view.findViewById<TextView>(R.id.categorySuggestion)
        if (description.isEmpty()) {
            note.setText(R.string.report_suggestion_empty)
            return
        }
        val category = when (classifier.classify(description)) {
            ReportClassifier.Category.FLOODING -> ReportCategory.FLOODING
            ReportClassifier.Category.BLOCKED_DRAIN -> ReportCategory.BLOCKED_DRAIN
            ReportClassifier.Category.LITTER -> ReportCategory.LITTER
            else -> ReportCategory.OTHER
        }
        view.findViewById<Spinner>(R.id.reportCategory).setSelection(category.ordinal + 1)
        view.findViewById<TextView>(R.id.reportCategoryError).isVisible = false
        note.text = getString(R.string.report_suggestion_result, getString(category.label))
    }

    private fun preparePhoto(view: View, uri: Uri) {
        photoJob?.cancel()
        val resolver = requireContext().contentResolver
        view.findViewById<TextView>(R.id.photoNote).setText(R.string.report_photo_loading)
        view.findViewById<View>(R.id.reviewReportButton).isEnabled = false
        photoJob = viewLifecycleOwner.lifecycleScope.launch {
            val result = withContext(Dispatchers.IO) { runCatching { ReportPhoto.read(resolver, uri) } }
            result.onSuccess {
                photoUri = uri
                photo = it
            }.onFailure {
                if (photo == null) photoUri = null
                Toast.makeText(requireContext(), R.string.report_photo_error, Toast.LENGTH_LONG).show()
            }
            updatePhoto(view)
        }
    }

    private fun updatePhoto(view: View) {
        val bytes = photo
        val image = view.findViewById<ImageView>(R.id.reportPhoto)
        image.setImageBitmap(bytes?.let { BitmapFactory.decodeByteArray(it, 0, it.size) })
        image.isVisible = bytes != null
        view.findViewById<View>(R.id.photoPlaceholder).isVisible = bytes == null
        view.findViewById<View>(R.id.removePhotoButton).isVisible = bytes != null
        view.findViewById<TextView>(R.id.photoNote).setText(
            if (bytes == null) R.string.report_photo_empty else R.string.report_photo_selected
        )
        view.findViewById<View>(R.id.reviewReportButton).isEnabled = !saving
    }

    private fun reviewReport(view: View) {
        val categoryField = view.findViewById<Spinner>(R.id.reportCategory)
        val locationField = view.findViewById<EditText>(R.id.reportLocation)
        val descriptionField = view.findViewById<EditText>(R.id.reportDescription)
        val category = ReportCategory.entries.getOrNull(categoryField.selectedItemPosition - 1)
        val location = locationField.text.toString().trim()
        val description = descriptionField.text.toString().trim()
        val locationValid = location.length in 1..180
        val descriptionValid = description.length in 5..2000

        view.findViewById<TextView>(R.id.reportCategoryError).isVisible = category == null
        locationField.error = if (locationValid) null else getString(R.string.report_location_limits)
        descriptionField.error = if (descriptionValid) null else getString(R.string.report_description_limits)
        if (category == null || !locationValid || !descriptionValid || !classifier.isValidReport(description, location)) return

        val report = ReportEntity(draftId, category.name, location, description, photo,
            ReportStatus.PENDING.name, System.currentTimeMillis(), null)
        val photoLabel = getString(if (report.photo == null) R.string.report_photo_no else R.string.report_photo_yes)
        AlertDialog.Builder(requireContext())
            .setTitle(R.string.report_preview_title)
            .setMessage(getString(R.string.report_preview_body, getString(category.label), location, description, photoLabel))
            .setNegativeButton(R.string.dialog_edit, null)
            .setPositiveButton(R.string.report_submit) { _, _ -> saveReport(view, report) }
            .show()
    }

    private fun saveReport(view: View, report: ReportEntity) {
        if (saving) return
        val context = requireContext().applicationContext
        setSaving(view, true)
        viewLifecycleOwner.lifecycleScope.launch {
            val saved = withContext(Dispatchers.IO) {
                runCatching { ReportDatabase.getInstance(context).reports().insert(report) }
            }
            setSaving(view, false)
            if (saved.isSuccess) {
                clearDraft(view)
                loadHistory(view)
                Toast.makeText(requireContext(), R.string.report_saved, Toast.LENGTH_SHORT).show()
            } else {
                Toast.makeText(requireContext(), R.string.report_save_error, Toast.LENGTH_LONG).show()
            }
        }
    }

    private fun setSaving(view: View, active: Boolean) {
        saving = active
        val controls = listOf(R.id.reportCategory, R.id.reportLocation, R.id.reportDescription,
            R.id.chooseReportLocationButton, R.id.choosePhotoButton, R.id.removePhotoButton,
            R.id.suggestCategoryButton, R.id.reviewReportButton)
        controls.forEach { view.findViewById<View>(it).isEnabled = !active }
        view.findViewById<Button>(R.id.reviewReportButton).setText(
            if (active) R.string.report_saving else R.string.review_report
        )
    }

    private fun clearDraft(view: View) {
        draftId = UUID.randomUUID().toString()
        photoJob?.cancel()
        photoUri = null
        photo = null
        view.findViewById<Spinner>(R.id.reportCategory).setSelection(0)
        view.findViewById<EditText>(R.id.reportLocation).text?.clear()
        view.findViewById<EditText>(R.id.reportDescription).text?.clear()
        view.findViewById<TextView>(R.id.categorySuggestion).setText(R.string.suggestion_note)
        updatePhoto(view)
    }

    private fun loadHistory(view: View, lookForSavedDraft: Boolean = false) {
        val context = requireContext().applicationContext
        viewLifecycleOwner.lifecycleScope.launch {
            val result = withContext(Dispatchers.IO) {
                runCatching { ReportDatabase.getInstance(context).reports().listReports() }
            }
            result.onSuccess { reports ->
                if (lookForSavedDraft && reports.any { it.id == draftId }) clearDraft(view)
                showReportRows(view, reports, R.string.report_history_empty, ::showReport)
            }.onFailure {
                showReportRows(view, emptyList(), R.string.reports_load_error, ::showReport)
            }
        }
    }

    private fun showReport(id: String) {
        val context = requireContext().applicationContext
        viewLifecycleOwner.lifecycleScope.launch {
            val report = withContext(Dispatchers.IO) {
                runCatching { ReportDatabase.getInstance(context).reports().findReport(id) }.getOrNull()
            }
            if (report == null) {
                Toast.makeText(requireContext(), R.string.report_detail_error, Toast.LENGTH_LONG).show()
            } else {
                reportDetailsDialog(report).setPositiveButton(R.string.dialog_close, null).show()
            }
        }
    }

    companion object {
        const val LOCATION_RESULT = "reportLocationSelected"
    }
}
