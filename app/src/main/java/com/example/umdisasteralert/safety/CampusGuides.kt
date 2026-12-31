package com.example.umdisasteralert.safety

import android.content.DialogInterface
import android.view.View
import android.widget.*
import androidx.appcompat.app.AlertDialog
import androidx.fragment.app.Fragment
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.lifecycleScope
import com.example.umdisasteralert.CurrentSession
import com.example.umdisasteralert.data.remote.SupabaseException
import com.example.umdisasteralert.data.repository.SafetyGuideRepository
import com.example.umdisasteralert.data.repository.CampusGuide
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import java.net.URI

internal class CampusGuides(private val host: Fragment, private val managing: Boolean) {
    private val owner = host.viewLifecycleOwner
    private val context = host.requireContext()
    private var active: AlertDialog? = null
    private var busy = false

    fun bind(button: View) {
        button.isEnabled = !managing || CurrentSession.session?.isAdmin == true
        button.setOnClickListener { load() }
        owner.lifecycle.addObserver(object : DefaultLifecycleObserver {
            override fun onDestroy(owner: LifecycleOwner) {
                active?.dismiss()
                active = null
            }
        })
    }

    private fun display(dialog: AlertDialog) {
        active?.dismiss()
        active = dialog
        dialog.show()
    }

    private fun toast(text: String) = Toast.makeText(context, text, Toast.LENGTH_LONG).show()

    private fun error(e: Exception) {
        val code = (e as? SupabaseException)?.statusCode
        toast(when (code) {
            401 -> "Session expired. Sign in again."
            403 -> "Access denied. Check your account permissions."
            else -> "Could not confirm the request" + (code?.let { " (HTTP $it)" } ?: "") +
                ". Refresh the list before retrying."
        })
    }

    private fun load() {
        if (busy) return
        val session = CurrentSession.session ?: return
        if (managing && !session.isAdmin) return
        busy = true
        owner.lifecycleScope.launch {
            try {
                val rows = SafetyGuideRepository.list(session, managing)
                if (host.isResumed && CurrentSession.session === session) showList(rows)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                error(e)
            } finally { busy = false }
        }
    }

    private fun showList(rows: List<CampusGuide>) {
        val builder = AlertDialog.Builder(context)
            .setTitle(if (managing) "Manage safety guides" else "Campus safety guides")
            .setNegativeButton("Close", null)
            .setNeutralButton("Refresh") { _, _ -> load() }
        if (managing) builder.setPositiveButton("Create") { _, _ -> edit(null) }
        if (rows.isEmpty()) builder.setMessage("No safety guides available.")
        else {
            val labels = rows.map {
                val state = when {
                    !managing -> ""
                    !it.published -> "Draft · "
                    else -> "Published · "
                }
                state + it.category + " · " + it.title
            }
            builder.setItems(labels.toTypedArray()) { _, index ->
                val row = rows[index]
                if (managing) edit(row) else {
                    val source = row.source?.let { "\n\nSource: " + it }.orEmpty()
                    val details = AlertDialog.Builder(context).setTitle(row.title)
                        .setMessage(row.category + "\n\n" + row.content + source)
                        .setPositiveButton("Back") { _, _ -> load() }.create()
                    display(details)
                    details.findViewById<TextView>(android.R.id.message)?.setTextIsSelectable(true)
                }
            }
        }
        display(builder.create())
    }

    private fun edit(old: CampusGuide?) {
        if (!managing || CurrentSession.session?.isAdmin != true) return
        val pad = (20 * context.resources.displayMetrics.density).toInt()
        val form = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(pad, 0, pad, pad / 2)
        }
        fun field(label: String, initial: String, single: Boolean = true): EditText {
            form.addView(TextView(context).apply { text = label })
            return EditText(context).apply {
                setSingleLine(single)
                if (!single) minLines = 3
                setText(initial)
                form.addView(this)
            }
        }
        val title = field("Title", old?.title.orEmpty())
        val content = field("Content", old?.content.orEmpty(), false)
        val category = field("Category", old?.category.orEmpty())
        val source = field("Source URL (optional)", old?.source.orEmpty())
        val published = CheckBox(context).apply {
            text = "Published · visible to students"
            isChecked = old?.published == true
            form.addView(this)
        }
        val editor = AlertDialog.Builder(context)
            .setTitle(if (old == null) "New safety guide" else "Edit safety guide")
            .setView(ScrollView(context).apply { addView(form) })
            .setNegativeButton("Cancel", null).setPositiveButton("Save", null)
        if (old != null) editor.setNeutralButton("Delete", null)
        val dialog = editor.create()
        display(dialog)
        dialog.getButton(DialogInterface.BUTTON_POSITIVE).setOnClickListener {
            val name = title.text.toString().trim()
            val body = content.text.toString().trim()
            if (name.isBlank()) { title.error = "Enter a title"; return@setOnClickListener }
            if (body.isBlank()) { content.error = "Enter guide content"; return@setOnClickListener }
            val group = category.text.toString().trim()
            if (group.isBlank()) {
                category.error = "Enter a category"
                return@setOnClickListener
            }
            val url = source.text.toString().trim().ifEmpty { null }
            if (url != null && !runCatching {
                    val uri = URI(url)
                    uri.scheme?.lowercase() in listOf("https", "http") && uri.host != null
                }.getOrDefault(false)) {
                source.error = "Enter a full web address or leave blank"
                return@setOnClickListener
            }
            val entry = CampusGuide(old?.id.orEmpty(), name, body,
                group, published.isChecked, url)
            change(dialog, entry, false)
        }
        if (old != null) dialog.getButton(DialogInterface.BUTTON_NEUTRAL).setOnClickListener {
            val confirm = AlertDialog.Builder(context).setTitle("Delete safety guide?")
                .setMessage(old.title + "\n\nThis permanently removes this safety guide.")
                .setNegativeButton("Cancel", null).setPositiveButton("Delete", null).create()
            display(confirm)
            confirm.getButton(DialogInterface.BUTTON_POSITIVE).setOnClickListener {
                change(confirm, old, true)
            }
        }
    }

    private fun change(dialog: AlertDialog, entry: CampusGuide, deleting: Boolean) {
        val session = CurrentSession.session ?: return
        if (!managing || !session.isAdmin || busy) return
        busy = true
        val buttons = listOf(-1, -2, -3).mapNotNull { dialog.getButton(it) }
        buttons.forEach { it.isEnabled = false }
        dialog.setCancelable(false)
        owner.lifecycleScope.launch {
            try {
                if (deleting) SafetyGuideRepository.delete(session, entry.id)
                else SafetyGuideRepository.save(session, entry, entry.id.isEmpty())
                dialog.dismiss()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                error(e)
                return@launch
            } finally {
                busy = false
                buttons.forEach { it.isEnabled = true }
                dialog.setCancelable(true)
            }
            if (host.isResumed && CurrentSession.session === session) load()
        }
    }
}
