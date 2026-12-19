package com.example.widget

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Radio
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.RadioPlayerController
import com.example.data.SettingsRepository
import com.example.model.ActiveRadioStation
import com.example.model.AppLanguage
import com.example.model.RadioStation
import com.example.ui.theme.CamPanelTheme
import com.example.ui.theme.LocalDashPalette
import com.example.ui.theme.TempAmber
import com.example.ui.theme.tr
import kotlinx.coroutines.launch

/**
 * Compact dialog Activity launched when tapping the station card on the Online Radio Home Widget.
 * Allows selecting any preset or saved favorite station immediately from the home screen.
 */
class RadioWidgetStationPickerActivity : ComponentActivity() {

  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)

    val settingsRepo = SettingsRepository(applicationContext)
    val radioController = RadioPlayerController.getInstance(applicationContext)

    setContent {
      val appearance by settingsRepo.appearanceSettingsFlow.collectAsStateWithLifecycle(
        initialValue = com.example.model.AppearanceSettings()
      )
      val language by settingsRepo.appLanguageFlow.collectAsStateWithLifecycle(
        initialValue = AppLanguage.CS
      )
      val favorites by settingsRepo.favoriteRadiosFlow.collectAsStateWithLifecycle(
        initialValue = emptyList()
      )
      val selectedId by settingsRepo.selectedRadioIdFlow.collectAsStateWithLifecycle(
        initialValue = RadioStation.KISS.id
      )
      val scope = rememberCoroutineScope()

      val allStations =
        RadioStation.entries.map { ActiveRadioStation.fromPreset(it) } +
          favorites.map { ActiveRadioStation.fromFavorite(it) }

      CamPanelTheme(appearance = appearance, language = language) {
        val palette = LocalDashPalette.current
        Box(
          modifier =
            Modifier.fillMaxSize()
              .clickable { finish() }
              .padding(20.dp),
          contentAlignment = Alignment.Center,
        ) {
          Surface(
            modifier =
              Modifier.widthIn(max = 420.dp)
                .fillMaxWidth()
                .clickable(enabled = false) {}
                .border(1.dp, palette.surfaceBorder, RoundedCornerShape(16.dp)),
            shape = RoundedCornerShape(16.dp),
            color = palette.surface,
          ) {
            Column(modifier = Modifier.padding(14.dp)) {
              Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
              ) {
                Row(
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                  Icon(
                    imageVector = Icons.Rounded.Radio,
                    contentDescription = null,
                    tint = palette.accent,
                    modifier = Modifier.size(20.dp),
                  )
                  Text(
                    text = tr(language, "Výběr online rádia", "Select Online Radio"),
                    style = MaterialTheme.typography.titleMedium,
                    color = palette.textPrimary,
                    fontWeight = FontWeight.Bold,
                  )
                }
                IconButton(
                  onClick = { finish() },
                  modifier = Modifier.size(40.dp),
                ) {
                  Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = tr(language, "Zavřít", "Close"),
                    tint = palette.textSecondary,
                  )
                }
              }

              Spacer(Modifier.height(8.dp))

              LazyColumn(
                modifier = Modifier.fillMaxWidth().heightIn(max = 320.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
              ) {
                items(allStations, key = { it.id }) { station ->
                  val isSelected = station.id == selectedId
                  val accent = Color(station.accentColorHex)
                  Row(
                    modifier =
                      Modifier.fillMaxWidth()
                        .height(52.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(if (isSelected) accent.copy(alpha = 0.22f) else palette.surfaceElevated)
                        .border(
                          1.dp,
                          if (isSelected) accent else palette.surfaceBorder,
                          RoundedCornerShape(10.dp),
                        )
                        .clickable {
                          scope.launch {
                            settingsRepo.saveSelectedRadioId(station.id)
                            radioController.setSelectedActiveStation(
                              station = station,
                              preset = RadioStation.fromId(station.id),
                            )
                            finish()
                          }
                        }
                        .padding(horizontal = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                  ) {
                    Row(
                      verticalAlignment = Alignment.CenterVertically,
                      horizontalArrangement = Arrangement.spacedBy(10.dp),
                      modifier = Modifier.weight(1f).padding(end = 6.dp),
                    ) {
                      Box(
                        modifier =
                          Modifier.size(30.dp)
                            .clip(CircleShape)
                            .background(accent.copy(alpha = 0.25f)),
                        contentAlignment = Alignment.Center,
                      ) {
                        Text(
                          text = station.shortTag,
                          style = MaterialTheme.typography.labelSmall,
                          color = accent,
                          fontWeight = FontWeight.Bold,
                          maxLines = 1,
                        )
                      }
                      Column(modifier = Modifier.weight(1f)) {
                        Row(
                          verticalAlignment = Alignment.CenterVertically,
                          horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                          if (station.isFavorite) {
                            Icon(
                              imageVector = Icons.Rounded.Star,
                              contentDescription = tr(language, "Oblíbené", "Favorite"),
                              tint = if (palette.isLight) palette.statusWarning else TempAmber,
                              modifier = Modifier.size(13.dp),
                            )
                          }
                          Text(
                            text = station.displayName,
                            style = MaterialTheme.typography.bodyLarge,
                            color = palette.textPrimary,
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                          )
                        }
                        if (station.subtitle.isNotBlank() && station.isFavorite) {
                          Text(
                            text = station.subtitle,
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.textSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                          )
                        }
                      }
                    }
                    if (isSelected) {
                      Icon(
                        imageVector = Icons.Rounded.Check,
                        contentDescription = tr(language, "Vybráno", "Selected"),
                        tint = accent,
                        modifier = Modifier.size(20.dp),
                      )
                    }
                  }
                }
              }

              Spacer(Modifier.height(6.dp))
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
              ) {
                TextButton(onClick = { finish() }) {
                  Text(tr(language, "Zavřít", "Close"), color = palette.textSecondary)
                }
              }
            }
          }
        }
      }
    }
  }
}
