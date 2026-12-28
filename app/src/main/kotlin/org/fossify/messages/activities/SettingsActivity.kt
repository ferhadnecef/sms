package org.fossify.messages.activities

import android.content.Intent
import android.os.Bundle
import androidx.activity.result.contract.ActivityResultContracts
import org.fossify.commons.activities.ManageBlockedNumbersActivity
import org.fossify.commons.dialogs.ChangeDateTimeFormatDialog
import org.fossify.commons.dialogs.ConfirmationDialog
import org.fossify.commons.dialogs.RadioGroupDialog
import org.fossify.commons.dialogs.SecurityDialog
import org.fossify.commons.extensions.beGone
import org.fossify.commons.extensions.beVisible
import org.fossify.commons.extensions.beVisibleIf
import org.fossify.commons.extensions.formatWithDeprecatedBadge
import org.fossify.commons.extensions.getBlockedNumbers
import org.fossify.commons.extensions.getFontSizeText
import org.fossify.commons.extensions.getProperPrimaryColor
import org.fossify.commons.extensions.toast
import org.fossify.commons.extensions.updateTextColors
import org.fossify.commons.extensions.viewBinding
import org.fossify.commons.helpers.FONT_SIZE_EXTRA_LARGE
import org.fossify.commons.helpers.FONT_SIZE_LARGE
import org.fossify.commons.helpers.FONT_SIZE_MEDIUM
import org.fossify.commons.helpers.FONT_SIZE_SMALL
import org.fossify.commons.helpers.NavigationIcon
import org.fossify.commons.helpers.PROTECTION_FINGERPRINT
import org.fossify.commons.helpers.SHOW_ALL_TABS
import org.fossify.commons.helpers.ensureBackgroundThread
import org.fossify.commons.helpers.isQPlus
import org.fossify.commons.helpers.isTiramisuPlus
import org.fossify.commons.models.RadioItem
import org.fossify.messages.R
import org.fossify.messages.databinding.ActivitySettingsBinding
import org.fossify.messages.dialogs.ExportMessagesDialog
import org.fossify.messages.extensions.config
import org.fossify.messages.extensions.emptyMessagesRecycleBin
import org.fossify.messages.extensions.messagesDB
import org.fossify.messages.helpers.FILE_SIZE_100_KB
import org.fossify.messages.helpers.FILE_SIZE_1_MB
import org.fossify.messages.helpers.FILE_SIZE_200_KB
import org.fossify.messages.helpers.FILE_SIZE_2_MB
import org.fossify.messages.helpers.FILE_SIZE_300_KB
import org.fossify.messages.helpers.FILE_SIZE_600_KB
import org.fossify.messages.helpers.FILE_SIZE_NONE
import org.fossify.messages.helpers.LOCK_SCREEN_NOTHING
import org.fossify.messages.helpers.LOCK_SCREEN_SENDER
import org.fossify.messages.helpers.LOCK_SCREEN_SENDER_MESSAGE
import org.fossify.messages.helpers.MessagesImporter
import org.fossify.messages.helpers.refreshConversations
import java.util.Locale
import kotlin.system.exitProcess

class SettingsActivity : SimpleActivity() {
    private var blockedNumbersAtPause = -1
    private var recycleBinMessages = 0
    private val messagesFileType = "application/json"
    private val messageImportFileTypes = buildList {
        add("application/json")
        add("application/xml")
        add("text/xml")
        if (!isQPlus()) {
            add("application/octet-stream")
        }
    }

