package com.exteragram.messenger.plugins.utils;

import android.content.Context;
import android.content.ContextWrapper;

import xyz.nextalone.nagram.NaConfig;

/** Wraps the host Context so plugins can see a configurable fake package name. */
public class PluginPackageContext extends ContextWrapper {

    public PluginPackageContext(Context base) {
        super(base);
    }

    @Override
    public String getPackageName() {
        String fake = NaConfig.INSTANCE.getPluginFakePackage().String();
        return fake == null || fake.isEmpty() ? super.getPackageName() : fake;
    }
}
