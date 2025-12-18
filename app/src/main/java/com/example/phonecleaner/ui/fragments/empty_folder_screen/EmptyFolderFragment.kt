package com.example.phonecleaner.ui.fragments.empty_folder_screen

import android.app.AlertDialog
import android.os.Bundle
import android.util.Log
import android.view.View
import android.view.ViewTreeObserver
import android.widget.Toast
import androidx.core.view.isVisible
import androidx.fragment.app.viewModels
import androidx.navigation.fragment.findNavController
import androidx.recyclerview.widget.LinearLayoutManager
import com.example.phonecleaner.base.BaseFragment
import com.example.phonecleaner.databinding.FragmentEmptyFolderBinding
import com.example.phonecleaner.ui.adapters.EmptyFolderAdapter
import com.example.phonecleaner.ui.viewmodel.EmptyFolderViewModel
import com.example.phonecleaner.utils.FileDeletionHelper
import dagger.hilt.android.AndroidEntryPoint
import java.io.File

@AndroidEntryPoint
class EmptyFolderFragment :
    BaseFragment<FragmentEmptyFolderBinding>(FragmentEmptyFolderBinding::inflate) {

    private val viewModel: EmptyFolderViewModel by viewModels()
    private lateinit var adapter: EmptyFolderAdapter

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        // Show progress bar immediately when fragment starts
        showLoadingState()

        setupRecyclerView()
        setupClickListeners()
        setupObservers()
    }

    override fun setUpClickListeners() {
        // Handled in setupClickListeners() method
    }

    private fun setupClickListeners() {
        binding.ifvBack.setOnClickListener {
            findNavController().popBackStack()
        }

        binding.cbSelectAll.setOnCheckedChangeListener { _, isChecked ->
            adapter.selectAll(isChecked)
            if (isChecked) {
                viewModel.selectAll()
            } else {
                viewModel.deselectAll()
            }
            updateSelectedCount()
        }

        binding.btnDelete.setOnClickListener {
            showDeleteConfirmation()
        }
    }

    private fun setupRecyclerView() {
        adapter = EmptyFolderAdapter(
            onItemClick = { folder ->
                // Can add folder detail view or action here
            },
            onSelectionChange = { folder, isChecked ->
                viewModel.toggleFolderSelection(folder.absolutePath)
                updateSelectedCount()
            }
        )

        val layoutManager = LinearLayoutManager(context)
        binding.rvEmptyFolders.layoutManager = layoutManager
        binding.rvEmptyFolders.adapter = adapter
        binding.rvEmptyFolders.setHasFixedSize(false)

        Log.d(
            "EmptyFolderFragment",
            "RecyclerView setup complete. Adapter initialized: ${::adapter.isInitialized}"
        )
        Log.d(
            "EmptyFolderFragment",
            "RecyclerView adapter set: ${binding.rvEmptyFolders.adapter != null}"
        )
    }

    private fun setupObservers() {
        viewModel.isEmptyLoading.observe(viewLifecycleOwner) { isLoading ->
            if (isLoading) {
                showLoadingState()
            }
            // Don't hide loading here - wait for data to arrive
        }

        viewModel.emptyFolders.observe(viewLifecycleOwner) { folders ->
            Log.d("EmptyFolderFragment", "Received ${folders.size} folders from ViewModel")

            // Hide loading when data arrives
            hideLoadingState()

            if (folders.isEmpty()) {
                showEmptyState()
                Log.d("EmptyFolderFragment", "No folders - showing empty state")
            } else {
                showContentState()
                binding.tvSummaryInfo.text = "${folders.size} TOTAL"

                // CRITICAL: Ensure adapter is attached and wait for layout
                // Force adapter attachment before submitting
                binding.rvEmptyFolders.adapter = adapter

                // Wait for RecyclerView to be laid out before submitting list
                if (binding.rvEmptyFolders.isLaidOut) {
                    submitFoldersList(folders)
                } else {
                    binding.rvEmptyFolders.viewTreeObserver.addOnGlobalLayoutListener(
                        object : ViewTreeObserver.OnGlobalLayoutListener {
                            override fun onGlobalLayout() {
                                binding.rvEmptyFolders.viewTreeObserver.removeOnGlobalLayoutListener(
                                    this
                                )
                                submitFoldersList(folders)
                            }
                        }
                    )
                }
            }
        }

        viewModel.selectedFolders.observe(viewLifecycleOwner) { selected ->
            updateSelectedCount()
            selected.forEach { folderPath ->
                adapter.updateItemSelection(folderPath, true)
            }
            // Update items that are not selected
            viewModel.emptyFolders.value?.forEach { folder ->
                if (!selected.contains(folder.absolutePath)) {
                    adapter.updateItemSelection(folder.absolutePath, false)
                }
            }
        }

        viewModel.error.observe(viewLifecycleOwner) { error ->
            // Hide loading on error
            hideLoadingState()
            showErrorState(error)
            Toast.makeText(context, error, Toast.LENGTH_LONG).show()
        }
    }

    private fun submitFoldersList(folders: List<File>) {
        Log.d("EmptyFolderFragment", "submitFoldersList: ${folders.size} folders")
        Log.d("EmptyFolderFragment", "Adapter current list size: ${adapter.currentList.size}")

        // Ensure adapter is attached
        if (binding.rvEmptyFolders.adapter != adapter) {
            Log.w("EmptyFolderFragment", "Adapter mismatch! Re-attaching...")
            binding.rvEmptyFolders.adapter = adapter
        }

        // Create a new list to ensure DiffUtil recognizes changes
        val newList = ArrayList(folders)

        adapter.submitList(newList) {
            Log.d("EmptyFolderFragment", "Adapter list updated. New size: ${adapter.itemCount}")
            Log.d(
                "EmptyFolderFragment",
                "RecyclerView visible: ${binding.rvEmptyFolders.isVisible}"
            )
            Log.d(
                "EmptyFolderFragment",
                "RecyclerView has adapter: ${binding.rvEmptyFolders.adapter != null}"
            )
            Log.d(
                "EmptyFolderFragment",
                "RecyclerView child count: ${binding.rvEmptyFolders.childCount}"
            )

            // Verify adapter item count matches RecyclerView
            if (adapter.itemCount > 0 && binding.rvEmptyFolders.childCount == 0) {
                Log.w(
                    "EmptyFolderFragment",
                    "Adapter has items but RecyclerView has no children! Forcing update..."
                )
                binding.rvEmptyFolders.post {
                    binding.rvEmptyFolders.adapter = adapter // Force re-attach
                    binding.rvEmptyFolders.invalidate()
                }
            }
        }
    }

    private fun updateSelectedCount() {
        val selectedCount = viewModel.getSelectedCount()
        if (selectedCount > 0) {
            binding.tvSelectedCount.text = "$selectedCount folder(s) selected"
            binding.clCountAndActions.isVisible = true
        } else {
            binding.tvSelectedCount.text = ""
            binding.clCountAndActions.isVisible = false
        }
    }

    private fun showDeleteConfirmation() {
        val selectedCount = viewModel.getSelectedCount()
        if (selectedCount == 0) {
            Toast.makeText(context, "No folders selected", Toast.LENGTH_SHORT).show()
            return
        }

        AlertDialog.Builder(requireContext())
            .setTitle("Delete Empty Folders")
            .setMessage("Are you sure you want to delete $selectedCount empty folder(s)?")
            .setPositiveButton("Delete") { _, _ ->
                // Show progress during deletion
                showDeletionProgress()

                // Perform deletion with FileDeletionHelper using ContentResolver
                val selected = viewModel.getSelectedFolders()
                val results =
                    FileDeletionHelper.deleteFiles(selected, requireContext().contentResolver)

                // Get successfully deleted folder paths
                val deletedPaths = results
                    .filter { it.success }
                    .map { it.file.absolutePath }

                val failed = results.count { !it.success }

                // Remove successfully deleted folders from the list without reloading
                if (deletedPaths.isNotEmpty()) {
                    viewModel.removeFolders(deletedPaths)
                    // Update adapter to remove deleted items
                    deletedPaths.forEach { path ->
                        adapter.updateItemSelection(path, false)
                    }
                }

                // Hide deletion progress
                hideDeletionProgress()

                if (failed > 0) {
                    Toast.makeText(context, "Failed to delete $failed folder(s)", Toast.LENGTH_LONG)
                        .show()
                } else if (deletedPaths.isNotEmpty()) {
                    Toast.makeText(
                        context,
                        "Deleted ${deletedPaths.size} folder(s)",
                        Toast.LENGTH_SHORT
                    ).show()
                }

                updateSelectedCount()

                // If all folders are deleted, show empty state
                if (viewModel.emptyFolders.value?.isEmpty() == true) {
                    showEmptyState()
                }
            }
            .setNegativeButton("Cancel", null)
            .show()
    }

    // UI State Management Methods
    private fun showLoadingState() {
        binding.layoutProgress.progressLayout.isVisible = true
        binding.rvEmptyFolders.visibility = View.GONE
//        binding.layoutNoDataFound.visibility = View.GONE
        binding.clSummaryInfo.visibility = View.GONE
        binding.clCountAndActions.visibility = View.GONE
    }

    private fun hideLoadingState() {
        binding.layoutProgress.progressLayout.isVisible = false
    }

    private fun showContentState() {
        binding.layoutProgress.progressLayout.isVisible = false
        binding.rvEmptyFolders.visibility = View.VISIBLE
//        binding.layoutNoDataFound.visibility = View.GONE
        binding.clSummaryInfo.visibility = View.VISIBLE
        // clCountAndActions visibility is managed by updateSelectedCount()
    }

    private fun showEmptyState() {
        binding.layoutProgress.progressLayout.isVisible = false
        binding.rvEmptyFolders.visibility = View.GONE
//        binding.layoutNoDataFound.visibility = View.VISIBLE
        binding.clSummaryInfo.visibility = View.VISIBLE
        binding.clCountAndActions.visibility = View.GONE
    }

    private fun showErrorState(error: String) {
        binding.layoutProgress.progressLayout.isVisible = false
        binding.rvEmptyFolders.visibility = View.GONE
//        binding.layoutNoDataFound.visibility = View.VISIBLE
        binding.clSummaryInfo.visibility = View.VISIBLE
        binding.clCountAndActions.visibility = View.GONE

        // You can also update the empty state layout to show error message
        // For example, if you have a TextView in your not_filter_layout for errors
        // binding.layoutNoDataFound.findViewById<TextView>(R.id.tvNoData)?.text = error
    }

    private fun showDeletionProgress() {
        binding.btnDelete.isEnabled = false
        binding.btnDelete.text = "Deleting..."
    }

    private fun hideDeletionProgress() {
        binding.btnDelete.isEnabled = true
        binding.btnDelete.text = "Delete Selected"
    }
}
/*
class EmptyFolderFragment :
    BaseFragment<FragmentEmptyFolderBinding>(FragmentEmptyFolderBinding::inflate) {

    private val viewModel: EmptyFolderViewModel by viewModels()
    private lateinit var adapter: EmptyFolderAdapter

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        setupRecyclerView()
        setupClickListeners()
        setupObservers()
    }

    override fun setUpClickListeners() {
        // Handled in setupClickListeners() method
    }

    private fun setupClickListeners() {
        binding.ifvBack.setOnClickListener {
            findNavController().popBackStack()
        }

//        binding.ivRefresh.setOnClickListener {
//            viewModel.loadEmptyFolders()
//        }

        binding.cbSelectAll.setOnCheckedChangeListener { _, isChecked ->
            adapter.selectAll(isChecked)
            if (isChecked) {
                viewModel.selectAll()
            } else {
                viewModel.deselectAll()
            }
            updateSelectedCount()
        }

        binding.btnDelete.setOnClickListener {
            showDeleteConfirmation()
        }
    }

    private fun setupRecyclerView() {
        adapter = EmptyFolderAdapter(
            onItemClick = { folder ->
                // Can add folder detail view or action here
            },
            onSelectionChange = { folder, isChecked ->
                viewModel.toggleFolderSelection(folder.absolutePath)
                updateSelectedCount()
            }
        )

        val layoutManager = LinearLayoutManager(context)
        binding.rvEmptyFolders.layoutManager = layoutManager
        binding.rvEmptyFolders.adapter = adapter
        binding.rvEmptyFolders.setHasFixedSize(false)

        Log.d(
            "EmptyFolderFragment",
            "RecyclerView setup complete. Adapter initialized: ${::adapter.isInitialized}"
        )
        Log.d(
            "EmptyFolderFragment",
            "RecyclerView adapter set: ${binding.rvEmptyFolders.adapter != null}"
        )
    }

    private fun setupObservers() {
        viewModel.isEmptyLoading.observe(viewLifecycleOwner) { isLoading ->
            binding.progressBar.isVisible = isLoading
            binding.layoutProgress.progressLayout.isVisible = isLoading
        }

        viewModel.emptyFolders.observe(viewLifecycleOwner) { folders ->
            Log.d("EmptyFolderFragment", "Received ${folders.size} folders from ViewModel")


            if (folders.isEmpty()) {
                binding.layoutNoDataFound.mainCons.isVisible = true
                binding.rvEmptyFolders.isVisible = false
                Log.d("EmptyFolderFragment", "No folders - showing empty state")
            } else {
                binding.tvSummaryInfo.text = "${folders.size} TOTAL"
                binding.layoutNoDataFound.mainCons.isVisible = false
                binding.rvEmptyFolders.isVisible = true

                // CRITICAL: Ensure adapter is attached and wait for layout
                // Force adapter attachment before submitting
                binding.rvEmptyFolders.adapter = adapter

                // Wait for RecyclerView to be laid out before submitting list
                if (binding.rvEmptyFolders.isLaidOut) {
                    submitFoldersList(folders)
                } else {
                    binding.rvEmptyFolders.viewTreeObserver.addOnGlobalLayoutListener(
                        object : ViewTreeObserver.OnGlobalLayoutListener {
                            override fun onGlobalLayout() {
                                binding.rvEmptyFolders.viewTreeObserver.removeOnGlobalLayoutListener(
                                    this
                                )
                                submitFoldersList(folders)
                            }
                        }
                    )
                }
            }
        }

        viewModel.selectedFolders.observe(viewLifecycleOwner) { selected ->
            updateSelectedCount()
            selected.forEach { folderPath ->
                adapter.updateItemSelection(folderPath, true)
            }
            // Update items that are not selected
            viewModel.emptyFolders.value?.forEach { folder ->
                if (!selected.contains(folder.absolutePath)) {
                    adapter.updateItemSelection(folder.absolutePath, false)
                }
            }
        }

        viewModel.error.observe(viewLifecycleOwner) { error ->
            Toast.makeText(context, error, Toast.LENGTH_LONG).show()
        }
    }

    private fun submitFoldersList(folders: List<File>) {
        Log.d("EmptyFolderFragment", "submitFoldersList: ${folders.size} folders")
        Log.d("EmptyFolderFragment", "Adapter current list size: ${adapter.currentList.size}")

        // Ensure adapter is attached
        if (binding.rvEmptyFolders.adapter != adapter) {
            Log.w("EmptyFolderFragment", "Adapter mismatch! Re-attaching...")
            binding.rvEmptyFolders.adapter = adapter
        }

        // Create a new list to ensure DiffUtil recognizes changes
        val newList = ArrayList(folders)

        adapter.submitList(newList) {
            Log.d("EmptyFolderFragment", "Adapter list updated. New size: ${adapter.itemCount}")
            Log.d(
                "EmptyFolderFragment",
                "RecyclerView visible: ${binding.rvEmptyFolders.isVisible}"
            )
            Log.d(
                "EmptyFolderFragment",
                "RecyclerView has adapter: ${binding.rvEmptyFolders.adapter != null}"
            )
            Log.d(
                "EmptyFolderFragment",
                "RecyclerView child count: ${binding.rvEmptyFolders.childCount}"
            )

            // Verify adapter item count matches RecyclerView
            if (adapter.itemCount > 0 && binding.rvEmptyFolders.childCount == 0) {
                Log.w(
                    "EmptyFolderFragment",
                    "Adapter has items but RecyclerView has no children! Forcing update..."
                )
                binding.rvEmptyFolders.post {
                    binding.rvEmptyFolders.adapter = adapter // Force re-attach
                    binding.rvEmptyFolders.invalidate()
                }
            }
        }
    }

    private fun updateSelectedCount() {
        val selectedCount = viewModel.getSelectedCount()
        if (selectedCount > 0) {
            binding.tvSelectedCount.text = "$selectedCount folder(s) selected"
            binding.clCountAndActions.isVisible = true
        } else {
            binding.tvSelectedCount.text = ""
            binding.clCountAndActions.isVisible = false
        }
    }

    private fun showDeleteConfirmation() {
        val selectedCount = viewModel.getSelectedCount()
        if (selectedCount == 0) {
            Toast.makeText(context, "No folders selected", Toast.LENGTH_SHORT).show()
            return
        }

        AlertDialog.Builder(requireContext())
            .setTitle("Delete Empty Folders")
            .setMessage("Are you sure you want to delete $selectedCount empty folder(s)?")
            .setPositiveButton("Delete") { _, _ ->
                // Perform deletion with FileDeletionHelper using ContentResolver
                val selected = viewModel.getSelectedFolders()
                val results =
                    FileDeletionHelper.deleteFiles(selected, requireContext().contentResolver)

                // Get successfully deleted folder paths
                val deletedPaths = results
                    .filter { it.success }
                    .map { it.file.absolutePath }

                val failed = results.count { !it.success }

                // Remove successfully deleted folders from the list without reloading
                if (deletedPaths.isNotEmpty()) {
                    viewModel.removeFolders(deletedPaths)
                    // Update adapter to remove deleted items
                    deletedPaths.forEach { path ->
                        adapter.updateItemSelection(path, false)
                    }
                }

                if (failed > 0) {
                    Toast.makeText(context, "Failed to delete $failed folder(s)", Toast.LENGTH_LONG)
                        .show()
                } else if (deletedPaths.isNotEmpty()) {
                    Toast.makeText(
                        context,
                        "Deleted ${deletedPaths.size} folder(s)",
                        Toast.LENGTH_SHORT
                    ).show()
                }

                updateSelectedCount()
            }
            .setNegativeButton("Cancel", null)
            .show()
    }
}*/
