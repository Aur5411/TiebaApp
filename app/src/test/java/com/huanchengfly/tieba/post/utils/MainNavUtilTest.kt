package com.huanchengfly.tieba.post.utils

import org.junit.Assert.assertEquals
import org.junit.Test

class MainNavUtilTest {

    private val defaultOrder = listOf(
        MainNavUtil.ID_HOME,
        MainNavUtil.ID_EXPLORE,
        MainNavUtil.ID_NOTIFICATION,
        MainNavUtil.ID_USER,
    )

    private val reordered = listOf(
        MainNavUtil.ID_NOTIFICATION,
        MainNavUtil.ID_HOME,
        MainNavUtil.ID_EXPLORE,
        MainNavUtil.ID_USER,
    )

    @Test
    fun startIdMapsIndexToId() {
        assertEquals(MainNavUtil.ID_HOME, MainNavUtil.startIdOf(0))
        assertEquals(MainNavUtil.ID_EXPLORE, MainNavUtil.startIdOf(1))
        assertEquals(MainNavUtil.ID_NOTIFICATION, MainNavUtil.startIdOf(2))
    }

    @Test
    fun startIdFallsBackToHome() {
        assertEquals(MainNavUtil.ID_HOME, MainNavUtil.startIdOf(3))
        assertEquals(MainNavUtil.ID_HOME, MainNavUtil.startIdOf(-1))
    }

    @Test
    fun startPageFollowsIdAfterReorder() {
        val pageIds = MainNavUtil.buildPageIds(reordered, MainNavUtil.ID_NOTIFICATION)
        assertEquals(0, MainNavUtil.resolveStartPage(MainNavUtil.ID_NOTIFICATION, pageIds))
    }

    @Test
    fun startPageFollowsIdInDefaultOrder() {
        val pageIds = MainNavUtil.buildPageIds(defaultOrder, MainNavUtil.ID_NOTIFICATION)
        assertEquals(2, MainNavUtil.resolveStartPage(MainNavUtil.ID_NOTIFICATION, pageIds))
    }

    @Test
    fun startPageKeepsHiddenTargetAsFirstPage() {
        val withoutUser = defaultOrder - MainNavUtil.ID_USER
        val pageIds = MainNavUtil.buildPageIds(withoutUser, MainNavUtil.ID_USER)
        assertEquals(MainNavUtil.ID_USER, pageIds.first())
        assertEquals(4, pageIds.size)
        assertEquals(0, MainNavUtil.resolveStartPage(MainNavUtil.ID_USER, pageIds))
    }

    @Test
    fun startPageIgnoresUnknownOrderEntry() {
        val partial = listOf(MainNavUtil.ID_NOTIFICATION)
        val pageIds = MainNavUtil.buildPageIds(partial, MainNavUtil.ID_HOME)
        assertEquals(MainNavUtil.ID_HOME, pageIds.first())
        assertEquals(0, MainNavUtil.resolveStartPage(MainNavUtil.ID_HOME, pageIds))
    }

    @Test
    fun buildPageIdsFallsBackForEmptyOrder() {
        val pageIds = MainNavUtil.buildPageIds(emptyList(), MainNavUtil.ID_EXPLORE)
        assertEquals(listOf(MainNavUtil.ID_EXPLORE, MainNavUtil.ID_HOME), pageIds)
    }

    @Test
    fun buildPageIdsDoesNotDuplicatePresentId() {
        val pageIds = MainNavUtil.buildPageIds(defaultOrder, MainNavUtil.ID_HOME)
        assertEquals(defaultOrder, pageIds)
    }

    @Test
    fun resolveStartPageClampsMissingIdToZero() {
        assertEquals(0, MainNavUtil.resolveStartPage(MainNavUtil.ID_USER, emptyList()))
    }

    @Test
    fun normalizeKeepsAllFourIdsAndDropsUnknown() {
        val parsed = MainNavUtil.normalize("user,home,bogus,user")
        assertEquals(
            listOf(
                MainNavUtil.ID_USER,
                MainNavUtil.ID_HOME,
                MainNavUtil.ID_EXPLORE,
                MainNavUtil.ID_NOTIFICATION,
            ),
            parsed,
        )
    }

    @Test
    fun normalizeOfNullGivesDefaultOrder() {
        assertEquals(defaultOrder, MainNavUtil.normalize(null))
    }

    @Test
    fun moveSwapsPositionsAndIgnoresOutOfRange() {
        assertEquals(reordered, MainNavUtil.move(defaultOrder, 2, 0))
        assertEquals(defaultOrder, MainNavUtil.move(defaultOrder, 0, 9))
        assertEquals(defaultOrder, MainNavUtil.move(defaultOrder, 1, 1))
    }
}
