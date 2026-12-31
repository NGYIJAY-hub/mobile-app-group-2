package com.example.umdisasteralert.alerts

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
import com.example.umdisasteralert.data.repository.AnnouncementRepository
import com.example.umdisasteralert.data.repository.CampusAnnouncement
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.*

internal class CampusAnnouncements(private val host: Fragment, private val managing: Boolean) {
    private val owner = host.viewLifecycleOwner
    private val context = host.requireContext()
    private val priorities = listOf("LOW", "NORMAL", "HIGH", "EMERGENCY")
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

    private fun time(pattern: String, zone: String) = SimpleDateFormat(pattern, Locale.US).apply {
        timeZone = TimeZone.getTimeZone(zone)
        isLenient = false
    }

    private fun local() = time("yyyy-MM-dd HH:mm", "Asia/Kuala_Lumpur")
    private fun expiry(value: String?): Date? {
        if (value == null) return null
        val clean = value.replace(Regex("""[.][0-9]+"""), "")
            .replace("Z", "+0000").replace(Regex("""([+-][0-9]{2}):([0-9]{2})$"""), "$1$2")
        return runCatching { time("yyyy-MM-dd'T'HH:mm:ssZ", "UTC").parse(clean) }.getOrNull()
    }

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
                val rows = AnnouncementRepository.list(session, managing)
                if (host.isResumed && CurrentSession.session === session) showList(rows)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                error(e)
            } finally { busy = false }
        }
    }

    private fun showList(rows: List<CampusAnnouncement>) {
        val builder = AlertDialog.Builder(context)
            .setTitle(if (managing) "Manage announcements" else "Campus announcements")
            .setNegativeButton("Close", null)
            .setNeutralButton("Refresh") { _, _ -> load() }
        if (managing) builder.setPositiveButton("Create") { _, _ -> edit(null) }
        if (rows.isEmpty()) builder.setMessage("No announcements available.")
        else {
            val labels = rows.map {
                val state = when {
                    !managing -> ""
                    !it.published -> "Draft · "
                    expiry(it.expiry)?.before(Date()) == true -> "Expired · "
                    else -> "Published · "
                }
                state + it.priority + " · " + it.title
            }
            builder.setItems(labels.toTypedArray()) { _, index ->
                val row = rows[index]
                if (managing) edit(row) else {
                    val until = expiry(row.expiry)
                    if (until != null && !until.after(Date())) {
                        toast("This announcement has expired.")
                        load()
                    } else {
                        val end = until?.let { "\n\nExpires " + local().format(it) + " MYT" }.orEmpty()
                        display(AlertDialog.Builder(context).setTitle(row.title)
                            .setMessage(row.priority + "\n\n" + row.content + end)
                            .setPositiveButton("Back") { _, _ -> load() }.create())
                    }
                }
            }
        }
        display(builder.create())
    }

    private fun edit(old: CampusAnnouncement?) {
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
        val content = field("Message", old?.content.orEmpty(), false)
        form.addView(TextView(context).apply { text = "Priority" })
        val priority = Spinner(context).apply {
            adapter = ArrayAdapter(context, android.R.layout.simple_spinner_dropdown_item, priorities)
            setSelection(priorities.indexOf(old?.priority ?: "NORMAL").coerceAtLeast(0))
            form.addView(this)
        }
        val original = expiry(old?.expiry)?.let { local().format(it) }.orEmpty()
        val until = field("Expiry in MYT (optional)", original)
        until.hint = "yyyy-MM-dd HH:mm"
        val published = CheckBox(context).apply {
            text = "Published · visible to students until expiry"
            isChecked = old?.published == true
            form.addView(this)
        }
        val editor = AlertDialog.Builder(context)
            .setTitle(if (old == null) "New announcement" else "Edit announcement")
            .setView(ScrollView(context).apply { addView(form) })
            .setNegativeButton("Cancel", null).setPositiveButton("Save", null)
        if (old != null) editor.setNeutralButton("Delete", null)
        val dialog = editor.create()
        display(dialog)
        dialog.getButton(DialogInterface.BUTTON_POSITIVE).setOnClickListener {
            val name = title.text.toString().trim()
            val body = content.text.toString().trim()
            if (name.isBlank()) { title.error = "Enter a title"; return@setOnClickListener }
            if (body.isBlank()) { content.error = "Enter a message"; return@setOnClickListener }
            val input = until.text.toString().trim()
            val date = runCatching { local().parse(input) }.getOrNull()
            if (input.isNotEmpty() && (date == null || local().format(date) != input)) {
                until.error = "Use yyyy-MM-dd HH:mm"
                return@setOnClickListener
            }
            if (published.isChecked && date != null && !date.after(Date())) {
                until.error = "Choose a future time or clear the expiry"
                return@setOnClickListener
            }
            val iso = if (input == original) old?.expiry else date?.let {
                time("yyyy-MM-dd'T'HH:mm:ss'Z'", "UTC").format(it)
            }
            val entry = CampusAnnouncement(old?.id.orEmpty(), name, body,
                priority.selectedItem.toString(), published.isChecked, iso)
            change(dialog, entry, false)
        }
        if (old != null) dialog.getButton(DialogInterface.BUTTON_NEUTRAL).setOnClickListener {
            val confirm = AlertDialog.Builder(context).setTitle("Delete announcement?")
                .setMessage(old.title + "\n\nThis permanently removes this announcement.")
                .setNegativeButton("Cancel", null).setPositiveButton("Delete", null).create()
            display(confirm)
            confirm.getButton(DialogInterface.BUTTON_POSITIVE).setOnClickListener {
                change(confirm, old, true)
            }
        }
    }

    private fun change(dialog: AlertDialog, entry: CampusAnnouncement, deleting: Boolean) {
        val session = CurrentSession.session ?: return
        if (!managing || !session.isAdmin || busy) return
        busy = true
        val buttons = listOf(-1, -2, -3).mapNotNull { dialog.getButton(it) }
        buttons.forEach { it.isEnabled = false }
        dialog.setCancelable(false)
        owner.lifecycleScope.launch {
            try {
                if (deleting) AnnouncementRepository.delete(session, entry.id)
                else AnnouncementRepository.save(session, entry, entry.id.isEmpty())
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
