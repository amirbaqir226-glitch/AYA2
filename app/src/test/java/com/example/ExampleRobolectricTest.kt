package com.example

import android.app.Application
import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.auth.AyaAuthManager
import com.example.model.AiCapabilityMode
import com.example.model.AppSettings
import com.example.model.BuilderWidgetType
import com.example.model.ProviderTokenEntry
import com.example.model.RobotGender
import com.example.model.UserGender
import com.example.model.UserTier
import com.example.viewmodel.AyaViewModel
import com.example.voice.DeviceCommandParser
import com.example.voice.InstantCommandResult
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

  @Test
  fun `read string from context`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val appName = context.getString(R.string.app_name)
    assertTrue("Expected non-blank app_name", appName.isNotBlank())
  }

  @Test
  fun `authManager and viewModel initialize cleanly and enforce 5 modes plus admin rules`() {
    val app = ApplicationProvider.getApplicationContext<Application>()
    val authManager = AyaAuthManager(app)
    assertEquals("GUEST", authManager.session.value.authSource)
    assertEquals(UserTier.NORMAL, authManager.session.value.tier)

    val adminRes = authManager.signInWithAdminCredentials("AA", "A 2019")
    assertTrue(adminRes.isSuccess)
    assertTrue(authManager.session.value.isAdmin)
    assertEquals(UserTier.ADMIN, authManager.session.value.tier)
    authManager.release()

    val vm = AyaViewModel(app)
    assertEquals("GUEST", vm.authSession.value.authSource)
    // Only ADAPTIVE unlocked by default
    assertTrue(vm.isModeUnlocked(AiCapabilityMode.ADAPTIVE))
    assertFalse(vm.isModeUnlocked(AiCapabilityMode.DAILY_HELP))
    assertFalse(vm.isModeUnlocked(AiCapabilityMode.DEEP_ANALYSIS))
    assertFalse(vm.isModeUnlocked(AiCapabilityMode.CODER))
    assertFalse(vm.isModeUnlocked(AiCapabilityMode.COMPLEX_TASKS))

    // Paid video token still required even without credit card
    assertFalse(vm.hasPaidVideoToken())
    vm.addOrUpdateToken(
      ProviderTokenEntry(
        id = "paid_vid_1",
        label = "Paid Gemini Video",
        token = "test_paid_token_value",
        isPaidVideoToken = true
      )
    )
    assertTrue(vm.hasPaidVideoToken())

    // Friends, Role grant/revoke, and Visual Builder
    vm.addFriend("علي", "ali@example.com", "ali_99")
    vm.grantOrRevokeRole("ali_99", UserTier.MODERATOR)
    assertEquals(UserTier.MODERATOR, vm.friends.value.first { it.id == "ali_99" }.tier)
    vm.grantOrRevokeRole("ali_99", UserTier.NORMAL)
    assertEquals(UserTier.NORMAL, vm.friends.value.first { it.id == "ali_99" }.tier)

    vm.addBuilderWidget(BuilderWidgetType.BUTTON, "ملخص سريع", "اعطني ملخصاً")
    assertTrue(vm.builderWidgets.value.any { it.title == "ملخص سريع" })
  }

  @Test
  fun `device command parser handles custom robot name wake word and torch`() {
    val settingsMaleUser = AppSettings(
      robotName = "نور",
      robotGender = RobotGender.MALE,
      userGender = UserGender.MALE,
      useArabicUi = true,
      wakeWordEnabled = true
    )
    val wake = DeviceCommandParser.parse("أوكي يا نور", settingsMaleUser)
    assertTrue(wake is InstantCommandResult.WakeWordTriggered)
    assertTrue((wake as InstantCommandResult.WakeWordTriggered).replyText.contains("نعم أستاذ"))

    val settingsFemaleUser = settingsMaleUser.copy(userGender = UserGender.FEMALE)
    val wakeFemale = DeviceCommandParser.parse("أوكي يا نور", settingsFemaleUser)
    assertTrue(wakeFemale is InstantCommandResult.WakeWordTriggered)
    assertTrue((wakeFemale as InstantCommandResult.WakeWordTriggered).replyText.contains("نعم يا فتاة"))

    val torch = DeviceCommandParser.parse("شغل ضوء الفلاش", settingsMaleUser)
    assertTrue(torch is InstantCommandResult.TorchToggled && torch.turnOn)
  }
}
