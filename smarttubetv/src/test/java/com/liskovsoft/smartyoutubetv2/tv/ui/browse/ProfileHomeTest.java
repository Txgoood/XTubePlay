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
    @Test public void switchingProfilesRejectsLateWritesAndSeparatesHistoryAndFollows() {
        AppPrefs prefs = AppPrefs.instance(RuntimeEnvironment.application);
        String first = prefs.createLocalProfile("First");
        String second = prefs.createLocalProfile("Second");
        String child = prefs.createLocalChildProfile("Child");
        Video item = Video.from("sample");
        item.channelId = "channel";
        prefs.selectLocalProfile(first);
        prefs.updateLocalItem(first, item, false, true);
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
