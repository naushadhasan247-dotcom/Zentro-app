package com.example

import com.example.data.model.AccountSettingsState
import com.example.data.model.ChatSession
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

class ExampleUnitTest {
  @Test
  fun appLanguageMapsToSupportedTranslationTargets() {
    assertEquals("en", AccountSettingsState(appLanguage = "English (US)").translationLanguageCode)
    assertEquals("hi", AccountSettingsState(appLanguage = "Hindi (हिन्दी)").translationLanguageCode)
    assertEquals("ur", AccountSettingsState(appLanguage = "Urdu (اردو)").translationLanguageCode)
    assertEquals("ar", AccountSettingsState(appLanguage = "Arabic (العربية)").translationLanguageCode)
  }

  @Test
  fun newChatSessionsDoNotAssumeMutualFollow() {
    val session = ChatSession(
      id = "chat-id",
      participantName = "User",
      participantHandle = "@user",
      participantAvatar = "",
      lastMessage = ""
    )

    assertFalse(session.isMutualFollow)
  }
}
