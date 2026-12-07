package com.example.core

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.location.Address
import android.location.Geocoder
import android.location.Location
import android.location.LocationManager
import android.net.Uri
import android.os.Build
import android.os.Looper
import androidx.core.content.ContextCompat
import com.google.android.gms.location.CurrentLocationRequest
import com.google.android.gms.location.Granularity
import com.google.android.gms.location.LocationCallback
import com.google.android.gms.location.LocationRequest
import com.google.android.gms.location.LocationResult
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.LocationSettingsRequest
import com.google.android.gms.location.Priority
import com.google.android.gms.tasks.CancellationTokenSource
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.util.Locale
import kotlin.coroutines.resume

data class ApproxLocation(
    val lat: Double,
    val lng: Double,
    val timestampMillis: Long,
    val accuracyMeters: Float? = null,
    val geocodedAddress: String? = null,
    val subLocality: String? = null,
    val locality: String? = null,
    val postalCode: String? = null,
    val isPrecise: Boolean = false,
    val isEmulatorDefaultGps: Boolean = false,
    val source: String = "Google Fused Location",
)

data class LocationApiDiagnostics(
    val fineLocationGranted: Boolean,
    val coarseLocationGranted: Boolean,
    val deviceLocationEnabled: Boolean,
    val geocoderAvailable: Boolean,
    val isEmulatorDevice: Boolean,
)

object LocationHelper {

