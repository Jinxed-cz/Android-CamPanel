package com.example.ui.components

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.BuildConfig
import com.example.ui.theme.DashTextMuted
import com.example.ui.theme.DashTextPrimary
import com.example.ui.theme.DashTextSecondary
import com.example.ui.theme.LiveEmerald
import com.example.ui.theme.LocalAppLanguage
import com.example.ui.theme.LocalDashPalette
import com.example.ui.theme.tr

private const val ABOUT_FACEBOOK_URL = "https://www.facebook.com/profile.php?id=61596804189573"
private const val ABOUT_GITHUB_RELEASES_URL = "https://github.com/Jinxed-cz/Android-CamPanel/releases"

@Composable
fun AboutSettingsTab(
  onUserActivity: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val palette = LocalDashPalette.current
  val lang = LocalAppLanguage.current
  val context = LocalContext.current
  val versionLabel = BuildConfig.VERSION_NAME.ifBlank { "1.4" }

  fun openExternalUrl(url: String) {
    onUserActivity()
    runCatching {
      val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
      }
      context.startActivity(intent)
    }
  }

  BoxWithConstraints(modifier = modifier.testTag("about_settings_tab")) {
    val isStacked = maxWidth < 620.dp

    val appSummaryCard: @Composable (Modifier) -> Unit = { cardMod ->
      Column(
        modifier =
          cardMod
            .clip(RoundedCornerShape(10.dp))
            .background(palette.surfaceElevated.copy(alpha = 0.6f))
            .border(1.dp, palette.surfaceBorder, RoundedCornerShape(10.dp))
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          Box(
            modifier =
              Modifier.size(38.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(palette.accent),
            contentAlignment = Alignment.Center,
          ) {
            Icon(
              imageVector = Icons.Rounded.Videocam,
              contentDescription = null,
              tint = Color.White,
              modifier = Modifier.size(22.dp),
            )
          }
          Column {
            Text(
              text = "CamPanel",
              style = MaterialTheme.typography.titleLarge,
              color = DashTextPrimary,
              fontWeight = FontWeight.Bold,
            )
            Text(
              text = "${tr(lang, "Verze", "Version")}: $versionLabel",
              style = MaterialTheme.typography.labelLarge,
              color = LiveEmerald,
              fontWeight = FontWeight.SemiBold,
              modifier = Modifier.testTag("about_version_text"),
            )
          }
        }

        Box(
          modifier =
            Modifier.fillMaxWidth()
              .clip(RoundedCornerShape(8.dp))
              .background(palette.surface)
              .border(1.dp, palette.surfaceBorder, RoundedCornerShape(8.dp))
              .padding(10.dp),
        ) {
          Text(
            text =
              tr(
                lang,
                "Domácí panel pro sledování IP kamer a NVR (Hikvision, TP-Link Tapo & VIGI, Dahua, EseeCloud, XMEye, Reolink, Uniview, UniFi, Synology, ONVIF, RTSP/RTSPS, RTMP/RTMPS, HTTP/MJPEG/HLS/DASH, UDP/RTP, LSC / SmartLife), předpovědi počasí s radarovou mapou, online rádia a kontinuálního i pohybového nahrávání.",
                "Smart home panel for IP cameras & NVRs (Hikvision, TP-Link Tapo & VIGI, Dahua, EseeCloud, XMEye, Reolink, Uniview, UniFi, Synology, ONVIF, RTSP/RTSPS, RTMP/RTMPS, HTTP/MJPEG/HLS/DASH, UDP/RTP, LSC / SmartLife), weather forecast & live radar map, online radio, and continuous or motion MP4 recording.",
              ),
            style = MaterialTheme.typography.bodyMedium,
            color = DashTextSecondary,
          )
        }
      }
    }

    val linksCard: @Composable (Modifier) -> Unit = { cardMod ->
      Column(
        modifier =
          cardMod
            .clip(RoundedCornerShape(10.dp))
            .background(palette.surfaceElevated.copy(alpha = 0.6f))
            .border(1.dp, palette.surfaceBorder, RoundedCornerShape(10.dp))
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
          Icon(
            imageVector = Icons.Rounded.Info,
            contentDescription = null,
            tint = palette.accentBright,
            modifier = Modifier.size(18.dp),
          )
          Text(
            text = tr(lang, "Odkazy a aktualizace", "Links & Updates"),
            style = MaterialTheme.typography.titleMedium,
            color = DashTextPrimary,
            fontWeight = FontWeight.SemiBold,
          )
        }

        AboutLinkCard(
          icon = Icons.Rounded.Public,
          accentColor = Color(0xFF1877F2),
          title = "Facebook",
          subtitle = tr(lang, "Novinky, podpora a komunita CamPanel", "CamPanel news, support & community"),
          url = ABOUT_FACEBOOK_URL,
          testTag = "about_facebook_button",
          onClick = { openExternalUrl(ABOUT_FACEBOOK_URL) },
        )

        AboutLinkCard(
          icon = Icons.Rounded.Code,
          accentColor = LiveEmerald,
          title = "GitHub – Releases",
          subtitle = tr(lang, "Nejnovější verze APK a zdrojové kódy", "Latest APK releases & source code"),
          url = ABOUT_GITHUB_RELEASES_URL,
          testTag = "about_github_button",
          onClick = { openExternalUrl(ABOUT_GITHUB_RELEASES_URL) },
        )

        Spacer(Modifier.height(2.dp))
        Text(
          text = tr(
            lang,
            "Klepnutím na odkaz se otevře prohlížeč v zařízení.",
            "Tap a link card to open it in your device browser.",
          ),
          style = MaterialTheme.typography.labelSmall,
          color = DashTextMuted,
        )
      }
    }

    if (isStacked) {
      Column(
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        appSummaryCard(Modifier.fillMaxWidth())
        linksCard(Modifier.fillMaxWidth())
      }
    } else {
      Row(
        modifier = Modifier.fillMaxSize(),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
      ) {
        appSummaryCard(Modifier.weight(1f).fillMaxHeight().verticalScroll(rememberScrollState()))
        linksCard(Modifier.weight(1f).fillMaxHeight().verticalScroll(rememberScrollState()))
      }
    }
  }
}

