package com.android.purebilibili.feature.search

import android.app.Activity
import android.app.SearchManager
import android.content.Intent
import android.os.Bundle
import com.android.purebilibili.MainActivity

/** Search entry for apps that launch an explicit Activity, including OCR tools. */
class SearchActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val searchIntent = Intent(this, MainActivity::class.java).setAction(Intent.ACTION_SEARCH)
        if (intent.action == Intent.ACTION_SEARCH) {
            searchIntent.putExtra(SearchManager.QUERY, intent.getStringExtra(SearchManager.QUERY))
        }
        startActivity(searchIntent)
        finish()
    }
}
