package org.fossify.messages.activities

import android.content.Intent
import android.os.Bundle
import org.fossify.commons.activities.AppLockActivity
import org.fossify.commons.activities.BaseSimpleActivity
import org.fossify.commons.extensions.overrideActivityTransition
import org.fossify.messages.R
import org.fossify.messages.helpers.EmeraldThemeHelper

open class SimpleActivity : BaseSimpleActivity() {
    private var spoofOrgPackage = false

    override fun getPackageName(): String =
        if (spoofOrgPackage) "org.fossify.messages" else super.getPackageName()

    @Suppress("DEPRECATION")
    override fun startActivityForResult(intent: Intent, requestCode: Int, options: Bundle?) {
        if (intent.component?.className == AppLockActivity::class.java.name) {
            intent.setClass(this, EmeraldAppLockActivity::class.java)
        }
        super.startActivityForResult(intent, requestCode, options)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        EmeraldThemeHelper.applyBaseColors(this)
        overrideActivityTransition(org.fossify.commons.R.anim.fadein, org.fossify.commons.R.anim.fadeout, exiting = false)
        spoofOrgPackage = true
        try {
            super.onCreate(savedInstanceState)
        } finally {
            spoofOrgPackage = false
        }
        EmeraldThemeHelper.applyWindowTheme(this)
    }

    override fun onResume() {
        EmeraldThemeHelper.applyBaseColors(this)
        super.onResume()
        EmeraldThemeHelper.applyWindowTheme(this)
    }

    override fun finish() {
        super.finish()
        overrideActivityTransition(org.fossify.commons.R.anim.fadein, org.fossify.commons.R.anim.fadeout, exiting = true)
    }

    override fun getAppIconIDs() = arrayListOf(R.mipmap.ic_launcher)

    override fun getAppLauncherName() = getString(R.string.app_launcher_name)

    override fun getRepositoryName() = "Messages"
}
