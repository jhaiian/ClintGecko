package com.jhaiian.clint.ui.theme

import androidx.annotation.StringRes
import com.jhaiian.clint.R

enum class SurfaceIntensity(val key: String, @StringRes val labelRes: Int) {
    NO_TINT("no_tint", R.string.surface_intensity_no_tint),
    SOFT_TINT("soft_tint", R.string.surface_intensity_soft),
    STRONG_TINT("strong_tint", R.string.surface_intensity_strong),
    PURE_MODE("pure_mode", R.string.surface_intensity_pure),
    AMOLED_NO_TINT("amoled_no_tint", R.string.surface_intensity_amoled_no_tint)
}
