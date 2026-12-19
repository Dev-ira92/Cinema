package com.cinema.ui.theme

import androidx.compose.ui.text.font.FontFamily

/**
 * Typeface for the whole app. The reference uses Poppins (Latin) with Saira for the brand.
 * Until Poppins files are added, this uses the system sans-serif.
 *
 * To switch to Poppins: download Poppins-Regular/Medium/SemiBold/Bold .ttf from Google Fonts,
 * put them in app/src/main/res/font/ as poppins_regular.ttf, poppins_medium.ttf,
 * poppins_semibold.ttf, poppins_bold.ttf, then replace the line below with:
 *
 * val CinemaFontFamily = FontFamily(
 *     Font(R.font.poppins_regular, FontWeight.Normal),
 *     Font(R.font.poppins_medium, FontWeight.Medium),
 *     Font(R.font.poppins_semibold, FontWeight.SemiBold),
 *     Font(R.font.poppins_bold, FontWeight.Bold)
 * )
 *
 * Note: Poppins has no Persian letters, so Persian text still uses the system font.
 */
val CinemaFontFamily: FontFamily = FontFamily.SansSerif
