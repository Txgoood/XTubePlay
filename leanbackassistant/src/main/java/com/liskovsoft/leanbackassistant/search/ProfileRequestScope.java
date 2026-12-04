package com.liskovsoft.leanbackassistant.search;

import android.content.Context;
import android.preference.PreferenceManager;
import java.util.concurrent.atomic.AtomicLong;

public final class ProfileRequestScope {
    private static final AtomicLong generation = new AtomicLong();
    public static final String CHILD_KEY = "xtube_child_home_profile";

    private ProfileRequestScope() {}

    public static void invalidate() {
        generation.incrementAndGet();
    }

    public static long capture() {
        return generation.get();
    }

    public static boolean allowsAdultResult(Context context, long captured) {
        return captured == generation.get() && context != null &&
                PreferenceManager.getDefaultSharedPreferences(context).getString(CHILD_KEY, "").isEmpty();
    }
}
