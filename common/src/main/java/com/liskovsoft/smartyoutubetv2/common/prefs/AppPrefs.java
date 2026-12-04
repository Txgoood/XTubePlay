package com.liskovsoft.smartyoutubetv2.common.prefs;

import com.liskovsoft.leanbackassistant.search.ProfileRequestScope;

import com.liskovsoft.smartyoutubetv2.common.app.models.data.Video;

import android.annotation.SuppressLint;
import android.content.Context;
import android.text.TextUtils;

import com.liskovsoft.mediaserviceinterfaces.oauth.Account;
import com.liskovsoft.sharedutils.misc.WeakHashSet;
import com.liskovsoft.sharedutils.prefs.SharedPreferencesBase;
import com.liskovsoft.smartyoutubetv2.common.app.presenters.service.SidebarService;
import com.liskovsoft.smartyoutubetv2.common.misc.MediaServiceManager;
import com.liskovsoft.smartyoutubetv2.common.misc.MediaServiceManager.AccountChangeListener;

public class AppPrefs extends SharedPreferencesBase implements AccountChangeListener {
    private static final String TAG = AppPrefs.class.getSimpleName();
    private static final String PREFS_DIR = "app_prefs";
    @SuppressLint("StaticFieldLeak")
    private static AppPrefs sInstance;
    private static final String ANONYMOUS_PROFILE_NAME = "anonymous";
    private static final String MULTI_PROFILES = "multi_profiles";
    private static final String STATE_UPDATER_DATA = "state_updater_data";
    private static final String CHANNEL_GROUP_DATA = "channel_group_data";
    private static final String SIDEBAR_DATA = "sidebar_data";
    private static final String VIEW_MANAGER_DATA = "view_manager_data";
    private static final String WEB_PROXY_URI = "web_proxy_uri";
    private static final String WEB_PROXY_ENABLED = "web_proxy_enabled";
    private static final String LAST_PROFILE_NAME = "last_profile_name";
    private static final String LOCAL_PROFILES = "xtube_local_profiles_v1";
    private static final String LOCAL_ACTIVE = "xtube_local_active_v1";
    private String mBootResolution;

    public java.util.LinkedHashMap<String, String> getLocalProfiles() {
        java.util.LinkedHashMap<String, String> profiles = new java.util.LinkedHashMap<>();
        try {
            org.json.JSONArray rows = new org.json.JSONArray(getString(LOCAL_PROFILES, "[]"));
            for (int i = 0; i < rows.length(); i++) {
                org.json.JSONObject row = rows.getJSONObject(i);
                profiles.put(row.getString("id"), row.getString("name"));
            }
        } catch (org.json.JSONException ignored) {}
        return profiles;
    }

    private void saveLocalProfiles(java.util.Map<String, String> profiles) {
        org.json.JSONArray rows = new org.json.JSONArray();
        for (java.util.Map.Entry<String, String> profile : profiles.entrySet()) {
            try {
                org.json.JSONObject row = new org.json.JSONObject();
                row.put("id", profile.getKey());
                row.put("name", profile.getValue());
                rows.put(row);
            } catch (org.json.JSONException ignored) {}
        }
        putString(LOCAL_PROFILES, rows.toString());
    }

    public boolean isLocalChildProfile(String id) {
        return id != null && id.startsWith("child-");
    }

    public int getChildAgeGroup(String id) {
        if (!isLocalChildProfile(id)) return 0;
        String age = getString("xtube_child_age_" + id, "");
        return "6".equals(age) ? 6 : "9".equals(age) ? 9 : 0;
    }

    public boolean setChildAgeGroup(String id, int group) {
        if (!isLocalChildProfile(id) || !getLocalProfiles().containsKey(id) || (group != 6 && group != 9)) return false;
        putString("xtube_child_age_" + id, String.valueOf(group));
        return true;
    }

    public String createLocalChildProfile(String name) {
        if (name == null || name.trim().isEmpty() || name.trim().length() > 32) return null;
        java.util.LinkedHashMap<String, String> profiles = getLocalProfiles();
        if (profiles.size() >= 20) return null;
        String id = "child-" + java.util.UUID.randomUUID().toString();
        profiles.put(id, name.trim());
        saveLocalProfiles(profiles);
        return id;
    }

    public String createLocalProfile(String name) {
        if (name == null || name.trim().isEmpty() || name.trim().length() > 32) return null;
        java.util.LinkedHashMap<String, String> profiles = getLocalProfiles();
        if (profiles.size() >= 20) return null;
        String id = java.util.UUID.randomUUID().toString();
        profiles.put(id, name.trim());
        saveLocalProfiles(profiles);
        return id;
    }

