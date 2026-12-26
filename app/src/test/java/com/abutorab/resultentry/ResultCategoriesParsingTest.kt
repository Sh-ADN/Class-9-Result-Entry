package com.abutorab.resultentry

import com.abutorab.resultentry.data.DEFAULT_RESULT_CATEGORIES
import com.abutorab.resultentry.data.ResultCategory
import com.abutorab.resultentry.data.parseResultCategories
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ResultCategoriesParsingTest {

    @Test
    fun parseResultCategories_fallsBackWhenAbsentNullOrEmpty() {
        assertEquals(DEFAULT_RESULT_CATEGORIES, parseResultCategories(JSONObject()))
        assertEquals(
            DEFAULT_RESULT_CATEGORIES,
            parseResultCategories(JSONObject().put("categories", JSONObject.NULL))
        )
        assertEquals(
            DEFAULT_RESULT_CATEGORIES,
            parseResultCategories(JSONObject().put("categories", JSONArray()))
        )
    }

    @Test
    fun parseResultCategories_parsesOrderedCustomCategoriesAndDeduplicates() {
        val json = JSONObject().put(
            "categories",
            JSONArray()
                .put(
                    JSONObject()
                        .put("key", "MERIT")
                        .put("label", "মেধাতালিকা")
                        .put("shortLabel", "মেধা")
                        .put("passed", true)
                )
                .put(
                    JSONObject()
                        .put("key", "HONOURS")
                        .put("label", "সম্মানসূচক")
                        .put("passed", true)
                )
                .put(
                    JSONObject()
                        .put("key", "MERIT")
                        .put("label", "Duplicate Ignored")
                        .put("passed", false)
                )
                .put(
                    JSONObject()
                        .put("key", "NOT_PASSED")
                        .put("label", "অনুত্তীর্ণ")
                        .put("shortLabel", "ফেল")
                        .put("passed", false)
                )
                .put(JSONObject().put("key", "   ").put("label", "Blank Key Ignored"))
        )

        val parsed = parseResultCategories(json)
        assertEquals(
            listOf(
                ResultCategory("MERIT", "মেধাতালিকা", "মেধা", true),
                ResultCategory("HONOURS", "সম্মানসূচক", "সম্মানসূচক", true),
                ResultCategory("NOT_PASSED", "অনুত্তীর্ণ", "ফেল", false)
            ),
            parsed
        )
    }
}
