package com.example.phonecleaner.billing

/**
 * Interface for premium status changes
 */
interface PremiumListener {
    /**
     * Called when premium is activated
     */
    fun premiumActivated()
    
    /**
     * Called when premium is not activated or revoked
     */
    fun premiumNotActivated()
}

