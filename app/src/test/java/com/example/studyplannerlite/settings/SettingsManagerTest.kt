package com.example.studyplannerlite.settings

import android.content.SharedPreferences
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.mockito.ArgumentMatchers.anyString
import org.mockito.Mock
import org.mockito.Mockito.`when`
import org.mockito.Mockito.verify
import org.mockito.MockitoAnnotations

class SettingsManagerTest {

    @Mock
    lateinit var preferences: SharedPreferences

    @Mock
    lateinit var editor: SharedPreferences.Editor

    private lateinit var settingsManager: SettingsManager
    private lateinit var mocks: AutoCloseable

    @Before
    fun setUp() {
        mocks = MockitoAnnotations.openMocks(this)
        `when`(preferences.edit()).thenReturn(editor)
        `when`(editor.putString(anyString(), anyString())).thenReturn(editor)
        settingsManager = SettingsManager(preferences)
    }

    @After
    fun tearDown() {
        mocks.close()
    }

    @Test
    fun getSortOrderReturnsStoredValue() {
        `when`(preferences.getString("sort_order", SettingsManager.SORT_DEADLINE))
            .thenReturn(SettingsManager.SORT_TITLE)

        assertEquals(SettingsManager.SORT_TITLE, settingsManager.getSortOrder())
    }

    @Test
    fun getSortOrderReturnsDefaultWhenNothingStored() {
        `when`(preferences.getString("sort_order", SettingsManager.SORT_DEADLINE))
            .thenReturn(null)

        assertEquals(SettingsManager.SORT_DEADLINE, settingsManager.getSortOrder())
    }

    @Test
    fun setSortOrderSavesValue() {
        settingsManager.setSortOrder(SettingsManager.SORT_TITLE)

        verify(editor).putString("sort_order", SettingsManager.SORT_TITLE)
        verify(editor).apply()
    }
}
