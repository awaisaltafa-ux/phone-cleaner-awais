package com.example.phonecleaner.core.speedtest

import android.animation.Animator
import android.animation.AnimatorListenerAdapter
import android.animation.AnimatorSet
import android.animation.ObjectAnimator
import android.annotation.SuppressLint
import android.content.Context
import android.net.ConnectivityManager
import android.net.wifi.WifiManager
import android.os.Bundle
import android.telephony.TelephonyManager
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.view.animation.Animation
import android.view.animation.LinearInterpolator
import android.view.animation.RotateAnimation
import android.widget.Button
import android.widget.Toast
import androidx.fragment.app.Fragment
import androidx.navigation.fragment.findNavController
import com.example.phonecleaner.R
import com.example.phonecleaner.core.speedtest.speedtest.DownloadSpeedTest
import com.example.phonecleaner.core.speedtest.speedtest.HttpUploadTest
import com.example.phonecleaner.core.speedtest.speedtest.PingTest
import com.example.phonecleaner.core.speedtest.speedtest.getSpeedTestHostsHandler
import com.example.phonecleaner.databinding.FragmentSpeedBinding
import java.net.URL
import java.text.DecimalFormat

class SpeedFragment : Fragment() {
    private var _binding: FragmentSpeedBinding? = null
    private val binding get() = _binding!!

    var getSpeedTestHostsHandler: getSpeedTestHostsHandler? = null
    var tempBlackList: HashSet<String>? = null
    private val ratingme: Button? = null
    private var ping: Double? = null
    private var upload: Double? = null
    private var download: Double? = null
    private var jitter: Double? = null
    private var dec: DecimalFormat? = null
    private var decmbs: DecimalFormat? = null
    private var timer = 0
    private val TAG = "NewSpeedFragment"

    // Add flags to track test state and prevent crashes
    private var isSpeedTestRunning = false
    private var shouldStopTest = false
    private var speedTestThread: Thread? = null

    override fun onResume() {
        super.onResume()
        // Only start host handler if not already running and fragment is visible
        if (getSpeedTestHostsHandler == null) {
            getSpeedTestHostsHandler = getSpeedTestHostsHandler()
            getSpeedTestHostsHandler!!.start()
        }
    }

