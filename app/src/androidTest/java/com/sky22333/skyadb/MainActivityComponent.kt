package com.sky22333.skyadb

import android.content.ComponentName
import androidx.test.platform.app.InstrumentationRegistry

// The installed application ID can differ from the Kotlin package of MainActivity.
internal val mainActivityComponent: String
    get() = ComponentName(
        InstrumentationRegistry.getInstrumentation().targetContext,
        MainActivity::class.java,
    ).flattenToString()
