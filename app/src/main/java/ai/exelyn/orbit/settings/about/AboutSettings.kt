package ai.exelyn.orbit.settings.about

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Info
import ai.exelyn.orbit.R
import ai.exelyn.orbit.settings.common.SettingSpec
import ai.exelyn.orbit.settings.common.SettingsGroupSpec

object AboutSettings {
    val VERSION = SettingSpec(R.string.about_section_version, Icons.Filled.Info)
    val LICENSE = SettingSpec(R.string.about_section_license, Icons.Filled.Info)
    val REPOSITORY = SettingSpec(R.string.about_section_repository, Icons.Filled.Info)
    val PRIVACY_POLICY = SettingSpec(R.string.document_viewer_privacy_policy_title, Icons.Filled.Info)
    val TERMS = SettingSpec(R.string.document_viewer_terms_title, Icons.Filled.Info)

    val PROJECT = SettingsGroupSpec(null, VERSION, LICENSE, REPOSITORY)
    val LEGAL = SettingsGroupSpec(R.string.about_section_legal, PRIVACY_POLICY, TERMS)
    val groups = listOf(PROJECT, LEGAL)
}
