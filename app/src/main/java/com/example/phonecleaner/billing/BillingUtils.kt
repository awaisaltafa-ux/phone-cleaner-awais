package com.example.phonecleaner.billing

import android.annotation.SuppressLint
import android.app.Activity
import android.content.Context
import android.os.Handler
import android.os.Looper
import android.util.Log
import androidx.lifecycle.MutableLiveData
import com.android.billingclient.api.AcknowledgePurchaseParams
import com.android.billingclient.api.BillingClient
import com.android.billingclient.api.BillingClientStateListener
import com.android.billingclient.api.BillingFlowParams
import com.android.billingclient.api.BillingResult
import com.android.billingclient.api.PendingPurchasesParams
import com.android.billingclient.api.ProductDetails
import com.android.billingclient.api.Purchase
import com.android.billingclient.api.PurchasesUpdatedListener
import com.android.billingclient.api.QueryProductDetailsParams
import com.android.billingclient.api.QueryProductDetailsResult
import com.android.billingclient.api.QueryPurchasesParams
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@SuppressLint("StaticFieldLeak")
object BillingUtils {
    
    private const val TAG = "BillingUtils"
    
    private var billingClient: BillingClient? = null
    private val handler by lazy { Handler(Looper.getMainLooper()) }
    
    lateinit var billingPreferences: BillingPreferences
    

    @JvmField
    var isPurchased: Boolean = false
    
    var isPremiumUser = false
    
    @JvmField
    var isPremium: MutableLiveData<Boolean> = MutableLiveData(false)
    
    var premiumListener: PremiumListener? = null
    
    private var billingEventListener: BillingEventListener? = null
    
    private val productDetailsMap = mutableMapOf<String, ProductDetails>()
    
    // Cache for purchase status
    private var cachedSubsPurchases: List<Purchase> = emptyList()
    
    /**
     * Set up billing connection
     */
    fun setUpConnection(context: Context) {
        Log.i(TAG, "setUpConnection")
        
        billingPreferences = BillingPreferences(context)
        isPurchased = billingPreferences.getBooleanPreferences("USER_PREMIUM")
        
        billingClient = BillingClient.newBuilder(context)
            .setListener(purchasesUpdatedListener)
            .enablePendingPurchases(
                PendingPurchasesParams.newBuilder()
                    .enableOneTimeProducts()
                    .build()
            )
            .enableAutoServiceReconnection()
            .build()
        
        startConnection(context)
    }
    
    /**
     * Start billing client connection
     */
    private fun startConnection(context: Context) {
        billingClient?.startConnection(object : BillingClientStateListener {
            override fun onBillingSetupFinished(billingResult: BillingResult) {
                if (billingResult.responseCode == BillingClient.BillingResponseCode.OK) {
                    Log.i(TAG, "onBillingSetupFinished: Success")
                    onClientReady(context)
                } else {
                    Log.e(TAG, "onBillingSetupFinished: ${billingResult.debugMessage}")
                    billingEventListener?.onBillingError(BillingErrorType.CLIENT_NOT_READY)
                }
            }
            
            override fun onBillingServiceDisconnected() {
                Log.w(TAG, "onBillingServiceDisconnected")
                billingEventListener?.onBillingError(BillingErrorType.CLIENT_DISCONNECTED)
                // Try to restart the connection after a delay
                handler.postDelayed({
                    startConnection(context)
                }, 3000)
            }
        })
    }
    
