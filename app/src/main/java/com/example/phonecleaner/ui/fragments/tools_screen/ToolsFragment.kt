package com.example.phonecleaner.ui.fragments.tools_screen

import android.os.Bundle
import android.view.View
import android.widget.Toast
import androidx.navigation.fragment.findNavController
import androidx.recyclerview.widget.GridLayoutManager
import androidx.recyclerview.widget.LinearLayoutManager
import com.example.phonecleaner.R
import com.example.phonecleaner.base.BaseFragment
import com.example.phonecleaner.data.model.FileType
import com.example.phonecleaner.data.model.FolderType
import com.example.phonecleaner.data.model.ShowOnly
import com.example.phonecleaner.data.model.SortBy
import com.example.phonecleaner.databinding.FragmentToolsBinding
import com.example.phonecleaner.ui.adapters.SpaceSetting
import com.example.phonecleaner.ui.adapters.SpaceSettingsAdapter
import com.example.phonecleaner.ui.adapters.Tool
import com.example.phonecleaner.ui.adapters.ToolsAdapter
import com.example.phonecleaner.utils.navigateFragment

class ToolsFragment : BaseFragment<FragmentToolsBinding>(FragmentToolsBinding::inflate) {

    private lateinit var toolsAdapter: ToolsAdapter
    private lateinit var spaceSettingsAdapter: SpaceSettingsAdapter


    override fun setUpClickListeners() {

    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        setupToolsRecyclerView()
        setupSpaceSettingsRecyclerView()
    }

    private fun setupToolsRecyclerView() {
        val tools = listOf(
            Tool(key = "app_manager", name = getString(R.string.app_manage), R.drawable.ic_tools_app_manager),
            Tool(key = "app_dairy", name = getString(R.string.app_dairy), R.drawable.ic_tools_app_diary),
            Tool(key = "app_usage", name =getString(R.string.app_usage), R.drawable.ic_tools_app_usage),
            Tool(key = "app_notification", name = getString(R.string.app_notification), R.drawable.ic_tools_notification)
        )

        toolsAdapter = ToolsAdapter(tools) { tool ->
            when (tool.key) {
                "app_manager" -> {
                    navigateFragment(R.id.toolsFragment, R.id.appManagerFragment)
                }

                "app_dairy" -> {
                    navigateToAppListing("times_opened")
                }

                "app_usage" -> {
                    navigateToAppListing("screen_time")
                }

                "app_notification" -> {
                    navigateFragment(R.id.toolsFragment, R.id.notifyFragment)

                }

                else -> {
                    Toast.makeText(context, "${tool.name} clicked", Toast.LENGTH_SHORT).show()
                }
            }
        }

        binding.rvTools.apply {
            layoutManager = GridLayoutManager(context, 3)
            adapter = toolsAdapter
            setHasFixedSize(true)
        }
    }