    public boolean renameLocalProfile(String id, String name) {
        java.util.LinkedHashMap<String, String> profiles = getLocalProfiles();
        if (!profiles.containsKey(id) || name == null || name.trim().isEmpty() || name.trim().length() > 32) return false;
        profiles.put(id, name.trim());
        saveLocalProfiles(profiles);
        return true;
    }

    // The child selection survives account refreshes and process recreation.
    public long captureRequestScope() {
        return ProfileRequestScope.capture();
    }

    public boolean allowsAdultResult(long scope) {
        return ProfileRequestScope.allowsAdultResult(getContext(), scope);
    }

    public String getChildHomeProfile() {
        return getString(ProfileRequestScope.CHILD_KEY, "");
    }

    public boolean setChildHomeProfile(String id) {
        if (!id.isEmpty() && (!isLocalChildProfile(id) || !getLocalProfiles().containsKey(id))) return false;
        ProfileRequestScope.invalidate();
        return android.preference.PreferenceManager.getDefaultSharedPreferences(getContext())
                .edit().putString(ProfileRequestScope.CHILD_KEY, id).commit();
    }

    public boolean isActiveAdultLocal(String id) {
        return id != null && !id.isEmpty() && getChildHomeProfile().isEmpty() && id.equals(getActiveLocalProfile());
    }

    public synchronized java.util.List<Video> localItems(String id, boolean channels) {
        java.util.List<Video> items = new java.util.ArrayList<>();
        if (!isActiveAdultLocal(id)) return items;
        try {
            org.json.JSONArray rows = new org.json.JSONArray(getString(localItemsKey(id, channels), "[]"));
            for (int i = 0; i < rows.length(); i++) {
                Video item = Video.fromString(rows.getString(i));
                if (item != null) items.add(item);
            }
        } catch (org.json.JSONException ignored) {}
        return items;
    }

    private String localItemsKey(String id, boolean channels) {
        return "xtube_library_" + id + (channels ? "_channels" : "_history");
    }

    public java.util.List<Video> localRecommendations(String id) {
        java.util.List<Video> history = localItems(id, false);
        java.util.Set<String> followed = new java.util.HashSet<>();
        for (Video channel : localItems(id, true)) followed.add(channel.channelId);
        java.util.Collections.sort(history, (left, right) ->
                Boolean.compare(followed.contains(right.channelId), followed.contains(left.channelId)));
        return history;
    }

    public boolean follows(String id, String channelId) {
        for (Video item : localItems(id, true)) {
            if (item.channelId.equals(channelId)) return true;
        }
        return false;
    }

    public synchronized void updateLocalItem(String id, Video item, boolean channel, boolean add) {
        if (!isActiveAdultLocal(id) || item == null) return;
        String key = channel ? item.channelId : item.videoId;
        if (key == null) return;
        org.json.JSONArray rows = new org.json.JSONArray();
        if (add) {
            Video saved = item;
            if (channel) {
                saved = new Video();
                saved.channelId = key;
                saved.title = item.getAuthor() == null ? key : item.getAuthor();
            }
            rows.put(saved.toString());
        }
        for (Video old : localItems(id, channel)) {
            if (!key.equals(channel ? old.channelId : old.videoId)) rows.put(old.toString());
            if (!channel && rows.length() >= 200) break;
        }
        putString(localItemsKey(id, channel), rows.toString());
    }

    public String getActiveLocalProfile() {
        String id = getString(LOCAL_ACTIVE, "");
        return getLocalProfiles().containsKey(id) ? id : "";
    }

    public void selectLocalProfile(String id) {
        if (!getLocalProfiles().containsKey(id) || isLocalChildProfile(id)) return;
        putString(LOCAL_ACTIVE, id);
        onProfileChanged();
    }

    public void clearLocalProfile() {
        if (getActiveLocalProfile().isEmpty()) return;
        putString(LOCAL_ACTIVE, "");
        onProfileChanged();
    }

    public void removeLocalProfile(String id) {
        java.util.LinkedHashMap<String, String> profiles = getLocalProfiles();
        if (!profiles.containsKey(id)) return;
        if (id.equals(getActiveLocalProfile())) clearLocalProfile();
        profiles.remove(id);
        saveLocalProfiles(profiles);
    }

    private final WeakHashSet<ProfileChangeListener> mListeners = new WeakHashSet<>();

    public interface ProfileChangeListener {
        void onProfileChanged();
    }

    private AppPrefs(Context context) {
        //super(context, R.xml.app_prefs); // IndexOutOfBoundsException on Google Streamer
        super(context);

        initProfiles();
    }

    private void initProfiles() {
        MediaServiceManager.instance().addAccountListener(this);
    }

