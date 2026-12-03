package yz.li.music.fragment

import android.os.Bundle
import android.view.View
import androidx.activity.OnBackPressedCallback
import androidx.core.net.toUri
import androidx.lifecycle.lifecycleScope
import androidx.navigation.NavController
import androidx.navigation.NavDeepLinkRequest
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavOptions
import androidx.navigation.fragment.NavHostFragment
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import yz.li.core_mvvm.BaseBindingFragment
import yz.li.music.R
import yz.li.music.constant.BottonNavConstants.NAV_ITEMS
import yz.li.music.databinding.MainFrgBinding
import kotlin.time.Duration.Companion.seconds

/**
 * 首页容器 Fragment。
 *
 * 负责：
 * 1. 获取内嵌的 NavHostFragment 与 NavController；
 * 2. 配置底部液态玻璃导航的四个入口；
 * 3. 把导航切换、选中态同步和玻璃效果采样源连接起来；
 * 4. 处理返回键：非一级页面先回退，一级页面退回桌面而不结束 Activity；
 *    同时避免重复拉起认证页。
 */
@AndroidEntryPoint
class MainFrg : BaseBindingFragment<MainFrgBinding>(MainFrgBinding::inflate) {

    companion object {
        private const val KEY_AUTH_NAVIGATION_REQUESTED = "auth_navigation_requested"
    }

    private fun findNavControllerOrNull(): NavController? {
        return (childFragmentManager.findFragmentById(R.id.nav_host_fragment) as? NavHostFragment)
            ?.navController
    }

    private val navController: NavController
        get() = findNavControllerOrNull() ?: error("NavHostFragment 尚未创建")

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        setup()
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
    }

    private fun auth() {
        val request = NavDeepLinkRequest.Builder
            .fromUri("lyzmusic://app/auth".toUri())
            .build()

        // 可选：配置滑入滑出转场动画
        val navOptions = NavOptions.Builder()
            .build()
        navController.navigate(request, navOptions)
    }

    private fun setup() {
        setupBackPress()
        setupBottomNav()
        lifecycleScope.launch {
            delay(5.seconds)
            auth()
        }
    }

    /**
     * 统一接管返回键：
     * 1. 非一级 Tab 页面先执行 popBackStack；
     * 2. 一级 Tab 页面或回退栈为空时，调用 moveTaskToBack 退回桌面，
     *    不 finish Activity，保证再次点击桌面图标复用当前任务和进程。
     */
    private fun setupBackPress() {
        val topLevelDestinations = NAV_ITEMS.mapTo(HashSet()) { it.itemId }

        val callback = object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                val controller = findNavControllerOrNull()
                val currentId = controller?.currentDestination?.id
                if (
                    controller != null &&
                    currentId != null &&
                    currentId !in topLevelDestinations &&
                    controller.popBackStack()
                ) {
                    return
                }
                requireActivity().moveTaskToBack(false)
            }
        }
        requireActivity().onBackPressedDispatcher.addCallback(viewLifecycleOwner, callback)
    }

    private fun setupBottomNav() {
        val controller = navController

        binding.glassNav.setItems(NAV_ITEMS)

        val options = NavOptions.Builder()
            .setLaunchSingleTop(true)
            .setRestoreState(true)
            .setPopUpTo(
                controller.graph.findStartDestination().id,
                inclusive = false,
                saveState = true
            )
            .build()

        binding.glassNav.setOnItemSelectedListener { itemId ->
            controller.navigate(itemId, null, options)
        }
        binding.glassNav.setNavController(controller)
        binding.glassNav.setContentSource(binding.navHostFragment)
    }
}