    fun hasFineLocationPermission(context: Context): Boolean {
        return ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_FINE_LOCATION,
        ) == PackageManager.PERMISSION_GRANTED
    }

    fun hasCoarseLocationPermission(context: Context): Boolean {
        return ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_COARSE_LOCATION,
        ) == PackageManager.PERMISSION_GRANTED
    }

    fun hasLocationPermission(context: Context): Boolean {
        return hasFineLocationPermission(context) || hasCoarseLocationPermission(context)
    }

    fun isDeviceLocationEnabled(context: Context): Boolean {
        val manager = context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager ?: return false
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            manager.isLocationEnabled
        } else {
            @Suppress("DEPRECATION")
            manager.isProviderEnabled(LocationManager.GPS_PROVIDER) ||
                manager.isProviderEnabled(LocationManager.NETWORK_PROVIDER)
        }
    }

    fun isRunningOnEmulator(): Boolean {
        val fingerprint = Build.FINGERPRINT.lowercase(Locale.US)
        val model = Build.MODEL.lowercase(Locale.US)
        val manufacturer = Build.MANUFACTURER.lowercase(Locale.US)
        val brand = Build.BRAND.lowercase(Locale.US)
        val device = Build.DEVICE.lowercase(Locale.US)
        val product = Build.PRODUCT.lowercase(Locale.US)
        val hardware = Build.HARDWARE.lowercase(Locale.US)
        return fingerprint.startsWith("generic") ||
            fingerprint.startsWith("unknown") ||
            fingerprint.contains("emulator") ||
            model.contains("google_sdk") ||
            model.contains("emulator") ||
            model.contains("android sdk built for") ||
            manufacturer.contains("genymotion") ||
            (brand.startsWith("generic") && device.startsWith("generic")) ||
            product.contains("sdk_gphone") ||
            product.contains("emulator") ||
            hardware.contains("goldfish") ||
            hardware.contains("ranchu")
    }

    private fun isMountainViewEmulatorDefault(lat: Double, lng: Double): Boolean {
        if (!isRunningOnEmulator()) return false
        return ShirpurServiceability.haversineKm(lat, lng, 37.4220, -122.0840) <= 5.0
    }

    fun inspectDiagnostics(context: Context): LocationApiDiagnostics {
        return LocationApiDiagnostics(
            fineLocationGranted = hasFineLocationPermission(context),
            coarseLocationGranted = hasCoarseLocationPermission(context),
            deviceLocationEnabled = isDeviceLocationEnabled(context),
            geocoderAvailable = Geocoder.isPresent(),
            isEmulatorDevice = isRunningOnEmulator(),
        )
    }

    @SuppressLint("MissingPermission")
    fun getLastApproximateLocation(context: Context): ApproxLocation? {
        if (!hasLocationPermission(context)) return null
        val manager = context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager ?: return null
        val providers = listOf(
            LocationManager.GPS_PROVIDER,
            LocationManager.NETWORK_PROVIDER,
            LocationManager.PASSIVE_PROVIDER,
        )
        var best: Location? = null
        for (p in providers) {
            val loc = runCatching { manager.getLastKnownLocation(p) }.getOrNull() ?: continue
            if (best == null || loc.time > best.time) best = loc
        }
        return best?.let {
            val emuDefault = isMountainViewEmulatorDefault(it.latitude, it.longitude)
            ApproxLocation(
                lat = it.latitude,
                lng = it.longitude,
                timestampMillis = it.time,
                accuracyMeters = if (it.hasAccuracy()) it.accuracy else null,
                isPrecise = hasFineLocationPermission(context),
                isEmulatorDefaultGps = emuDefault,
                source = if (emuDefault) "Emulator Virtual GPS (CA Default)" else "Device GPS Cache",
            )
        }
    }

    @SuppressLint("MissingPermission")
    suspend fun detectCurrentLocation(context: Context): ApproxLocation? {
        if (!hasLocationPermission(context)) return null

        val fineGranted = hasFineLocationPermission(context)
        val fusedClient = runCatching {
            LocationServices.getFusedLocationProviderClient(context)
        }.getOrNull()

        var rawLocation: Location? = null
        var sourceLabel = if (fineGranted) "Google Fused GPS (High Accuracy)" else "Google Fused Location (Approximate)"

        if (fusedClient != null) {
            val priority = if (fineGranted) Priority.PRIORITY_HIGH_ACCURACY else Priority.PRIORITY_BALANCED_POWER_ACCURACY
            val granularity = if (fineGranted) Granularity.GRANULARITY_FINE else Granularity.GRANULARITY_PERMISSION_LEVEL

            // Check Play Services Location Settings (safe diagnostic, non-fatal if GMS is absent)
            val settingsRequest = LocationSettingsRequest.Builder()
                .addLocationRequest(LocationRequest.Builder(priority, 2_000L).build())
                .build()
            runCatching {
                LocationServices.getSettingsClient(context).checkLocationSettings(settingsRequest).await()
            }

            // Force a fresh location reading (maxUpdateAgeMillis = 0) instead of stale cached coordinates
            val currentRequest = CurrentLocationRequest.Builder()
                .setPriority(priority)
                .setGranularity(granularity)
                .setMaxUpdateAgeMillis(0L)
                .setDurationMillis(8_000L)
                .build()
            val cts = CancellationTokenSource()
            rawLocation = withTimeoutOrNull(9_000L) {
                runCatching {
                    fusedClient.getCurrentLocation(currentRequest, cts.token).await()
                }.getOrNull()
            }
            if (rawLocation == null) {
                cts.cancel()
            }

            // If GPS is still warming up or accuracy is > 100m on fine mode, wait briefly for a sharper fix
            if (fineGranted && (rawLocation == null || (rawLocation.hasAccuracy() && rawLocation.accuracy > 100f))) {
                val activeFix = requestFreshFusedFix(fusedClient)
                if (activeFix != null) {
                    val existingAcc = rawLocation?.takeIf { it.hasAccuracy() }?.accuracy ?: Float.MAX_VALUE
                    val newAcc = activeFix.takeIf { it.hasAccuracy() }?.accuracy ?: Float.MAX_VALUE
                    if (rawLocation == null || newAcc <= existingAcc) {
                        rawLocation = activeFix
                        sourceLabel = "Google Fused GPS (Live Fix)"
                    }
                }
            }

            if (rawLocation == null) {
                rawLocation = runCatching { fusedClient.lastLocation.await() }.getOrNull()
                if (rawLocation != null) {
                    sourceLabel = "Google Fused Last Location"
                }
            }
        }

        val fallback = if (rawLocation == null) {
            sourceLabel = "Device GPS"
            getLastApproximateLocation(context)
        } else null

        val lat = rawLocation?.latitude ?: fallback?.lat ?: return null
        val lng = rawLocation?.longitude ?: fallback?.lng ?: return null
        val time = rawLocation?.time ?: fallback?.timestampMillis ?: System.currentTimeMillis()
        val accuracy = rawLocation?.takeIf { it.hasAccuracy() }?.accuracy ?: fallback?.accuracyMeters

        val address = reverseGeocode(context, lat, lng)
        val formattedAddress = address?.let { formatAddress(it) }
        val emuDefault = isMountainViewEmulatorDefault(lat, lng)

        return ApproxLocation(
            lat = lat,
            lng = lng,
            timestampMillis = time,
            accuracyMeters = accuracy,
            geocodedAddress = formattedAddress,
            subLocality = address?.subLocality ?: address?.featureName,
            locality = address?.locality ?: address?.subAdminArea,
            postalCode = address?.postalCode,
            isPrecise = fineGranted,
            isEmulatorDefaultGps = emuDefault,
            source = if (emuDefault) "Emulator Virtual GPS (CA Default)" else sourceLabel,
        )
    }

    @SuppressLint("MissingPermission")
    private suspend fun requestFreshFusedFix(
        fusedClient: com.google.android.gms.location.FusedLocationProviderClient,
    ): Location? = withTimeoutOrNull(6_000L) {
        suspendCancellableCoroutine { cont ->
            val request = LocationRequest.Builder(Priority.PRIORITY_HIGH_ACCURACY, 1_000L)
                .setMinUpdateIntervalMillis(500L)
                .setMaxUpdates(3)
                .setWaitForAccurateLocation(true)
                .build()
            var bestFix: Location? = null
            val callback = object : LocationCallback() {
                override fun onLocationResult(result: LocationResult) {
                    for (loc in result.locations) {
                        if (bestFix == null || !bestFix!!.hasAccuracy() || (loc.hasAccuracy() && loc.accuracy < bestFix!!.accuracy)) {
                            bestFix = loc
                        }
                    }
                    val acc = bestFix?.takeIf { it.hasAccuracy() }?.accuracy ?: Float.MAX_VALUE
                    if (acc <= 40f && cont.isActive) {
                        fusedClient.removeLocationUpdates(this)
                        cont.resume(bestFix)
                    }
                }
            }
            fusedClient.requestLocationUpdates(request, callback, Looper.getMainLooper())
                .addOnFailureListener {
                    if (cont.isActive) cont.resume(bestFix)
                }
            cont.invokeOnCancellation {
                fusedClient.removeLocationUpdates(callback)
            }
        }
    }

    private suspend fun reverseGeocode(context: Context, lat: Double, lng: Double): Address? {
        if (!Geocoder.isPresent()) return null
        val geocoder = Geocoder(context, Locale.getDefault())
        return withTimeoutOrNull(4_000L) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                suspendCancellableCoroutine { cont ->
                    runCatching {
                        geocoder.getFromLocation(lat, lng, 1, object : Geocoder.GeocodeListener {
                            override fun onGeocode(addresses: MutableList<Address>) {
                                if (cont.isActive) cont.resume(addresses.firstOrNull())
                            }

                            override fun onError(errorMessage: String?) {
                                if (cont.isActive) cont.resume(null)
                            }
                        })
                    }.onFailure {
                        if (cont.isActive) cont.resume(null)
                    }
                }
            } else {
                withContext(Dispatchers.IO) {
                    @Suppress("DEPRECATION")
                    runCatching { geocoder.getFromLocation(lat, lng, 1)?.firstOrNull() }.getOrNull()
                }
            }
        }
    }

    private fun formatAddress(address: Address): String {
        val parts = listOfNotNull(
            address.featureName?.takeIf { it.isNotBlank() && !it.matches(Regex("^[0-9+-]+$")) },
            address.thoroughfare?.takeIf { it.isNotBlank() },
            address.subLocality?.takeIf { it.isNotBlank() },
            address.locality?.takeIf { it.isNotBlank() },
            address.adminArea?.takeIf { it.isNotBlank() },
            address.postalCode?.takeIf { it.isNotBlank() },
        ).distinct()
        if (parts.isNotEmpty()) return parts.joinToString(", ")
        return runCatching { address.getAddressLine(0) }.getOrNull().orEmpty()
    }

    fun openInGoogleMaps(context: Context, lat: Double, lng: Double, label: String) {
        val encodedLabel = Uri.encode(label.ifBlank { "NearSeva Verified Location" })
        val geoUri = Uri.parse("geo:$lat,$lng?q=$lat,$lng($encodedLabel)")
        val mapsIntent = Intent(Intent.ACTION_VIEW, geoUri).apply {
            setPackage("com.google.android.apps.maps")
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        val startedMaps = runCatching {
            if (mapsIntent.resolveActivity(context.packageManager) != null) {
                context.startActivity(mapsIntent)
                true
            } else false
        }.getOrDefault(false)

        if (!startedMaps) {
            val genericGeo = Intent(Intent.ACTION_VIEW, geoUri).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            val startedGeneric = runCatching {
                context.startActivity(genericGeo)
                true
            }.getOrDefault(false)

            if (!startedGeneric) {
                val webUri = Uri.parse("https://maps.google.com/?q=$lat,$lng")
                runCatching {
                    context.startActivity(
                        Intent(Intent.ACTION_VIEW, webUri).apply {
                            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        }
                    )
                }
            }
        }
    }

    fun openAreaInGoogleMaps(context: Context, areaQuery: String) {
        val encoded = Uri.encode(areaQuery)
        val geoUri = Uri.parse("geo:21.3489,74.8805?q=$encoded")
        val mapsIntent = Intent(Intent.ACTION_VIEW, geoUri).apply {
            setPackage("com.google.android.apps.maps")
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        val launched = runCatching {
            if (mapsIntent.resolveActivity(context.packageManager) != null) {
                context.startActivity(mapsIntent)
                true
            } else false
        }.getOrDefault(false)
        if (!launched) {
            val webUri = Uri.parse("https://maps.google.com/?q=$encoded")
            runCatching {
                context.startActivity(
                    Intent(Intent.ACTION_VIEW, webUri).apply {
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    }
                )
            }
        }
    }
}
