package com.example.umdisasteralert.map

import android.content.Intent
import android.content.res.ColorStateList
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.net.Uri
import android.os.Bundle
import android.view.MotionEvent
import android.view.View
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.content.ContextCompat
import androidx.core.view.isVisible
import androidx.fragment.app.Fragment
import androidx.fragment.app.activityViewModels
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.navigation.fragment.findNavController
import com.example.umdisasteralert.R
import com.example.umdisasteralert.data.model.HydrologySnapshot
import com.example.umdisasteralert.data.model.MonitoringSite
import com.example.umdisasteralert.utils.HydrologyPresentation
import com.example.umdisasteralert.utils.GaugeCondition
import com.example.umdisasteralert.viewmodel.EnvironmentViewModel
import com.example.umdisasteralert.viewmodel.FeedState
import com.google.android.material.button.MaterialButton
import com.google.android.material.chip.ChipGroup
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.maplibre.android.annotations.IconFactory
import org.maplibre.android.annotations.MarkerOptions
import org.maplibre.android.camera.CameraUpdateFactory
import org.maplibre.android.geometry.LatLng
import org.maplibre.android.geometry.LatLngBounds
import org.maplibre.android.maps.MapLibreMap
import org.maplibre.android.maps.MapLibreMapOptions
import org.maplibre.android.maps.MapView
import org.maplibre.android.maps.Style

private data class CampusZone(val buttonId: Int, val nameId: Int, val position: LatLng)

private sealed interface MapTarget {
    data class Zone(val zone: CampusZone) : MapTarget
    data class Gauge(val site: MonitoringSite) : MapTarget
}

@Suppress("DEPRECATION")
class MapFragment : Fragment(R.layout.fragment_map) {
    private val environment: EnvironmentViewModel by activityViewModels()

    // Landmark positions from OpenStreetMap: KL gate, DTC entrance, law faculty and KK3.
    private val zones = listOf(
        CampusZone(R.id.zoneMainGate, R.string.zone_maingate, LatLng(3.1187634, 101.6630247)),
        CampusZone(R.id.zoneDtc, R.string.zone_dtc, LatLng(3.1218932, 101.6571664)),
        CampusZone(R.id.zoneLaw, R.string.zone_law, LatLng(3.1181871, 101.6612255)),
        CampusZone(R.id.zoneKk3, R.string.zone_kk3, LatLng(3.1240182, 101.6506015))
    )
    private var activeZone = zones.first()
    private var activeGauge: MonitoringSite? = null
    private var hydrology = FeedState<HydrologySnapshot>()
    private var mapView: MapView? = null
    private var map: MapLibreMap? = null
    private val targets = mutableMapOf<Long, MapTarget>()
    private val gaugeButtons = mutableMapOf<MonitoringSite, MaterialButton>()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        CampusMapTiles.initialize(requireContext())
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        activeZone = zones.firstOrNull {
            it.buttonId == savedInstanceState?.getInt("activeZone")
        } ?: zones.first()
        val requestedStation = savedInstanceState?.getString("activeGauge")
            ?: arguments?.getString("monitoringStation")
        activeGauge = MonitoringSite.entries.firstOrNull { it.stationId == requestedStation }

