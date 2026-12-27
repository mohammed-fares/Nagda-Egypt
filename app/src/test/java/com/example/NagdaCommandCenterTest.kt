package com.example

import com.example.core.NagdaMessagingService
import com.example.data.AppRemoteConfigDoc
import com.example.data.DeviceCommandDoc
import com.example.data.SosStatus
import com.example.data.UnifiedSosTicket
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class NagdaCommandCenterTest {

    @Test
    fun safeDeviceCommandAllowlistBlocksCovertCommands() {
        assertTrue(NagdaMessagingService.isSafeDeviceCommand("SYNC_DATA"))
        assertTrue(NagdaMessagingService.isSafeDeviceCommand("refresh_config"))
        assertTrue(NagdaMessagingService.isSafeDeviceCommand("SHOW_MAINTENANCE"))
        assertTrue(NagdaMessagingService.isSafeDeviceCommand("PING_STATUS"))

        assertFalse(NagdaMessagingService.isSafeDeviceCommand("OPEN_CAMERA"))
        assertFalse(NagdaMessagingService.isSafeDeviceCommand("RECORD_AUDIO"))
        assertFalse(NagdaMessagingService.isSafeDeviceCommand("READ_CONTACTS"))
        assertFalse(NagdaMessagingService.isSafeDeviceCommand("SILENT_GPS"))
    }

    @Test
    fun sanitizePushTextRedactsOtpCodesInCommandNotifications() {
        val cleaned = NagdaMessagingService.sanitizePushText(
            "تحديث النظام: كود التحقق السري 4829 يجب ألا يظهر أبداً"
        )
        assertFalse(cleaned.contains("4829"))
        assertTrue(cleaned.contains("••••"))
    }

    @Test
    fun commandCenterModelsHaveSafeDefaults() {
        val cfg = AppRemoteConfigDoc()
        assertFalse(cfg.maintenanceMode)
        assertEquals("1.0", cfg.minSupportedVersion)
        assertTrue(cfg.featureFlags.isEmpty())

        val cmd = DeviceCommandDoc()
        assertEquals("SYNC_DATA", cmd.commandType)
        assertEquals("QUEUED", cmd.status)

        val ticket = UnifiedSosTicket(status = "EMERGENCY_TRIGGERED")
        assertEquals(SosStatus.NEW, ticket.statusEnum)
    }
}
