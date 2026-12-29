package com.vsekat.space.view.apps

import android.app.Activity
import android.content.Intent
import android.graphics.Point
import android.net.Uri
import android.os.Bundle
import android.text.TextUtils
import android.util.Log
import android.view.LayoutInflater
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import androidx.appcompat.widget.PopupMenu
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.os.bundleOf
import androidx.fragment.app.Fragment
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.GridLayoutManager
import androidx.recyclerview.widget.ItemTouchHelper
import androidx.recyclerview.widget.RecyclerView
import com.vsekat.space.widget.rv.RVAdapter
import com.vsekat.space.util.M3Dialog
import top.niunaijun.blackbox.BlackBoxCore
import top.niunaijun.blackbox.core.env.SamsungHealthCompat
import com.vsekat.space.R
import com.vsekat.space.app.AppFreezeManager
import com.vsekat.space.app.AppManager
import com.vsekat.space.backup.AppPackageExporter
import com.vsekat.space.backup.AppPackageRestorer
import com.vsekat.space.backup.PackageOperationDaemon
import com.vsekat.space.bean.AppInfo
import com.vsekat.space.databinding.FragmentAppsBinding
import com.vsekat.space.util.InjectionUtil
import com.vsekat.space.util.ShortcutUtil
import com.vsekat.space.util.inflate
import com.vsekat.space.util.MemoryManager
import com.vsekat.space.util.toast
import com.vsekat.space.view.base.LoadingActivity
import com.vsekat.space.view.main.MainActivity
import java.util.*
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.math.abs



class AppsFragment : Fragment() {

    var userID: Int = 0

    private lateinit var viewModel: AppsViewModel

    private lateinit var mAdapter: RVAdapter<AppInfo>

    private val viewBinding: FragmentAppsBinding by inflate()

    private var popupMenu: PopupMenu? = null
    private var selectionMode = false
    private val selectedApps = LinkedHashMap<String, AppInfo>()
    private var pendingExportPackage: String? = null
    private var pendingExportWithData = false
    private var pendingExportStopDaemon = false
    private var pendingRestoreStopDaemon = false