    /**
     * Called when billing client is ready
     */
    private fun onClientReady(context: Context) {
        Log.i(TAG, "onClientReady")
        
        isPremium(context)
        
        // Fetch active purchases
        fetchActivePurchases()
        
        // Query product details
        queryProductDetails(context)
        
        // Check premium status after a delay to allow queries to complete
        handler.postDelayed({
            CoroutineScope(Dispatchers.IO).launch {
                delay(3000) // Increased delay to allow async queries to complete

                withContext(Dispatchers.Main) {
                    val prices = getAllProductPrices()
                    Log.d(TAG, "allPrice: $prices")
                    Log.d(TAG, "Product details map size: ${productDetailsMap.size}")
                    Log.d(TAG, "Product IDs in map: ${productDetailsMap.keys}")
                    
                    val isInAppPremium = isInAppPremiumUser()
                    val isSubsPremium = isSubsPremiumUser()
                    
                    if (isInAppPremium || isSubsPremium) {
                        // Commented out premium activation - uncomment when needed
                        // billingPreferences.setPremiumUser(true)
                        // Log.i(TAG, "setUpConnection: is Premium")
                        // isPurchased = true
                        // isPremium.postValue(true)
                        
                        billingPreferences.setPremiumUser(false)
                        Log.i(TAG, "setUpConnection: is Premium")
                        isPurchased = false
                        isPremium.postValue(false)
                        premiumListener?.premiumActivated()
                    } else {
                        billingPreferences.setPremiumUser(false)
                        Log.i(TAG, "setUpConnection: is not Premium")
                        isPurchased = false
                        isPremium.postValue(false)
                        premiumListener?.premiumNotActivated()
                    }
                }
            }
        }, 1500)
    }
    
    /**
     * Query product details for subscriptions
     */
    private fun queryProductDetails(context: Context) {
        // Query subscriptions
        val subscriptionIds = listOf(
            BillingConstants.WEEKLY_BASE,
            BillingConstants.MONTHLY_BASE,
            BillingConstants.YEARLY_BASE
        )
        
        val subscriptionParams = subscriptionIds.map { productId: String ->
            QueryProductDetailsParams.Product.newBuilder()
                .setProductId(productId)
                .setProductType(BillingClient.ProductType.SUBS)
                .build()
        }
        
        val subscriptionParamsList = QueryProductDetailsParams.newBuilder()
            .setProductList(subscriptionParams)
            .build()
        
        billingClient?.queryProductDetailsAsync(subscriptionParamsList) { result: BillingResult, productDetailsResult: QueryProductDetailsResult ->
            Log.d(TAG, "Subscription query result: code=${result.responseCode}, msg=${result.debugMessage}, count=${productDetailsResult.productDetailsList.size}")
            if (result.responseCode == BillingClient.BillingResponseCode.OK) {
                if (productDetailsResult.productDetailsList.isEmpty()) {
                    Log.w(TAG, "No subscription products found. Make sure products are created in Google Play Console with IDs: $subscriptionIds")
                } else {
                    productDetailsResult.productDetailsList.forEach { productDetails: ProductDetails ->
                        productDetailsMap[productDetails.productId] = productDetails
                        Log.d(TAG, "Loaded subscription product: ${productDetails.productId}, title=${productDetails.title}")
                    }
                }
            } else {
                Log.e(TAG, "Failed to query subscriptions: code=${result.responseCode}, msg=${result.debugMessage}")
            }
        }
    }
    
    /**
     * Purchases updated listener
     */
    private val purchasesUpdatedListener = object : PurchasesUpdatedListener {
        override fun onPurchasesUpdated(billingResult: BillingResult, purchases: MutableList<Purchase>?) {
            if (billingResult.responseCode == BillingClient.BillingResponseCode.OK && purchases != null) {
                handlePurchases(purchases)
                billingEventListener?.onProductsPurchased(purchases)
            } else if (billingResult.responseCode == BillingClient.BillingResponseCode.USER_CANCELED) {
                Log.i(TAG, "User canceled the purchase")
                billingEventListener?.onBillingError(BillingErrorType.USER_CANCELED)
            } else {
                Log.e(TAG, "Purchase error: ${billingResult.debugMessage}")
                billingEventListener?.onBillingError(mapBillingResponseToErrorType(billingResult.responseCode))
            }
        }
    }
    
    /**
     * Handle purchases
     */
    private fun handlePurchases(purchases: List<Purchase>) {
        for (purchase in purchases) {
            if (purchase.purchaseState == Purchase.PurchaseState.PURCHASED) {
                if (!purchase.isAcknowledged) {
                    acknowledgePurchase(purchase)
                }
                verifyAndEnablePremium(purchase)
            }
        }
    }
    
