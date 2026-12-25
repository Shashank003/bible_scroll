package com.coderustlers.stillword

import android.app.Activity
import android.content.Context
import com.revenuecat.purchases.CustomerInfo
import com.revenuecat.purchases.Offering
import com.revenuecat.purchases.Package
import com.revenuecat.purchases.PurchaseParams
import com.revenuecat.purchases.Purchases
import com.revenuecat.purchases.PurchasesConfiguration
import com.revenuecat.purchases.getCustomerInfoWith
import com.revenuecat.purchases.getOfferingsWith
import com.revenuecat.purchases.purchaseWith
import com.revenuecat.purchases.restorePurchasesWith
import com.revenuecat.purchases.interfaces.UpdatedCustomerInfoListener
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

data class SubscriptionState(
    // null means subscription status has not been verified yet.
    val customerInfo: CustomerInfo? = null,
    val offering: Offering? = null,
    val rescuePackage: Package? = null,
    val checking: Boolean = false,
    val loadingPlans: Boolean = false,
    val busy: Boolean = false,
    val referralAccess: Boolean = false,
    val message: String? = null
) {
    val isPremium: Boolean
        get() = customerInfo?.entitlements?.active?.containsKey(Subscriptions.ENTITLEMENT_ID) == true
    val hasAccess: Boolean get() = isPremium || referralAccess
}

/** Subscription status comes from RevenueCat; reviewer access is a separate local grant. */
object Subscriptions {
    const val ENTITLEMENT_ID = "stillword_pro"
    const val OFFERING_ID = "default"
    // Store-specific PUBLIC SDK key, intended to ship in the Android app.
    private const val PUBLIC_SDK_KEY = "goog_yISNsnuyDishsSkFgBCjalLbrtr"
    private val mutableState = MutableStateFlow(SubscriptionState())
    val state = mutableState.asStateFlow()
    private lateinit var accessPreferences: android.content.SharedPreferences

    fun configure(context: Context) {
        accessPreferences = context.applicationContext.getSharedPreferences("referral_access", Context.MODE_PRIVATE)
        mutableState.update { it.copy(referralAccess = accessPreferences.getBoolean("reviewer", false)) }
        Purchases.configure(PurchasesConfiguration.Builder(context.applicationContext, PUBLIC_SDK_KEY).build())
        Purchases.sharedInstance.updatedCustomerInfoListener = object : UpdatedCustomerInfoListener {
            override fun onReceived(customerInfo: CustomerInfo) {
                mutableState.update { it.copy(customerInfo = customerInfo) }
            }
        }
    }

    fun redeemReferralCode(code: String): Boolean {
        if (!code.trim().equals("REVIEWER", ignoreCase = true)) return false
        accessPreferences.edit().putBoolean("reviewer", true).apply()
        mutableState.update { it.copy(referralAccess = true, message = null) }
        return true
    }

    fun refresh() {
        refreshCustomerInfo()
        loadPlans()
    }

    private fun refreshCustomerInfo() {
        if (state.value.checking) return
        mutableState.update { it.copy(checking = true) }
        Purchases.sharedInstance.getCustomerInfoWith(
            onError = {
                mutableState.update { it.copy(checking = false, message = "Unable to check your subscription. Please try again.") }
            },
            onSuccess = { info ->
                mutableState.update { it.copy(customerInfo = info, checking = false) }
            }
        )
    }

    fun loadPlans() {
        if (state.value.loadingPlans) return
        mutableState.update { it.copy(loadingPlans = true, message = null) }
        Purchases.sharedInstance.getOfferingsWith(
            onError = {
                mutableState.update { it.copy(loadingPlans = false, message = "Subscription plans aren’t available right now. Please try again.") }
            },
            onSuccess = { offerings ->
                val offering = offerings.all[OFFERING_ID]
                val rescue = offerings.all["duplicate_default"]?.availablePackages?.firstOrNull {
                    it.identifier == "custom_yearly_2" &&
                        it.product.defaultOption?.billingPeriod?.unit == com.revenuecat.purchases.models.Period.Unit.YEAR &&
                        it.product.defaultOption?.freePhase == null
                }
                mutableState.update {
                    it.copy(offering = offering, rescuePackage = rescue, loadingPlans = false,
                        message = if (offering?.availablePackages.isNullOrEmpty()) "No subscription plans are available right now." else null)
                }
            }
        )
    }

    fun purchase(activity: Activity, selectedPackage: Package) {
        if (state.value.busy) return
        val option = selectedPackage.product.defaultOption ?: return
        mutableState.update { it.copy(busy = true, message = null) }
        Purchases.sharedInstance.purchaseWith(
            // Purchase the exact option whose trial and pricing phases the paywall displays.
            PurchaseParams.Builder(activity, option).build(),
            onError = { _, cancelled ->
                mutableState.update {
                    it.copy(busy = false, message = if (cancelled) null else "Your purchase hasn’t completed. Please try again or restore purchases.")
                }
            },
            onSuccess = { _, info ->
                mutableState.update {
                    it.copy(customerInfo = info, busy = false,
                        message = if (info.entitlements.active.containsKey(ENTITLEMENT_ID)) null
                        else "Premium isn’t active yet. If payment is pending, access will update after it completes.")
                }
            }
        )
    }

    fun restore() {
        if (state.value.busy) return
        mutableState.update { it.copy(busy = true, message = null) }
        Purchases.sharedInstance.restorePurchasesWith(
            onError = {
                mutableState.update { it.copy(busy = false, message = "Unable to restore purchases. Please try again.") }
            },
            onSuccess = { info ->
                mutableState.update {
                    it.copy(customerInfo = info, busy = false,
                        message = if (info.entitlements.active.containsKey(ENTITLEMENT_ID)) "Your subscription has been restored."
                        else "No active subscription was found for this Google Play account.")
                }
            }
        )
    }
}
