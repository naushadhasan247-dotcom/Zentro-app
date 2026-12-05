package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.data.model.User
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class ExampleRobolectricTest {

  @Test
  fun `read string from context`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val appName = context.getString(R.string.app_name)
    assertEquals("Nestroflox", appName)
  }

  @Test
  fun `verify VIP Admin Profile Logic for MD Naushad Alam`() {
    val vipUser = User.createProfile("noushadalam5507@gmail.com")
    assertEquals(User.VIP_NAME, vipUser.fullName)
    assertEquals("noushadalam5507", vipUser.username)
    assertTrue("VIP user must have verified badge", vipUser.isVerified)
    assertEquals("100M", vipUser.followersDisplay)
    assertTrue("isVipAdmin flag must be true", vipUser.isVipAdmin)
  }

  @Test
  fun `verify Standard User Initializes with Zero Metrics`() {
    val standardUser = User.createProfile("newcreator@example.com")
    assertEquals("0", standardUser.followersDisplay)
    assertEquals("0", standardUser.followingDisplay)
    assertEquals("0", standardUser.postsDisplay)
    assertEquals(0L, standardUser.rawFollowers)
    assertEquals(0L, standardUser.rawFollowing)
    assertEquals(0L, standardUser.rawPosts)
    assertEquals(false, standardUser.isVipAdmin)
    assertEquals(false, standardUser.isVerified)
  }

  @Test
  fun `verify FaceSwap Default Templates Exist and are Valid`() {
    val templates = com.example.data.model.FaceSwapTemplate.getDefaultTemplates()
    assertTrue("Should have default templates", templates.isNotEmpty())
    val samurai = templates.find { it.id == "tpl_cyber_samurai" }
    org.junit.Assert.assertNotNull(samurai)
    assertEquals("Cyber Katana Legend", samurai?.characterRole)
  }

  @Test
  fun `rewarded ad gives no coins when no ad can be shown`() {
    val app = ApplicationProvider.getApplicationContext<android.app.Application>()
    val adsManager = com.example.service.AdMobManager(app)
    var rewarded = 0
    var message: String? = null
    adsManager.onMessage = { message = it }
    // No Activity attached -> nothing can be shown -> no free coins
    adsManager.showRewardedVideoAd { coins -> rewarded = coins }
    assertEquals(0, rewarded)
    assertEquals(0, adsManager.adState.value.rewardedCoins)
    assertTrue(message != null)
  }

  @Test
  fun `follow entity is a directed edge`() {
    val a = com.example.data.model.Follow(followerId = "a", followeeId = "b")
    val b = com.example.data.model.Follow(followerId = "b", followeeId = "a")
    assertTrue(a != b)
  }
}