    private val getContent =
        registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
            if (uri != null) {
                MessagesImporter(this).importMessages(uri)
            }
        }

    private var exportMessagesDialog: ExportMessagesDialog? = null

    private val saveDocument =
        registerForActivityResult(ActivityResultContracts.CreateDocument(messagesFileType)) { uri ->
            if (uri != null) {
                toast(org.fossify.commons.R.string.exporting)
                exportMessagesDialog?.exportMessages(uri)
            }
        }

    private val binding by viewBinding(ActivitySettingsBinding::inflate)

    private val pickFontFile = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri == null) return@registerForActivityResult
        try {
            val tmpFile = java.io.File(cacheDir, "tmp_custom_font.ttf")
            contentResolver.openInputStream(uri)?.use { input ->
                tmpFile.outputStream().use { output -> input.copyTo(output) }
            } ?: throw IllegalStateException("Empty font stream")
            // Validate font file before replacing active custom font
            android.graphics.Typeface.createFromFile(tmpFile)
            val destFile = java.io.File(filesDir, "custom_font.ttf")
            tmpFile.copyTo(destFile, overwrite = true)
            tmpFile.delete()
            val name = queryFileName(uri) ?: "custom.ttf"
            config.customFontName = name
            config.appFontType = org.fossify.messages.helpers.EmeraldThemeHelper.FONT_CUSTOM
            org.fossify.messages.helpers.EmeraldThemeHelper.clearFontCache()
            binding.settingsFont.text = name
            org.fossify.messages.helpers.EmeraldThemeHelper.applyFontAndSize(this, binding.root)
            toast(getString(R.string.font_loaded, name))
        } catch (_: Exception) {
            toast(getString(R.string.font_load_error))
        }
    }

    private fun queryFileName(uri: android.net.Uri): String? = runCatching {
        contentResolver.query(uri, arrayOf(android.provider.OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
            if (c.moveToFirst()) c.getString(0) else null
        }
    }.getOrNull()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(binding.root)

        setupEdgeToEdge(padBottomImeAndSystem = listOf(binding.settingsNestedScrollview))
        styleSettingsCapsules()
    }

    private fun dp(value: Int): Int =
        (value * resources.displayMetrics.density).toInt()

    private fun styleSettingsCapsules() {
        val holder = binding.settingsHolder
        val hMargin = dp(12)
        val bMargin = dp(8)
        val hPad = dp(18)
        val vPad = dp(10)
        val minH = dp(72)
        val secHPad = dp(20)
        val secTopPad = dp(14)
        val secBotPad = dp(6)
        holder.setPadding(0, dp(4), 0, dp(16))

        for (i in 0 until holder.childCount) {
            val child = holder.getChildAt(i)
            when (child) {
                is android.widget.TextView -> {
                    child.setPadding(secHPad, secTopPad, secHPad, secBotPad)
                }
                is android.view.ViewGroup -> {
                    val lp = child.layoutParams as? android.view.ViewGroup.MarginLayoutParams
                    if (lp != null) {
                        lp.marginStart = hMargin
                        lp.marginEnd = hMargin
                        lp.topMargin = 0
                        lp.bottomMargin = bMargin
                        child.layoutParams = lp
                    }
                    child.setPadding(hPad, vPad, hPad, vPad)
                    if (child.id != R.id.settings_glass_opacity_holder) {
                        child.minimumHeight = minH
                        if (child is android.widget.RelativeLayout) {
                            child.gravity = android.view.Gravity.CENTER_VERTICAL
                        } else if (child is androidx.constraintlayout.widget.ConstraintLayout) {
                            child.minHeight = minH
                        }
                    }
                }
                else -> {
                    child.beGone()
                }
            }
        }
        updateCapsuleBackgrounds()
    }

    private fun updateCapsuleBackgrounds() {
        val holder = binding.settingsHolder
        for (i in 0 until holder.childCount) {
            val child = holder.getChildAt(i)
            if (child is android.view.ViewGroup) {
                child.background = org.fossify.messages.helpers.EmeraldThemeHelper.cardDrawable(this, 22f)
            }
        }
    }

    override fun onResume() {
        super.onResume()
        setupTopAppBar(binding.settingsAppbar, NavigationIcon.Arrow)

        setupEmeraldTheme()
        setupGlassOpacity()
        setupDeliveryStyle()
        setupCustomizeNotifications()
        setupUseEnglish()
        setupLanguage()
        setupManageBlockedNumbers()
        setupManageBlockedKeywords()
        setupChangeDateTimeFormat()
        setupFontSize()
        setupFontFamily()
        setupShowCharacterCounter()
        setupUseSimpleCharacters()
        setupSendOnEnter()
        setupEnableDeliveryReports()
        setupSendLongMessageAsMMS()
        setupGroupMessageAsMMS()
        setupKeepConversationsArchived()
        setupLockScreenVisibility()
        setupMMSFileSizeLimit()
        setupUseRecycleBin()
        setupEmptyRecycleBin()
        setupAppPasswordProtection()
        setupMessagesExport()
        setupMessagesImport()
        updateTextColors(binding.settingsNestedScrollview)
        updateCapsuleBackgrounds()
        org.fossify.messages.helpers.EmeraldThemeHelper.applyFontAndSize(this, binding.root)

        if (
            blockedNumbersAtPause != -1 && blockedNumbersAtPause != getBlockedNumbers().hashCode()
        ) {
            refreshConversations()
        }

        arrayOf(
            binding.settingsColorCustomizationSectionLabel,
            binding.settingsGeneralSettingsLabel,
            binding.settingsOutgoingMessagesLabel,
            binding.settingsNotificationsLabel,
            binding.settingsArchivedMessagesLabel,
            binding.settingsRecycleBinLabel,
            binding.settingsSecurityLabel,
            binding.settingsMigratingLabel
        ).forEach {
            it.setTextColor(getProperPrimaryColor())
        }
    }

    private fun setupMessagesExport() {
        binding.settingsExportMessagesHolder.setOnClickListener {
            exportMessagesDialog = ExportMessagesDialog(this) { fileName ->
                saveDocument.launch("$fileName.json")
            }
        }
    }

    private fun setupMessagesImport() {
        binding.settingsImportMessagesHolder.setOnClickListener {
            getContent.launch(messageImportFileTypes.toTypedArray())
        }
    }

    override fun onPause() {
        super.onPause()
        blockedNumbersAtPause = getBlockedNumbers().hashCode()
    }

    private fun setupEmeraldTheme() = binding.apply {
        val labels = arrayOf(
            org.fossify.messages.helpers.EmeraldThemeHelper.THEME_AUTO to "Авто",
            org.fossify.messages.helpers.EmeraldThemeHelper.THEME_AMOLED to "AMOLED",
            org.fossify.messages.helpers.EmeraldThemeHelper.THEME_LIQUID_GLASS to "Стекло жидкое",
            org.fossify.messages.helpers.EmeraldThemeHelper.THEME_FROSTED_GLASS to "Стекло матовое"
        )
        fun updateLabel() {
            val cur = config.appThemeMode
            settingsAppThemeValue.text = labels.firstOrNull { it.first == cur }?.second ?: "Стекло жидкое"
            val isGlass = cur == org.fossify.messages.helpers.EmeraldThemeHelper.THEME_LIQUID_GLASS ||
                cur == org.fossify.messages.helpers.EmeraldThemeHelper.THEME_FROSTED_GLASS
            settingsGlassOpacityHolder.visibility = if (isGlass) android.view.View.VISIBLE else android.view.View.GONE
        }
        updateLabel()
        settingsAppThemeHolder.setOnClickListener {
            val items = arrayListOf(
                RadioItem(0, "Авто", org.fossify.messages.helpers.EmeraldThemeHelper.THEME_AUTO),
                RadioItem(1, "AMOLED", org.fossify.messages.helpers.EmeraldThemeHelper.THEME_AMOLED),
                RadioItem(2, "Стекло жидкое", org.fossify.messages.helpers.EmeraldThemeHelper.THEME_LIQUID_GLASS),
                RadioItem(3, "Стекло матовое", org.fossify.messages.helpers.EmeraldThemeHelper.THEME_FROSTED_GLASS)
            )
            RadioGroupDialog(this@SettingsActivity, items, config.appThemeMode) {
                config.appThemeMode = it as Int
                org.fossify.messages.helpers.EmeraldThemeHelper.applyBaseColors(this@SettingsActivity)
                updateLabel()
                recreate()
            }
        }
    }

    private fun setupGlassOpacity() = binding.apply {
        fun updatePreview() {
            settingsGlassOpacityValue.text = "${config.glassOpacity}%"
            settingsGlassPreview.background = org.fossify.messages.helpers.EmeraldThemeHelper.cardDrawable(this@SettingsActivity, 16f)
            updateCapsuleBackgrounds()
        }
        settingsGlassOpacitySeek.progress = (config.glassOpacity - 10).coerceIn(0, 85)
        updatePreview()
        settingsGlassOpacitySeek.setOnSeekBarChangeListener(object : android.widget.SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(seekBar: android.widget.SeekBar?, progress: Int, fromUser: Boolean) {
                val pct = (progress + 10).coerceIn(10, 95)
                if (fromUser) config.glassOpacity = pct
                updatePreview()
            }
            override fun onStartTrackingTouch(seekBar: android.widget.SeekBar?) = Unit
            override fun onStopTrackingTouch(seekBar: android.widget.SeekBar?) {
                refreshConversations()
            }
        })
    }

    private fun setupDeliveryStyle() = binding.apply {
        val styles = arrayOf(
            org.fossify.messages.helpers.EmeraldThemeHelper.DELIVERY_CHECKS to "✓ / ✓✓ (Галочки)",
            org.fossify.messages.helpers.EmeraldThemeHelper.DELIVERY_DOTS to "• / •• (Точки)",
            org.fossify.messages.helpers.EmeraldThemeHelper.DELIVERY_CIRCLES to "○ / ● (Кружки)",
            org.fossify.messages.helpers.EmeraldThemeHelper.DELIVERY_ARROW_CHECK to "↑ / ✓ (Стрелка / Галочка)",
            org.fossify.messages.helpers.EmeraldThemeHelper.DELIVERY_TEXT to "Отпр. / Дост. (Текст)"
        )
        fun updateLabel() {
            settingsDeliveryStyleValue.text = styles.firstOrNull { it.first == config.deliveryIndicatorStyle }?.second ?: "✓ / ✓✓ (Галочки)"
        }
        updateLabel()
        settingsDeliveryStyleHolder.setOnClickListener {
            val items = ArrayList(styles.map { RadioItem(it.first, it.second, it.first) })
            RadioGroupDialog(this@SettingsActivity, items, config.deliveryIndicatorStyle) {
                config.deliveryIndicatorStyle = it as Int
                updateLabel()
            }
        }
    }

    private fun setupCustomizeNotifications() = binding.apply {
        settingsCustomizeNotificationsHolder.setOnClickListener {
            launchCustomizeNotificationsIntent()
        }
    }

    private fun setupUseEnglish() = binding.apply {
        settingsUseEnglishHolder.beVisibleIf(
            (config.wasUseEnglishToggled || Locale.getDefault().language != "en")
                    && !isTiramisuPlus()
        )
        settingsUseEnglish.isChecked = config.useEnglish
        settingsUseEnglishHolder.setOnClickListener {
            settingsUseEnglish.toggle()
            config.useEnglish = settingsUseEnglish.isChecked
            exitProcess(0)
        }
    }

    private fun setupLanguage() = binding.apply {
        settingsLanguage.text = Locale.getDefault().displayLanguage
        if (isTiramisuPlus()) {
            settingsLanguageHolder.beVisible()
            settingsLanguageHolder.setOnClickListener {
                launchChangeAppLanguageIntent()
            }
        } else {
            settingsLanguageHolder.beGone()
        }
    }

    private fun setupManageBlockedNumbers() = binding.apply {
        settingsManageBlockedNumbers.text =
            getString(org.fossify.commons.R.string.manage_blocked_numbers)
        settingsManageBlockedNumbersHolder.beVisible()
        settingsManageBlockedNumbersHolder.setOnClickListener {
            Intent(this@SettingsActivity, ManageBlockedNumbersActivity::class.java).apply {
                startActivity(this)
            }
        }
    }

    private fun setupManageBlockedKeywords() = binding.apply {
        settingsManageBlockedKeywords.text =
            getString(R.string.manage_blocked_keywords)

        settingsManageBlockedKeywordsHolder.setOnClickListener {
            Intent(this@SettingsActivity, ManageBlockedKeywordsActivity::class.java).apply {
                startActivity(this)
            }
        }
    }

    private fun setupChangeDateTimeFormat() = binding.apply {
        settingsChangeDateTimeFormatHolder.setOnClickListener {
            ChangeDateTimeFormatDialog(this@SettingsActivity) {
                refreshConversations()
            }
        }
    }

    private fun setupFontSize() = binding.apply {
        fun fontSizeLabel(): String =
            if (config.fontSize == org.fossify.messages.helpers.EmeraldThemeHelper.FONT_SIZE_SYSTEM) {
                getString(R.string.font_system)
            } else {
                getFontSizeText()
            }
        settingsFontSize.text = fontSizeLabel()
        settingsFontSizeHolder.setOnClickListener {
            val items = arrayListOf(
                RadioItem(org.fossify.messages.helpers.EmeraldThemeHelper.FONT_SIZE_SYSTEM, getString(R.string.font_system)),
                RadioItem(FONT_SIZE_SMALL, getString(org.fossify.commons.R.string.small)),
                RadioItem(FONT_SIZE_MEDIUM, getString(org.fossify.commons.R.string.medium)),
                RadioItem(FONT_SIZE_LARGE, getString(org.fossify.commons.R.string.large)),
                RadioItem(
                    FONT_SIZE_EXTRA_LARGE,
                    getString(org.fossify.commons.R.string.extra_large)
                )
            )

            RadioGroupDialog(this@SettingsActivity, items, config.fontSize) {
                config.fontSize = it as Int
                settingsFontSize.text = fontSizeLabel()
                org.fossify.messages.helpers.EmeraldThemeHelper.applyFontAndSize(this@SettingsActivity, binding.root)
            }
        }
    }

    private fun setupFontFamily() = binding.apply {
        fun fontLabel(): String = when (config.appFontType) {
            org.fossify.messages.helpers.EmeraldThemeHelper.FONT_HELVETICA -> getString(R.string.font_helvetica)
            org.fossify.messages.helpers.EmeraldThemeHelper.FONT_SERIF -> getString(R.string.font_serif)
            org.fossify.messages.helpers.EmeraldThemeHelper.FONT_MONO -> getString(R.string.font_mono)
            org.fossify.messages.helpers.EmeraldThemeHelper.FONT_CUSTOM ->
                config.customFontName.ifEmpty { getString(R.string.font_load_file) }
            else -> getString(R.string.font_system)
        }
        settingsFont.text = fontLabel()
        settingsFontHolder.setOnClickListener {
            val items = arrayListOf(
                RadioItem(org.fossify.messages.helpers.EmeraldThemeHelper.FONT_SYSTEM, getString(R.string.font_system)),
                RadioItem(org.fossify.messages.helpers.EmeraldThemeHelper.FONT_HELVETICA, getString(R.string.font_helvetica)),
                RadioItem(org.fossify.messages.helpers.EmeraldThemeHelper.FONT_SERIF, getString(R.string.font_serif)),
                RadioItem(org.fossify.messages.helpers.EmeraldThemeHelper.FONT_MONO, getString(R.string.font_mono)),
                RadioItem(org.fossify.messages.helpers.EmeraldThemeHelper.FONT_CUSTOM, getString(R.string.font_load_file)),
            )
            RadioGroupDialog(this@SettingsActivity, items, config.appFontType) {
                val chosen = it as Int
                if (chosen == org.fossify.messages.helpers.EmeraldThemeHelper.FONT_CUSTOM) {
                    pickFontFile.launch(arrayOf("font/ttf", "font/otf", "application/x-font-ttf", "application/x-font-opentype", "*/*"))
                } else {
                    config.appFontType = chosen
                    org.fossify.messages.helpers.EmeraldThemeHelper.clearFontCache()
                    settingsFont.text = fontLabel()
                    org.fossify.messages.helpers.EmeraldThemeHelper.applyFontAndSize(this@SettingsActivity, binding.root)
                }
            }
        }
    }

    private fun setupShowCharacterCounter() = binding.apply {
        settingsShowCharacterCounter.isChecked = config.showCharacterCounter
        settingsShowCharacterCounterHolder.setOnClickListener {
            settingsShowCharacterCounter.toggle()
            config.showCharacterCounter = settingsShowCharacterCounter.isChecked
        }
    }

    private fun setupUseSimpleCharacters() = binding.apply {
        settingsUseSimpleCharacters.isChecked = config.useSimpleCharacters
        settingsUseSimpleCharactersHolder.setOnClickListener {
            settingsUseSimpleCharacters.toggle()
            config.useSimpleCharacters = settingsUseSimpleCharacters.isChecked
        }
    }

    private fun setupSendOnEnter() = binding.apply {
        settingsSendOnEnter.isChecked = config.sendOnEnter
        settingsSendOnEnterHolder.setOnClickListener {
            settingsSendOnEnter.toggle()
            config.sendOnEnter = settingsSendOnEnter.isChecked
        }
    }

    private fun setupEnableDeliveryReports() = binding.apply {
        settingsEnableDeliveryReports.isChecked = config.enableDeliveryReports
        settingsEnableDeliveryReportsHolder.setOnClickListener {
            settingsEnableDeliveryReports.toggle()
            config.enableDeliveryReports = settingsEnableDeliveryReports.isChecked
        }
    }

    private fun setupSendLongMessageAsMMS() = binding.apply {
        settingsSendLongMessageMms.isChecked = config.sendLongMessageMMS
        settingsSendLongMessageMmsHolder.setOnClickListener {
            settingsSendLongMessageMms.toggle()
            config.sendLongMessageMMS = settingsSendLongMessageMms.isChecked
        }
    }

    private fun setupGroupMessageAsMMS() = binding.apply {
        settingsSendGroupMessageMms.isChecked = config.sendGroupMessageMMS
        settingsSendGroupMessageMmsHolder.setOnClickListener {
            settingsSendGroupMessageMms.toggle()
            config.sendGroupMessageMMS = settingsSendGroupMessageMms.isChecked
        }
    }

    private fun setupKeepConversationsArchived() = binding.apply {
        settingsKeepConversationsArchived.isChecked = config.keepConversationsArchived
        settingsKeepConversationsArchivedHolder.setOnClickListener {
            settingsKeepConversationsArchived.toggle()
            config.keepConversationsArchived = settingsKeepConversationsArchived.isChecked
        }
    }

    private fun setupLockScreenVisibility() = binding.apply {
        settingsLockScreenVisibility.text = getLockScreenVisibilityText()
        settingsLockScreenVisibilityHolder.setOnClickListener {
            val items = arrayListOf(
                RadioItem(LOCK_SCREEN_SENDER_MESSAGE, getString(R.string.sender_and_message)),
                RadioItem(LOCK_SCREEN_SENDER, getString(R.string.sender_only)),
                RadioItem(LOCK_SCREEN_NOTHING, getString(org.fossify.commons.R.string.nothing)),
            )

            RadioGroupDialog(this@SettingsActivity, items, config.lockScreenVisibilitySetting) {
                config.lockScreenVisibilitySetting = it as Int
                settingsLockScreenVisibility.text = getLockScreenVisibilityText()
            }
        }
    }

    private fun getLockScreenVisibilityText() = getString(
        when (config.lockScreenVisibilitySetting) {
            LOCK_SCREEN_SENDER_MESSAGE -> R.string.sender_and_message
            LOCK_SCREEN_SENDER -> R.string.sender_only
            else -> org.fossify.commons.R.string.nothing
        }
    )

    private fun setupMMSFileSizeLimit() = binding.apply {
        settingsMmsFileSizeLimit.text = getMMSFileLimitText()
        settingsMmsFileSizeLimitHolder.setOnClickListener {
            val items = arrayListOf(
                RadioItem(7, getString(R.string.mms_file_size_limit_none), FILE_SIZE_NONE),
                RadioItem(6, getString(R.string.mms_file_size_limit_2mb), FILE_SIZE_2_MB),
                RadioItem(5, getString(R.string.mms_file_size_limit_1mb), FILE_SIZE_1_MB),
                RadioItem(4, getString(R.string.mms_file_size_limit_600kb), FILE_SIZE_600_KB),
                RadioItem(3, getString(R.string.mms_file_size_limit_300kb), FILE_SIZE_300_KB),
                RadioItem(2, getString(R.string.mms_file_size_limit_200kb), FILE_SIZE_200_KB),
                RadioItem(1, getString(R.string.mms_file_size_limit_100kb), FILE_SIZE_100_KB),
            )

            val checkedItemId = items.find { it.value == config.mmsFileSizeLimit }?.id ?: 7
            RadioGroupDialog(this@SettingsActivity, items, checkedItemId) {
                config.mmsFileSizeLimit = it as Long
                settingsMmsFileSizeLimit.text = getMMSFileLimitText()
            }
        }
    }

    private fun setupUseRecycleBin() = binding.apply {
        updateRecycleBinButtons()
        settingsUseRecycleBin.isChecked = config.useRecycleBin
        settingsUseRecycleBin.text = formatWithDeprecatedBadge(
            labelRes = org.fossify.commons.R.string.move_items_into_recycle_bin
        )
        settingsUseRecycleBinHolder.setOnClickListener {
            settingsUseRecycleBin.toggle()
            config.useRecycleBin = settingsUseRecycleBin.isChecked
            updateRecycleBinButtons()
        }
    }

    private fun updateRecycleBinButtons() = binding.apply {
        settingsEmptyRecycleBinHolder.beVisibleIf(config.useRecycleBin)
    }

    private fun setupEmptyRecycleBin() = binding.apply {
        ensureBackgroundThread {
            recycleBinMessages = messagesDB.getArchivedCount()
            runOnUiThread {
                settingsEmptyRecycleBinSize.text =
                    resources.getQuantityString(
                        R.plurals.delete_messages,
                        recycleBinMessages,
                        recycleBinMessages
                    )
            }
        }

        settingsEmptyRecycleBinHolder.setOnClickListener {
            if (recycleBinMessages == 0) {
                toast(org.fossify.commons.R.string.recycle_bin_empty)
            } else {
                ConfirmationDialog(
                    activity = this@SettingsActivity,
                    message = "",
                    messageId = R.string.empty_recycle_bin_messages_confirmation,
                    positive = org.fossify.commons.R.string.yes,
                    negative = org.fossify.commons.R.string.no
                ) {
                    ensureBackgroundThread {
                        emptyMessagesRecycleBin()
                    }
                    recycleBinMessages = 0
                    settingsEmptyRecycleBinSize.text =
                        resources.getQuantityString(
                            R.plurals.delete_messages,
                            recycleBinMessages,
                            recycleBinMessages
                        )
                }
            }
        }
    }

    private fun setupAppPasswordProtection() = binding.apply {
        settingsAppPasswordProtection.isChecked = config.isAppPasswordProtectionOn
        settingsAppPasswordProtectionHolder.setOnClickListener {
            if (config.isAppPasswordProtectionOn && config.appProtectionType == PROTECTION_FINGERPRINT) {
                verifyFastBiometric {
                    settingsAppPasswordProtection.isChecked = false
                    config.isAppPasswordProtectionOn = false
                    config.appPasswordHash = ""
                }
                return@setOnClickListener
            }

            val tabToShow = if (config.isAppPasswordProtectionOn) {
                config.appProtectionType
            } else {
                SHOW_ALL_TABS
            }

            SecurityDialog(
                activity = this@SettingsActivity,
                requiredHash = config.appPasswordHash,
                showTabIndex = tabToShow
            ) { hash, type, success ->
                if (success) {
                    val hasPasswordProtection = config.isAppPasswordProtectionOn
                    settingsAppPasswordProtection.isChecked = !hasPasswordProtection
                    config.isAppPasswordProtectionOn = !hasPasswordProtection
                    config.appPasswordHash = if (hasPasswordProtection) "" else hash
                    config.appProtectionType = type

                    if (config.isAppPasswordProtectionOn) {
                        val confirmationTextId =
                            if (config.appProtectionType == PROTECTION_FINGERPRINT) {
                                org.fossify.commons.R.string.fingerprint_setup_successfully
                            } else {
                                org.fossify.commons.R.string.protection_setup_successfully
                            }

                        ConfirmationDialog(
                            activity = this@SettingsActivity,
                            message = "",
                            messageId = confirmationTextId,
                            positive = org.fossify.commons.R.string.ok,
                            negative = 0
                        ) { }
                    }
                }
            }
        }
    }

    private fun verifyFastBiometric(onSuccess: () -> Unit) {
        val manager = androidx.biometric.BiometricManager.from(this)
        val combined = androidx.biometric.BiometricManager.Authenticators.BIOMETRIC_STRONG or
            androidx.biometric.BiometricManager.Authenticators.BIOMETRIC_WEAK
        val authenticators = when {
            manager.canAuthenticate(combined) == androidx.biometric.BiometricManager.BIOMETRIC_SUCCESS -> combined
            manager.canAuthenticate(androidx.biometric.BiometricManager.Authenticators.BIOMETRIC_STRONG) ==
                androidx.biometric.BiometricManager.BIOMETRIC_SUCCESS ->
                androidx.biometric.BiometricManager.Authenticators.BIOMETRIC_STRONG
            else -> androidx.biometric.BiometricManager.Authenticators.BIOMETRIC_WEAK
        }
        val prompt = androidx.biometric.BiometricPrompt(
            this,
            androidx.core.content.ContextCompat.getMainExecutor(this),
            object : androidx.biometric.BiometricPrompt.AuthenticationCallback() {
                override fun onAuthenticationSucceeded(result: androidx.biometric.BiometricPrompt.AuthenticationResult) {
                    onSuccess()
                }
            }
        )
        val promptInfo = androidx.biometric.BiometricPrompt.PromptInfo.Builder()
            .setTitle(getString(org.fossify.commons.R.string.authenticate))
            .setNegativeButtonText(getString(org.fossify.commons.R.string.cancel))
            .setAllowedAuthenticators(authenticators)
            .setConfirmationRequired(false)
            .build()
        runCatching { prompt.authenticate(promptInfo) }
    }

    private fun getMMSFileLimitText() = getString(
        when (config.mmsFileSizeLimit) {
            FILE_SIZE_100_KB -> R.string.mms_file_size_limit_100kb
            FILE_SIZE_200_KB -> R.string.mms_file_size_limit_200kb
            FILE_SIZE_300_KB -> R.string.mms_file_size_limit_300kb
            FILE_SIZE_600_KB -> R.string.mms_file_size_limit_600kb
            FILE_SIZE_1_MB -> R.string.mms_file_size_limit_1mb
            FILE_SIZE_2_MB -> R.string.mms_file_size_limit_2mb
            else -> R.string.mms_file_size_limit_none
        }
    )
}
