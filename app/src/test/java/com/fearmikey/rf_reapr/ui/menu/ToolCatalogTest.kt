package com.fearmikey.rf_reapr.ui.menu

import com.fearmikey.rf_reapr.data.local.FavoriteToolsMigration
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Favorites and list keys depend on tool ids being unique and stable. */
class ToolCatalogTest {

    @Test
    fun toolIdsAreUniqueAndWellFormed() {
        val ids = ToolCatalog.searchable.map { it.id }
        assertEquals("duplicate tool id", ids.size, ids.toSet().size)
        assertTrue(ids.all { it.matches(Regex("[a-z0-9_]+")) })
        assertTrue("log lists are namespaced", ToolCatalog.logs.all { it.id.startsWith("logs_") })
    }

    @Test
    fun everyToolHasItsOwnNameAndDescriptionResource() {
        val all = ToolCatalog.searchable
        assertEquals(all.size, all.map { it.nameRes }.toSet().size)
        assertEquals(all.size, all.map { it.descriptionRes }.toSet().size)
    }

    @Test
    fun everyMigratedFavoriteStillPointsAtATool() {
        val ids = ToolCatalog.searchable.map { it.id }.toSet()
        val dangling = FavoriteToolsMigration.targetIds.filterNot { it in ids }
        assertTrue("favorites migration targets missing from the catalog: $dangling", dangling.isEmpty())
        // The migration covers the whole catalog as it was when names were replaced by ids.
        assertEquals(ids, FavoriteToolsMigration.targetIds.toSet())
    }

    @Test
    fun categoriesStayShortEnoughToScan() {
        ToolCatalog.byCategory.forEach { (category, tools) ->
            assertTrue("${category.name} has ${tools.size} tools", tools.size in 1..7)
        }
        assertEquals(ToolCategory.entries.toSet(), ToolCatalog.byCategory.keys)
    }
}
