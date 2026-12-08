package com.example

import com.example.bluetooth.BrandResolver
import com.example.model.EqualizerPreset
import com.example.model.PowerProfile
import com.example.model.SpeakerPlaybackSelectionMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ExampleUnitTest {
  @Test
  fun brandResolver_identifiesMultipleSpeakerBrandsByNameAndCompanyId() {
    val sony = BrandResolver.resolve("SRS-XB43", emptyList())
    val jbl = BrandResolver.resolve("Flip 6", listOf(0x0057))
    val bose = BrandResolver.resolve("SoundLink Flex", emptyList())
    val unknownSig = BrandResolver.resolve("Studio Pod", listOf(0x015D))

    assertEquals("Sony", sony.displayName)
    assertEquals("JBL / Harman", jbl.displayName)
    assertEquals("Bose", bose.displayName)
    assertTrue(unknownSig.displayName.contains("015D"))
  }

  @Test
  fun powerProfiles_tradeLatencyForBatteryEfficiency() {
    assertTrue(
      PowerProfile.LOW_LATENCY.gattIntervalMs < PowerProfile.BATTERY_SAVER.gattIntervalMs
    )
    assertTrue(
      PowerProfile.LOW_LATENCY.scanDurationMs >= PowerProfile.BATTERY_SAVER.scanDurationMs
    )
  }

  @Test
  fun equalizerPresets_provideFiveValidBandsWithinDecibelBounds() {
    EqualizerPreset.entries.forEach { preset ->
      assertEquals(5, preset.bandsDb.size)
      assertTrue(preset.bandsDb.all { it in -12f..12f })
    }
    assertEquals(3, SpeakerPlaybackSelectionMode.entries.size)
  }

  @Test
  fun cloudSyncRepository_sanitizesBluetoothAddressesIntoValidDocumentIds() {
    val validRegex = Regex("^[a-zA-Z0-9_-]{1,128}$")
    val sanitizedMac = com.example.data.CloudSyncRepository.sanitizeDocumentId("AA:BB:CC:DD:EE:01")
    val sanitizedBlank = com.example.data.CloudSyncRepository.sanitizeDocumentId("   ")
    assertTrue(validRegex.matches(sanitizedMac))
    assertEquals("AA_BB_CC_DD_EE_01", sanitizedMac)
    assertTrue(validRegex.matches(sanitizedBlank))
  }
}
