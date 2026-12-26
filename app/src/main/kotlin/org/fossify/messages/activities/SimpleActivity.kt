package org.fossify.messages.activities

import android.os.Bundle
import org.fossify.commons.activities.BaseSimpleActivity
import org.fossify.messages.R
import org.fossify.messages.helpers.EmeraldThemeHelper

open class SimpleActivity : BaseSimpleActivity() {
    private var spoofOrgPackage = false

    override fun getPackageName(): String =
        if (spoofOrgPackage) "org.fossify.messages" else super.getPackageName()

    override fun onCreate(savedInstanceState: Bundle?) {
        EmeraldThemeHelper.applyBaseColors(this)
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

    override fun getAppIconIDs() = arrayListOf(R.mipmap.ic_launcher)

    override fun getAppLauncherName() = getString(R.string.app_launcher_name)

    override fun getRepositoryName() = "Messages"
}
