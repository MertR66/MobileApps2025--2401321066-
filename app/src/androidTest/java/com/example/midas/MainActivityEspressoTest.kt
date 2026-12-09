package com.example.midas

import androidx.test.espresso.Espresso.onView
import androidx.test.espresso.action.ViewActions.click
import androidx.test.espresso.action.ViewActions.closeSoftKeyboard
import androidx.test.espresso.action.ViewActions.replaceText
import androidx.test.espresso.assertion.ViewAssertions.matches
import androidx.test.espresso.matcher.RootMatchers.isDialog
import androidx.test.espresso.matcher.ViewMatchers.isDisplayed
import androidx.test.espresso.matcher.ViewMatchers.withHint
import androidx.test.espresso.matcher.ViewMatchers.withId
import androidx.test.espresso.matcher.ViewMatchers.withText
import androidx.test.ext.junit.rules.ActivityScenarioRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.hamcrest.Matchers.allOf
import org.hamcrest.Matchers.containsString
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class MainActivityEspressoTest {

    @get:Rule
    val activityRule = ActivityScenarioRule(MainActivity::class.java)

    @Test
    fun mainFlow_addTransactionAndNavigateSections() {
        val uniqueDesc = "Тест приход ${System.currentTimeMillis()}"

        onView(withId(R.id.tvBalanceAmount)).check(matches(isDisplayed()))
        onView(withId(R.id.btnAddIncome)).check(matches(isDisplayed()))

        onView(withId(R.id.btnAddIncome)).perform(click())

        onView(withHint("Сума (напр. 25.50)"))
            .inRoot(isDialog())
            .perform(replaceText("150.00"), closeSoftKeyboard())

        onView(withHint("Описание (напр. обяд)"))
            .inRoot(isDialog())
            .perform(replaceText(uniqueDesc), closeSoftKeyboard())

        onView(withText("Запази"))
            .inRoot(isDialog())
            .perform(click())

        onView(allOf(withId(R.id.tvDescription), withText(containsString(uniqueDesc))))
            .check(matches(isDisplayed()))

        onView(withId(R.id.nav_stats)).perform(click())
        onView(withId(R.id.tvStatsHeader)).check(matches(isDisplayed()))

        onView(withId(R.id.nav_categories)).perform(click())
        onView(withId(R.id.tvCategoriesHeader)).check(matches(isDisplayed()))

        onView(withId(R.id.nav_more)).perform(click())
        onView(withId(R.id.btnExportCsv)).check(matches(isDisplayed()))

        onView(withId(R.id.nav_home)).perform(click())
        onView(withId(R.id.rvTransactions)).check(matches(isDisplayed()))
    }
}
