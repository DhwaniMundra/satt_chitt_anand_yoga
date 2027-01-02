package com.sattchittanand.yoga.companion

import androidx.annotation.ArrayRes
import com.sattchittanand.yoga.R

/** What the notes say, word for word, of who should not do a [pose], or how they should change it: what the card begins with
 *  when a message names the pose. */
data class Caution(val pose: String, val text: String)

/** The care to take with a health topic of the studio's notes: the app's own [lines] of who should skip what, when to stop
 *  and when to see a doctor, shown under a reply made from one of the topic's [sections] (by their titles in the notes), as
 *  Gemma may leave any of it out. */
enum class Care(@param:ArrayRes val lines: Int, vararg val sections: String) {
    BACK(R.array.care_back, "Back pain"),
    KNEES(R.array.care_knees, "Knees and joints"),
    NECK(R.array.care_neck, "Neck, shoulders and desk work"),
    HEART(R.array.care_heart, "High blood pressure and the heart"),
    PREGNANCY(R.array.care_pregnancy, "Pregnancy"),
    PERIODS(R.array.care_periods, "Periods"),
    SURYA_NAMASKAR(R.array.care_surya_namaskar, "Surya Namaskar (sun salutation)"),
    PRANAYAMA(R.array.care_pranayama, "Pranayama practices"),

    /** For the sections with no lines of their own: shown only when none of the others fits. */
    ANY_POSE(R.array.care_any_pose, "Common poses (asanas)", "Diabetes", "Older adults and chair yoga", "When to stop and get help");

    companion object {
        /** The care that goes with [section]; null for one that needs none. */
        fun of(section: Section): Care? = entries.firstOrNull { section.title in it.sections }
    }
}
