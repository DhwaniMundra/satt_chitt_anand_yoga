package com.sattchittanand.yoga

import android.annotation.SuppressLint
import android.content.Context
import android.net.Uri

/*
 * The pictures the app carries of the library's items, by an item's key: a still in colour (drawable-nodpi/still_<key>),
 * an icon in one colour (drawable/pose_<key>) and a short animation (assets/clips/<key>.mp4). Where a sequence practises
 * an item in a way of its own (the gentler poses of the pain management sequence), the picture of that is named
 * <key>__<sequence>, and comes before the item's own. An item the teacher has added has none, and shows the generic one.
 */

/** How an item is practised: how much and how, as [plan] says, in the [sequence] it comes from (a curriculum's key); both
 *  null for an item in no sequence. */
data class Practised(val sequence: String?, val plan: PlanItem?)

/** How [item] is practised by a student of the level [tag] in a [sequence], if it is part of one: as that sequence says; else
 *  as their own level's does; else as the first that has it. So an item taken alone from the library still comes with its
 *  words, a care to take above all. */
fun Curricula.practised(item: String, sequence: String?, tag: String?): Practised =
    (listOfNotNull(find(sequence), find(tag)) + curricula).firstNotNullOfOrNull { c -> c.items.firstOrNull { it.item == item }?.let { Practised(c.key, it) } }
        ?: Practised(null, null)

/** The key of the item the server or this phone calls [name], in whichever language; null for one the library does not have. */
fun Curricula.keyOf(name: String): String? = library.values.firstOrNull { name == it.name || name == it.sanskrit || name == it.key }?.key

/** The names a picture of [item] in a [sequence] may have, the one to look for first first. */
fun artNames(item: String, sequence: String?): List<String> = listOfNotNull(sequence?.let { "${item}__$it" }, item)

/** The animation of [item] in a [sequence], among those [there]; null without one. */
fun animationName(item: String, sequence: String?, there: Set<String>): String? =
    artNames(item, sequence).firstOrNull { it in there }

/** The pictures themselves. */
object PoseArt {
    @Volatile private var clips: Set<String>? = null

    fun still(context: Context, item: String, sequence: String? = null): Int =
        drawable(context, artNames(item, sequence).map { "still_$it" }) ?: R.drawable.still_generic

    fun icon(context: Context, item: String): Int = drawable(context, listOf("pose_$item")) ?: R.drawable.pose_generic

    fun animation(context: Context, item: String, sequence: String?): Uri? {
        val there = clips ?: context.assets.list("clips").orEmpty().map { it.substringBefore('.') }.toSet().also { clips = it }
        return animationName(item, sequence, there)?.let { Uri.parse("asset:///clips/$it.mp4") }
    }

    @SuppressLint("DiscouragedApi") // the names come from the library's keys
    private fun drawable(context: Context, names: List<String>): Int? =
        names.firstNotNullOfOrNull { name -> context.resources.getIdentifier(name, "drawable", context.packageName).takeIf { it != 0 } }
}