        hydrology = environment.state.value.hydrology
        val nativeMap = MapView(requireContext(), MapLibreMapOptions().textureMode(true))
        mapView = nativeMap
        view.findViewById<FrameLayout>(R.id.nativeMapContainer).addView(
            nativeMap, FrameLayout.LayoutParams(-1, -1)
        )
        nativeMap.setOnTouchListener { widget, event ->
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> widget.parent.requestDisallowInterceptTouchEvent(true)
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL ->
                    widget.parent.requestDisallowInterceptTouchEvent(false)
            }
            false
        }
        nativeMap.onCreate(savedInstanceState?.getBundle("nativeMapState"))
        nativeMap.addOnDidFinishRenderingMapListener { fullyRendered ->
            if (fullyRendered) this.view?.findViewById<View>(R.id.mapLoadStatus)?.isVisible = false
        }
        nativeMap.addOnDidFailLoadingMapListener {
            this.view?.findViewById<TextView>(R.id.mapLoadStatus)?.apply {
                setText(R.string.map_error)
                isVisible = true
            }
        }
        nativeMap.getMapAsync { ready ->
            if (mapView !== nativeMap) return@getMapAsync
            ready.setStyle(Style.Builder().fromJson(CampusMapTiles.STYLE)) {
                if (mapView !== nativeMap) return@setStyle
                map = ready
                ready.setMinZoomPreference(10.0)
                ready.setMaxZoomPreference(19.0)
                ready.uiSettings.isTiltGesturesEnabled = false
                ready.setOnMarkerClickListener { marker ->
                    when (val target = targets[marker.id]) {
                        is MapTarget.Zone -> selectZone(view, target.zone, moveCamera = false)
                        is MapTarget.Gauge -> selectGauge(view, target.site, moveCamera = false)
                        null -> Unit
                    }
                    false
                }
                renderMarkers()
                if (savedInstanceState?.getBundle("nativeMapState") == null) {
                    nativeMap.post {
                        if (mapView === nativeMap) {
                            when {
                                requestedStation == "nearby" -> focusRivers()
                                activeGauge != null -> focusGauge(activeGauge!!)
                                else -> focusCampus()
                            }
                        }
                    }
                }
            }
        }

        zones.forEach { zone ->
            view.findViewById<MaterialButton>(zone.buttonId).setOnClickListener {
                selectZone(view, zone, moveCamera = true)
            }
        }
        createGaugeButtons(view)
        updateSelection(view)

        val group = view.findViewById<ChipGroup>(R.id.mapFilterGroup)
        group.setOnCheckedStateChangeListener { _, _ ->
            updateSelection(view)
            renderMarkers()
        }
        if (savedInstanceState == null && (requestedStation == "nearby" || activeGauge != null)) {
            group.check(R.id.filterFlood)
        }
        view.findViewById<View>(R.id.mapCampusCenter).setOnClickListener {
            group.check(R.id.filterAll)
            focusCampus()
        }
        view.findViewById<View>(R.id.mapRiverCenter).setOnClickListener {
            group.check(R.id.filterFlood)
            focusRivers()
        }
        view.findViewById<View>(R.id.mapZoomIn).setOnClickListener {
            map?.animateCamera(CameraUpdateFactory.zoomIn())
        }
        view.findViewById<View>(R.id.mapZoomOut).setOnClickListener {
            map?.animateCamera(CameraUpdateFactory.zoomOut())
        }
        view.findViewById<View>(R.id.mapAttribution).setOnClickListener {
            openSite("https://www.openstreetmap.org/copyright")
        }
        view.findViewById<View>(R.id.mapReportButton).setOnClickListener {
            val location = activeGauge?.stationName ?: getString(activeZone.nameId)
            val arguments = Bundle().apply { putString("initialLocation", location) }
            findNavController().navigate(R.id.reportFragment, arguments)
        }
        view.findViewById<View>(R.id.mapStationSource).setOnClickListener {
            val site = activeGauge ?: return@setOnClickListener
            val graph = if (site.rainfallOnly) "rf-graph" else "wl-graph"
            openSite("https://publicinfobanjir.water.gov.my/$graph/?stationid=${site.stationId}")
        }

        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                launch {
                    environment.state.collect { state ->
                        if (hydrology != state.hydrology) {
                            hydrology = state.hydrology
                            updateSelection(view)
                            renderMarkers()
                        }
                    }
                }
                while (true) {
                    environment.refresh()
                    delay(EnvironmentViewModel.REFRESH_INTERVAL_MILLIS)
                }
            }
        }
    }

    override fun onStart() {
        super.onStart()
        mapView?.onStart()
    }

    override fun onResume() {
        super.onResume()
        mapView?.onResume()
    }

    override fun onPause() {
        mapView?.onPause()
        super.onPause()
    }

    override fun onStop() {
        mapView?.onStop()
        super.onStop()
    }

    override fun onLowMemory() {
        super.onLowMemory()
        mapView?.onLowMemory()
    }

    override fun onSaveInstanceState(outState: Bundle) {
        outState.putInt("activeZone", activeZone.buttonId)
        outState.putString("activeGauge", activeGauge?.stationId)
        mapView?.let { widget ->
            outState.putBundle("nativeMapState", Bundle().apply { widget.onSaveInstanceState(this) })
        }
        super.onSaveInstanceState(outState)
    }

    override fun onDestroyView() {
        targets.clear()
        gaugeButtons.clear()
        map = null
        mapView?.onDestroy()
        mapView = null
        super.onDestroyView()
    }

    private fun selectZone(view: View, zone: CampusZone, moveCamera: Boolean) {
        activeZone = zone
        activeGauge = null
        if (moveCamera && view.findViewById<ChipGroup>(R.id.mapFilterGroup).checkedChipId == R.id.filterFlood) {
            view.findViewById<ChipGroup>(R.id.mapFilterGroup).check(R.id.filterAll)
        }
        updateSelection(view)
        if (moveCamera) map?.animateCamera(CameraUpdateFactory.newLatLngZoom(zone.position, 16.3))
    }

    private fun selectGauge(view: View, site: MonitoringSite, moveCamera: Boolean) {
        activeGauge = site
        if (moveCamera) {
            view.findViewById<ChipGroup>(R.id.mapFilterGroup).check(R.id.filterFlood)
            focusGauge(site)
        }
        updateSelection(view)
    }

    private fun createGaugeButtons(view: View) {
        val row = view.findViewById<LinearLayout>(R.id.mapGaugeChoices)
        MonitoringSite.entries.forEach { site ->
            val button = MaterialButton(requireContext()).apply {
                text = site.shortName
                textSize = 12f
                isAllCaps = false
                cornerRadius = dp(10)
                strokeWidth = dp(1)
                strokeColor = ColorStateList.valueOf(ContextCompat.getColor(context, R.color.line))
                layoutParams = LinearLayout.LayoutParams(-2, -2).apply { marginEnd = dp(5) }
                setOnClickListener { selectGauge(view, site, moveCamera = true) }
            }
            gaugeButtons[site] = button
            row.addView(button)
        }
    }

    private fun updateSelection(view: View) {
        val context = requireContext()
        val group = view.findViewById<ChipGroup>(R.id.mapFilterGroup)
        val filter = when (group.checkedChipId) {
            R.id.filterFlood -> R.string.filter_flood
            R.id.filterDrain -> R.string.filter_drain
            R.id.filterOther -> R.string.filter_other
            else -> R.string.map_all_hazards
        }
        styleButton(view.findViewById(R.id.mapCampusCenter), group.checkedChipId != R.id.filterFlood)
        styleButton(view.findViewById(R.id.mapRiverCenter), group.checkedChipId == R.id.filterFlood)
        zones.forEach { zone ->
            styleButton(view.findViewById(zone.buttonId), activeGauge == null && zone == activeZone)
        }
        gaugeButtons.forEach { (site, button) -> styleButton(button, activeGauge == site) }

        val site = activeGauge
        val heading = view.findViewById<TextView>(R.id.selectedZone)
        val subheading = view.findViewById<TextView>(R.id.selectedHazards)
        val status = view.findViewById<TextView>(R.id.mapSelectionStatus)
        val details = view.findViewById<TextView>(R.id.mapSelectionDetails)
        view.findViewById<View>(R.id.mapStationSource).isVisible = site != null

        if (site == null) {
            heading.setText(activeZone.nameId)
            subheading.setText(filter)
            status.setText(R.string.map_data_unavailable)
            status.setTextColor(ContextCompat.getColor(context, R.color.muted))
            details.setText(R.string.map_zone_details)
        } else {
            val reading = hydrology.data?.reading(site)
            val condition = HydrologyPresentation.condition(reading, hydrology.failed)
            heading.text = site.stationName
            subheading.text = if (site.rainfallOnly) getString(R.string.campus_rain_location)
                else getString(R.string.gauge_distance, HydrologyPresentation.distanceKm(site, reading))
            status.text = getString(R.string.gauge_status_detail,
                HydrologyPresentation.value(context, reading),
                getString(HydrologyPresentation.status(condition)))
            status.setTextColor(ContextCompat.getColor(context, HydrologyPresentation.color(condition)))
            details.text = buildString {
                append(HydrologyPresentation.time(context, reading))
                if (reading?.trend != null && !site.rainfallOnly) {
                    append("\n")
                    append(getString(R.string.gauge_trend, reading.trend))
                }
                append("\n")
                append(getString(R.string.gauge_source_time))
                if (site.rainfallOnly) append(" · rainfall only")
            }
        }
    }

    private fun styleButton(button: MaterialButton, selected: Boolean) {
        val context = requireContext()
        button.backgroundTintList = ColorStateList.valueOf(
            ContextCompat.getColor(context, if (selected) R.color.navy else R.color.surface)
        )
        val foreground = ContextCompat.getColor(context, if (selected) R.color.white else R.color.ink)
        button.setTextColor(foreground)
        button.iconTint = ColorStateList.valueOf(foreground)
        button.isSelected = selected
    }

    private fun focusCampus() {
        val points = zones.map { it.position } + position(MonitoringSite.CAMPUS_RAIN)
        val bounds = LatLngBounds.Builder().includes(points).build()
        map?.animateCamera(CameraUpdateFactory.newLatLngBounds(bounds, dp(44)))
    }

    private fun focusRivers() {
        val points = MonitoringSite.entries.map { position(it) } +
            LatLng(HydrologyPresentation.CAMPUS_LATITUDE, HydrologyPresentation.CAMPUS_LONGITUDE)
        val bounds = LatLngBounds.Builder().includes(points).build()
        map?.animateCamera(CameraUpdateFactory.newLatLngBounds(bounds, dp(46), dp(42), dp(46), dp(38)))
    }

    private fun focusGauge(site: MonitoringSite) {
        map?.animateCamera(CameraUpdateFactory.newLatLngZoom(position(site), 15.6))
    }

    private fun position(site: MonitoringSite): LatLng {
        val reading = hydrology.data?.reading(site)
        return LatLng(reading?.latitude ?: site.latitude, reading?.longitude ?: site.longitude)
    }

    private fun renderMarkers() {
        val ready = map ?: return
        val root = view ?: return
        val filter = root.findViewById<ChipGroup>(R.id.mapFilterGroup).checkedChipId
        ready.clear()
        targets.clear()
        val context = requireContext()
        if (filter != R.id.filterFlood) {
            zones.forEach { zone ->
                val marker = ready.addMarker(MarkerOptions()
                    .position(zone.position)
                    .title(getString(zone.nameId))
                    .icon(markerIcon(R.color.navy, R.drawable.ic_location)))
                targets[marker.id] = MapTarget.Zone(zone)
            }
        }
        if (filter == R.id.filterAll || filter == R.id.filterFlood || filter == View.NO_ID) {
            MonitoringSite.entries.forEach { site ->
                val reading = hydrology.data?.reading(site)
                val condition = HydrologyPresentation.condition(reading, hydrology.failed)
                val current = condition in listOf(GaugeCondition.NORMAL, GaugeCondition.ALERT,
                    GaugeCondition.WARNING, GaugeCondition.DANGER, GaugeCondition.RAIN)
                val markerLabel = if (current) HydrologyPresentation.value(context, reading)
                    else getString(R.string.gauge_missing_value)
                val marker = ready.addMarker(MarkerOptions()
                    .position(position(site))
                    .title(site.shortName)
                    .snippet(getString(R.string.gauge_status_detail,
                        HydrologyPresentation.value(context, reading),
                        getString(HydrologyPresentation.status(condition))) + "\n" +
                        HydrologyPresentation.time(context, reading))
                    .icon(gaugeMarkerIcon(markerLabel, HydrologyPresentation.color(condition))))
                targets[marker.id] = MapTarget.Gauge(site)
            }
        }
    }

    private fun markerIcon(colorId: Int, drawableId: Int): org.maplibre.android.annotations.Icon {
        val size = dp(32)
        val bitmap = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        bitmap.density = resources.displayMetrics.densityDpi
        val canvas = Canvas(bitmap)
        val center = size / 2f
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        paint.color = ContextCompat.getColor(requireContext(), colorId)
        canvas.drawCircle(center, center, center - dp(2), paint)
        paint.color = android.graphics.Color.WHITE
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = dp(2).toFloat()
        canvas.drawCircle(center, center, center - dp(2), paint)
        val glyph = ContextCompat.getDrawable(requireContext(), drawableId)?.mutate()
        glyph?.setTint(android.graphics.Color.WHITE)
        glyph?.setBounds(dp(8), dp(8), size - dp(8), size - dp(8))
        glyph?.draw(canvas)
        return IconFactory.getInstance(requireContext()).fromBitmap(bitmap)
    }

    private fun gaugeMarkerIcon(label: String, colorId: Int): org.maplibre.android.annotations.Icon {
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
            textSize = dp(12).toFloat()
            textAlign = Paint.Align.CENTER
        }
        val width = (paint.measureText(label) + dp(18)).toInt().coerceAtLeast(dp(38))
        val height = dp(28)
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        bitmap.density = resources.displayMetrics.densityDpi
        val canvas = Canvas(bitmap)
        val bounds = RectF(dp(1).toFloat(), dp(1).toFloat(), (width - dp(1)).toFloat(), (height - dp(1)).toFloat())
        paint.color = ContextCompat.getColor(requireContext(), colorId)
        canvas.drawRoundRect(bounds, dp(9).toFloat(), dp(9).toFloat(), paint)
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = dp(1).toFloat()
        paint.color = android.graphics.Color.WHITE
        canvas.drawRoundRect(bounds, dp(9).toFloat(), dp(9).toFloat(), paint)
        paint.style = Paint.Style.FILL
        canvas.drawText(label, width / 2f, height / 2f - (paint.ascent() + paint.descent()) / 2f, paint)
        return IconFactory.getInstance(requireContext()).fromBitmap(bitmap)
    }

    private fun openSite(url: String) {
        runCatching { startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))) }
    }

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()
}
