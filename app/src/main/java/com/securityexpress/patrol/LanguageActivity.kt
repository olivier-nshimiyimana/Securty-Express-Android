package com.securityexpress.patrol

import android.content.Intent
import android.os.Bundle
import android.widget.Button

class LanguageActivity : PatrolActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val picking = intent.getBooleanExtra(EXTRA_PICK, false)
        if (!picking && AppLanguage.isChosen(this)) {
            openHome()
            return
        }
        setContentView(R.layout.activity_language)
        findViewById<Button>(R.id.englishButton).setOnClickListener { choose("en") }
        findViewById<Button>(R.id.frenchButton).setOnClickListener { choose("fr") }
    }

    private fun choose(languageTag: String) {
        AppLanguage.apply(this, languageTag)
        AlertNotifications.ensureChannel(this)
        openHome()
    }

    private fun openHome() {
        startActivity(
            Intent(this, MainActivity::class.java).addFlags(
                Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
            )
        )
        finish()
    }

    companion object {
        const val EXTRA_PICK = "pick_language"
    }
}