    private fun setupSpaceSettingsRecyclerView() {
        val settings = listOf(
            SpaceSetting(
                key = "similar_photos",
                name = getString(R.string.similar_photos),
                R.drawable.ic_tools_similar_photos
            ),

            SpaceSetting(
                key = "whatsapp_cleaner",
                name = getString(R.string.whatsapp_cleaner),
                R.drawable.ic_tools_similar_photos
            ),
            SpaceSetting(
                key = "big_file",
                name = getString(R.string.big_file),
                R.drawable.ic_tools_large_file_cleaner
            ),
//            SpaceSetting(key = "whatsApp_cleaner", name = "WhatsApp Cleaner", R.drawable.ic_tools_whatsapp_cleaner),
            SpaceSetting(
                key = "duplicate_images",
                name = getString(R.string.duplicate_images),
                R.drawable.ic_tools_duplicate_image
            ),
            SpaceSetting(
                key = "empty_folder",
                name = getString(R.string.empty_folder),
                R.drawable.ic_tools_empty_folder_cleaner
            ),
            SpaceSetting(
                key = "screenshot_cleaner",
                name = getString(R.string.screenshot_cleaner),
                R.drawable.ic_tools_screenshot_cleaner
            ),
            SpaceSetting(
                key = "photo_compressor",
                name = getString(R.string.photo_compressor),
                R.drawable.ic_tools_photo_compressor
            ),
            SpaceSetting(
                key = "speed_test",
                name = getString(R.string.speed_test),
                R.drawable.ic_tools_photo_compressor
            )
        )

        spaceSettingsAdapter = SpaceSettingsAdapter(settings) { setting ->

            when (setting.key) {
                "duplicate_images" -> {
                    navigateFragment(
                        R.id.toolsFragment,
                        R.id.duplicateImagesFragment
                    )
                }

                "similar_photos" -> {
                    navigateFragment(
                        R.id.toolsFragment,
                        R.id.similarImagesFragment
                    )
                }

                "whatsapp_cleaner" -> {
                    navigateFragment(
                        R.id.toolsFragment,
                        R.id.whatsappCleanerFragment
                    )
                }


                "big_file" -> {
                    navigateToFileListing(
                        fileType = FileType.ALL_FILES,
                        showOnly = ShowOnly.LARGE_FILES
                    )
                }

                "screenshot_cleaner" -> {
                    navigateToFileListing(
                        fileType = FileType.IMAGE,
                        folderType = FolderType.SCREENSHOTS
                    )
                }

                "empty_folder" -> {
                    navigateFragment(
                        R.id.toolsFragment,
                        R.id.emptyFolderFragment
                    )
                }

                "photo_compressor" -> {
                    navigateFragment(
                        R.id.toolsFragment,
                        R.id.photoSelectionFragment
                    )
                }

                "speed_test" -> {
                    navigateFragment(
                        R.id.toolsFragment,
                        R.id.speedFragment
                    )
                }


                else -> {
                    Toast.makeText(context, "${setting.name} clicked", Toast.LENGTH_SHORT).show()
                }
            }
        }

        binding.rvSpaceSettings.apply {
            layoutManager = LinearLayoutManager(context)
            adapter = spaceSettingsAdapter
            setHasFixedSize(true)
        }
    }

    private fun navigateToFileListing(
        fileType: FileType,
        filterBy: String = "ALL",
        folderType: FolderType = FolderType.ALL_FOLDER,
        sortBy: SortBy = SortBy.SIZE,
        showOnly: ShowOnly = ShowOnly.ALL
    ) {
        try {

            // Use bundle for navigation since we're navigating from ToolsFragment
            val bundle = Bundle().apply {
                putString("fileType", fileType.name)
                putString("filterBy", filterBy)
                putString("folderType", folderType.name)
                putString("sortBy", sortBy.name)
                putString("showOnly", showOnly.name)
            }
            findNavController().navigate(R.id.fileManagerListingFragment, bundle)
        } catch (e: Exception) {
            Toast.makeText(context, "Failed to navigate: ${e.message}", Toast.LENGTH_SHORT).show()
        }
    }

    private fun navigateToAppListing(listingType: String) {
        try {
            val timeInterval = "weekly"

            // Try to use Safe Args if available
            val action =
                ToolsFragmentDirections.actionToolsFragmentToAppManagerListingFragment(
                    listingType,
                    timeInterval
                )
            findNavController().navigate(action)
        } catch (e: Exception) {
            // Fallback navigation using bundle if Safe Args is not generated yet
            try {
                val timeInterval = "weekly"

                val bundle = Bundle().apply {
                    putString("listingType", listingType)
                    putString("timeInterval", timeInterval)
                }
                findNavController().navigate(R.id.appManagerListingFragment, bundle)
            } catch (e2: Exception) {
                Toast.makeText(context, "Navigate to $listingType", Toast.LENGTH_SHORT).show()
            }
        }
    }

}