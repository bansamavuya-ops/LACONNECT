package com.example.bluetooth

import androidx.compose.ui.graphics.Color
import com.example.model.SpeakerBrand

object BrandResolver {

  private val sonyBrand =
    SpeakerBrand(
      id = "sony",
      displayName = "Sony",
      accentColor = Color(0xFF38BDF8),
      chipFamily = "LDAC / BLE",
    )

  private val harmanJblBrand =
    SpeakerBrand(
      id = "jbl",
      displayName = "JBL / Harman",
      accentColor = Color(0xFFFF6B35),
      chipFamily = "Auracast / PartyBoost",
    )

  private val boseBrand =
    SpeakerBrand(
      id = "bose",
      displayName = "Bose",
      accentColor = Color(0xFFA78BFA),
      chipFamily = "SimpleSync / BLE",
    )

  private val samsungBrand =
    SpeakerBrand(
      id = "samsung",
      displayName = "Samsung / AKG",
      accentColor = Color(0xFF60A5FA),
      chipFamily = "SSC / LE Audio",
    )

  private val soundcoreBrand =
    SpeakerBrand(
      id = "soundcore",
      displayName = "Soundcore",
      accentColor = Color(0xFF2EE6D6),
      chipFamily = "PartyCast / BLE",
    )

  private val bangOlufsenBrand =
    SpeakerBrand(
      id = "bo",
      displayName = "Bang & Olufsen",
      accentColor = Color(0xFFFBBF24),
      chipFamily = "Beolink / BLE",
    )

  private val marshallBrand =
    SpeakerBrand(
      id = "marshall",
      displayName = "Marshall",
      accentColor = Color(0xFFEAB308),
      chipFamily = "Stack / BLE",
    )

  private val sonosBrand =
    SpeakerBrand(
      id = "sonos",
      displayName = "Sonos",
      accentColor = Color(0xFFE2E8F0),
      chipFamily = "Roam / BLE",
    )

  private val appleBeatsBrand =
    SpeakerBrand(
      id = "beats",
      displayName = "Apple / Beats",
      accentColor = Color(0xFFF43F5E),
      chipFamily = "AAC / BLE",
    )

  private val googleBrand =
    SpeakerBrand(
      id = "google",
      displayName = "Google Audio",
      accentColor = Color(0xFF34D399),
      chipFamily = "Fast Pair / LEA",
    )

  private val ueBrand =
    SpeakerBrand(
      id = "ue",
      displayName = "Ultimate Ears",
      accentColor = Color(0xFFEC4899),
      chipFamily = "PartyUp / BLE",
    )

  private val sennheiserBrand =
    SpeakerBrand(
      id = "sennheiser",
      displayName = "Sennheiser",
      accentColor = Color(0xFF22D3EE),
      chipFamily = "aptX / LEA",
    )

  // Bluetooth SIG Company Identifiers (16-bit)
  private val companyIdMap: Map<Int, SpeakerBrand> =
    mapOf(
      0x012D to sonyBrand,
      0x0057 to harmanJblBrand,
      0x009E to boseBrand,
      0x0075 to samsungBrand,
      0x038F to soundcoreBrand,
      0x01DA to bangOlufsenBrand,
      0x05A7 to sonosBrand,
      0x004C to appleBeatsBrand,
      0x00E0 to googleBrand,
      0x0103 to marshallBrand,
      0x0494 to sennheiserBrand,
      0x000A to
        SpeakerBrand(
          id = "qualcomm",
          displayName = "Qualcomm Audio",
          accentColor = Color(0xFF818CF8),
          chipFamily = "QCC / aptX",
        ),
      0x0059 to
        SpeakerBrand(
          id = "nordic",
          displayName = "Nordic Sensor",
          accentColor = Color(0xFF2DD4BF),
          chipFamily = "nRF BLE",
        ),
      0x0087 to
        SpeakerBrand(
          id = "garmin",
          displayName = "Garmin Sensor",
          accentColor = Color(0xFF38BDF8),
          chipFamily = "ANT+ / BLE",
        ),
    )

  fun resolve(
    deviceName: String?,
    manufacturerIds: List<Int> = emptyList(),
    gattManufacturerName: String? = null,
  ): SpeakerBrand {
    val combined =
      listOfNotNull(gattManufacturerName, deviceName).joinToString(" ").lowercase()

    // 1. Name & GATT Manufacturer string matching (most accurate for multi-brand audio gear)
    when {
      "sony" in combined || "srs-" in combined || "wh-1000" in combined || "wf-1000" in combined || "ult " in combined ->
        return sonyBrand
      "jbl" in combined || "harman" in combined || "flip" in combined || "charge" in combined || "xtreme" in combined || "boombox" in combined ->
        return harmanJblBrand
      "bose" in combined || "soundlink" in combined || "quietcomfort" in combined ->
        return boseBrand
      "soundcore" in combined || "anker" in combined || "motion" in combined || "flare" in combined ->
        return soundcoreBrand
      "samsung" in combined || "galaxy" in combined || "akg" in combined ->
        return samsungBrand
      "bang" in combined || "beosound" in combined || "beolit" in combined || "beoplay" in combined ->
        return bangOlufsenBrand
      "marshall" in combined || "emberton" in combined || "acton" in combined || "stanmore" in combined ->
        return marshallBrand
      "sonos" in combined -> return sonosBrand
      "beats" in combined || "airpods" in combined || "homepod" in combined ->
        return appleBeatsBrand
      "pixel" in combined || "nest" in combined || "google" in combined ->
        return googleBrand
      "ultimate ears" in combined || "megaboom" in combined || "wonderboom" in combined || "ue " in combined ->
        return ueBrand
      "sennheiser" in combined || "momentum" in combined ->
        return sennheiserBrand
    }

    // 2. Fallback to Bluetooth SIG Company ID in Manufacturer Specific Data
    for (id in manufacturerIds) {
      companyIdMap[id]?.let { return it }
    }

    if (manufacturerIds.isNotEmpty()) {
      val primaryId = manufacturerIds.first()
      return SpeakerBrand(
        id = "sig_${primaryId}",
        displayName = "BT SIG 0x${primaryId.toString(16).uppercase().padStart(4, '0')}",
        accentColor = Color(0xFF94A3B8),
        chipFamily = "GATT / A2DP",
      )
    }

    if (!gattManufacturerName.isNullOrBlank()) {
      return SpeakerBrand(
        id = gattManufacturerName.lowercase().replace(" ", "_"),
        displayName = gattManufacturerName.take(18),
        accentColor = Color(0xFF2EE6D6),
        chipFamily = "GATT Info",
      )
    }

    return SpeakerBrand(
      id = "generic_ble",
      displayName = "Generic Audio",
      accentColor = Color(0xFF94A3B8),
      chipFamily = "Standard BT",
    )
  }
}
