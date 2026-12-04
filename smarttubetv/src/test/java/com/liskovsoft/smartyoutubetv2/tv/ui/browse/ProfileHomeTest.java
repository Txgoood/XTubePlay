package com.liskovsoft.smartyoutubetv2.tv.ui.browse;

import android.content.Intent;
import com.liskovsoft.smartyoutubetv2.common.app.models.data.Video;
import com.liskovsoft.smartyoutubetv2.common.prefs.AppPrefs;
import com.liskovsoft.smartyoutubetv2.tv.ui.main.SplashActivity;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;
import static org.junit.Assert.*;
import static org.robolectric.Shadows.shadowOf;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 28, application = android.app.Application.class)
public class ProfileHomeTest {
    @org.junit.Before public void startWithFreshPreferences() throws Exception {
        java.lang.reflect.Field instance = AppPrefs.class.getDeclaredField("sInstance");
        instance.setAccessible(true);
        instance.set(null, null);
        android.preference.PreferenceManager.getDefaultSharedPreferences(RuntimeEnvironment.application)
                .edit().clear().commit();
    }

    @Test public void switchingProfilesRejectsLateWritesAndSeparatesHistoryAndFollows() {
        AppPrefs prefs = AppPrefs.instance(RuntimeEnvironment.application);
        String first = prefs.createLocalProfile("First");
        String second = prefs.createLocalProfile("Second");
        String child = prefs.createLocalChildProfile("Child");
        Video item = Video.from("sample");
        item.channelId = "channel";
        prefs.selectLocalProfile(first);
        assertTrue("Selected adult profile", prefs.isActiveAdultLocal(first));
        assertNotNull("Video serialization round trip", Video.fromString(item.toString()));
        prefs.updateLocalItem(first, item, false, true);
        assertEquals("First history write", 1, prefs.localItems(first, false).size());
        prefs.updateLocalItem(first, item, true, true);
        prefs.selectLocalProfile(second);
        prefs.updateLocalItem(first, Video.from("late"), false, true);
        assertTrue(prefs.localRecommendations(second).isEmpty());
        assertFalse(prefs.follows(second, "channel"));
        prefs.selectLocalProfile(first);
        assertEquals(1, prefs.localItems(first, false).size());
        assertTrue(prefs.follows(first, "channel"));
        long beforeSwitch = prefs.captureRequestScope();
        assertTrue(prefs.setChildHomeProfile(child));
        assertTrue(prefs.localRecommendations(first).isEmpty());
        assertFalse(prefs.follows(first, "channel"));
        assertTrue(prefs.setChildHomeProfile(""));
        assertFalse(prefs.allowsAdultResult(beforeSwitch));
    }

    @Test @Config(qualifiers = "en-rUS-land")
    public void childBrowseShowsAgeTopicsAndRemoteSearchStaysOnHome() {
        AppPrefs prefs = AppPrefs.instance(RuntimeEnvironment.application);
        String id = prefs.createLocalChildProfile("Child");
        assertTrue(prefs.setChildAgeGroup(id, 6));
        assertTrue(prefs.setChildHomeProfile(id));
        BrowseActivity home = Robolectric.buildActivity(BrowseActivity.class).create().get();
        android.view.View root = home.findViewById(android.R.id.content);
        boolean turkish = "tr".equals(home.getResources().getConfiguration().locale.getLanguage());
        assertEquals(6, prefs.getChildAgeGroup(id));
        assertEquals(id, prefs.getChildHomeProfile());
        assertNotNull("Age-specific category", findText(root, turkish ? "Çizgi film" : "Cartoons"));
        assertNull(findText(root, turkish ? "Bilim" : "Science"));
        assertNull(home.findViewById(com.liskovsoft.smartyoutubetv2.tv.R.id.main_frame));
        assertTrue(findText(root, turkish ? "Ara" : "Search").performClick());
        assertNotNull(findText(root, turkish ? "Bu yaş grubunun kataloğunda" : "There are no reviewed videos to search for this age group."));
        assertTrue(home.onSearchRequested());
        assertNull(shadowOf(home).getNextStartedActivity());
        assertTrue(findText(root, turkish ? "Geçmiş" : "History").performClick());
        assertNotNull(findText(root, turkish ? "Bu profilde izlenen video yok." : "No videos watched in this profile."));
    }

    private android.widget.TextView findText(android.view.View view, String text) {
        if (view instanceof android.widget.TextView &&
                ((android.widget.TextView) view).getText().toString().startsWith(text)) {
            return (android.widget.TextView) view;
        }
        if (view instanceof android.view.ViewGroup) {
            android.view.ViewGroup group = (android.view.ViewGroup) view;
            for (int i = 0; i < group.getChildCount(); i++) {
                android.widget.TextView match = findText(group.getChildAt(i), text);
                if (match != null) return match;
            }
        }
        return null;
    }

    @Test public void externalPlaybackIntentGoesToChildHomeWithoutForwardingVideo() {
        AppPrefs prefs = AppPrefs.instance(RuntimeEnvironment.application);
        assertTrue(prefs.setChildHomeProfile(prefs.createLocalChildProfile("Child")));
        Intent link = new Intent(Intent.ACTION_VIEW, android.net.Uri.parse("https://www.youtube.com/watch?v=sample"));
        SplashActivity entry = Robolectric.buildActivity(SplashActivity.class, link).create().get();
        Intent routed = shadowOf(entry).getNextStartedActivity();
        assertEquals(BrowseActivity.class.getName(), routed.getComponent().getClassName());
        assertNull(routed.getData());
        assertTrue(entry.isFinishing());
    }
}
