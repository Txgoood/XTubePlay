package com.liskovsoft.smartyoutubetv2.common.app.presenters.dialogs;

import android.annotation.SuppressLint;
import android.content.Context;
import com.liskovsoft.appupdatechecker2.AppUpdateChecker;
import com.liskovsoft.appupdatechecker2.AppUpdateCheckerListener;
import com.liskovsoft.sharedutils.helpers.MessageHelpers;
import com.liskovsoft.smartyoutubetv2.common.R;
import com.liskovsoft.smartyoutubetv2.common.app.models.errors.ErrorFragmentData;
import com.liskovsoft.smartyoutubetv2.common.app.models.playback.ui.OptionItem;
import com.liskovsoft.smartyoutubetv2.common.app.models.playback.ui.UiOptionItem;
import com.liskovsoft.smartyoutubetv2.common.app.presenters.AppDialogPresenter;
import com.liskovsoft.smartyoutubetv2.common.app.presenters.BrowsePresenter;
import com.liskovsoft.smartyoutubetv2.common.app.presenters.base.BasePresenter;
import com.liskovsoft.smartyoutubetv2.common.prefs.GeneralData;
import com.liskovsoft.smartyoutubetv2.common.utils.LoadingManager;
import com.liskovsoft.smartyoutubetv2.common.utils.Utils;

import java.util.ArrayList;
import java.util.List;

public class AppUpdatePresenter extends BasePresenter<Void> implements AppUpdateCheckerListener {
    @SuppressLint("StaticFieldLeak")
    private static AppUpdatePresenter sInstance;
    private final AppUpdateChecker mUpdateChecker;
    private final AppDialogPresenter mSettingsPresenter;
    private final String[] mUpdateManifestUrls;
    private boolean mIsForceCheck;

    public AppUpdatePresenter(Context context) {
        super(context);
        mUpdateChecker = new AppUpdateChecker(context, this);
        mSettingsPresenter = AppDialogPresenter.instance(context);
        mUpdateManifestUrls = context.getResources().getStringArray(R.array.update_urls);
    }

    public static AppUpdatePresenter instance(Context context) {
        if (sInstance == null) {
            sInstance = new AppUpdatePresenter(context);
        }

        sInstance.setContext(context);

        return sInstance;
    }

    public static void unhold() {
        sInstance = null;
    }

    public void start(boolean forceCheck) {
        // XTube Play uses its own signed releases, not upstream APKs.
        if ("com.xtubeplay.tv".equals(getContext().getPackageName())) {
            if (forceCheck) {
                MessageHelpers.showMessage(getContext(), "XTube Play: GitHub releases");
            }
            onFinish();
            return;
        }
        mIsForceCheck = forceCheck;

        if (forceCheck) {
            LoadingManager.showLoading(getContext(), true);
            mUpdateChecker.forceCheckForUpdates(mUpdateManifestUrls);
        } else {
            mUpdateChecker.checkForUpdates(mUpdateManifestUrls);
        }
    }

    private boolean mXTubeCheckRunning;

    private void checkXTubeRelease(boolean forceCheck) {
        if (mXTubeCheckRunning || (!forceCheck && !mUpdateChecker.isUpdateCheckEnabled())) {
            return;
        }
        final Context context = getContext();
        mXTubeCheckRunning = true;
        new Thread(() -> {
            String version = null;
            int build = -1;
            boolean failed = false;
            java.net.HttpURLConnection connection = null;
            try {
                connection = (java.net.HttpURLConnection) new java.net.URL(
                        "https://api.github.com/repos/Txgoood/XTubePlay/releases/latest").openConnection();
                connection.setConnectTimeout(10000);
                connection.setReadTimeout(10000);
                connection.setRequestProperty("Accept", "application/vnd.github+json");
                connection.setRequestProperty("User-Agent", "XTubePlay");
                if (connection.getResponseCode() != 200) {
                    throw new java.io.IOException("Release unavailable");
                }
                java.io.ByteArrayOutputStream data = new java.io.ByteArrayOutputStream();
                try (java.io.InputStream input = connection.getInputStream()) {
                    byte[] buffer = new byte[4096];
                    int count;
                    while ((count = input.read(buffer)) != -1) {
                        data.write(buffer, 0, count);
                        if (data.size() > 1048576) throw new java.io.IOException("Release response too large");
                    }
                }
                org.json.JSONObject release = new org.json.JSONObject(data.toString("UTF-8"));
                String tag = release.getString("tag_name");
                java.util.regex.Matcher match = java.util.regex.Pattern.compile("v([0-9]+\\.[0-9]+\\.[0-9]+)-build([0-9]+)").matcher(tag);
                if (!match.matches()) throw new java.io.IOException("Unexpected release tag");
                version = match.group(1);
                build = Integer.parseInt(match.group(2));
                org.json.JSONArray assets = release.getJSONArray("assets");
                boolean hasApk = false;
                for (int i = 0; i < assets.length(); i++) {
                    String name = assets.getJSONObject(i).getString("name");
                    if (name.startsWith("XTubePlay-") && name.endsWith("-universal.apk")) hasApk = true;
                }
                if (!hasApk) throw new java.io.IOException("No release APK");
            } catch (Exception error) {
                failed = true;
            } finally {
                if (connection != null) connection.disconnect();
            }
            final boolean error = failed;
            final int latestBuild = build;
            final String latestVersion = version;
            new android.os.Handler(android.os.Looper.getMainLooper()).post(() -> {
                mXTubeCheckRunning = false;
                if (!Utils.isAppInForegroundFixed() || getViewManager().isPlayerInForeground()) return;
                int installedBuild;
                try {
                    installedBuild = context.getPackageManager().getPackageInfo(context.getPackageName(), 0).versionCode;
                } catch (Exception e) {
                    return;
                }
                if (error) {
                    if (forceCheck) MessageHelpers.showMessage(context, R.string.update_error);
                } else if (latestBuild > installedBuild) {
                    AppDialogPresenter dialog = AppDialogPresenter.instance(getContext());
                    dialog.appendSingleButton(UiOptionItem.from(context.getString(R.string.releases),
                            option -> Utils.openLink(context, Utils.toQrCodeLink("https://github.com/Txgoood/XTubePlay/releases/latest"))));
                    dialog.showDialog("XTube Play v" + latestVersion + " - Build #" + latestBuild);
                } else if (forceCheck) {
                    MessageHelpers.showMessage(context, R.string.update_not_found);
                }
            });
        }, "xtube-release-check").start();
    }