    private val restorePackagePicker =
        registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
            val stopDaemonAfter = pendingRestoreStopDaemon
            pendingRestoreStopDaemon = false
            if (uri != null) {
                restorePackage(uri, stopDaemonAfter)
            } else {
                PackageOperationDaemon.release(requireContext().applicationContext, stopDaemonAfter)
            }
        }

    private val exportDestination =
        registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
            val packageName = pendingExportPackage
            val withData = pendingExportWithData
            val stopDaemonAfter = pendingExportStopDaemon
            pendingExportPackage = null
            pendingExportWithData = false
            pendingExportStopDaemon = false
            val destination = result.data?.data
            if (result.resultCode == Activity.RESULT_OK && destination != null && packageName != null) {
                exportApp(packageName, withData, destination, stopDaemonAfter)
            } else {
                PackageOperationDaemon.release(requireContext().applicationContext, stopDaemonAfter)
            }
        }

    companion object {
        private const val TAG = "AppsFragment"
        private const val BULK_ITEM_TIMEOUT_MS = 60_000L
        
        fun newInstance(userID:Int): AppsFragment {
            val fragment = AppsFragment()
            val bundle = bundleOf("userID" to userID)
            fragment.arguments = bundle
            return fragment
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        userID = arguments?.getInt("userID", 0) ?: 0
        pendingExportPackage = savedInstanceState?.getString("pendingExportPackage")
        pendingExportWithData = savedInstanceState?.getBoolean("pendingExportWithData") ?: false
        pendingExportStopDaemon = savedInstanceState?.getBoolean("pendingExportStopDaemon") ?: false
        pendingRestoreStopDaemon = savedInstanceState?.getBoolean("pendingRestoreStopDaemon") ?: false
        try {
            viewModel =
                ViewModelProvider(this, InjectionUtil.getAppsFactory()).get(AppsViewModel::class.java)
        } catch (e: Exception) {
            Log.e(TAG, "Error in onCreate (ViewModel init): ${e.message}")
        }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putString("pendingExportPackage", pendingExportPackage)
        outState.putBoolean("pendingExportWithData", pendingExportWithData)
        outState.putBoolean("pendingExportStopDaemon", pendingExportStopDaemon)
        outState.putBoolean("pendingRestoreStopDaemon", pendingRestoreStopDaemon)
    }

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        try {
            viewBinding.stateView.showEmpty()

            mAdapter =
                RVAdapter<AppInfo>(requireContext(), AppsAdapter()).bind(viewBinding.recyclerView)

            viewBinding.recyclerView.adapter = mAdapter
            
            
            val layoutManager = GridLayoutManager(requireContext(), 4)
            layoutManager.isItemPrefetchEnabled = true
            layoutManager.initialPrefetchItemCount = 8
            viewBinding.recyclerView.layoutManager = layoutManager
            
            
            viewBinding.recyclerView.setItemViewCacheSize(20)
            viewBinding.recyclerView.setHasFixedSize(true)
            
            
            viewBinding.recyclerView.addOnScrollListener(object : RecyclerView.OnScrollListener() {
                override fun onScrollStateChanged(recyclerView: RecyclerView, newState: Int) {
                    try {
                        super.onScrollStateChanged(recyclerView, newState)
                        when (newState) {
                            RecyclerView.SCROLL_STATE_IDLE -> {
                                
                                MemoryManager.optimizeMemoryForRecyclerView()
                            }
                            RecyclerView.SCROLL_STATE_DRAGGING -> {
                                
                                
                            }
                            RecyclerView.SCROLL_STATE_SETTLING -> {
                                
                                
                            }
                        }
                    } catch (e: Exception) {
                        Log.e(TAG, "Error in scroll state change: ${e.message}")
                    }
                }
                
                override fun onScrolled(recyclerView: RecyclerView, dx: Int, dy: Int) {
                    try {
                        super.onScrolled(recyclerView, dx, dy)
                        
                        if (Math.abs(dy) > 100) {
                            
                            
                            
                            if (MemoryManager.isMemoryCritical()) {
                                Log.w(TAG, "Memory critical during fast scrolling, forcing GC")
                                MemoryManager.forceGarbageCollectionIfNeeded()
                            }
                        }
                    } catch (e: Exception) {
                        Log.e(TAG, "Error in scroll: ${e.message}")
                    }
                }
            })

            val touchCallBack = AppsTouchCallBack { from, to ->
                try {
                    onItemMove(from, to)
                    viewModel.updateSortLiveData.postValue(true)
                } catch (e: Exception) {
                    Log.e(TAG, "Error in touch callback: ${e.message}")
                }
            }

            val itemTouchHelper = ItemTouchHelper(touchCallBack)
            itemTouchHelper.attachToRecyclerView(viewBinding.recyclerView)

            mAdapter.setItemClickListener { _, data, _ ->
                try {
                    if (selectionMode && !data.isAddAction) {
                        toggleSelection(data)
                        return@setItemClickListener
                    }
                    if (data.isAddAction) {
                        (activity as? MainActivity)?.showAddAppOptions(userID)
                        return@setItemClickListener
                    }
                    showLoading()
                    viewModel.launchApk(data.packageName, userID)
                } catch (e: Exception) {
                    Log.e(TAG, "Error launching app: ${e.message}")
                    hideLoading()
                }
            }

            interceptTouch()
            setOnLongClick()
            return viewBinding.root
        } catch (e: Exception) {
            Log.e(TAG, "Error in onCreateView: ${e.message}")
            
            return View(requireContext())
        }
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        try {
            super.onViewCreated(view, savedInstanceState)
            initData()
        } catch (e: Exception) {
            Log.e(TAG, "Error in onViewCreated: ${e.message}")
        }
    }

    override fun onStart() {
        try {
            super.onStart()
            
            
            try {
                BlackBoxCore.get().addServiceAvailableCallback {
                    Log.d(TAG, "Services became available, refreshing app list")
                    
                    viewModel.getInstalledApps(userID)
                }
            } catch (e: Exception) {
                Log.e(TAG, "Error registering service available callback: ${e.message}")
                viewModel.getInstalledApps(userID)
            }
            
            // No direct scan here: the callback above runs immediately
            // when services are ready and on ready otherwise. Doing both
            // scanned every space twice on every return (live log: 6
            // duplicate getVmInstallList in one second).
        } catch (e: Exception) {
            Log.e(TAG, "Error in onStart: ${e.message}")
        }
    }

    
    private fun interceptTouch() {
        try {
            val point = Point()
            var isScrolling = false
            
            viewBinding.recyclerView.setOnTouchListener { _, e ->
                try {
                    when (e.action) {
                        MotionEvent.ACTION_DOWN -> {
                            isScrolling = false
                            point.set(e.rawX.toInt(), e.rawY.toInt())
                        }
                        
                        MotionEvent.ACTION_UP -> {
                            // Keep a long-press menu open unless the gesture actually moved.
                            if (isScrolling || isMove(point, e)) {
                                popupMenu?.dismiss()
                                popupMenu = null
                            }
                            point.set(0, 0)
                            isScrolling = false
                        }

                        MotionEvent.ACTION_MOVE -> {
                            if (isMove(point, e)) {
                                isScrolling = true
                                popupMenu?.dismiss()
                            }
                            
                            
                            isDownAndUp(point, e)
                        }
                    }
                } catch (e: Exception) {
                    Log.e(TAG, "Error in touch listener: ${e.message}")
                }
                return@setOnTouchListener false
            }
        } catch (e: Exception) {
            Log.e(TAG, "Error in interceptTouch: ${e.message}")
        }
    }

    private fun isMove(point: Point, e: MotionEvent): Boolean {
        return try {
            val max = 40

            val x = point.x
            val y = point.y

            val xU = abs(x - e.rawX)
            val yU = abs(y - e.rawY)
            xU > max || yU > max
        } catch (e: Exception) {
            Log.e(TAG, "Error in isMove: ${e.message}")
            false
        }
    }

    private fun isDownAndUp(point: Point, e: MotionEvent) {
        try {
            val min = 10
            val y = point.y
            val yU = y - e.rawY

            if (abs(yU) > min) {
                try {
                    (requireActivity() as? MainActivity)?.showFloatButton(yU < 0)
                } catch (e: Exception) {
                    Log.e(TAG, "Error showing/hiding float button: ${e.message}")
                }
            }
        } catch (e: Exception) {
            Log.e(TAG, "Error in isDownAndUp: ${e.message}")
        }
    }

    private fun onItemMove(fromPosition: Int, toPosition: Int) {
        try {
            
            val items = mAdapter.getItems()
            if (fromPosition < 0 || toPosition < 0 || 
                fromPosition >= items.size || toPosition >= items.size) {
                Log.w(TAG, "Invalid positions for move: from=$fromPosition, to=$toPosition, size=${items.size}")
                return
            }

            if (items[fromPosition].isAddAction || items[toPosition].isAddAction) {
                return
            }
            
            if (fromPosition < toPosition) {
                for (i in fromPosition until toPosition) {
                    try {
                        Collections.swap(items, i, i + 1)
                    } catch (e: Exception) {
                        Log.e(TAG, "Error swapping items at position $i: ${e.message}")
                        return
                    }
                }
            } else {
                for (i in fromPosition downTo toPosition + 1) {
                    try {
                        Collections.swap(items, i, i - 1)
                    } catch (e: Exception) {
                        Log.e(TAG, "Error swapping items at position $i: ${e.message}")
                        return
                    }
                }
            }
            
            try {
                mAdapter.notifyItemMoved(fromPosition, toPosition)
            } catch (e: Exception) {
                Log.e(TAG, "Error notifying item moved: ${e.message}")
                
                mAdapter.notifyDataSetChanged()
            }
        } catch (e: Exception) {
            Log.e(TAG, "Error in onItemMove: ${e.message}")
        }
    }

    private fun setOnLongClick() {
        try {
            mAdapter.setItemLongClickListener { view, data, _ ->
                if (data.isAddAction) {
                    return@setItemLongClickListener
                }
                if (selectionMode) {
                    showBulkActions()
                    return@setItemLongClickListener
                }
                try {
                    popupMenu = PopupMenu(requireContext(),view).also {
                        it.inflate(R.menu.app_menu)
                        if (!AppFreezeManager.isGlobalAutoFreezeEnabled()) {
                            it.menu.removeItem(R.id.app_freeze_options)
                        }

                        val isSamsungHealth = data.packageName == "com.sec.android.app.shealth"
                        if (!isSamsungHealth) {
                            it.menu.removeItem(R.id.app_shealth_login_fallback)
                        } else {
                            val enabled = SamsungHealthCompat.isHostSamsungAccountFallbackEnabled(userID, data.packageName)
                            it.menu.findItem(R.id.app_shealth_login_fallback)?.setTitle(
                                    if (enabled) R.string.shealth_login_fallback_disable else R.string.shealth_login_fallback_enable
                            )
                        }
                        it.setOnMenuItemClickListener { item ->
                            try {
                                when (item.itemId) {
                                    R.id.app_select -> {
                                        enterSelection(data)
                                    }

                                    R.id.app_details -> {
                                        CloneDetailsActivity.start(
                                            requireContext(), data.packageName,
                                            userID, data.name
                                        )
                                    }

                                    R.id.app_remove -> {
                                        if (data.isXpModule) {
                                            toast(R.string.uninstall_module_toast)
                                        } else {
                                            unInstallApk(data)
                                        }
                                    }

                                    R.id.app_clear_cache -> {
                                        clearCacheApk(data)
                                    }

                                    R.id.app_clear -> {
                                        clearApk(data)
                                    }

                                    R.id.app_stop -> {
                                        stopApk(data)
                                    }

                                    R.id.app_export -> {
                                        showExportOptions(data)
                                    }

                                    R.id.app_shortcut -> {
                                        ShortcutUtil.createShortcut(requireContext(), userID, data)
                                    }

                                    R.id.app_freeze_options -> {
                                        showFreezeOptions(data)
                                    }

                                    R.id.app_shealth_login_fallback -> {
                                        toggleSamsungHealthLoginFallback(data)
                                    }
                                }
                                return@setOnMenuItemClickListener true
                            } catch (e: Exception) {
                                Log.e(TAG, "Error in menu item click: ${e.message}")
                                return@setOnMenuItemClickListener false
                            }
                        }
                        it.show()
                    }
                } catch (e: Exception) {
                    Log.e(TAG, "Error in long click: ${e.message}")
                }
            }
        } catch (e: Exception) {
            Log.e(TAG, "Error in setOnLongClick: ${e.message}")
        }
    }

    private fun enterSelection(first: AppInfo) {
        selectionMode = true
        selectedApps.clear()
        toggleSelection(first)
        toast(R.string.bulk_select_hint)
    }

    private fun toggleSelection(info: AppInfo) {
        if (selectedApps.containsKey(info.packageName)) {
            selectedApps.remove(info.packageName)
            AppsAdapter.selectedPackages.remove(info.packageName)
        } else {
            selectedApps[info.packageName] = info
            AppsAdapter.selectedPackages.add(info.packageName)
        }
        if (selectedApps.isEmpty()) exitSelection()
        mAdapter.notifyDataSetChanged()
    }

    private fun exitSelection() {
        selectionMode = false
        selectedApps.clear()
        AppsAdapter.selectedPackages.clear()
        if (this::mAdapter.isInitialized) mAdapter.notifyDataSetChanged()
    }

    private enum class BulkAction { CLEAR_CACHE, CLEAR_DATA, FORCE_STOP, UNINSTALL }

    private fun showBulkActions() {
        val count = selectedApps.size
        if (count == 0) { exitSelection(); return }
        val labels = arrayOf(
            getString(R.string.app_clear_cache),
            getString(R.string.app_clear),
            getString(R.string.app_stop),
            getString(R.string.app_remove),
            getString(R.string.bulk_select_all),
            getString(R.string.bulk_deselect_all),
            getString(R.string.bulk_done)
        )
        MaterialAlertDialogBuilder(requireContext())
            .setTitle(getString(R.string.bulk_actions, count))
            .setItems(labels) { _, which ->
                when (which) {
                    0 -> confirmBulk(BulkAction.CLEAR_CACHE, labels[0])
                    1 -> confirmBulk(BulkAction.CLEAR_DATA, labels[1])
                    2 -> confirmBulk(BulkAction.FORCE_STOP, labels[2])
                    3 -> confirmBulk(BulkAction.UNINSTALL, labels[3])
                    4 -> {
                        mAdapter.getItems().filterNot { it.isAddAction }.forEach {
                            selectedApps[it.packageName] = it
                            AppsAdapter.selectedPackages.add(it.packageName)
                        }
                        mAdapter.notifyDataSetChanged()
                        showBulkActions()
                    }
                    5 -> {
                        selectedApps.clear()
                        AppsAdapter.selectedPackages.clear()
                        mAdapter.notifyDataSetChanged()
                        exitSelection()
                    }
                    else -> exitSelection()
                }
            }
            .show()
    }

    private fun confirmBulk(action: BulkAction, label: String) {
        val targets = selectedApps.values.toList()
        val names = targets.joinToString("\n") { it.name }
        MaterialAlertDialogBuilder(requireContext())
            .setTitle(label)
            .setMessage(getString(R.string.bulk_confirm, label, targets.size, names))
            .setPositiveButton(R.string.done) { _, _ -> runBulk(action, targets) }
            .setNegativeButton(R.string.cancel, null)
            .show()
    }

    private fun runBulk(action: BulkAction, targets: List<AppInfo>) {
        showLoading()
        viewLifecycleOwner.lifecycleScope.launch {
            val results = mutableListOf<String>()
            try {
                for (info in targets) {
                    // Clear Data is a synchronous binder call that kills
                    // the guest and deletes its whole data tree in the
                    // core process; a wedged guest/core left the loading
                    // spinner up forever (live v61). Bound each app and
                    // always release the spinner in finally below.
                    val ok = withTimeoutOrNull(BULK_ITEM_TIMEOUT_MS) {
                        withContext(Dispatchers.IO) {
                            try {
                                when (action) {
                                    BulkAction.CLEAR_CACHE -> {
                                        BlackBoxCore.get().stopPackage(info.packageName, userID)
                                        clearCacheDirs(info.packageName)
                                        true
                                    }
                                    BulkAction.CLEAR_DATA -> {
                                        BlackBoxCore.get().stopPackage(info.packageName, userID)
                                        BlackBoxCore.get().clearPackage(info.packageName, userID)
                                        true
                                    }
                                    BulkAction.FORCE_STOP -> {
                                        BlackBoxCore.get().stopPackage(info.packageName, userID)
                                        true
                                    }
                                    BulkAction.UNINSTALL -> {
                                        if (info.isXpModule) false
                                        else {
                                            BlackBoxCore.get()
                                                .uninstallPackageAsUser(info.packageName, userID)
                                            true
                                        }
                                    }
                                }
                            } catch (e: CancellationException) {
                                throw e
                            } catch (e: Throwable) {
                                Log.e(TAG, "Bulk $action ${info.packageName}: ${e.message}")
                                false
                            }
                        }
                    }
                    if (ok == null) {
                        Log.e(TAG, "Bulk $action ${info.packageName}: timed out")
                    }
                    results += (if (ok == true) "\u2713 " else "\u2717 ") + info.name
                }
            } finally {
                hideLoading()
            }
            exitSelection()
            viewModel.getInstalledApps(userID)
            MaterialAlertDialogBuilder(requireContext())
                .setTitle(R.string.bulk_result)
                .setMessage(results.joinToString("\n"))
                .setPositiveButton(R.string.done, null)
                .show()
        }
    }

    private fun clearCacheDirs(packageName: String) {
        val dirs = listOf(
            top.niunaijun.blackbox.core.env.BEnvironment.getDataCacheDir(packageName, userID),
            java.io.File(
                top.niunaijun.blackbox.core.env.BEnvironment.getDataDir(packageName, userID),
                "code_cache"
            ),
            java.io.File(
                top.niunaijun.blackbox.core.env.BEnvironment.getDeDataDir(packageName, userID),
                "cache"
            ),
            java.io.File(
                top.niunaijun.blackbox.core.env.BEnvironment.getDeDataDir(packageName, userID),
                "code_cache"
            ),
            top.niunaijun.blackbox.core.env.BEnvironment
                .getExternalDataCacheDir(packageName, userID)
        )
        dirs.forEach { dir -> dir.listFiles()?.forEach { it.deleteRecursively() } }
    }

    private fun showExportOptions(info: AppInfo) {
        MaterialAlertDialogBuilder(requireContext())
            .setTitle(getString(R.string.app_export_title, info.name))
            .setItems(arrayOf(getString(R.string.app_export_only), getString(R.string.app_export_with_data))) { _, choice ->
                val withData = choice == 1
                MaterialAlertDialogBuilder(requireContext())
                    .setTitle(R.string.app_export)
                    .setMessage(if (withData) R.string.app_export_data_message else R.string.app_export_only_message)
                    .setPositiveButton(R.string.app_export_choose_location) { _, _ ->
                        val stopDaemonAfter = try {
                            PackageOperationDaemon.acquire(
                                requireContext().applicationContext,
                                AppManager.mBlackBoxLoader.daemonEnable()
                            )
                        } catch (error: Exception) {
                            Log.e(TAG, "Cannot keep BlackBox core active for export", error)
                            requireContext().toast(getString(R.string.package_backup_core_start_failed))
                            return@setPositiveButton
                        }
                        pendingExportPackage = info.packageName
                        pendingExportWithData = withData
                        pendingExportStopDaemon = stopDaemonAfter
                        val intent = Intent(Intent.ACTION_CREATE_DOCUMENT).apply {
                            addCategory(Intent.CATEGORY_OPENABLE)
                            type = "application/octet-stream"
                            putExtra(Intent.EXTRA_TITLE, info.packageName + ".00z")
                        }
                        try {
                            exportDestination.launch(intent)
                        } catch (error: Exception) {
                            pendingExportPackage = null
                            pendingExportWithData = false
                            pendingExportStopDaemon = false
                            PackageOperationDaemon.release(requireContext().applicationContext, stopDaemonAfter)
                            Log.e(TAG, "Cannot open export destination picker", error)
                            requireContext().toast(getString(R.string.app_export_picker_failed))
                        }
                    }
                    .setNegativeButton(R.string.cancel, null)
                    .show()
            }
            .show()
    }

    fun showRestorePackagePicker() {
        try {
            MaterialAlertDialogBuilder(requireContext())
                .setTitle(R.string.restore_from_package)
                .setMessage(R.string.restore_package_warning)
                .setPositiveButton(R.string.restore_choose_package) { _, _ ->
                    val stopDaemonAfter = try {
                        PackageOperationDaemon.acquire(
                            requireContext().applicationContext,
                            AppManager.mBlackBoxLoader.daemonEnable()
                        )
                    } catch (error: Exception) {
                        Log.e(TAG, "Cannot keep BlackBox core active for restore", error)
                        requireContext().toast(getString(R.string.package_backup_core_start_failed))
                        return@setPositiveButton
                    }
                    pendingRestoreStopDaemon = stopDaemonAfter
                    try {
                        restorePackagePicker.launch(arrayOf("*/*"))
                    } catch (error: Exception) {
                        pendingRestoreStopDaemon = false
                        PackageOperationDaemon.release(requireContext().applicationContext, stopDaemonAfter)
                        Log.e(TAG, "Cannot open restore package picker", error)
                        requireContext().toast(getString(R.string.app_export_picker_failed))
                    }
                }
                .setNegativeButton(R.string.cancel, null)
                .show()
        } catch (error: Exception) {
            Log.e(TAG, "Cannot show restore package warning", error)
        }
    }

    private fun restorePackage(source: Uri, stopDaemonAfter: Boolean) {
        val appContext = requireContext().applicationContext
        showLoading()
        viewLifecycleOwner.lifecycleScope.launch {
            var result: com.vsekat.space.backup.AppPackageRestoreResult? = null
            var failure: String? = null
            try {
                result = withContext(Dispatchers.IO) {
                    AppPackageRestorer.restore(appContext, source, userID)
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                Log.e(TAG, "Package restore failed", error)
                failure = error.localizedMessage ?: getString(R.string.restore_unknown_error)
            } finally {
                hideLoading()
                PackageOperationDaemon.release(appContext, stopDaemonAfter)
            }

            if (result != null) {
                viewModel.getInstalledApps(userID)
                scanUser()
                val message = if (result.includesData) {
                    getString(R.string.restore_success_with_data, result.packageName)
                } else {
                    getString(R.string.restore_success_app_only, result.packageName)
                }
                requireContext().toast(message)
            } else {
                MaterialAlertDialogBuilder(requireContext())
                    .setTitle(R.string.restore_failed_title)
                    .setMessage(failure ?: getString(R.string.restore_unknown_error))
                    .setPositiveButton(R.string.done, null)
                    .show()
            }
        }
    }

    private fun exportApp(
        packageName: String,
        withData: Boolean,
        destination: Uri,
        stopDaemonAfter: Boolean
    ) {
        val appContext = requireContext().applicationContext
        showLoading()
        viewLifecycleOwner.lifecycleScope.launch {
            var failure: String? = null
            try {
                withContext(Dispatchers.IO) {
                    AppPackageExporter.export(appContext, destination, packageName, userID, withData)
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                Log.e(TAG, "App export failed for " + packageName, error)
                failure = error.localizedMessage ?: getString(R.string.app_export_unknown_error)
            } finally {
                hideLoading()
                PackageOperationDaemon.release(appContext, stopDaemonAfter)
            }
            if (failure == null) {
                requireContext().toast(getString(R.string.app_export_success))
            } else {
                MaterialAlertDialogBuilder(requireContext())
                    .setTitle(R.string.app_export_failed_title)
                    .setMessage(getString(R.string.app_export_failed_message, failure))
                    .setPositiveButton(android.R.string.ok, null)
                    .show()
            }
        }
    }

    private fun toggleSamsungHealthLoginFallback(info: AppInfo) {
        try {
            val enabled = SamsungHealthCompat.isHostSamsungAccountFallbackEnabled(userID, info.packageName)
            if (enabled) {
                SamsungHealthCompat.setHostSamsungAccountFallbackEnabled(userID, info.packageName, false)
                requireContext().toast(getString(R.string.shealth_login_fallback_disabled))
                return
            }

            MaterialAlertDialogBuilder(requireContext())
                    .setTitle(R.string.shealth_login_fallback_dialog_title)
                    .setMessage(R.string.shealth_login_fallback_dialog_message)
                    .setPositiveButton(R.string.enable) { _, _ ->
                        SamsungHealthCompat.setHostSamsungAccountFallbackEnabled(userID, info.packageName, true)
                        requireContext().toast(getString(R.string.shealth_login_fallback_enabled))
                    }
                    .setNegativeButton(R.string.cancel, null)
                    .show()
        } catch (e: Exception) {
            Log.e(TAG, "Error toggling Samsung Health login fallback: ${e.message}")
        }
    }
    
    private fun initData() {
        try {
            viewBinding.stateView.showLoading()
            viewModel.getInstalledApps(userID)
            viewModel.appsLiveData.observe(viewLifecycleOwner) {
                try {
                    if (it != null) {
                        // No [+] Add app tile in the grid: the FAB is
                        // the single add-app path.
                        val displayedApps = it.filterNot { app -> app.isAddAction }
                        mAdapter.setItems(displayedApps)
                        if (displayedApps.isEmpty()) {
                            viewBinding.stateView.showEmpty()
                        } else {
                            viewBinding.stateView.showContent()
                        }
                    }
                } catch (e: Exception) {
                    Log.e(TAG, "Error observing apps data: ${e.message}")
                }
            }

            viewModel.resultLiveData.observe(viewLifecycleOwner) {
                try {
                    if (!TextUtils.isEmpty(it)) {
                        hideLoading()
                        requireContext().toast(it)
                        viewModel.getInstalledApps(userID)
                        scanUser()
                    }
                } catch (e: Exception) {
                    Log.e(TAG, "Error observing result data: ${e.message}")
                }
            }

            viewModel.launchLiveData.observe(viewLifecycleOwner) {
                try {
                    it?.run {
                        hideLoading()
                        if (!it) {
                            toast(R.string.start_fail)
                        }
                    }
                } catch (e: Exception) {
                    Log.e(TAG, "Error observing launch data: ${e.message}")
                }
            }

            viewModel.updateSortLiveData.observe(viewLifecycleOwner) {
                try {
                    if (this::mAdapter.isInitialized) {
                        viewModel.updateApkOrder(
                            userID,
                            mAdapter.getItems().filterNot { app -> app.isAddAction }
                        )
                    }
                } catch (e: Exception) {
                    Log.e(TAG, "Error observing sort data: ${e.message}")
                }
            }
        } catch (e: Exception) {
            Log.e(TAG, "Error in initData: ${e.message}")
        }
    }

    override fun onStop() {
        try {
            super.onStop()
            viewModel.resultLiveData.value = null
            viewModel.launchLiveData.value = null
        } catch (e: Exception) {
            Log.e(TAG, "Error in onStop: ${e.message}")
        }
    }

    private fun unInstallApk(info: AppInfo) {
        try {
            M3Dialog(requireContext()).show {
                title(R.string.uninstall_app)
                message(text = getString(R.string.uninstall_app_hint, info.name))
                positiveButton(R.string.done) {
                    try {
                        showLoading()
                        viewModel.unInstall(info.packageName, userID)
                    } catch (e: Exception) {
                        Log.e(TAG, "Error uninstalling app: ${e.message}")
                        hideLoading()
                    }
                }
                negativeButton(R.string.cancel)
            }
        } catch (e: Exception) {
            Log.e(TAG, "Error showing uninstall dialog: ${e.message}")
        }
    }

    
    private fun stopApk(info: AppInfo) {
        try {
            M3Dialog(requireContext()).show {
                title(R.string.app_stop)
                message(text = getString(R.string.app_stop_hint,info.name))
                positiveButton(R.string.done) {
                    try {
                        BlackBoxCore.get().stopPackage(info.packageName, userID)
                        toast(getString(R.string.is_stop,info.name))
                    } catch (e: Exception) {
                        Log.e(TAG, "Error stopping app: ${e.message}")
                    }
                }
                negativeButton(R.string.cancel)
            }
        } catch (e: Exception) {
            Log.e(TAG, "Error showing stop dialog: ${e.message}")
        }
    }

    
    private fun clearCacheApk(info: AppInfo) {
        try {
            M3Dialog(requireContext()).show {
                title(R.string.app_clear_cache)
                message(text = getString(R.string.app_clear_cache_hint,info.name))
                positiveButton(R.string.done) {
                    try {
                        showLoading()
                        viewModel.clearApkCache(info.packageName, userID)
                    } catch (e: Exception) {
                        Log.e(TAG, "Error clearing app cache: ${e.message}")
                        hideLoading()
                    }
                }
                negativeButton(R.string.cancel)
            }
        } catch (e: Exception) {
            Log.e(TAG, "Error showing clear cache dialog: ${e.message}")
        }
    }

    private fun clearApk(info: AppInfo) {
        try {
            M3Dialog(requireContext()).show {
                title(R.string.app_clear)
                message(text = getString(R.string.app_clear_hint,info.name))
                positiveButton(R.string.done) {
                    try {
                        showLoading()
                        viewModel.clearApkData(info.packageName, userID)
                    } catch (e: Exception) {
                        Log.e(TAG, "Error clearing app data: ${e.message}")
                        hideLoading()
                    }
                }
                negativeButton(R.string.cancel)
            }
        } catch (e: Exception) {
            Log.e(TAG, "Error showing clear dialog: ${e.message}")
        }
    }

    private fun showFreezeOptions(info: AppInfo) {
        try {
            MaterialAlertDialogBuilder(requireContext())
                    .setTitle(R.string.app_freeze_options)
                    .setMessage(getString(R.string.app_freeze_options_hint, info.name))
                    .setPositiveButton("Yes") { _, _ ->
                        AppFreezeManager.setExcludedFromAutoFreeze(
                                info.packageName,
                                userID,
                                true
                        )
                        requireContext().toast(
                                getString(
                                        R.string.app_excluded_from_auto_freeze_enabled
                                )
                        )
                    }
                    .setNegativeButton("No") { _, _ ->
                        AppFreezeManager.setExcludedFromAutoFreeze(
                                info.packageName,
                                userID,
                                false
                        )
                        requireContext().toast(
                                getString(R.string.app_excluded_from_auto_freeze_disabled)
                        )
                    }
                    .setNeutralButton(R.string.app_freeze_now) { _, _ ->
                        try {
                            BlackBoxCore.get().stopPackage(info.packageName, userID)
                            requireContext().toast(getString(R.string.app_is_frozen, info.name))
                        } catch (e: Exception) {
                            Log.e(TAG, "Error freezing app: ${e.message}")
                            toast(R.string.start_fail)
                        }
                    }
                    .show()
        } catch (e: Exception) {
            Log.e(TAG, "Error showing freeze options: ${e.message}")
        }
    }

    fun installApk(source: String) {
        try {
            showLoading()
            viewModel.install(source, userID)
        } catch (e: Exception) {
            Log.e(TAG, "Error installing APK: ${e.message}")
            hideLoading()
        }
    }

    private fun scanUser() {
        try {
            (requireActivity() as? MainActivity)?.scanUser()
        } catch (e: Exception) {
            Log.e(TAG, "Error scanning user: ${e.message}")
        }
    }

    private fun showLoading() {
        try {
            if(requireActivity() is LoadingActivity){
                (requireActivity() as LoadingActivity).showLoading()
            }
        } catch (e: Exception) {
            Log.e(TAG, "Error showing loading: ${e.message}")
        }
    }

    private fun hideLoading() {
        try {
            if(requireActivity() is LoadingActivity){
                (requireActivity() as LoadingActivity).hideLoading()
            }
        } catch (e: Exception) {
            Log.e(TAG, "Error hiding loading: ${e.message}")
        }
    }
}
