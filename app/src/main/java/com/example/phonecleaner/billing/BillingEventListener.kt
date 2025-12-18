package com.example.phonecleaner.billing

import com.android.billingclient.api.Purchase

/**
 * Interface for handling billing events
 */
interface BillingEventListener {
    /**
     * Called when products are successfully purchased
     */
    fun onProductsPurchased(purchases: List<Purchase>)
    
    /**
     * Called when a purchase is acknowledged
     */
    fun onPurchaseAcknowledged(purchase: Purchase)
    
    /**
     * Called when a purchase is consumed
     */
    fun onPurchaseConsumed(purchase: Purchase)
    
    /**
     * Called when a billing error occurs
     */
    fun onBillingError(errorType: BillingErrorType)
}

/**
 * Enum representing different types of billing errors
 */
enum class BillingErrorType {
    CLIENT_NOT_READY,
    CLIENT_DISCONNECTED,
    PRODUCT_NOT_EXIST,
    BILLING_ERROR,
    USER_CANCELED,
    SERVICE_UNAVAILABLE,
    BILLING_UNAVAILABLE,
    ITEM_UNAVAILABLE,
    DEVELOPER_ERROR,
    ERROR,
    ITEM_ALREADY_OWNED,
    ITEM_NOT_OWNED,
    SERVICE_DISCONNECTED,
    ACKNOWLEDGE_ERROR,
    ACKNOWLEDGE_WARNING,
    OLD_PURCHASE_TOKEN_NOT_FOUND,
    UNKNOWN_ERROR
}

