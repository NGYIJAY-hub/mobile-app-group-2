package com.example.umdisasteralert.alerts

import android.content.Context
import android.graphics.Typeface
import android.widget.LinearLayout
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.core.view.isVisible
import com.example.umdisasteralert.CurrentSession
import com.example.umdisasteralert.data.repository.InboxNotice
import com.example.umdisasteralert.data.repository.NotificationRepository
import com.example.umdisasteralert.data.remote.SupabaseException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.TimeZone
import android.os.Bundle
import android.view.View
import android.widget.CompoundButton
import android.widget.TextView
import androidx.fragment.app.Fragment
import androidx.fragment.app.activityViewModels
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.example.umdisasteralert.R
import com.example.umdisasteralert.utils.EnvironmentPresentation
import com.example.umdisasteralert.viewmodel.EnvironmentViewModel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

class AlertsFragment : Fragment(R.layout.fragment_alerts) {
    private val environment: EnvironmentViewModel by activityViewModels()

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        bindInbox(view)
        CampusAnnouncements(this, false).bind(view.findViewById(R.id.campusAnnouncements))
        val preferences = requireContext().getSharedPreferences("alert_preferences", Context.MODE_PRIVATE)
        val controls = mapOf(
            R.id.prefFlood to "flooding",
            R.id.prefRain to "heavy_rain",
            R.id.prefHaze to "haze",
            R.id.prefMainGate to "main_gate",
            R.id.prefDtc to "dtc"
        )

        for ((id, key) in controls) {
            val control = view.findViewById<CompoundButton>(id)
            control.isChecked = preferences.getBoolean(key, true)
            control.setOnCheckedChangeListener { _, enabled ->
                val editor = preferences.edit()
                editor.putBoolean(key, enabled)
                editor.apply()
            }
        }

        view.findViewById<View>(R.id.readNationalNoticesButton).setOnClickListener {
            EnvironmentPresentation.showWarnings(requireContext(), environment.state.value.warnings)
        }
        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                launch {
                    environment.state.collect { state ->
                        view.findViewById<TextView>(R.id.alertFeedValue).text =
                            EnvironmentPresentation.warningsStatus(requireContext(), state.warnings, state.refreshing)
                        view.findViewById<TextView>(R.id.alertFeedDetails).text =
                            EnvironmentPresentation.warningsDetails(requireContext(), state.warnings)
                    }
                }
                while (true) {
                    environment.refresh()
                    delay(EnvironmentViewModel.REFRESH_INTERVAL_MILLIS)
                }
            }
        }
    }

    private fun displayTime(value: String): String {
        val normalized = value.replace(Regex("""[.][0-9]+"""), "")
            .replace("Z", "+0000").replace(Regex("""([+-][0-9]{2}):([0-9]{2})$"""), "$1$2")
        return try {
            val date = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ssZ", Locale.US)
                .parse(normalized) ?: return value
            SimpleDateFormat("dd MMM yyyy, HH:mm 'MYT'", Locale.ENGLISH).apply {
                timeZone = TimeZone.getTimeZone("Asia/Kuala_Lumpur")
            }.format(date)
        } catch (_: java.text.ParseException) {
            value
        }
    }

    private fun bindInbox(root: View) {
        val status = root.findViewById<TextView>(R.id.inboxStatus)
        val refresh = root.findViewById<View>(R.id.inboxRefresh)
        val more = root.findViewById<View>(R.id.inboxMore)
        val list = root.findViewById<LinearLayout>(R.id.inboxItems)
        val owner = viewLifecycleOwner
        val context = root.context
        val unit = resources.displayMetrics.density
        fun dp(n: Int) = (n * unit).toInt()
        var rows = emptyList<InboxNotice>()
        var limit = 10
        var task: Job? = null
        var account: String? = null
        var dialog: AlertDialog? = null

        fun clear() {
            list.removeAllViews()
            rows = emptyList()
            more.isVisible = false
            limit = 10
        }

        fun render() {
            list.removeAllViews()
            status.text = if (rows.isEmpty()) getString(R.string.inbox_empty)
                else getString(R.string.inbox_count, rows.count { !it.read }, rows.size)
            more.isVisible = rows.size > limit
            for (item in rows.take(limit)) {
                val card = LinearLayout(context).apply {
                    orientation = LinearLayout.VERTICAL
                    setPadding(dp(16), dp(14), dp(16), dp(14))
                    setBackgroundResource(R.drawable.bg_card)
                    isFocusable = true
                }
                fun line(value: String, size: Float, color: Int, bold: Boolean = false) {
                    card.addView(TextView(context).apply {
                        text = value
                        textSize = size
                        setTextColor(context.getColor(color))
                        if (bold) setTypeface(typeface, Typeface.BOLD)
                        setPadding(0, dp(2), 0, dp(2))
                    })
                }
                val time = displayTime(item.createdAt)
                val label = getString(if (item.read) R.string.inbox_read else R.string.inbox_unread)
                line("$label  •  $time", 13f, if (item.read) R.color.muted else R.color.blue, !item.read)
                line(item.title, 16f, R.color.ink, !item.read)
                line(item.message.take(140) + if (item.message.length > 140) "…" else "", 14f, R.color.ink)
                card.setOnClickListener {
                    val session = CurrentSession.session ?: return@setOnClickListener
                    if (session.userId != account || task?.isActive == true || !isResumed)
                        return@setOnClickListener
                    dialog?.dismiss()
                    dialog = AlertDialog.Builder(requireContext())
                        .setTitle(item.title)
                        .setMessage(time + "\n\n" + item.message)
                        .setPositiveButton(R.string.dialog_close, null).show()
                    if (!item.read) {
                        refresh.isEnabled = false
                        task = owner.lifecycleScope.launch {
                            try {
                                NotificationRepository.markRead(session, item.id)
                                if (CurrentSession.session === session) {
                                    rows = rows.map { if (it.id == item.id) it.copy(read = true) else it }
                                    render()
                                }
                            } catch (e: CancellationException) {
                                throw e
                            } catch (_: Exception) {
                                Toast.makeText(context, R.string.inbox_save_error, Toast.LENGTH_LONG).show()
                            } finally {
                                refresh.isEnabled = true
                            }
                        }
                    }
                }
                list.addView(card, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(10) })
            }
        }

        fun reload() {
            if (task?.isActive == true) return
            val session = CurrentSession.session
            if (session == null || account != session.userId) clear()
            account = session?.userId
            if (session == null) {
                status.setText(R.string.inbox_session)
                return
            }
            refresh.isEnabled = false
            more.isEnabled = false
            status.setText(R.string.inbox_loading)
            task = owner.lifecycleScope.launch {
                try {
                    val result = NotificationRepository.history(session)
                    if (CurrentSession.session !== session) {
                        clear()
                        status.setText(R.string.inbox_session)
                        return@launch
                    }
                    rows = result
                    render()
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    clear()
                    status.setText(if (e is SupabaseException && e.statusCode == 401)
                        R.string.inbox_session else R.string.inbox_error)
                } finally {
                    refresh.isEnabled = true
                    more.isEnabled = true
                }
            }
        }

        refresh.setOnClickListener { reload() }
        more.setOnClickListener { limit += 10; render() }
        owner.lifecycleScope.launch {
            owner.repeatOnLifecycle(Lifecycle.State.RESUMED) {
                try {
                    reload()
                    kotlinx.coroutines.awaitCancellation()
                } finally {
                    dialog?.dismiss()
                    dialog = null
                }
            }
        }
    }
}
