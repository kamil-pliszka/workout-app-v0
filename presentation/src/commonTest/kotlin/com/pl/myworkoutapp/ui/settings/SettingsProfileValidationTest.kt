package com.pl.myworkoutapp.ui.settings

import com.pl.myworkoutapp.domain.model.user.Gender
import com.pl.myworkoutapp.domain.model.user.UserProfile
import com.pl.myworkoutapp.ui.common.UiText
import myworkoutapplication.presentation.generated.resources.Res
import myworkoutapplication.presentation.generated.resources.profile_error_invalid_birth_year
import myworkoutapplication.presentation.generated.resources.profile_error_invalid_weight
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNull

class SettingsProfileValidationTest {

    @Test
    fun parseRestSettings_acceptsZeroAndCustomValues() {
        val settings = parseRestSettings("0", "45")

        assertEquals(0, settings?.exerciseRest)
        assertEquals(45, settings?.circuitRest)
    }

    @Test
    fun parseRestSettings_rejectsNegativeAndNonNumericValues() {
        assertNull(parseRestSettings("-1", "45"))
        assertNull(parseRestSettings("12", "abc"))
        assertNull(parseRestSettings("", "60"))
    }

    @Test
    fun withProfile_mapsBirthYearAndOtherFields() {
        val initial = SettingsUiState(isLoading = true, isDirty = true, tmpPhotoPath = "/tmp/a.jpg")
        val profile = UserProfile(
            name = "Kamil",
            weightKg = 78.5f,
            birthYear = 1990,
            gender = Gender.MALE,
            photoPath = "/files/profile_photo.jpg",
        )

        val updated = initial.withProfile(profile)

        assertFalse(updated.isLoading)
        assertFalse(updated.isDirty)
        assertNull(updated.tmpPhotoPath)
        assertEquals("Kamil", updated.name)
        assertEquals("78.5", updated.weightKg)
        assertEquals("1990", updated.birthYear)
        assertEquals(Gender.MALE, updated.gender)
        assertEquals("/files/profile_photo.jpg", updated.photoPath)
    }

    @Test
    fun withProfile_mapsNullBirthYearAndWeightToEmptyStrings() {
        val initial = SettingsUiState(isLoading = true, weightKg = "80", birthYear = "1985")
        val profile = UserProfile(
            name = null,
            weightKg = null,
            birthYear = null,
            gender = null,
            photoPath = null,
        )

        val updated = initial.withProfile(profile)

        assertEquals("", updated.name)
        assertEquals("", updated.weightKg)
        assertEquals("", updated.birthYear)
        assertEquals(Gender.UNSPECIFIED, updated.gender)
    }

    @Test
    fun validateProfileInput_allowsBlankOptionalFields() {
        val result = validateProfileInput(
            name = "   ",
            weightKg = "  ",
            birthYear = "",
            currentYear = 2026,
        )

        val valid = assertIs<ProfileValidationResult.Valid>(result)
        assertNull(valid.name)
        assertNull(valid.weightKg)
        assertNull(valid.birthYear)
    }

    @Test
    fun validateProfileInput_parsesValidValuesIncludingCommaDecimal() {
        val result = validateProfileInput(
            name = "  Jan  ",
            weightKg = " 75,5 ",
            birthYear = " 1992 ",
            currentYear = 2026,
        )

        val valid = assertIs<ProfileValidationResult.Valid>(result)
        assertEquals("Jan", valid.name)
        assertEquals(75.5f, valid.weightKg)
        assertEquals(1992, valid.birthYear)
    }

    @Test
    fun validateProfileInput_rejectsInvalidWeight() {
        listOf("abc", "-10", "0", "19.9", "500.1", "NaN", "Infinity").forEach { invalidWeight ->
            val result = validateProfileInput(
                name = "Jan",
                weightKg = invalidWeight,
                birthYear = "1990",
                currentYear = 2026,
            )

            val invalid = assertIs<ProfileValidationResult.Invalid>(
                result,
                "Expected invalid weight for '$invalidWeight'"
            )
            val text = assertIs<UiText.StringResourceId>(invalid.message)
            assertEquals(Res.string.profile_error_invalid_weight, text.id)
        }
    }

    @Test
    fun validateProfileInput_rejectsInvalidBirthYear() {
        listOf("abc", "1899", "2027", "1990.5", "-1990").forEach { invalidYear ->
            val result = validateProfileInput(
                name = "Jan",
                weightKg = "75",
                birthYear = invalidYear,
                currentYear = 2026,
            )

            val invalid = assertIs<ProfileValidationResult.Invalid>(
                result,
                "Expected invalid birthYear for '$invalidYear'"
            )
            val text = assertIs<UiText.StringResourceId>(invalid.message)
            assertEquals(Res.string.profile_error_invalid_birth_year, text.id)
        }
    }
}
