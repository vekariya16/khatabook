package com.example

import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import com.example.data.Customer
import com.example.ui.LedgerSummary
import com.example.ui.theme.MyApplicationTheme
import com.github.takahirom.roborazzi.RobolectricDeviceQualifiers
import com.github.takahirom.roborazzi.captureRoboImage
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = RobolectricDeviceQualifiers.Pixel8, sdk = [36])
class GreetingScreenshotTest {

  @get:Rule val composeTestRule = createComposeRule()

  @Test
  fun greeting_screenshot() {
    composeTestRule.setContent {
      MyApplicationTheme {
        DashboardScreen(
          customers = listOf(
            Customer(
              id = 1,
              name = "Ramesh Kumar",
              phone = "+91 98765 43210",
              businessName = "Kiran Provision Store",
              balance = 2500.0 // रमेश owes us ₹2500
            ),
            Customer(
              id = 2,
              name = "Suresh Patel",
              phone = "+91 99988 77766",
              balance = -500.0 // We owe सुरेश ₹500 (Advance)
            )
          ),
          summary = LedgerSummary(
            totalDue = 2500.0,
            totalAdvance = 500.0,
            netBalance = 2000.0
          ),
          searchQuery = "",
          onSearchQueryChange = {},
          currentFilter = com.example.ui.CustomerFilter.ALL,
          onFilterChange = {},
          onCustomerClick = {},
          onAddCustomerClick = {},
          onDeleteCustomerClick = {},
          onLogoutClick = {}
        )
      }
    }

    composeTestRule.onRoot().captureRoboImage(filePath = "src/test/screenshots/greeting.png")
  }
}
