package com.ghostcam.rec.settings

import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import com.ghostcam.rec.data.StealthDisguise
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class StealthAliasManager @Inject constructor(
    @ApplicationContext private val context: Context
) {
    fun applyDisguise(targetDisguise: StealthDisguise) {
        val pm = context.packageManager
        // Enable target first so the system always keeps at least one launcher component active
        val targetComponent = ComponentName(context, targetDisguise.aliasClassName)
        pm.setComponentEnabledSetting(
            targetComponent,
            PackageManager.COMPONENT_ENABLED_STATE_ENABLED,
            PackageManager.DONT_KILL_APP
        )

        StealthDisguise.entries.forEach { alias ->
            if (alias != targetDisguise) {
                val component = ComponentName(context, alias.aliasClassName)
                val state = pm.getComponentEnabledSetting(component)
                if (state != PackageManager.COMPONENT_ENABLED_STATE_DISABLED) {
                    pm.setComponentEnabledSetting(
                        component,
                        PackageManager.COMPONENT_ENABLED_STATE_DISABLED,
                        PackageManager.DONT_KILL_APP
                    )
                }
            }
        }
    }

    fun getCurrentlyActiveDisguise(): StealthDisguise {
        val pm = context.packageManager
        return StealthDisguise.entries.firstOrNull { alias ->
            val state = pm.getComponentEnabledSetting(ComponentName(context, alias.aliasClassName))
            state == PackageManager.COMPONENT_ENABLED_STATE_ENABLED ||
                (alias == StealthDisguise.GHOSTREC && state == PackageManager.COMPONENT_ENABLED_STATE_DEFAULT)
        } ?: StealthDisguise.GHOSTREC
    }
}
