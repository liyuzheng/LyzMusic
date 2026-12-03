package yz.li.core_mvvm

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.viewbinding.ViewBinding

/**
 * 适用于底部导航栏一级 Tab 页面的视图缓存基类。
 *
 * 特性：
 * 1. 切换 Tab 时复用已创建的 rootView，避免重复 inflate 布局与列表滚动位置丢失；
 * 2. 允许 FragmentManager 正常执行 onDestroyView，只缓存 binding 和 rootView 引用，
 *    不再用空实现拦截 destroyView，降低与 Navigation saveState/restoreState 冲突的风险；
 * 3. initViewAndLoadData() 仅在首次进入时执行一次；
 * 4. Fragment 彻底销毁时释放所有视图引用，避免内存泄漏。
 */
abstract class KeepAliveTabFragment<VB : ViewBinding>(
    private val inflate: (LayoutInflater, ViewGroup?, Boolean) -> VB
) : BaseBindingFragment<VB>(inflate) {

    private var cachedRootView: View? = null
    private var cachedBinding: VB? = null
    private var isInitialized = false

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        val cachedView = cachedRootView
        if (cachedView != null) {
            // 复用缓存 View 前先把它从旧的 container 中摘掉。
            (cachedView.parent as? ViewGroup)?.removeView(cachedView)
            cachedBinding?.let { mBinding = it }
            return cachedView
        }

        val newBinding = inflate(inflater, container, false)
        cachedBinding = newBinding
        mBinding = newBinding
        cachedRootView = newBinding.root
        return newBinding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        if (!isInitialized) {
            isInitialized = true
            initViewAndLoadData()
        }
    }

    protected abstract fun initViewAndLoadData()

    override fun onDestroy() {
        super.onDestroy()
        mBinding = null
        cachedBinding = null
        cachedRootView = null
        isInitialized = false
    }
}