    @Override
    public void onAccountChanged(Account account) {
        if (account != null) putString(LOCAL_ACTIVE, "");
        selectProfile(account);
        onProfileChanged();
    }

    public static AppPrefs instance(Context context) {
        if (sInstance == null) {
            sInstance = new AppPrefs(context);
        }

        return sInstance;
    }

    public boolean isMultiProfilesEnabled() {
        return getBoolean(MULTI_PROFILES, false);
    }

    public void enableMultiProfiles(boolean enabled) {
        if (isMultiProfilesEnabled() == enabled) {
            return;
        }

        putBoolean(MULTI_PROFILES, enabled);
        onProfileChanged();
        //selectAccount(enabled ? MediaServiceManager.instance().getSelectedAccount() : null);
    }

    public String getBootResolution() {
        return mBootResolution;
    }

    public void setBootResolution(String resolution) {
        mBootResolution = resolution;
    }

    public String getStateUpdaterData() {
        // Always use multiple profiles for the history
        return getData(getProfileKey(STATE_UPDATER_DATA, true));
    }

    public void setStateUpdaterData(String data) {
        // Always use multiple profiles for the history
        setData(getProfileKey(STATE_UPDATER_DATA, true), data);
    }

    public String getChannelGroupData() {
        // Always use multiple profiles
        return getData(getProfileKey(CHANNEL_GROUP_DATA,  true));
    }

    public void setChannelGroupData(String data) {
        // Always use multiple profiles
        setData(getProfileKey(CHANNEL_GROUP_DATA,  true), data);
    }

    public String getSidebarData() {
        // Always use multiple profiles
        return getData(getProfileKey(SIDEBAR_DATA,  true));
    }

    public void setSidebarData(String data) {
        // Always use multiple profiles
        setData(getProfileKey(SIDEBAR_DATA,  true), data);
    }

    public String getProfileData(String key) {
        //String data = getData(getProfileKey(key, isMultiProfilesEnabled()));

        // Fallback to non-profile settings
        //return data != null ? data : getData(key);

        return getData(getProfileKey(key, isMultiProfilesEnabled()));
    }

    public void setProfileData(String key, String data) {
        setData(getProfileKey(key, isMultiProfilesEnabled()), data);
    }

    //public String getData(String key) {
    //    // Don't sync hash here. Hashes won't match.
    //    return getString(key, null);
    //}
    //
    //public void setData(String key, String data) {
    //    if (checkData(key, data)) {
    //        putString(key, data);
    //    }
    //}

    public String getWebProxyUri() {
        return getString(WEB_PROXY_URI, "");
    }

    public void setWebProxyUri(String uri) {
        putString(WEB_PROXY_URI, uri);
    }

    public boolean isWebProxyEnabled() {
        return getBoolean(WEB_PROXY_ENABLED, false);
    }

    public void setWebProxyEnabled(boolean enabled) {
        putBoolean(WEB_PROXY_ENABLED, enabled);
    }

    private String getProfileName() {
        return getString(LAST_PROFILE_NAME, null);
    }

    private void setProfileName(String profileName) {
        putString(LAST_PROFILE_NAME, profileName);
    }

    private void selectProfile(Account account) {
        String profileName = account != null && account.getName() != null ? account.getName().replace(" ", "_") : ANONYMOUS_PROFILE_NAME;

        setProfileName(profileName);
    }

    private void onProfileChanged() {
        ProfileRequestScope.invalidate();
        mListeners.forEach(ProfileChangeListener::onProfileChanged);
    }

    public void addListener(ProfileChangeListener listener) {
        if (!mListeners.contains(listener)) {
            if (listener instanceof GeneralData) {
                mListeners.add(0, listener); // data classes should be called before regular listeners
            } else if (listener instanceof SidebarService) {
                mListeners.add(mListeners.isEmpty() ? 0 : 1, listener); // data classes should be called before regular listeners
            } else {
                mListeners.add(listener);
            }
        }
    }

    public void removeListener(ProfileChangeListener listener) {
        mListeners.remove(listener);
    }

    //private String getProfileKey(String key) {
    //    String profileName = getProfileName();
    //    if (!TextUtils.isEmpty(profileName)) {
    //        key = profileName + "_" + key;
    //    }
    //
    //    return key;
    //}

    private String getProfileKey(String key, boolean isMultiProfilesEnabled) {
        String local = getActiveLocalProfile();
        if (!local.isEmpty()) return "xtube_local_" + local + "_" + key;
        String profileName = getProfileName();
        if (!TextUtils.isEmpty(profileName) && isMultiProfilesEnabled) {
            key = profileName + "_" + key;
        }

        return key;
    }
    
    @Override
    protected String getPrefsDir() {
        return PREFS_DIR;
    }
}
