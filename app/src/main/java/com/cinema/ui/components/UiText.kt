package com.cinema.ui.components

/**
 * UI-only helpers that localise short, well-known labels (genres, departments).
 * Titles and person names are never translated: they are shown exactly as the source returns them.
 */
private val GENRES_FA = mapOf(
    "action" to "اکشن",
    "adventure" to "ماجراجویی",
    "animation" to "انیمیشن",
    "comedy" to "کمدی",
    "crime" to "جنایی",
    "documentary" to "مستند",
    "drama" to "درام",
    "family" to "خانوادگی",
    "fantasy" to "فانتزی",
    "history" to "تاریخی",
    "horror" to "ترسناک",
    "music" to "موسیقی",
    "mystery" to "معمایی",
    "romance" to "عاشقانه",
    "sci-fi" to "علمی‌تخیلی",
    "science fiction" to "علمی‌تخیلی",
    "thriller" to "هیجانی",
    "war" to "جنگی",
    "western" to "وسترن"
)

private val DEPARTMENTS_FA = mapOf(
    "acting" to "بازیگری",
    "directing" to "کارگردانی",
    "writing" to "نویسندگی",
    "production" to "تهیه‌کنندگی",
    "camera" to "فیلم‌برداری",
    "sound" to "صدا",
    "editing" to "تدوین",
    "art" to "طراحی هنری",
    "crew" to "عوامل",
    "visual effects" to "جلوه‌های ویژه",
    "costume & make-up" to "لباس و گریم"
)

fun localizedGenre(raw: String): String {
    val clean = raw.trim()
    return GENRES_FA[clean.lowercase()] ?: clean
}

fun localizedDepartment(raw: String): String {
    val clean = raw.trim()
    return DEPARTMENTS_FA[clean.lowercase()] ?: clean
}
