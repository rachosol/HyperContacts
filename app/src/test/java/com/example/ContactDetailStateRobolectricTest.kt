package com.example

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextReplacement
import com.example.data.local.ContactEntity
import com.example.ui.ContactDetailUiState
import com.example.ui.observeContactDetailUiState
import com.example.ui.screens.ContactDetailScreen
import com.example.ui.theme.HyperContactsTheme
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.take
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], application = HyperContactsApp::class)
class ContactDetailStateRobolectricTest {

  @get:Rule val composeTestRule = createComposeRule()

  @Test
  fun `state starts Loading then Success and preserves last valid contact on transient null`() =
    runTest {
      val source = MutableSharedFlow<ContactEntity?>(replay = 0)
      val emitted = mutableListOf<ContactDetailUiState>()
      val job =
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
          observeContactDetailUiState(source = source, initialCached = null).collect {
            emitted.add(it)
          }
        }

      // Initial state while DB query is in flight is Loading (never NotFound)
      assertEquals(listOf(ContactDetailUiState.Loading), emitted)

      val original = ContactEntity(id = 12L, name = "Elena Gomez", phoneNumber = "+34611223344")
      source.emit(original)
      assertEquals(
        listOf(ContactDetailUiState.Loading, ContactDetailUiState.Success(original)),
        emitted,
      )

      // Transient null during background sync / table update must NOT flicker to NotFound or Loading
      source.emit(null)
      assertEquals(
        listOf(ContactDetailUiState.Loading, ContactDetailUiState.Success(original)),
        emitted,
      )

      // Subsequent updated contact cleanly updates Success
      val updated = original.copy(company = "HyperLabs")
      source.emit(updated)
      assertEquals(
        listOf(
          ContactDetailUiState.Loading,
          ContactDetailUiState.Success(original),
          ContactDetailUiState.Success(updated),
        ),
        emitted,
      )

      job.cancel()
    }

  @Test
  fun `state emits NotFound only when DB completes with null and no cached contact`() = runTest {
    val states =
      observeContactDetailUiState(source = flowOf(null), initialCached = null).take(2).toList()
    assertEquals(listOf(ContactDetailUiState.Loading, ContactDetailUiState.NotFound), states)
  }

  @Test
  fun `state starts immediately in Success when cached contact is present`() = runTest {
    val cached = ContactEntity(id = 5L, name = "Carlos Ruiz", phoneNumber = "+34622334455")
    val refreshed = cached.copy(notes = "VIP client")
    val states =
      observeContactDetailUiState(source = flowOf(refreshed), initialCached = cached)
        .take(2)
        .toList()
    assertEquals(
      listOf(ContactDetailUiState.Success(cached), ContactDetailUiState.Success(refreshed)),
      states,
    )
  }

  @Test
  @Config(qualifiers = "w411dp-h915dp")
  fun `detail screen renders Loading without flashing NotFound`() {
    composeTestRule.mainClock.autoAdvance = false

    composeTestRule.setContent {
      HyperContactsTheme {
        ContactDetailScreen(
          uiState = ContactDetailUiState.Loading,
          logs = emptyList(),
          recordings = emptyList(),
          onBack = {},
          onCall = {},
          onSaveContact = {},
          onToggleFavorite = {},
          onToggleVip = {},
          onToggleAutoRecord = {},
          onToggleBlocked = {},
          onDelete = {},
          onPlayRecording = {},
        )
      }
    }

    composeTestRule.mainClock.advanceTimeByFrame()
    composeTestRule.onNodeWithTag("contact_detail_loading").assertIsDisplayed()
    composeTestRule.onNodeWithTag("contact_detail_not_found").assertDoesNotExist()
  }

  @Test
  @Config(qualifiers = "w411dp-h915dp")
  fun `detail screen keeps editor stable on background updates and shows explicit NotFound`() {
    val contact = ContactEntity(id = 42L, name = "Ana", phoneNumber = "+34699887766")
    var uiState by mutableStateOf<ContactDetailUiState>(ContactDetailUiState.Success(contact))

    composeTestRule.setContent {
      HyperContactsTheme {
        ContactDetailScreen(
          uiState = uiState,
          logs = emptyList(),
          recordings = emptyList(),
          onBack = {},
          onCall = {},
          onSaveContact = {},
          onToggleFavorite = {},
          onToggleVip = {},
          onToggleAutoRecord = {},
          onToggleBlocked = {},
          onDelete = {},
          onPlayRecording = {},
        )
      }
    }

    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("contact_detail_screen").assertIsDisplayed()

    // Open editor dialog and verify stability across background contact updates
    composeTestRule.onNodeWithTag("detail_edit_button").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("editor_name_input").assertIsDisplayed()
    composeTestRule.onNodeWithTag("editor_name_input").performTextReplacement("Ana Maria")
    composeTestRule.waitForIdle()

    // Background contact refresh updates timestamp without closing or resetting editor input
    uiState = ContactDetailUiState.Success(contact.copy(updatedAt = contact.updatedAt + 5000L))
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("editor_name_input").assertIsDisplayed()
    composeTestRule.onNodeWithTag("editor_name_input").assertTextContains("Ana Maria")

    // Explicit NotFound renders NotFound state
    uiState = ContactDetailUiState.NotFound
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("contact_detail_not_found").assertIsDisplayed()
  }
}
