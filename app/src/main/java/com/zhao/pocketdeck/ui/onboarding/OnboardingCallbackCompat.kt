package com.zhao.pocketdeck.ui.onboarding

internal val OnboardingCallbacks.onBrowseLocal: () -> Unit
    get() = { onBrowseLocal() }

internal val OnboardingCallbacks.onBrowseDriver: () -> Unit
    get() = { onBrowseDriver() }
