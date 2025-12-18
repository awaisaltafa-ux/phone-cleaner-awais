package com.example.phonecleaner.core.sleepmode

import android.os.Bundle
import android.view.View
import androidx.fragment.app.activityViewModels
import androidx.navigation.fragment.findNavController
import com.example.phonecleaner.base.BaseFragment
import com.example.phonecleaner.databinding.FragmentSleepBinding
import com.example.phonecleaner.ui.viewmodel.FileManagerViewModel
import com.example.phonecleaner.ui.viewmodel.QuickScanViewModel
import com.example.phonecleaner.utils.navigateFragment
import kotlin.getValue
import com.example.phonecleaner.R


class SleepFragment : BaseFragment<FragmentSleepBinding>(FragmentSleepBinding::inflate) {

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        setUpClickListeners()


    }


    override fun setUpClickListeners() {
        binding.imBack.setOnClickListener {
            findNavController().popBackStack()
        }
        binding.deepBtn.setOnClickListener {
            navigateFragment(R.id.sleepFragment, R.id.sleepModeFragment)
        }
    }
}