    /**
     * Acknowledge purchase
     */
    private fun acknowledgePurchase(purchase: Purchase) {
        val acknowledgeParams = AcknowledgePurchaseParams.newBuilder()
            .setPurchaseToken(purchase.purchaseToken)
            .build()
        
        billingClient?.acknowledgePurchase(acknowledgeParams) { billingResult ->
            if (billingResult.responseCode == BillingClient.BillingResponseCode.OK) {
                Log.i(TAG, "Purchase acknowledged successfully")
                billingEventListener?.onPurchaseAcknowledged(purchase)
            } else {
                Log.e(TAG, "Failed to acknowledge purchase: ${billingResult.debugMessage}")
                billingEventListener?.onBillingError(BillingErrorType.ACKNOWLEDGE_ERROR)
            }
        }
    }
    
    /**
     * Verify and enable premium
     */
    private fun verifyAndEnablePremium(purchase: Purchase) {
        billingPreferences.setPremiumUser(true)
        isPurchased = true
        isPremium.postValue(true)
        premiumListener?.premiumActivated()
    }
    
    /**
     * Fetch active purchases
     */
    private fun fetchActivePurchases() {
        // Query subscription purchases
        val subsParams = QueryPurchasesParams.newBuilder()
            .setProductType(BillingClient.ProductType.SUBS)
            .build()
        
        billingClient?.queryPurchasesAsync(subsParams) { result: BillingResult, purchases: List<Purchase> ->
            if (result.responseCode == BillingClient.BillingResponseCode.OK) {
                cachedSubsPurchases = purchases
                purchases.forEach { purchase: Purchase ->
                    if (purchase.purchaseState == Purchase.PurchaseState.PURCHASED) {
                        if (!purchase.isAcknowledged) {
                            acknowledgePurchase(purchase)
                        }
                    }
                }
            } else {
                Log.e(TAG, "Failed to query subscription purchases: ${result.debugMessage}")
            }
        }
    }
    
    /**
     * Check if user has active in-app premium
     * Uses cached purchases from async query
     */
    private fun isInAppPremiumUser(): Boolean {
        // No in-app products, return false
        return false
    }
    
    /**
     * Check if user has active subscription premium
     * Uses cached purchases from async query
     */
    private fun isSubsPremiumUser(): Boolean {
        return cachedSubsPurchases.any { purchase: Purchase ->
            purchase.purchaseState == Purchase.PurchaseState.PURCHASED
        }
    }
    
    /**
     * Check premium status
     */
    private fun isPremium(context: Context): Boolean {
        val inAppPremium = isInAppPremiumUser()
        val subsPremium = isSubsPremiumUser()
        
        isPremiumUser = inAppPremium || subsPremium
        isPurchased = isPremiumUser
        
        return isPremiumUser
    }
    
    /**
     * Set billing event listener
     */
    fun setBillingEventListener(listener: BillingEventListener) {
        billingEventListener = listener
    }
    
    /**
     * Purchase in-app product (deprecated - use subscribe instead)
     */
    fun purchase(activity: Activity) {
        Log.w(TAG, "purchase() method called but no in-app products configured. Use subscribe() instead.")
        billingEventListener?.onBillingError(BillingErrorType.PRODUCT_NOT_EXIST)
    }
    
    /**
     * Subscribe to a subscription product
     */
    fun subscribe(activity: Activity, productId: String, offerId: String? = null) {
        val productDetails = productDetailsMap[productId]
        if (productDetails == null) {
            Log.e(TAG, "Product details not found for $productId")
            billingEventListener?.onBillingError(BillingErrorType.PRODUCT_NOT_EXIST)
            return
        }
        
        val offerToken = if (offerId != null && productDetails.subscriptionOfferDetails != null) {
            productDetails.subscriptionOfferDetails?.find { it.offerId == offerId }?.offerToken
        } else {
            productDetails.subscriptionOfferDetails?.firstOrNull()?.offerToken
        }
        
        if (offerToken == null) {
            Log.e(TAG, "Offer token not found for $productId")
            billingEventListener?.onBillingError(BillingErrorType.PRODUCT_NOT_EXIST)
            return
        }
        
        val productDetailsParamsList = listOf(
            BillingFlowParams.ProductDetailsParams.newBuilder()
                .setProductDetails(productDetails)
                .setOfferToken(offerToken)
                .build()
        )
        
        val billingFlowParams = BillingFlowParams.newBuilder()
            .setProductDetailsParamsList(productDetailsParamsList)
            .build()
        
        billingClient?.launchBillingFlow(activity, billingFlowParams)
    }
    
