package com.example

import android.content.Context
import android.os.Parcel
import android.view.LayoutInflater
import android.widget.FrameLayout
import android.widget.RemoteViews
import androidx.test.core.app.ApplicationProvider
import com.example.model.AppLanguage
import com.example.model.IntercomContact
import com.example.model.IntercomSettings
import com.example.model.WidgetThemeMode
import com.example.widget.IntercomWidgetProvider
import com.example.widget.RadioWidgetProvider
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class WidgetRobolectricTest {

  private fun assertParcelAndApplyClean(
    context: Context,
    parent: FrameLayout,
    remoteViews: RemoteViews,
  ) {
    val parcel = Parcel.obtain()
    try {
      remoteViews.writeToParcel(parcel, 0)
      val parcelSizeBytes = parcel.dataSize()
      assertTrue(
        "RemoteViews parcel too large ($parcelSizeBytes bytes) — risks TransactionTooLargeException",
        parcelSizeBytes < 700_000,
      )
      parcel.setDataPosition(0)
      val unparceled = RemoteViews.CREATOR.createFromParcel(parcel)
      assertNotNull(unparceled.apply(context, parent))
    } finally {
      parcel.recycle()
    }
  }

  @Test
  fun widgetInitialLayouts_inflateWithoutExceptions() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val inflater = LayoutInflater.from(context)
    val parent = FrameLayout(context)
    listOf(
      R.layout.widget_online_radio,
      R.layout.widget_intercom,
    ).forEach { layoutId ->
      val view = inflater.inflate(layoutId, parent, false)
      assertNotNull(view)
    }
  }

  @Test
  fun radioAndIntercomWidgetProviders_buildParcelAndApplyRemoteViewsCleanly() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val parent = FrameLayout(context)

    for (mode in WidgetThemeMode.entries) {
      val radioRv =
        RadioWidgetProvider.buildRemoteViews(
          context = context,
          state = com.example.model.RadioUiState(),
          themeMode = mode,
        )
      assertParcelAndApplyClean(context, parent, radioRv)

      val icSettings =
        IntercomSettings(
          contacts =
            listOf(
              IntercomContact(deviceId = "d1", name = "Panel 1", ipAddress = "192.168.1.50", pairKeyHex = "a".repeat(32)),
            ),
        )
      val icRv =
        IntercomWidgetProvider.buildRemoteViews(
          context = context,
          settings = icSettings,
          peerStatuses = emptyMap(),
          language = AppLanguage.CS,
          themeMode = mode,
        )
      assertParcelAndApplyClean(context, parent, icRv)
    }
  }
}