    @SuppressLint("MissingPermission", "ObjectAnimatorBinding")
    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentSpeedBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        initializeViews()
        showInitialState()
    }

    private fun initializeViews() {
        dec = DecimalFormat("#.##")
        decmbs = DecimalFormat("#.###")
        tempBlackList = HashSet()
        getSpeedTestHostsHandler = getSpeedTestHostsHandler()
        getSpeedTestHostsHandler!!.start()

        // Update provider and server info initially
        updateProviderAndServerInfo()

        // Animation for button (if needed)
        val fadeOut = ObjectAnimator.ofFloat(ratingme, "alpha", 1f, .3f)
        fadeOut.duration = 1600
        val fadeIn = ObjectAnimator.ofFloat(ratingme, "alpha", .3f, 1f)
        fadeIn.duration = 1600
        val mAnimationSet = AnimatorSet()
        mAnimationSet.play(fadeIn).after(fadeOut)
        mAnimationSet.addListener(object : AnimatorListenerAdapter() {
            override fun onAnimationEnd(animation: Animator) {
                super.onAnimationEnd(animation)
                if (isAdded && !shouldStopTest) {
                    mAnimationSet.start()
                    timer++
                }
            }
        })
        mAnimationSet.start()

        // Start speed test when button is clicked
        binding.imStartSpeed.setOnClickListener {
            startSpeedTest()
        }
        binding.imBack.setOnClickListener {
            // Stop any running tests before navigating back
            stopSpeedTest()
            findNavController().popBackStack()
        }
    }

    // Method to get mobile provider name
    private fun getMobileProviderName(): String {
        return try {
            val telephonyManager =
                requireContext().getSystemService(Context.TELEPHONY_SERVICE) as TelephonyManager
            val providerName = telephonyManager.networkOperatorName
            if (providerName.isNotBlank()) providerName else "Mobile Network"
        } catch (e: Exception) {
            "Mobile Network"
        }
    }

    // Method to get WiFi provider name
    private fun getWifiProviderName(): String {
        return try {
            val wifiManager =
                requireContext().applicationContext.getSystemService(Context.WIFI_SERVICE) as WifiManager
            val wifiInfo = wifiManager.connectionInfo
            val ssid = wifiInfo.ssid.removeSurrounding("\"")
            if (ssid.isNotBlank()) ssid else "Wi-Fi Network"
        } catch (e: Exception) {
            "Wi-Fi Network"
        }
    }

    // Method to get network provider name
    private fun getNetworkProviderName(): String {
        return try {
            val connectivityManager =
                requireContext().getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
            val activeNetwork = connectivityManager.activeNetworkInfo

            when (activeNetwork?.type) {
                ConnectivityManager.TYPE_WIFI -> getWifiProviderName()
                ConnectivityManager.TYPE_MOBILE -> getMobileProviderName()
                else -> "Unknown Network"
            }
        } catch (e: Exception) {
            "Unknown Network"
        }
    }

    // Method to get server information from speed test
    private fun getServerInfo(): Pair<String, String> {
        return try {
            if (getSpeedTestHostsHandler != null && getSpeedTestHostsHandler!!.isFinished()) {
                val findServerIndex = 0
                val mapValue = getSpeedTestHostsHandler!!.mapValue
                val mapKey = getSpeedTestHostsHandler!!.mapKey

                val serverUrl = mapKey.get(findServerIndex) ?: ""
                val serverInfo = mapValue.get(findServerIndex) ?: emptyList()

                // Extract server name and location
                val serverName = extractServerName(serverUrl, serverInfo)
                val serverLocation = extractServerLocation(serverInfo)

                Pair(serverName, serverLocation)
            } else {
                Pair("Selecting Server", "")
            }
        } catch (e: Exception) {
            Pair("Speed Test Server", "")
        }
    }

    private fun extractServerName(url: String, info: List<String>): String {
        return try {
            // Try to get server name from info list
            if (info.size > 1 && info[1].isNotBlank()) {
                info[1]
            } else {
                // Extract from URL as fallback
                try {
                    val domain = URL(url).host
                    domain.substringBefore(".").replaceFirstChar { it.uppercase() }
                } catch (e: Exception) {
                    "SpeedTest"
                }
            }
        } catch (e: Exception) {
            "SpeedTest"
        }
    }

    private fun extractServerLocation(info: List<String>): String {
        return try {
            if (info.size > 5 && info[5].isNotBlank()) {
                info[5]
            } else {
                "Unknown Location"
            }
        } catch (e: Exception) {
            "Unknown Location"
        }
    }

    // Update provider and server information in UI
    private fun updateProviderAndServerInfo() {
        val providerName = getNetworkProviderName()
        val (serverName, serverLocation) = getServerInfo()

        // Set provider name
        binding.tvProviderName.text = providerName

        // Set server name and location
        val serverDisplayText =
            if (serverLocation.isNotEmpty() && serverLocation != "Unknown Location") {
                "$serverName : $serverLocation"
            } else {
                serverName
            }
        binding.tvServerName.text = serverDisplayText
    }

    private fun showInitialState() {
        binding.csSpeed.visibility = View.VISIBLE
        binding.csdownup.visibility = View.GONE
        binding.imStartSpeed.isEnabled = true
        binding.tvSpeed60.text =getString(R.string.click_btn)
        resetSpeedometer()

        // Update provider and server info
        updateProviderAndServerInfo()
    }

    private fun showTestingState() {
        binding.csSpeed.visibility = View.GONE
        binding.csdownup.visibility = View.VISIBLE
        resetTestValues()

        // Update server info when testing starts
        updateProviderAndServerInfo()
    }

    private fun showResultsState() {
        binding.csSpeed.visibility = View.VISIBLE
        binding.csdownup.visibility = View.GONE
        binding.tvSpeed60.text = getString(R.string.test_comp)
        updateResultsUI()

        // Ensure provider and server info is updated
        updateProviderAndServerInfo()
    }

    private fun startSpeedTest() {
        if (isSpeedTestRunning) return

        isSpeedTestRunning = true
        shouldStopTest = false
        showTestingState()
        mainrun()
    }

    private fun stopSpeedTest() {
        shouldStopTest = true
        isSpeedTestRunning = false

        // Interrupt the speed test thread
        speedTestThread?.interrupt()
        speedTestThread = null

        // Stop any ongoing tests
        getSpeedTestHostsHandler?.interrupt()
        getSpeedTestHostsHandler = null

        // Show initial state when test is stopped
        requireActivity().runOnUiThread {
            if (isAdded) {
                showInitialState()
            }
        }
    }

    private fun resetTestValues() {
        binding.tvSpeed60.text = getString(R.string.selecting_server)
        binding.tvPing.text = "0 ms"
        binding.tvDownloadSpeed.text = "0.0 Mbps"
        binding.tvUploadSpeed.text = "0.0 Mbps"
        binding.tvJitter.text = "0 ms"
        resetSpeedometer()
    }

    private fun resetSpeedometer() {
        val rotate = RotateAnimation(
            lastposition.toFloat(),
            0f,
            Animation.RELATIVE_TO_SELF,
            0.5f,
            Animation.RELATIVE_TO_SELF,
            0.5f
        )
        rotate.interpolator = LinearInterpolator()
        rotate.duration = 300
        rotate.fillAfter = true
        binding.barImageView.startAnimation(rotate)
        lastposition = 0
        position = 0
    }

    private fun updateResultsUI() {
        // Update the main display with final results
        download?.let {
            binding.tvDownloadSpeed.text = "${dec?.format(it)} Mb"
        }
        upload?.let {
            binding.tvUploadSpeed.text = "${dec?.format(it)} Mb"
        }
        ping?.let {
            binding.tvPing.text = "${dec?.format(it)} ms"
        }
        jitter?.let {
            binding.tvJitter.text = "${dec?.format(it)} ms"
        }
    }

    fun mainrun() {
        binding.imStartSpeed.isEnabled = false
        if (getSpeedTestHostsHandler == null) {
            getSpeedTestHostsHandler = getSpeedTestHostsHandler()
            getSpeedTestHostsHandler!!.start()
        }

        speedTestThread = Thread(object : Runnable {
            var rotate: RotateAnimation? = null
            override fun run() {
                // Check if fragment is still alive before UI operations
                if (!isAdded || shouldStopTest) {
                    showInitialStateOnUI()
                    return
                }

                requireActivity().runOnUiThread {
                    if (isAdded) {
                        binding.tvSpeed60.text = getString(R.string.selecting_server)
                    }
                }

                var timeCount = 600 //1min
                while (!getSpeedTestHostsHandler!!.isFinished()) {
                    timeCount--
                    try {
                        Thread.sleep(100)
                    } catch (e: InterruptedException) {
                        // Thread was interrupted, stop the test
                        if (shouldStopTest) {
                            showInitialStateOnUI()
                            return
                        }
                    }

                    // Check if we should stop
                    if (shouldStopTest || !isAdded) {
                        showInitialStateOnUI()
                        return
                    }

                    if (timeCount <= 0) {
                        requireActivity().runOnUiThread {
                            if (isAdded) {
                                Toast.makeText(
                                    requireContext(),
                                    getString(R.string.no_connect),
                                    Toast.LENGTH_LONG
                                ).show()
                                showInitialState()
                            }
                        }
                        getSpeedTestHostsHandler = null
                        return
                    }
                }

                // Check if fragment is still alive before proceeding
                if (!isAdded || shouldStopTest) {
                    showInitialStateOnUI()
                    return
                }

                // Server selection completed, update server info
                requireActivity().runOnUiThread {
                    if (isAdded) {
                        updateProviderAndServerInfo()
                        binding.tvSpeed60.text =getString(R.string.selected_Server)
                    }
                }

                requireActivity().runOnUiThread {
                    if (isAdded) {
                        binding.tvPing.text = "0 ms"
                        binding.tvDownloadSpeed.text = "0.0 Mb"
                        binding.tvUploadSpeed.text = "0.0 Mb"
                        binding.tvJitter.text = "0 ms"
                    }
                }

                val pingRateList: MutableList<Double> = ArrayList()
                val downloadRateList: MutableList<Double> = ArrayList()
                val uploadRateList: MutableList<Double> = ArrayList()
                var pingTestStarted = false
                var pingTestFinished = false
                var downloadTestStarted = false
                var downloadTestFinished = false
                var uploadTestStarted = false
                var uploadTestFinished = false

                //Find closest server
                val findServerIndex = 0
                val mapValue = getSpeedTestHostsHandler!!.mapValue
                val mapKey = getSpeedTestHostsHandler!!.mapKey
                val testAddr: String =
                    mapKey.get(findServerIndex)?.replace("http://", "https://").toString()
                val info: List<String> = mapValue.get(findServerIndex)!!

                //Init Test
                val pingTest = PingTest(info[6].replace(":8080", ""), 3)
                val downloadTest = DownloadSpeedTest(
                    testAddr.replace(
                        testAddr.split("/".toRegex()).toTypedArray()[testAddr.split("/".toRegex())
                            .toTypedArray().size - 1], ""
                    )
                )
                val uploadTest = HttpUploadTest(testAddr)

                //Tests
                while (true) {
                    // Check if we should stop the test
                    if (shouldStopTest || !isAdded) {
                        showInitialStateOnUI()
                        break
                    }

                    if (!pingTestStarted) {
                        pingTest.start()
                        pingTestStarted = true
                    }
                    if (pingTestFinished && !downloadTestStarted) {
                        downloadTest.start()
                        downloadTestStarted = true
                    }
                    if (downloadTestFinished && !uploadTestStarted) {
                        uploadTest.start()
                        uploadTestStarted = true
                    }

                    //Ping Test
                    if (pingTestFinished) {
                        if (pingTest.getAvgRtt() == 0.0) {
                            println("Ping error...")
                        } else {
                            requireActivity().runOnUiThread {
                                if (isAdded) {
                                    ping = pingTest.getAvgRtt()
                                    jitter = calculateJitter(pingRateList)
                                    binding.tvPing.text = "${dec?.format(pingTest.getAvgRtt())} ms"
                                    binding.tvJitter.text = "${dec?.format(jitter)} ms"
                                    binding.tvSpeed60.text = getString(R.string.testing_ping)
                                }
                            }
                        }
                    } else {
                        val instantRtt = pingTest.getInstantRtt()
                        pingRateList.add(instantRtt)
                        requireActivity().runOnUiThread {
                            if (isAdded) {
                                ping = instantRtt
                                binding.tvPing.text = "${dec?.format(instantRtt)} ms"
                                binding.tvSpeed60.text = getString(R.string.testing_ping)
                            }
                        }
                    }

                    //Download Test
                    if (pingTestFinished) {
                        if (downloadTestFinished) {
                            if (downloadTest.getFinalDownloadRate() == 0.0) {
                                println("Download error...")
                            } else {
                                requireActivity().runOnUiThread {
                                    if (isAdded) {
                                        download = downloadTest.getFinalDownloadRate()
                                        binding.tvDownloadSpeed.text =
                                            "${dec?.format(downloadTest.getFinalDownloadRate())} Mbps"
                                        binding.tvSpeed60.text = getString(R.string.testing_down)
                                    }
                                }
                            }
                        } else {
                            //Calc position
                            val downloadRate: Double = downloadTest.getInstantDownloadRate()
                            downloadRateList.add(downloadRate)
                            position = getPositionByRate(downloadRate)
                            requireActivity().runOnUiThread {
                                if (isAdded) {
                                    rotate = RotateAnimation(
                                        lastposition.toFloat(),
                                        position.toFloat(),
                                        Animation.RELATIVE_TO_SELF,
                                        0.5f,
                                        Animation.RELATIVE_TO_SELF,
                                        0.5f
                                    )
                                    rotate!!.interpolator = LinearInterpolator()
                                    rotate!!.duration = 100
                                    rotate!!.fillAfter = true
                                    binding.barImageView.startAnimation(rotate)
                                    download = downloadTest.getInstantDownloadRate()
                                    binding.tvDownloadSpeed.text =
                                        "${dec?.format(downloadTest.getInstantDownloadRate())} Mbps"
                                    binding.tvSpeed60.text = getString(R.string.testing_down)
                                }
                            }
                            lastposition = position
                        }
                    }

                    //Upload Test
                    if (downloadTestFinished) {
                        if (uploadTestFinished) {
                            //Failure
                            if (uploadTest.getFinalUploadRate() == 0.0) {
                                println("Upload error...")
                            } else {
                                //Success
                                requireActivity().runOnUiThread {
                                    if (isAdded) {
                                        upload = uploadTest.getFinalUploadRate() / 8
                                        binding.tvUploadSpeed.text =
                                            "${decmbs?.format(uploadTest.getFinalUploadRate() / 8)} Mbps"
                                        // Test completed, show results
                                        showResultsState()
                                    }
                                }
                            }
                        } else {
                            //Calc position
                            val uploadRate: Double = uploadTest.getInstantUploadRate()
                            uploadRateList.add(uploadRate)
                            position = getPositionByRate(uploadRate)
                            requireActivity().runOnUiThread {
                                if (isAdded) {
                                    rotate = RotateAnimation(
                                        lastposition.toFloat(),
                                        position.toFloat(),
                                        Animation.RELATIVE_TO_SELF,
                                        0.5f,
                                        Animation.RELATIVE_TO_SELF,
                                        0.5f
                                    )
                                    rotate!!.interpolator = LinearInterpolator()
                                    rotate!!.duration = 100
                                    rotate!!.fillAfter = true
                                    binding.barImageView.startAnimation(rotate)
                                    upload = uploadTest.getInstantUploadRate()
                                    binding.tvUploadSpeed.text =
                                        "${dec?.format(uploadTest.getInstantUploadRate())} Mbps"
                                    binding.tvSpeed60.text = getString(R.string.testing_upload)
                                }
                            }
                            lastposition = position
                        }
                    }

                    //Test completed
                    if (pingTestFinished && downloadTestFinished && uploadTest.isFinished()) {
                        break
                    }
                    if (pingTest.isFinished()) {
                        pingTestFinished = true
                    }
                    if (downloadTest.isFinished()) {
                        downloadTestFinished = true
                    }
                    if (uploadTest.isFinished()) {
                        uploadTestFinished = true
                    }
                    if (pingTestStarted && !pingTestFinished) {
                        try {
                            Thread.sleep(300)
                        } catch (e: InterruptedException) {
                            if (shouldStopTest) {
                                showInitialStateOnUI()
                                break
                            }
                        }
                    } else {
                        try {
                            Thread.sleep(100)
                        } catch (e: InterruptedException) {
                            if (shouldStopTest) {
                                showInitialStateOnUI()
                                break
                            }
                        }
                    }
                }

                // Reset flags when test completes or is stopped
                isSpeedTestRunning = false

                requireActivity().runOnUiThread {
                    if (isAdded) {
                        binding.imStartSpeed.isEnabled = true
                    }
                }
            }
        })

        speedTestThread?.start()
    }

    private fun showInitialStateOnUI() {
        requireActivity().runOnUiThread {
            if (isAdded) {
                showInitialState()
            }
        }
    }

    private fun calculateJitter(pingRates: List<Double>): Double {
        if (pingRates.size < 2) return 0.0
        var jitter = 0.0
        for (i in 1 until pingRates.size) {
            jitter += Math.abs(pingRates[i] - pingRates[i - 1])
        }
        return jitter / (pingRates.size - 1)
    }

    fun getPositionByRate(rate: Double): Int {
        if (rate <= 1) {
            return (rate * 30).toInt()
        } else if (rate <= 10) {
            return (rate * 6).toInt() + 30
        } else if (rate <= 30) {
            return ((rate - 10) * 3).toInt() + 90
        } else if (rate <= 50) {
            return ((rate - 30) * 1.5).toInt() + 150
        } else if (rate <= 100) {
            return ((rate - 50) * 1.2).toInt() + 180
        }
        return 0
    }

    override fun onPause() {
        super.onPause()
        // Stop speed test when fragment is paused
        stopSpeedTest()
    }

    override fun onDestroyView() {
        super.onDestroyView()
        // Stop any running tests and clean up
        stopSpeedTest()
        _binding = null
    }

    override fun onDestroy() {
        super.onDestroy()
        // Final cleanup
        stopSpeedTest()
    }

    companion object {
        var position = 0
        var lastposition = 0
        private const val APP_PERMISSION_REQUEST = 102

        @JvmStatic
        fun newInstance(): SpeedFragment {
            return SpeedFragment()
        }
    }
}