    /**
     * Get product price by key and offer ID
     * basePlan can be a productId or basePlanId
     */
    fun getProductPriceByKey(basePlan: String, offerId: String?): String {
        // First, try to find by productId
        var productDetails = productDetailsMap[basePlan]
        
        // If not found, search through all products for matching basePlanId
        if (productDetails == null) {
            productDetails = productDetailsMap.values.find { details ->
                details.subscriptionOfferDetails?.any { offer ->
                    offer.basePlanId == basePlan
                } == true
            }
        }
        
        // If still not found and offerId is provided, search by offerId
        if (productDetails == null && offerId != null) {
            productDetails = productDetailsMap.values.find { details ->
                details.subscriptionOfferDetails?.any { offer ->
                    offer.offerId == offerId
                } == true
            }
        }
        
        // If product details found, get the price
        if (productDetails != null) {
            when (productDetails.productType) {
                BillingClient.ProductType.INAPP -> {
                    return productDetails.oneTimePurchaseOfferDetails?.formattedPrice ?: ""
                }
                BillingClient.ProductType.SUBS -> {
                    val offers = productDetails.subscriptionOfferDetails
                    if (offers != null) {
                        val offer = if (offerId != null && offerId.isNotEmpty()) {
                            // Find by offerId
                            offers.find { it.offerId == offerId }
                                ?: offers.find { it.basePlanId == basePlan }
                                ?: offers.firstOrNull()
                        } else {
                            // Find by basePlanId or get first
                            offers.find { it.basePlanId == basePlan }
                                ?: offers.firstOrNull()
                        }
                        return offer?.pricingPhases?.pricingPhaseList?.firstOrNull()?.formattedPrice ?: ""
                    }
                }
                else -> return ""
            }
        }
        
        return ""
    }
    
    /**
     * Get all product prices
     */
    fun getAllProductPrices(): Map<String, String> {
        val prices = mutableMapOf<String, String>()
        productDetailsMap.forEach { (key, value) ->
            if (value.productType == BillingClient.ProductType.INAPP) {
                prices[key] = value.oneTimePurchaseOfferDetails?.formattedPrice ?: ""
            } else {
                val price = value.subscriptionOfferDetails?.firstOrNull()
                    ?.pricingPhases?.pricingPhaseList?.firstOrNull()?.formattedPrice ?: ""
                prices[key] = price
            }
        }
        return prices
    }


    fun getWeekly(): String {
        return getProductPriceByKey(
            BillingConstants.WEEKLY_BASE,
            ""
        )
    }

    fun getMonthly(): String {
        return getProductPriceByKey(
            BillingConstants.MONTHLY_BASE,
            ""
        )
    }
    
    fun getYearly(): String {
        return getProductPriceByKey(
            BillingConstants.YEARLY_BASE,
            ""
        )
    }

    private fun mapBillingResponseToErrorType(responseCode: Int): BillingErrorType {
        return when (responseCode) {
            BillingClient.BillingResponseCode.SERVICE_DISCONNECTED -> BillingErrorType.SERVICE_DISCONNECTED
            BillingClient.BillingResponseCode.OK -> BillingErrorType.ERROR // Should not happen
            BillingClient.BillingResponseCode.USER_CANCELED -> BillingErrorType.USER_CANCELED
            BillingClient.BillingResponseCode.SERVICE_UNAVAILABLE -> BillingErrorType.SERVICE_UNAVAILABLE
            BillingClient.BillingResponseCode.BILLING_UNAVAILABLE -> BillingErrorType.BILLING_UNAVAILABLE
            BillingClient.BillingResponseCode.ITEM_UNAVAILABLE -> BillingErrorType.ITEM_UNAVAILABLE
            BillingClient.BillingResponseCode.DEVELOPER_ERROR -> BillingErrorType.DEVELOPER_ERROR
            BillingClient.BillingResponseCode.ERROR -> BillingErrorType.ERROR
            BillingClient.BillingResponseCode.ITEM_ALREADY_OWNED -> BillingErrorType.ITEM_ALREADY_OWNED
            BillingClient.BillingResponseCode.ITEM_NOT_OWNED -> BillingErrorType.ITEM_NOT_OWNED
            else -> BillingErrorType.UNKNOWN_ERROR
        }
    }
}

