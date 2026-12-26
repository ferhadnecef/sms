package org.fossify.messages.messaging

import android.telephony.SmsManager

class SmsSettings(
    var subscriptionId: Int = DEFAULT_SUBSCRIPTION_ID,
    var deliveryReports: Boolean = false
) {
    companion object {
        const val DEFAULT_SUBSCRIPTION_ID = -1
    }
}

private var smsManagerInstance: SmsManager? = null
private var associatedSubId: Int = -1

@Suppress("DEPRECATION")
fun getSmsManager(subId: Int): SmsManager {
    if (smsManagerInstance == null || subId != associatedSubId) {
        smsManagerInstance = if (subId != SmsSettings.DEFAULT_SUBSCRIPTION_ID) {
            try {
                smsManagerInstance = SmsManager.getSmsManagerForSubscriptionId(subId)
            } catch (e: Exception) {
                e.printStackTrace()
            }
            smsManagerInstance ?: SmsManager.getDefault()
        } else {
            SmsManager.getDefault()
        }
        associatedSubId = subId
    }
    return smsManagerInstance!!
}
