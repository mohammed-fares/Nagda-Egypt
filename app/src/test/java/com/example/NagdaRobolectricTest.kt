package com.example

import android.app.NotificationManager
import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.core.NagdaMessagingService
import com.example.core.ScooterDeepLinker
import com.example.core.ScooterProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class NagdaRobolectricTest {

    @Test
    fun notificationChannels_areCreatedProperly() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        NagdaMessagingService.ensureChannels(context)
        val manager = context.getSystemService(NotificationManager::class.java)
        assertNotNull(manager.getNotificationChannel(NagdaMessagingService.CHANNEL_SOS_URGENT))
        assertNotNull(manager.getNotificationChannel(NagdaMessagingService.CHANNEL_ORDERS))
        assertNotNull(manager.getNotificationChannel(NagdaMessagingService.CHANNEL_WALLET))
        assertNotNull(manager.getNotificationChannel(NagdaMessagingService.CHANNEL_CHAT))
    }

    @Test
    fun fareScooterDeepLink_usesCleanDomainWithoutTypo() {
        val uri = ScooterDeepLinker.buildUri(
            provider = ScooterProvider.FARE_SCOOTER,
            pickupLat = 30.05,
            pickupLng = 31.36,
            dropLat = 30.06,
            dropLng = 31.37,
            dropLabel = "مدينة نصر"
        )
        assertEquals("https", uri.scheme)
        assertEquals("www.farescooter.eg", uri.host)
        assertTrue(uri.toString().contains("from=30.05,31.36"))
    }
}