@Composable
private fun AboutLinkCard(
  icon: ImageVector,
  accentColor: Color,
  title: String,
  subtitle: String,
  url: String,
  testTag: String,
  onClick: () -> Unit,
) {
  val palette = LocalDashPalette.current
  Row(
    modifier =
      Modifier.fillMaxWidth()
        .heightIn(min = 64.dp)
        .clip(RoundedCornerShape(10.dp))
        .background(palette.surface)
        .border(1.dp, palette.surfaceBorder, RoundedCornerShape(10.dp))
        .clickable(onClick = onClick)
        .padding(horizontal = 12.dp, vertical = 10.dp)
        .testTag(testTag),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(10.dp),
  ) {
    Box(
      modifier =
        Modifier.size(40.dp)
          .clip(RoundedCornerShape(10.dp))
          .background(accentColor.copy(alpha = 0.2f))
          .border(1.dp, accentColor.copy(alpha = 0.55f), RoundedCornerShape(10.dp)),
      contentAlignment = Alignment.Center,
    ) {
      Icon(
        imageVector = icon,
        contentDescription = null,
        tint = accentColor,
        modifier = Modifier.size(22.dp),
      )
    }

    Column(modifier = Modifier.weight(1f)) {
      Text(
        text = title,
        style = MaterialTheme.typography.titleMedium,
        color = DashTextPrimary,
        fontWeight = FontWeight.Bold,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
      Text(
        text = subtitle,
        style = MaterialTheme.typography.labelMedium,
        color = DashTextSecondary,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
      Text(
        text = url,
        style = MaterialTheme.typography.labelSmall,
        fontSize = 10.sp,
        color = palette.accentBright,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
    }

    Icon(
      imageVector = Icons.AutoMirrored.Rounded.OpenInNew,
      contentDescription = title,
      tint = palette.accentBright,
      modifier = Modifier.size(20.dp),
    )
  }
}
