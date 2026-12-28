package com.grocerysuite.spoilage

import android.app.Application
import com.grocerysuite.core.GroceryCore

class SpoilageApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        GroceryCore.init(this)
        ExpiryAlerts.ensureScheduled(this)
    }
}
