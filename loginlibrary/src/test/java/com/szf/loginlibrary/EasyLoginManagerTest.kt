package com.szf.loginlibrary

import android.app.Activity
import android.content.Context
import android.content.Intent
import com.facebook.FacebookSdk
import com.google.android.gms.auth.api.signin.GoogleSignInAccount
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.Implementation
import org.robolectric.annotation.Implements

@RunWith(RobolectricTestRunner::class)
@Config(manifest = Config.NONE, sdk = [35])
class EasyLoginManagerTest {
    private class Events : EasyLoginManager.LoginCallback {
        var cancellations = 0
        var result: EasyLoginManager.LoginData? = null
        override fun onSuccess(data: EasyLoginManager.LoginData) { result = data }
        override fun onCancel() { cancellations++ }
        override fun onError(message: String) = error(message)
    }

    @Test
    fun googleResultAndLogoutDoNotRequireFacebookSetup() {
        assertFalse(FacebookSdk.isInitialized())
        val manager = EasyLoginManager.getInstance(RuntimeEnvironment.getApplication())
        val events = Events()
        manager.setLoginCallBack(events, enableFacebook = false)
        val account = GoogleSignInAccount.createDefault()
        manager.handleActivityResult(901, Activity.RESULT_OK, Intent().putExtra("googleSignInAccount", account))
        assertEquals(account, (events.result as EasyLoginManager.LoginData.Google).account)
        manager.handleActivityResult(42, Activity.RESULT_CANCELED, null)
        manager.facebookLogout()
        manager.destroy()
    }

    @Test
    fun originalApiStillWorksWithoutFacebookMetadata() {
        val manager = EasyLoginManager.getInstance(RuntimeEnvironment.getApplication())
        manager.setLoginCallBack(Events())
        manager.registerFacebookCallback()
        manager.handleActivityResult(42, Activity.RESULT_CANCELED, null)
        manager.facebookLogout()
        manager.destroy()
    }

    @Test
    @Config(shadows = [ConfiguredFacebook::class])
    fun pendingFacebookResultReachesOnlyTheRecreatedScreen() {
        assertTrue(FacebookSdk.isInitialized())
        val manager = EasyLoginManager.getInstance(RuntimeEnvironment.getApplication())
        val first = Events()
        val restored = Events()
        manager.setLoginCallBack(first)
        manager.destroy()
        manager.setLoginCallBack(restored)
        manager.handleActivityResult(FacebookSdk.getCallbackRequestCodeOffset(), Activity.RESULT_CANCELED, null)
        assertEquals(0, first.cancellations)
        assertEquals(1, restored.cancellations)
        manager.setLoginCallBack(restored, enableFacebook = false)
        manager.handleActivityResult(FacebookSdk.getCallbackRequestCodeOffset(), Activity.RESULT_CANCELED, null)
        assertEquals(1, restored.cancellations)
        manager.destroy()
    }
}

// Supply configuration only. LoginManager and CallbackManager still dispatch the result.
@Implements(FacebookSdk::class, isInAndroidSdk = false)
class ConfiguredFacebook {
    companion object {
        @JvmStatic @Implementation fun isInitialized() = true
        @JvmStatic @Implementation fun getApplicationContext(): Context = RuntimeEnvironment.getApplication()
        @JvmStatic @Implementation fun getApplicationId() = "123456"
        @JvmStatic @Implementation fun getCallbackRequestCodeOffset() = 64206
    }
}
