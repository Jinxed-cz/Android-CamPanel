package com.example.data

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.Address
import android.location.Geocoder
import android.location.Location
import android.location.LocationManager
import android.os.Build
import androidx.core.content.ContextCompat
import androidx.core.location.LocationManagerCompat
import androidx.core.os.CancellationSignal
import com.example.model.AppLanguage
import com.example.model.WeatherLocation
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.coroutines.resume

/**
 * Resolves the device's approximate geographical location using least-privilege
 * [Manifest.permission.ACCESS_COARSE_LOCATION] and reverse-geocodes it into a [WeatherLocation].
 */
object DeviceLocationResolver {

  fun hasLocationPermission(context: Context): Boolean {
    val coarse =
      ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) ==
        PackageManager.PERMISSION_GRANTED
    val fine =
      ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) ==
        PackageManager.PERMISSION_GRANTED
    return coarse || fine
  }

  @SuppressLint("MissingPermission")
  suspend fun resolveCurrentWeatherLocation(
    context: Context,
    language: AppLanguage = AppLanguage.CS,
  ): Result<WeatherLocation> =
    withContext(Dispatchers.IO) {
      runCatching {
        if (!hasLocationPermission(context)) {
          error(
            if (language == AppLanguage.EN) "Location permission is not granted."
            else "Oprávnění k poloze není uděleno."
          )
        }

        val lm = context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager
          ?: error(
            if (language == AppLanguage.EN) "Location service unavailable."
            else "Služba polohy není dostupná."
          )

        val candidates =
          listOf(
            LocationManager.NETWORK_PROVIDER,
            LocationManager.PASSIVE_PROVIDER,
            LocationManager.GPS_PROVIDER,
          ).filter { provider -> runCatching { lm.allProviders.contains(provider) }.getOrDefault(false) }

        var bestLocation: Location? = null
        val freshCutoffMs = System.currentTimeMillis() - 30L * 60L * 1000L

        for (provider in candidates) {
          val last = runCatching { lm.getLastKnownLocation(provider) }.getOrNull()
          if (last != null) {
            if (bestLocation == null || last.time > bestLocation.time) {
              bestLocation = last
            }
          }
        }

        // Request an up-to-date fix if none is cached or cache is older than 30 minutes
        if (bestLocation == null || bestLocation.time < freshCutoffMs) {
          val activeProvider =
            when {
              runCatching { lm.isProviderEnabled(LocationManager.NETWORK_PROVIDER) }.getOrDefault(false) ->
                LocationManager.NETWORK_PROVIDER
              runCatching { lm.isProviderEnabled(LocationManager.GPS_PROVIDER) }.getOrDefault(false) ->
                LocationManager.GPS_PROVIDER
              else -> candidates.firstOrNull()
            }

          if (activeProvider != null) {
            val fresh =
              withTimeoutOrNull(7_000L) {
                requestSingleFix(context, lm, activeProvider)
              }
            if (fresh != null) {
              bestLocation = fresh
            }
          }
        }

        val loc =
          bestLocation
            ?: error(
              if (language == AppLanguage.EN)
                "Unable to determine device location. Check Wi-Fi / Location settings."
              else
                "Polohu zařízení se nepodařilo zjistit. Zapněte v systému Polohu / Wi-Fi."
            )

        reverseGeocodeOrFallback(context, loc.latitude, loc.longitude, language)
      }
    }

  @SuppressLint("MissingPermission")
  private suspend fun requestSingleFix(
    context: Context,
    lm: LocationManager,
    provider: String,
  ): Location? =
    suspendCancellableCoroutine { cont ->
      val signal = CancellationSignal()
      cont.invokeOnCancellation { signal.cancel() }
      runCatching {
        LocationManagerCompat.getCurrentLocation(
          lm,
          provider,
          signal,
          ContextCompat.getMainExecutor(context),
        ) { location ->
          if (cont.isActive) {
            cont.resume(location)
          }
        }
      }.onFailure {
        if (cont.isActive) cont.resume(null)
      }
    }

  private suspend fun reverseGeocodeOrFallback(
    context: Context,
    lat: Double,
    lon: Double,
    language: AppLanguage,
  ): WeatherLocation {
    val address: Address? =
      if (Geocoder.isPresent()) {
        val locale = if (language == AppLanguage.EN) Locale.ENGLISH else Locale.forLanguageTag("cs-CZ")
        val geocoder = Geocoder(context, locale)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
          withTimeoutOrNull(3_000L) {
            suspendCancellableCoroutine { cont ->
              runCatching {
                geocoder.getFromLocation(lat, lon, 1) { list ->
                  if (cont.isActive) cont.resume(list.firstOrNull())
                }
              }.onFailure {
                if (cont.isActive) cont.resume(null)
              }
            }
          }
        } else {
          @Suppress("DEPRECATION")
          runCatching { geocoder.getFromLocation(lat, lon, 1)?.firstOrNull() }.getOrNull()
        }
      } else {
        null
      }

    val city =
      address?.locality
        ?: address?.subAdminArea
        ?: address?.adminArea
        ?: if (language == AppLanguage.EN) "Current location" else "Moje poloha"
    val regionParts =
      listOfNotNull(
        address?.adminArea?.takeIf { it.isNotBlank() && it != city },
        address?.countryCode?.takeIf { it.isNotBlank() },
      )
    val region =
      if (regionParts.isNotEmpty()) regionParts.joinToString(", ")
      else String.format(Locale.US, "%.3f, %.3f", lat, lon)

    return WeatherLocation(
      name = city,
      region = region,
      latitude = lat,
      longitude = lon,
    )
  }
}
