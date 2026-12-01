package com.liskovsoft.smartyoutubetv2.mobile.widget;

import android.content.Context;

import androidx.annotation.NonNull;

import com.bumptech.glide.GlideBuilder;
import com.bumptech.glide.annotation.GlideModule;
import com.bumptech.glide.load.engine.cache.InternalCacheDiskCacheFactory;
import com.bumptech.glide.module.AppGlideModule;

/**
 * Memoria pentru poze (miniaturi) / picture cache (thumbnails).<br/>
 * SmartTube Hunys Mobile — Hunys with Claude AI (MIT).
 */
@GlideModule
public class MobileGlideModule extends AppGlideModule {
    private static final long CACHE_SIZE = 60 * 1024 * 1024; // 60 MB

    @Override
    public void applyOptions(@NonNull Context context, @NonNull GlideBuilder builder) {
        builder.setDiskCache(new InternalCacheDiskCacheFactory(context, CACHE_SIZE));
    }

    @Override
    public boolean isManifestParsingEnabled() {
        return false;
    }
}
