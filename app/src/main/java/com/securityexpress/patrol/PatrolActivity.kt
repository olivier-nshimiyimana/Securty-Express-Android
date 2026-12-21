package com.securityexpress.patrol

import android.content.Context
import androidx.appcompat.app.AppCompatActivity

abstract class PatrolActivity : AppCompatActivity() {
    override fun attachBaseContext(newBase: Context) {
        super.attachBaseContext(AppLanguage.wrap(newBase))
    }
}
