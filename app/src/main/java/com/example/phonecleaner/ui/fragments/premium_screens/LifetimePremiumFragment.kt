package com.example.phonecleaner.ui.fragments.premium_screens

import android.os.Bundle
import android.view.View
import android.widget.Toast
import com.ads.module.admob.AppOpenManager
import com.ads.module.billing.AppPurchase
import com.ads.module.funtion.PurchaseListener
import com.example.phonecleaner.base.BaseFragment
import com.example.phonecleaner.databinding.FragmentLifetimePremiumBinding
import com.example.phonecleaner.ui.activities.MainActivity


class LifetimePremiumFragment :
    BaseFragment<FragmentLifetimePremiumBinding>(FragmentLifetimePremiumBinding::inflate) {
    
    override fun setUpClickListeners() {
        AppOpenManager.getInstance().disableAppResume()

        binding.btnClose.setOnClickListener {
            // Close the fragment or navigate back
            parentFragmentManager.popBackStack()
        }
        
        binding.btnSubscribe.setOnClickListener {
            // Handle subscription logic
            handleSubscription()
        }
        
        /*binding.radioLifetime.setOnCheckedChangeListener { _, isChecked ->
            if (isChecked) {
                // Lifetime option is selected
                Toast.makeText(requireContext(), "Lifetime option selected", Toast.LENGTH_SHORT).show()
            }
        }*/


        AppPurchase.getInstance().setPurchaseListener(object : PurchaseListener {
            override fun onProductPurchased(productId: String?, transactionDetails: String?) {
                Toast.makeText(requireActivity(), "onProductPurchased", Toast.LENGTH_SHORT).show()
            }

            override fun displayErrorMessage(errorMsg: String?) {
                Toast.makeText(requireActivity(), "displayErrorMessage", Toast.LENGTH_SHORT).show()
            }

            override fun onUserCancelBilling() {
                Toast.makeText(requireActivity(), "onUserCancelBilling", Toast.LENGTH_SHORT).show()
            }
        })

    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        
        // Set up any additional initialization here
        setupUI()
    }
    
    private fun setupUI() {
        // Any additional UI setup can be done here
        // For example, setting up animations, loading data, etc.
    }
    
    private fun handleSubscription() {
        AppPurchase.getInstance().purchase(requireActivity(), "android.test.purchased")
    }
}