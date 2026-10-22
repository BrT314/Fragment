package com.example.util

import android.content.Context

/**
 * Remembers where the synthetic "Untagged" folder sits in the tag folder list.
 *
 * The real folders are ordered by [com.example.data.Tag.orderIndex]; "Untagged"
 * is not a row in the database, so its position is stored next to the app's other
 * small preferences.
 */
object FolderOrderStore {
    private const val PREFS = "fragments_folder_order"
    private const val KEY_UNTAGGED_INDEX = "untagged_index"

    fun untaggedIndex(context: Context): Int =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getInt(KEY_UNTAGGED_INDEX, 0)

    fun setUntaggedIndex(context: Context, index: Int) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit()
            .putInt(KEY_UNTAGGED_INDEX, index.coerceAtLeast(0))
            .apply()
    }
}
