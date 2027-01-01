package com.sattchittanand.yoga.companion

import androidx.annotation.ArrayRes
import com.sattchittanand.yoga.R

/** The care to take with a health topic of the studio's notes: the app's own [lines] of who should skip what, when to stop
 *  and when to see a doctor, shown under a reply made from the topic's [section] (its title in the notes), as Gemma may
 *  leave any of it out. */
enum class Care(val section: String, @param:ArrayRes val lines: Int) {
    BACK("Back pain", R.array.care_back),
    KNEES("Knees and joints", R.array.care_knees),
    NECK("Neck, shoulders and desk work", R.array.care_neck),
    HEART("High blood pressure and the heart", R.array.care_heart),
    PREGNANCY("Pregnancy", R.array.care_pregnancy),
    PERIODS("Periods", R.array.care_periods),
    SURYA_NAMASKAR("Surya Namaskar (sun salutation)", R.array.care_surya_namaskar),
    PRANAYAMA("Pranayama practices", R.array.care_pranayama);

    companion object {
        /** The care that goes with [section]; null for one that is not of a health topic. */
        fun of(section: Section): Care? = entries.firstOrNull { it.section == section.title }
    }
}
