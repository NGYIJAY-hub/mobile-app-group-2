package com.example.umdisasteralert.reports

import android.net.Uri
import android.os.Bundle
import android.view.View
import android.widget.ArrayAdapter
import android.widget.AutoCompleteTextView
import android.widget.ImageView
import android.widget.TextView
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.view.isVisible
import androidx.fragment.app.Fragment
import com.example.umdisasteralert.R
import com.example.umdisasteralert.logic.ReportClassifier
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.android.material.textfield.TextInputEditText
import com.google.android.material.textfield.TextInputLayout

class ReportFragment : Fragment(R.layout.fragment_reports) {
    private val classifier = ReportClassifier()
    private var photoUri: Uri? = null
    private val choosePhoto = registerForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) {
            photoUri = uri
            view?.let(::updatePhoto)
        }
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        val category = view.findViewById<AutoCompleteTextView>(R.id.reportCategory)
        val categories = listOf(
            R.string.report_category_flooding,
            R.string.report_category_drain,
            R.string.report_category_haze,
            R.string.report_category_rain,
            R.string.report_category_litter,
            R.string.report_category_other
        ).map(::getString)
        category.setAdapter(ArrayAdapter(requireContext(), android.R.layout.simple_dropdown_item_1line, categories))
        category.setOnClickListener { category.showDropDown() }

        if (savedInstanceState != null) {
            photoUri = savedInstanceState.getString("photoUri")?.let(Uri::parse)
        } else {
            val location = arguments?.getString("initialLocation").orEmpty()
            if (location.isNotBlank()) {
                view.findViewById<TextInputEditText>(R.id.reportLocation).setText(location)
            }
        }
        updatePhoto(view)

        view.findViewById<View>(R.id.suggestCategoryButton).setOnClickListener { suggestCategory(view) }
        view.findViewById<View>(R.id.choosePhotoButton).setOnClickListener { choosePhoto.launch("image/*") }
        view.findViewById<View>(R.id.removePhotoButton).setOnClickListener {
            photoUri = null
            updatePhoto(view)
        }
        view.findViewById<View>(R.id.reviewReportButton).setOnClickListener { reviewReport(view, categories) }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        outState.putString("photoUri", photoUri?.toString())
        super.onSaveInstanceState(outState)
    }

    private fun suggestCategory(view: View) {
        val description = view.findViewById<TextInputEditText>(R.id.reportDescription).text.toString().trim()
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
        view.findViewById<AutoCompleteTextView>(R.id.reportCategory).setText(suggestion, false)
        view.findViewById<TextInputLayout>(R.id.categoryField).error = null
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

    private fun reviewReport(view: View, categories: List<String>) {
        val category = view.findViewById<AutoCompleteTextView>(R.id.reportCategory).text.toString().trim()
        val location = view.findViewById<TextInputEditText>(R.id.reportLocation).text.toString().trim()
        val description = view.findViewById<TextInputEditText>(R.id.reportDescription).text.toString().trim()
        val categoryValid = category in categories
        val locationValid = location.isNotBlank()
        val reportValid = classifier.isValidReport(description, location)

        view.findViewById<TextInputLayout>(R.id.categoryField).error =
            if (categoryValid) null else getString(R.string.report_error_category)
        view.findViewById<TextInputLayout>(R.id.locationField).error =
            if (locationValid) null else getString(R.string.report_error_location)
        view.findViewById<TextInputLayout>(R.id.descriptionField).error =
            if (description.length >= 5) null else getString(R.string.report_error_description)

        if (!categoryValid || !reportValid) return

        val photo = getString(if (photoUri == null) R.string.report_photo_no else R.string.report_photo_yes)
        MaterialAlertDialogBuilder(requireContext())
            .setTitle(R.string.report_preview_title)
            .setMessage(getString(R.string.report_preview_body, category, location, description, photo))
            .setPositiveButton(R.string.dialog_edit, null)
            .show()
    }
}
