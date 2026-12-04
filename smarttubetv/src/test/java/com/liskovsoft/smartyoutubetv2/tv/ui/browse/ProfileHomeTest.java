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

    @Test @Config(shadows = RecordingBrowse.class)
    public void bothProfilesUseBrowseFragmentAndHistoryChangesAtSectionEntry() {
        AppPrefs prefs = AppPrefs.instance(RuntimeEnvironment.application);
        String adult = prefs.createLocalProfile("Adult");
        String child = prefs.createLocalChildProfile("Child");
        prefs.selectLocalProfile(adult);
        prefs.updateLocalItem(adult, Video.from("adult-video"), false, true);
        BrowseActivity adultHome = Robolectric.buildActivity(BrowseActivity.class).create().get();
        assertTrue(adultHome.getSupportFragmentManager().findFragmentById(
                com.liskovsoft.smartyoutubetv2.tv.R.id.main_frame) instanceof BrowseFragment);
        assertEquals("adult-video", historyAtSectionEntry(adultHome).get(0).videoId);
        assertTrue(prefs.setChildHomeProfile(child));
        com.liskovsoft.smartyoutubetv2.common.app.presenters.BrowsePresenter.unhold();
        BrowseActivity childHome = Robolectric.buildActivity(BrowseActivity.class).create().get();
        assertTrue(childHome.getSupportFragmentManager().findFragmentById(
                com.liskovsoft.smartyoutubetv2.tv.R.id.main_frame) instanceof BrowseFragment);
        assertTrue(historyAtSectionEntry(childHome).isEmpty());
        assertTrue(childHome.onSearchRequested());
        assertNull(shadowOf(childHome).getNextStartedActivity());
    }

    private java.util.List<Video> historyAtSectionEntry(BrowseActivity activity) {
        com.liskovsoft.smartyoutubetv2.common.app.presenters.BrowsePresenter presenter =
                com.liskovsoft.smartyoutubetv2.common.app.presenters.BrowsePresenter.instance(activity);
        RecordingBrowse.delivered = null;
        presenter.updateSections();
        presenter.onSectionFocused(com.liskovsoft.mediaserviceinterfaces.data.MediaGroup.TYPE_HISTORY);
        assertNotNull("History section delivered to the actual browse fragment", RecordingBrowse.delivered);
        return RecordingBrowse.delivered;
    }

    @org.robolectric.annotation.Implements(BrowseFragment.class)
    public static class RecordingBrowse {
        static java.util.List<Video> delivered;
        @org.robolectric.annotation.RealObject BrowseFragment fragment;

        @org.robolectric.annotation.Implementation
        protected void updateSection(com.liskovsoft.smartyoutubetv2.common.app.models.data.VideoGroup group) {
            delivered = new java.util.ArrayList<>(group.getVideos());
            org.robolectric.shadow.api.Shadow.directlyOn(fragment, BrowseFragment.class, "updateSection",
                    org.robolectric.util.ReflectionHelpers.ClassParameter.from(
                            com.liskovsoft.smartyoutubetv2.common.app.models.data.VideoGroup.class, group));
        }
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
