package com.example.phonecleaner.ui.adapters

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView
import com.example.phonecleaner.R
import com.example.phonecleaner.data.model.OnBoardingData
import com.example.phonecleaner.data.model.OnBoardingIconType

class OnBoardingAdapter(
    private val onBoardingList: List<OnBoardingData>
) : RecyclerView.Adapter<OnBoardingAdapter.OnBoardingViewHolder>() {

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): OnBoardingViewHolder {
        val view = LayoutInflater.from(parent.context)
            .inflate(R.layout.item_onboarding_screen, parent, false)
        return OnBoardingViewHolder(view)
    }

    override fun onBindViewHolder(holder: OnBoardingViewHolder, position: Int) {
        holder.bind(onBoardingList[position])
    }

    override fun getItemCount(): Int = onBoardingList.size

    class OnBoardingViewHolder(itemView: View) : RecyclerView.ViewHolder(itemView) {
        private val tvTitle: TextView = itemView.findViewById(R.id.tvTitle)
        private val tvMainText: TextView = itemView.findViewById(R.id.tvMainText)
        private val tvDescription: TextView = itemView.findViewById(R.id.tvDescription)
        private val ivPieChart: ImageView = itemView.findViewById(R.id.ivPieChart)
        private val ivClock: ImageView = itemView.findViewById(R.id.ivClock)
        private val ivCompressor: ImageView = itemView.findViewById(R.id.ivCompressor)
        private val ivSpeedometer: ImageView = itemView.findViewById(R.id.ivSpeedometer)

        fun bind(onBoardingData: OnBoardingData) {
            tvTitle.text = onBoardingData.title
            tvMainText.text = onBoardingData.mainText
            tvDescription.text = onBoardingData.description

            // Hide all icons first
            ivPieChart.visibility = View.GONE
            ivClock.visibility = View.GONE
            ivCompressor.visibility = View.GONE
            ivSpeedometer.visibility = View.GONE

            // Show the appropriate icon based on type
            when (onBoardingData.iconType) {
                OnBoardingIconType.PIE_CHART -> ivPieChart.visibility = View.VISIBLE
                OnBoardingIconType.CLOCK -> ivClock.visibility = View.VISIBLE
                OnBoardingIconType.COMPRESSOR -> ivCompressor.visibility = View.VISIBLE
                OnBoardingIconType.SPEEDOMETER -> ivSpeedometer.visibility = View.VISIBLE
            }
        }
    }
}