    @Override
    public void onUpdateFound(String versionName, List<String> changelog, String apkPath) {
        if (mIsForceCheck) {
            LoadingManager.showLoading(getContext(), false);
            showUpdateDialog(versionName, changelog, apkPath);
        } else if (GeneralData.instance(getContext()).isOldUpdateNotificationsEnabled()) {
            showUpdateDialog(versionName, changelog, apkPath);
        } else {
            pinUpdateSection(versionName, changelog, apkPath);
        }
    }

    @Override
    public void onUpdateError(Exception error) {
        if (mIsForceCheck) {
            LoadingManager.showLoading(getContext(), false);

            if (AppUpdateCheckerListener.LATEST_VERSION.equals(error.getMessage())) {
                MessageHelpers.showMessage(getContext(), R.string.update_not_found);
            } else {
                MessageHelpers.showMessage(getContext(), String.format("%s: %s", getContext().getString(R.string.update_error),
                        error.getCause() != null ? error.getCause().getMessage() : error.getMessage()));
            }
        }

        onFinish();
    }

    private void showUpdateDialog(String versionName, List<String> changelog, String apkPath) {
        // Don't show update dialog if the player opened or the app is collapsed
        if (getContext() == null || getViewManager().isPlayerInForeground() || !Utils.isAppInForegroundFixed()) {
            return;
        }

        mSettingsPresenter.appendSingleButton(
                UiOptionItem.from(getContext().getString(R.string.install_update), optionItem -> {
                    GeneralData.instance(getContext()).setChangelog(changelog);
                    mUpdateChecker.installUpdate();
                }, false));
        mSettingsPresenter.appendStringsCategory(getContext().getString(R.string.update_changelog), createChangelogOptions(changelog));
        //mSettingsPresenter.appendSingleSwitch(UiOptionItem.from(getContext().getString(R.string.show_again), optionItem -> {
        //    mUpdateChecker.enableUpdateCheck(optionItem.isSelected());
        //}, mUpdateChecker.isUpdateCheckEnabled()));

        //mSettingsPresenter.setOnFinish(getOnFinish());
        mSettingsPresenter.showDialog(String.format("%s %s", getContext().getString(R.string.app_name), versionName), AppUpdatePresenter::unhold);
    }

    private void pinUpdateSection(String versionName, List<String> changelog, String apkPath) {
        // Don't show update dialog if the player opened or the app is collapsed
        if (getContext() == null) {
            return;
        }

        BrowsePresenter.instance(getContext()).pinItem(getContext().getString(R.string.update_found), R.drawable.action_info, new ErrorFragmentData() {
            @Override
            public void onAction() {
                GeneralData.instance(getContext()).setChangelog(changelog);
                mUpdateChecker.installUpdate();
            }

            @Override
            public String getMessage() {
                return String.format("%s %s", getContext().getString(R.string.app_name), versionName) + " " +
                        getContext().getString(R.string.update_changelog) + ":\n" +
                        createChangelog(changelog);
            }

            @Override
            public String getActionText() {
                return getContext().getString(R.string.install_update);
            }
        });
    }

    private List<OptionItem> createChangelogOptions(List<String> changelog) {
        List<OptionItem> options = new ArrayList<>();

        for (String change : changelog) {
            options.add(UiOptionItem.from(change));
        }

        return options;
    }

    private String createChangelog(List<String> changelog) {
        StringBuilder builder = new StringBuilder();

        int maxLines = 30;
        int lineNum = 0;

        for (String change : changelog) {
            if (lineNum > maxLines) {
                break;
            }

            builder.append("- ");
            builder.append(change);
            builder.append("\n");

            lineNum++;
        }

        return builder.toString();
    }
}
