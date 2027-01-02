package com.sattchittanand.yoga

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/** Which picture of an item shows, and whose words go with it. */
class PoseArtTest {
    private fun plan(item: String, cue: String) = PlanItem(item, 5, "breaths", cue)
    private val curricula = Curricula(emptyMap(), listOf(
        Curriculum("beginner", "Beginner", "", listOf(plan("bhujangasana", "Lift with the back"))),
        Curriculum("advanced", "Advanced", "", listOf(plan("shirshasana", "With Ramit ji only"), plan("bhujangasana", "Higher"))),
        Curriculum("pain_management", "Pain management", "", listOf(plan("bhujangasana", "On the forearms"))),
    ))

    @Test fun anItemInASequenceIsPractisedAsTheSequenceSays() {
        assertEquals(Practised("advanced", plan("bhujangasana", "Higher")), curricula.practised("bhujangasana", "advanced", "pain_management"))
    }

    @Test fun anItemTakenAloneIsPractisedAsTheStudentsOwnLevelSays() {
        assertEquals("On the forearms", curricula.practised("bhujangasana", null, "pain_management").plan?.cue)
        assertEquals("Lift with the back", curricula.practised("bhujangasana", null, null).plan?.cue)
    }

    @Test fun anItemOnlyAnotherLevelHasComesWithThatLevelsCare() {
        assertEquals("With Ramit ji only", curricula.practised("shirshasana", null, "beginner").plan?.cue)
        assertEquals("With Ramit ji only", curricula.practised("shirshasana", "pain_management", "pain_management").plan?.cue)
    }

    @Test fun anItemInNoSequenceHasNoWords() = assertEquals(Practised(null, null), curricula.practised("lolasana", "beginner", "advanced"))

    @Test fun anItemIsFoundByTheNameItIsWrittenWith() {
        fun item(key: String, name: String, sanskrit: String) = key to LibraryItem(key, "asana", sanskrit, name, "", emptyList())
        val library = Curricula(mapOf(item("vajrasana", "Vajrasana", "वज्रासन"), item("lolasana", "Lolasana", "")), emptyList())
        listOf("Vajrasana", "वज्रासन", "vajrasana").forEach { assertEquals("vajrasana", library.keyOf(it)) }
        assertEquals("the teacher's own, with no name in Devanagari", "lolasana", library.keyOf("Lolasana"))
        assertNull(library.keyOf("Mayurasana"))
    }

    @Test fun aSequencesOwnAnimationComesFirst() {
        val there = setOf("bhujangasana", "bhujangasana__pain_management", "tadasana")
        assertEquals("bhujangasana__pain_management", animationName("bhujangasana", "pain_management", there))
        assertEquals("bhujangasana", animationName("bhujangasana", "beginner", there))
        assertEquals("tadasana", animationName("tadasana", "pain_management", there))
        assertNull(animationName("halasana", "advanced", there))
    }

    /** Every item of the studio's library has its pictures in the app, a gentler pose both of its own; and the three
     *  inversions no animation: they are for practice with the teacher only. */
    @Test fun everyItemHasItsPictures() {
        val library = JSONObject(File("../../content/curriculum.json").readText()).getJSONArray("library").map { it.getString("key") }
        val res = File("src/main/res")
        val animations = File("src/main/assets/clips").list().orEmpty().map { it.removeSuffix(".mp4") }
        library.forEach { key ->
            assertTrue(key, File(res, "drawable-nodpi/still_$key.webp").isFile && File(res, "drawable/pose_$key.xml").isFile)
        }
        assertEquals(setOf("shirshasana", "sarvangasana", "halasana"), library.toSet() - animations.toSet())
        val gentler = animations.filter { "__" in it }
        assertEquals(gentler.toSet(), File(res, "drawable-nodpi").list().orEmpty().filter { "__" in it }.map { it.removePrefix("still_").removeSuffix(".webp") }.toSet())
        assertEquals(9, gentler.size)
    }
}
