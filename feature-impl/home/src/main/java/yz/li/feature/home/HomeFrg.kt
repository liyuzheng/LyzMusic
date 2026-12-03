package yz.li.feature.home

import android.os.Bundle
import android.view.View
import androidx.fragment.app.viewModels
import dagger.hilt.android.AndroidEntryPoint
import yz.li.core_mvvm.KeepAliveTabFragment
import yz.li.feature.home.databinding.HomeFrgBinding

/**
 * 首页 Fragment。
 *
 * 这里生成一个可上下滚动的随机图片列表，用于验证底部液态玻璃导航
 * 在内容穿过时产生的放大和模糊效果。
 */
@AndroidEntryPoint
class HomeFrg : KeepAliveTabFragment<HomeFrgBinding>(HomeFrgBinding::inflate) {
    private val mSplashViewModel by viewModels<HomeFrgViewModel>()

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        binding.header.setContentSource(binding.contentSource)
    }

    override fun setupData() {

    }
}
