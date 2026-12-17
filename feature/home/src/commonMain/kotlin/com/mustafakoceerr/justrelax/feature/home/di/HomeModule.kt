package com.mustafakoceerr.justrelax.feature.home.di

import com.mustafakoceerr.justrelax.feature.home.DeviceTimeZone
import com.mustafakoceerr.justrelax.feature.home.HomeViewModel
import com.mustafakoceerr.justrelax.feature.home.onboarding.OnboardingViewModel
import kotlinx.datetime.TimeZone
import org.koin.core.module.dsl.viewModelOf
import org.koin.dsl.module

val homeModule = module {
    single { DeviceTimeZone { TimeZone.currentSystemDefault() } }
    viewModelOf(::HomeViewModel)
    viewModelOf(::OnboardingViewModel)
}
