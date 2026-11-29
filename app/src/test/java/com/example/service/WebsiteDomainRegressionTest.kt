package com.example.service

import com.example.LockInApplication
import org.junit.After
import org.junit.Before
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class WebsiteDomainRegressionTest {
    private val app get() = LockInApplication.instance

    @Before @After fun reset() {
        app.getSharedPreferences("lock_in_website_blacklist", 0).edit().clear().commit()
        WebsiteBlacklistManager.initialize(app)
    }

    @Test fun blocksTheConfiguredHostAndItsSubdomains() {
        assertTrue(WebsiteBlacklistManager.addWebsite(app, "example.com"))
        for (url in listOf("example.com", "https://EXAMPLE.COM:443/path", "https://app.example.com/path")) {
            assertEquals("example.com", WebsiteBlacklistManager.isWebsiteBlacklisted(url))
        }
    }

    @Test fun doesNotBlockDifferentDomainsWithSimilarText() {
        assertTrue(WebsiteBlacklistManager.addWebsite(app, "example.com"))
        for (host in listOf("example.org", "notexample.com", "example.com.other.test", "myexample.com")) {
            assertNull(host, WebsiteBlacklistManager.isWebsiteBlacklisted(host))
        }
    }
}
