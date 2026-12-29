package com.example.umdisasteralert.reports

import android.net.Uri
import android.os.Bundle
import android.view.View
import android.widget.AdapterView
import android.widget.ArrayAdapter
import android.widget.EditText
import android.widget.ImageView
import android.widget.Spinner
import android.widget.TextView
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AlertDialog
import androidx.core.view.isVisible
import androidx.fragment.app.Fragment
import com.example.umdisasteralert.R
import com.example.umdisasteralert.logic.ReportClassifier

class ReportFragment : Fragment(R.layout.fragment_reports) {
    private val classifier = ReportClassifier()
    private val categoryLabels = listOf(
        R.string.report_category_hint,
        R.string.report_category_flooding,
        R.string.report_category_drain,
        R.string.report_category_haze,
        R.string.report_category_rain,
        R.string.report_category_litter,
        R.string.report_category_other
    )
    private var photoUri: Uri? = null
    private val choosePhoto = registerForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) {
            photoUri = uri
            view?.let(::updatePhoto)
        }
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        val category = view.findViewById<Spinner>(R.id.reportCategory)
        val categoryError = view.findViewById<TextView>(R.id.reportCategoryError)
        val adapter = ArrayAdapter(
            requireContext(),
            android.R.layout.simple_spinner_item,
            categoryLabels.map(::getString)
        )
        adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item)
        category.adapter = adapter
        category.onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
            override fun onItemSelected(parent: AdapterView<*>, item: View?, position: Int, id: Long) {
                if (position > 0) categoryError.isVisible = false
            }

            override fun onNothingSelected(parent: AdapterView<*>) = Unit
        }

        if (savedInstanceState != null) {
            photoUri = savedInstanceState.getString("photoUri")?.let(Uri::parse)
        } else {
            val location = arguments?.getString("initialLocation").orEmpty()
            if (location.isNotBlank()) {
                view.findViewById<EditText>(R.id.reportLocation).setText(location)
            }
        }
        updatePhoto(view)

        view.findViewById<View>(R.id.suggestCategoryButton).setOnClickListener { suggestCategory(view) }
        view.findViewById<View>(R.id.choosePhotoButton).setOnClickListener { choosePhoto.launch("image/*") }
        view.findViewById<View>(R.id.removePhotoButton).setOnClickListener {
            photoUri = null
            updatePhoto(view)
        }
        view.findViewById<View>(R.id.reviewReportButton).setOnClickListener { reviewReport(view) }
    }

    override fun onSaveInstanceState(outState: Bundle) {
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

        val categoryId = when (classifier.classify(description)) {
            ReportClassifier.Category.FLOODING -> R.string.report_category_flooding
            ReportClassifier.Category.BLOCKED_DRAIN -> R.string.report_category_drain
            ReportClassifier.Category.LITTER -> R.string.report_category_litter
            else -> R.string.report_category_other
        }
        val suggestion = getString(categoryId)
        view.findViewById<Spinner>(R.id.reportCategory).setSelection(categoryLabels.indexOf(categoryId))
        view.findViewById<TextView>(R.id.reportCategoryError).isVisible = false
        note.text = getString(R.string.report_suggestion_result, suggestion)
    }

    private fun updatePhoto(view: View) {
        val image = view.findViewById<ImageView>(R.id.reportPhoto)
        image.setImageURI(photoUri)
        image.isVisible = photoUri != null
        view.findViewById<View>(R.id.removePhotoButton).isVisible = photoUri != null
        view.findViewById<TextView>(R.id.photoNote).setText(
            if (photoUri == null) R.string.report_photo_empty else R.string.report_photo_selected
        )
    }

    private fun reviewReport(view: View) {
        val category = view.findViewById<Spinner>(R.id.reportCategory)
        val locationField = view.findViewById<EditText>(R.id.reportLocation)
        val descriptionField = view.findViewById<EditText>(R.id.reportDescription)
        val location = locationField.text.toString().trim()
        val description = descriptionField.text.toString().trim()
        val categoryValid = category.selectedItemPosition in 1 until categoryLabels.size

        view.findViewById<TextView>(R.id.reportCategoryError).isVisible = !categoryValid
        locationField.error = if (location.isNotBlank()) null else getString(R.string.report_error_location)
        descriptionField.error = if (description.length >= 5) null else getString(R.string.report_error_description)

        if (!categoryValid || !classifier.isValidReport(description, location)) return

        val photo = getString(if (photoUri == null) R.string.report_photo_no else R.string.report_photo_yes)
        AlertDialog.Builder(requireContext())
            .setTitle(R.string.report_preview_title)
            .setMessage(getString(R.string.report_preview_body, category.selectedItem.toString(), location, description, photo))
            .setPositiveButton(R.string.dialog_edit, null)
            .show()
    }
}
