package com.example.phonecleaner.ui.fragments.premium_screens

import android.os.Bundle
import android.view.View
import androidx.constraintlayout.utils.widget.ImageFilterView
import androidx.constraintlayout.widget.ConstraintLayout
import com.ads.module.admob.AppOpenManager
import com.example.phonecleaner.R
import com.example.phonecleaner.base.BaseFragment
import com.example.phonecleaner.billing.BillingConstants.MONTHLY_BASE
import com.example.phonecleaner.billing.BillingConstants.YEARLY_BASE
import com.example.phonecleaner.billing.BillingUtils
import com.example.phonecleaner.databinding.FragmentSubscriptionsBinding
import dagger.hilt.android.AndroidEntryPoint

@AndroidEntryPoint
class SubscriptionsFragment :
    BaseFragment<FragmentSubscriptionsBinding>(FragmentSubscriptionsBinding::inflate) {

    private var selectedPlan: String = "yearly" // No default selection

    override fun setUpClickListeners() {
        // Card click listeners
        binding.monthlyCard.setOnClickListener {
            selectPlan("monthly", binding.monthlyCard, binding.radioMonthly)
        }

        binding.yearlyCard.setOnClickListener {
            selectPlan("yearly", binding.yearlyCard, binding.radioYearly)
        }

        // Button click listeners
        binding.btnSubscribe.setOnClickListener {
            handleSubscribe()
        }

        binding.btnRestore.setOnClickListener {
            handleContinueFree()
        }

        // Close button
        binding.btnClose.setOnClickListener {
            requireActivity().onBackPressed()
        }
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        AppOpenManager.getInstance().disableAppResume()
        super.onViewCreated(view, savedInstanceState)

    }

    private fun selectPlan(
        plan: String,
        selectedCard: ConstraintLayout,
        selectedRadio: ImageFilterView
    ) {
        selectedPlan = plan
        // Reset all cards
        resetCardSelection(binding.monthlyCard, binding.radioMonthly)
        resetCardSelection(binding.yearlyCard, binding.radioYearly)
        // Highlight selected card
        highlightCardSelection(selectedCard, selectedRadio)
    }

    private fun resetCardSelection(card: ConstraintLayout, radio: ImageFilterView) {
        card.setBackgroundResource(R.drawable.lifetime_card_background)
        radio.setImageResource(R.drawable.ic_circle_un_check)
    }

    private fun highlightCardSelection(card: ConstraintLayout, radio: ImageFilterView) {
        card.setBackgroundResource(R.drawable.lifetime_card_background)
        radio.setImageResource(R.drawable.ic_tick)
    }

    private fun updateSubscribeButtonText() {
        val buttonText = when (selectedPlan) {
            "monthly" -> "Get Monthly Plan - Rs 399.00"
            "yearly" -> "Get Yearly Plan - Rs 2400.00"
            else -> "Subscribe Now"
        }
        binding.btnSubscribe.text = buttonText
    }

    private fun handleSubscribe() {
        when (selectedPlan) {
            "monthly" -> {
                BillingUtils.subscribe(requireActivity(), MONTHLY_BASE)
            }
            "yearly" -> {
                BillingUtils.subscribe(requireActivity(), YEARLY_BASE)
            }
        }
    }

    private fun handleContinueFree() {
        requireActivity().onBackPressed()
    }
}