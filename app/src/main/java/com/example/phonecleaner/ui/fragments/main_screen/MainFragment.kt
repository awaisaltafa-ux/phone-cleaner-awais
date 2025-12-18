package com.example.phonecleaner.ui.fragments.main_screen

import android.os.Bundle
import android.view.View
import androidx.navigation.fragment.findNavController
import com.example.phonecleaner.R
import com.example.phonecleaner.base.BaseFragment
import com.example.phonecleaner.databinding.FragmentMainBinding

class MainFragment : BaseFragment<FragmentMainBinding>(FragmentMainBinding::inflate) {

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        
        // Navigate to HomeFragment when MainFragment is created
        findNavController().navigate(R.id.homeFragment)
    }

    override fun setUpClickListeners() {
        // No click listeners needed as this fragment just navigates to Home
    }
}