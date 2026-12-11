package com.jhaiian.clint.settings.performance

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Animation
import androidx.compose.material.icons.filled.BlurOn
import androidx.compose.material.icons.filled.Gif
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.ViewInAr
import com.jhaiian.clint.R
import com.jhaiian.clint.settings.common.SettingSpec
import com.jhaiian.clint.settings.common.SettingsGroupSpec

object PerformanceSettings {
    val REDUCE_BLUR = SettingSpec(R.string.perf_boost_reduce_blur_title, Icons.Filled.BlurOn, R.string.perf_boost_reduce_blur_summary)
    val DISABLE_WEBGL = SettingSpec(R.string.perf_boost_disable_webgl_title, Icons.Filled.ViewInAr, R.string.perf_boost_disable_webgl_summary)
    val LIMIT_FRAME_RATE = SettingSpec(R.string.perf_boost_limit_frame_rate_title, Icons.Filled.Speed, R.string.perf_boost_limit_frame_rate_summary)
    val REDUCE_MOTION = SettingSpec(R.string.perf_boost_reduce_motion_title, Icons.Filled.Animation, R.string.perf_boost_reduce_motion_summary)
    val STOP_ANIMATED_IMAGES = SettingSpec(R.string.perf_boost_stop_animated_images_title, Icons.Filled.Gif, R.string.perf_boost_stop_animated_images_summary)

    val GRAPHICS = SettingsGroupSpec(R.string.perf_boost_section_graphics, REDUCE_BLUR, DISABLE_WEBGL, LIMIT_FRAME_RATE)
    val MOTION = SettingsGroupSpec(R.string.perf_boost_section_motion, REDUCE_MOTION, STOP_ANIMATED_IMAGES)

    val groups = listOf(GRAPHICS, MOTION)
}
