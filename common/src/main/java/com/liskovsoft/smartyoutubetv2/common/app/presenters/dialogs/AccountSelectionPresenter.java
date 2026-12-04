package com.liskovsoft.smartyoutubetv2.common.app.presenters.dialogs;

import android.annotation.SuppressLint;
import android.content.Context;
import android.graphics.drawable.Drawable;
import android.text.TextUtils;

import com.liskovsoft.mediaserviceinterfaces.ServiceManager;
import com.liskovsoft.mediaserviceinterfaces.SignInService;
import com.liskovsoft.mediaserviceinterfaces.oauth.Account;
import com.liskovsoft.sharedutils.helpers.Helpers;
import com.liskovsoft.smartyoutubetv2.common.R;
import com.liskovsoft.smartyoutubetv2.common.app.models.playback.ui.OptionItem;
import com.liskovsoft.smartyoutubetv2.common.app.models.playback.ui.UiOptionItem;
import com.liskovsoft.smartyoutubetv2.common.app.presenters.AppDialogPresenter;
import com.liskovsoft.smartyoutubetv2.common.app.presenters.base.BasePresenter;
import com.liskovsoft.smartyoutubetv2.common.app.presenters.settings.AccountSettingsPresenter;
import com.liskovsoft.smartyoutubetv2.common.misc.MediaServiceManager;
import com.liskovsoft.smartyoutubetv2.common.prefs.AccountsData;
import com.liskovsoft.smartyoutubetv2.common.prefs.AppPrefs;
import com.liskovsoft.smartyoutubetv2.common.prefs.GeneralData;
import com.liskovsoft.smartyoutubetv2.common.utils.GlideIconFetcher;
import com.liskovsoft.smartyoutubetv2.common.utils.Utils;
import com.liskovsoft.youtubeapi.service.YouTubeServiceManager;

import java.util.ArrayList;
import java.util.List;

public class AccountSelectionPresenter extends BasePresenter<Void> {
    private static final String TAG = AccountSelectionPresenter.class.getSimpleName();
    @SuppressLint("StaticFieldLeak")
    private static AccountSelectionPresenter sInstance;
    private final SignInService mSignInService;

    public AccountSelectionPresenter(Context context) {
        super(context);
        ServiceManager service = YouTubeServiceManager.instance();
        mSignInService = service.getSignInService();
    }

    public static AccountSelectionPresenter instance(Context context) {
        if (sInstance == null) {
            sInstance = new AccountSelectionPresenter(context);
        }

        sInstance.setContext(context);

        return sInstance;
    }

    public void show() {
        show(false);
    }

    public void show(boolean force) {
        if (!AccountsData.instance(getContext()).isSelectAccountOnBootEnabled() && !force) {
            // user don't want to see selection dialog
            return;
        }

        List<Account> currentAccounts = mSignInService.getAccounts();
        List<Account> accounts = currentAccounts == null ? new ArrayList<>() : new ArrayList<>(currentAccounts);
        if (accounts.isEmpty()) {
            createAndShowDialog(accounts, new ArrayList<>(), force);
            return;
        }
        GlideIconFetcher.fetchDrawables(getContext(),
                Helpers.map(accounts, Account::getAvatarImageUrl),
                icons -> createAndShowDialog(accounts, icons, force));
    }

    public void nextAccountOrDialog() {
        MediaServiceManager.instance().loadAccounts(this::nextAccountOrDialog);
    }

    public void unhold() {
        sInstance = null;
    }

    private void createAndShowDialog(List<Account> accounts, List<Drawable> icons, boolean force) {
        if (accounts.isEmpty() && !force && AppPrefs.instance(getContext()).getLocalProfiles().isEmpty()) {
            return;
        }

        if (getContext() instanceof android.app.Activity) {
            android.app.Activity activity = (android.app.Activity) getContext();
            if (!activity.isFinishing() && !activity.isDestroyed()) {
                showProfileCards(activity, accounts, icons);
                return;
            }
        }
        AppDialogPresenter dialogPresenter = AppDialogPresenter.instance(getContext());

        appendAccountSelection(accounts, icons, dialogPresenter);
        dialogPresenter.appendSingleButton(UiOptionItem.from(
                getContext().getString(R.string.dialog_add_account), option -> {
                    dialogPresenter.closeDialog();
                    com.liskovsoft.smartyoutubetv2.common.app.presenters.YTSignInPresenter.instance(getContext()).start();
                }));
        dialogPresenter.appendSingleButton(UiOptionItem.from(
                getContext().getString(R.string.settings_accounts), option -> {
                    dialogPresenter.closeDialog();
                    AccountSettingsPresenter.instance(getContext()).show();
                }));

        dialogPresenter.showDialog(getContext().getString(R.string.settings_accounts), this::unhold);
    }

    private String profileLabel(Context context, String tr, String en) {
        return "tr".equals(context.getResources().getConfiguration().locale.getLanguage()) ? tr : en;
    }

    private String childAgeLabel(Context context, int group) {
        return group == 6 ? profileLabel(context, "6–8 yaş", "Ages 6–8")
                : group == 9 ? profileLabel(context, "9–12 yaş", "Ages 9–12")
                : profileLabel(context, "Yaş seçilmedi", "Age not selected");
    }

    private Drawable childAvatar(Context context, int group) {
        int size = dp(context, 96);
        android.graphics.Bitmap bitmap = android.graphics.Bitmap.createBitmap(size, size, android.graphics.Bitmap.Config.ARGB_8888);
        android.graphics.Canvas canvas = new android.graphics.Canvas(bitmap);
        canvas.scale(size / 100f, size / 100f);
        android.graphics.Paint p = new android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG);
        p.setColor(group == 6 ? 0xff1565c0 : 0xff7b1fa2);
        canvas.drawCircle(50, 50, 48, p);
        p.setColor(0xfff8e47a);
        canvas.drawCircle(20, 25, 3, p);
        canvas.drawCircle(78, 28, 4, p);
        canvas.drawCircle(76, 77, 3, p);
        android.graphics.Path shape = new android.graphics.Path();
        if (group == 6) {
            p.setColor(0xffff7043);
            canvas.drawCircle(50, 76, 10, p);
            p.setColor(0xfff4f7ff);
            shape.moveTo(50, 12); shape.quadTo(76, 37, 64, 68);
            shape.lineTo(36, 68); shape.quadTo(24, 37, 50, 12); shape.close();
            canvas.drawPath(shape, p);
            p.setColor(0xff29b6f6);
            canvas.drawCircle(50, 42, 10, p);
            p.setColor(0xffffca28);
            canvas.drawCircle(50, 82, 5, p);
        } else {
            for (int i = 0; i < 10; i++) {
                double angle = -Math.PI / 2 + i * Math.PI / 5;
                float radius = i % 2 == 0 ? 35 : 16;
                float x = 50 + radius * (float)Math.cos(angle);
                float y = 50 + radius * (float)Math.sin(angle);
                if (i == 0) shape.moveTo(x, y); else shape.lineTo(x, y);
            }
            shape.close();
            p.setColor(0xffffd54f);
            canvas.drawPath(shape, p);
            p.setColor(0xff573451);
            canvas.drawCircle(43, 47, 3, p);
            canvas.drawCircle(57, 47, 3, p);
            p.setStyle(android.graphics.Paint.Style.STROKE);
            p.setStrokeWidth(2.5f);
            canvas.drawArc(43, 47, 57, 59, 0, 180, false, p);
        }
        return new android.graphics.drawable.BitmapDrawable(context.getResources(), bitmap);
    }

    private String[] childTopics(Context context, int group, int category) {
        if (group == 6) {
            if (category == 0) return new String[]{profileLabel(context, "Hayvanlar ve dostluk", "Animals and friendship"), profileLabel(context, "Masallar", "Stories")};
            if (category == 1) return new String[]{profileLabel(context, "Çocuk şarkıları", "Children's songs"), profileLabel(context, "Ritim ve hareket", "Rhythm and movement")};
            if (category == 2) return new String[]{profileLabel(context, "Sayılar ve harfler", "Numbers and letters"), profileLabel(context, "Doğa", "Nature")};
        }
        if (group == 9) {
            if (category == 0) return new String[]{profileLabel(context, "Uzay", "Space"), profileLabel(context, "Doğa ve deneyler", "Nature and experiments")};
            if (category == 1) return new String[]{profileLabel(context, "Matematik", "Mathematics"), profileLabel(context, "Sanat ve el işleri", "Arts and crafts")};
            if (category == 2) return new String[]{profileLabel(context, "Macera ve dostluk", "Adventure and friendship"), profileLabel(context, "Hikâyeler", "Stories")};
        }
        return new String[0];
    }

    private void showChildCategory(android.app.Activity activity, String id, String name, String category, int index) {
        AppPrefs prefs = AppPrefs.instance(activity);
        if (!prefs.isLocalChildProfile(id) || !prefs.getLocalProfiles().containsKey(id)) return;
        int group = prefs.getChildAgeGroup(id);
        String[] topics = childTopics(activity, group, index);
        android.app.AlertDialog catalog = new android.app.AlertDialog.Builder(activity)
                .setTitle(category + " • " + childAgeLabel(activity, group))
                .setItems(topics, (d, which) -> new android.app.AlertDialog.Builder(activity)
                        .setTitle(topics[which])
                        .setMessage(profileLabel(activity, "Bu konu için henüz doğrulanmış video yok. Oynatma açılmadı.", "No reviewed videos for this topic yet. Playback is disabled."))
                        .setPositiveButton(android.R.string.ok, (dd, ww) -> showChildCategory(activity, id, name, category, index))
                        .show())
                .setNegativeButton(android.R.string.cancel, (d, w) -> {})
                .create();
        catalog.show();
    }

    public void showChildHome(android.app.Activity activity) {
        String id = AppPrefs.instance(activity).getChildHomeProfile();
        String storedName = AppPrefs.instance(activity).getLocalProfiles().get(id);
        final String name = storedName != null ? storedName : profileLabel(activity, "Çocuk", "Child");
        AppPrefs prefs = AppPrefs.instance(activity);
        int group = prefs.getChildAgeGroup(id);
        android.widget.LinearLayout root = new android.widget.LinearLayout(activity);
        root.setOrientation(android.widget.LinearLayout.VERTICAL);
        root.setPadding(dp(activity, 32), dp(activity, 24), dp(activity, 32), dp(activity, 24));
        root.setBackgroundColor(0xff142b40);
        android.widget.TextView title = new android.widget.TextView(activity);
        title.setText(name + "  •  " + childAgeLabel(activity, group));
        title.setTextColor(0xffffffff);
        title.setTextSize(28);
        root.addView(title);
        android.widget.TextView notice = new android.widget.TextView(activity);
        notice.setText(profileLabel(activity, "İçerik paketleri hazırlanıyor. Henüz doğrulanmış video yok.", "Content packs are being prepared. No verified videos yet."));
        notice.setTextColor(0xffffffff);
        notice.setTextSize(18);
        notice.setPadding(0, dp(activity, 20), 0, dp(activity, 20));
        root.addView(notice);
        android.widget.LinearLayout navigation = new android.widget.LinearLayout(activity);
        navigation.setOrientation(android.widget.LinearLayout.HORIZONTAL);
        root.addView(navigation);
        String[] labels = {
                profileLabel(activity, "Geçmiş", "History"),
                profileLabel(activity, "Takip edilen kanallar", "Followed channels"),
                profileLabel(activity, "Öneriler", "Recommendations"),
                profileLabel(activity, "Ara", "Search")
        };
        String[] empty = {
                profileLabel(activity, "Bu profilde izlenen video yok.", "No videos watched in this profile."),
                profileLabel(activity, "Bu profilde takip edilen kanal yok.", "No channels followed in this profile."),
                profileLabel(activity, "Bu yaş grubu için doğrulanmış öneri yok.", "No reviewed recommendations for this age group."),
                profileLabel(activity, "Bu yaş grubunun kataloğunda aranabilecek doğrulanmış video yok.", "There are no reviewed videos to search for this age group.")
        };
        for (int i = 0; i < labels.length; i++) {
            android.widget.Button button = new android.widget.Button(activity);
            button.setText(labels[i]);
            final String message = empty[i];
            button.setOnClickListener(v -> notice.setText(message));
            navigation.addView(button);
        }
        String[] categories = group == 6
                ? new String[]{profileLabel(activity, "Çizgi film", "Cartoons"), profileLabel(activity, "Şarkılar", "Songs"), profileLabel(activity, "Öğreniyorum", "Learning")}
                : group == 9
                ? new String[]{profileLabel(activity, "Bilim", "Science"), profileLabel(activity, "Eğitim", "Education"), profileLabel(activity, "Çizgi film", "Cartoons")}
                : new String[0];
        android.widget.LinearLayout row = new android.widget.LinearLayout(activity);
        row.setOrientation(android.widget.LinearLayout.HORIZONTAL);
        root.addView(row);
        for (int categoryIndex = 0; categoryIndex < categories.length; categoryIndex++) {
            final int index = categoryIndex;
            String category = categories[index];
            android.widget.Button card = new android.widget.Button(activity);
            card.setText(category + "\n" + profileLabel(activity, "0 video", "0 videos"));
            card.setAllCaps(false);
            card.setFocusable(true);
            card.setOnClickListener(v -> showChildCategory(activity, id, name, category, index));
            card.setTextColor(0xffffffff);
            card.setTextSize(18);
            card.setGravity(android.view.Gravity.CENTER);
            android.graphics.drawable.GradientDrawable idle = new android.graphics.drawable.GradientDrawable();
            idle.setColor(0xff284e83);
            idle.setCornerRadius(dp(activity, 12));
            android.graphics.drawable.GradientDrawable focus = new android.graphics.drawable.GradientDrawable();
            focus.setColor(0xff3869a0);
            focus.setCornerRadius(dp(activity, 12));
            focus.setStroke(dp(activity, 3), 0xffffffff);
            android.graphics.drawable.StateListDrawable states = new android.graphics.drawable.StateListDrawable();
            states.addState(new int[]{android.R.attr.state_focused}, focus);
            states.addState(new int[]{}, idle);
            card.setBackground(states);
            android.widget.LinearLayout.LayoutParams params = new android.widget.LinearLayout.LayoutParams(0, dp(activity, 100), 1);
            params.setMargins(dp(activity, 6), dp(activity, 8), dp(activity, 6), dp(activity, 8));
            row.addView(card, params);
        }
        android.widget.Button back = new android.widget.Button(activity);
        back.setText(profileLabel(activity, "Profil değiştir", "Switch profile"));
        back.setOnClickListener(v -> instance(activity).show(true));
        root.addView(back);
        activity.setContentView(root);
        if (row.getChildCount() > 0) row.getChildAt(0).requestFocus();
        else back.requestFocus();
    }

    private void createChildProfileDraft(android.app.Activity activity) {
        android.widget.LinearLayout form = new android.widget.LinearLayout(activity);
        form.setOrientation(android.widget.LinearLayout.VERTICAL);
        form.setPadding(dp(activity, 20), dp(activity, 8), dp(activity, 20), dp(activity, 8));
        android.widget.EditText input = new android.widget.EditText(activity);
        input.setSingleLine(true);
        input.setHint(profileLabel(activity, "Profil adı", "Profile name"));
        input.setFilters(new android.text.InputFilter[]{new android.text.InputFilter.LengthFilter(32)});
        form.addView(input);
        android.widget.RadioGroup age = new android.widget.RadioGroup(activity);
        age.setOrientation(android.widget.RadioGroup.VERTICAL);
        for (int group : new int[]{6, 9}) {
            android.widget.RadioButton option = new android.widget.RadioButton(activity);
            option.setId(group);
            option.setText(childAgeLabel(activity, group));
            age.addView(option);
        }
        form.addView(age);
        android.app.AlertDialog dialog = new android.app.AlertDialog.Builder(activity)
                .setTitle(profileLabel(activity, "Çocuk profili oluştur", "Create child profile"))
                .setMessage(profileLabel(activity, "PIN gerekmez. İçerik denetimleri tamamlanana kadar profil taslak olarak kalır.", "No PIN required. Profile remains a draft until content checks are ready."))
                .setView(form)
                .setNegativeButton(android.R.string.cancel, (d, w) -> instance(activity).show(true))
                .setPositiveButton(android.R.string.ok, null).create();
        dialog.setOnShowListener(d -> dialog.getButton(android.app.AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
            int group = age.getCheckedRadioButtonId();
            if (group != 6 && group != 9) {
                android.widget.Toast.makeText(activity, profileLabel(activity, "Yaş grubunu seçin.", "Choose an age group."), android.widget.Toast.LENGTH_SHORT).show();
                age.requestFocus();
                return;
            }
            AppPrefs prefs = AppPrefs.instance(activity);
            String id = prefs.createLocalChildProfile(input.getText().toString().trim());
            if (id == null) {
                input.setError(profileLabel(activity, "Profil adı veya profil sınırını kontrol edin.", "Check profile name or profile limit."));
                return;
            }
            if (!prefs.setChildAgeGroup(id, group)) {
                prefs.removeLocalProfile(id);
                android.widget.Toast.makeText(activity, profileLabel(activity, "Yaş grubu kaydedilemedi.", "Age group could not be saved."), android.widget.Toast.LENGTH_LONG).show();
                return;
            }
            dialog.dismiss();
            instance(activity).show(true);
        }));
        dialog.show();
    }

    private void editChildAge(android.app.Activity activity, String id, String name) {
        AppPrefs prefs = AppPrefs.instance(activity);
        String[] items = {childAgeLabel(activity, 6), childAgeLabel(activity, 9)};
        int current = prefs.getChildAgeGroup(id);
        new android.app.AlertDialog.Builder(activity)
                .setTitle(name)
                .setSingleChoiceItems(items, current == 6 ? 0 : current == 9 ? 1 : -1, (d, which) -> {
                    prefs.setChildAgeGroup(id, which == 0 ? 6 : 9);
                    d.dismiss();
                    instance(activity).show(true);
                })
                .setNeutralButton(profileLabel(activity, "Ad / Sil", "Name / Delete"), (d, w) -> editLocalProfile(activity, id, name))
                .setNegativeButton(android.R.string.cancel, (d, w) -> instance(activity).show(true)).show();
    }

    private void editLocalProfile(android.app.Activity activity, String id, String name) {
        AppPrefs prefs = AppPrefs.instance(activity);
        android.widget.EditText input = new android.widget.EditText(activity);
        input.setSingleLine(true);
        input.setFilters(new android.text.InputFilter[]{new android.text.InputFilter.LengthFilter(32)});
        input.setText(name);
        android.app.AlertDialog.Builder builder = new android.app.AlertDialog.Builder(activity)
                .setTitle(profileLabel(activity, "Profil adı", "Profile name"))
                .setView(input)
                .setNegativeButton(android.R.string.cancel, (d, w) -> instance(activity).show(true))
                .setPositiveButton(android.R.string.ok, (d, w) -> {
                    String value = input.getText().toString().trim();
                    boolean saved = id == null ? prefs.createLocalProfile(value) != null : prefs.renameLocalProfile(id, value);
                    if (!saved) {
                        android.widget.Toast.makeText(activity, profileLabel(activity, "Profil kaydedilemedi. İsim ve profil sınırını kontrol edin.", "Could not save profile. Check name and profile limit."), android.widget.Toast.LENGTH_LONG).show();
                        editLocalProfile(activity, id, value);
                    } else instance(activity).show(true);
                });
        if (id != null) builder.setNeutralButton(profileLabel(activity, "Sil", "Delete"), (d, w) ->
                new android.app.AlertDialog.Builder(activity)
                        .setMessage(profileLabel(activity, "Profil silinsin mi?", "Delete profile?"))
                        .setNegativeButton(android.R.string.cancel, (dd, ww) -> instance(activity).show(true))
                        .setPositiveButton(android.R.string.ok, (dd, ww) -> {
                            prefs.removeLocalProfile(id);
                            Utils.updateChannels(activity);
                            instance(activity).show(true);
                        }).show());
        builder.show();
    }

    private void inspectLinkedProfiles(android.app.Activity activity) {
        if (!mSignInService.isSigned() || mSignInService.getSelectedAccount() == null) {
            new android.app.AlertDialog.Builder(activity)
                    .setTitle("YouTube Kids")
                    .setMessage(profileLabel(activity, "Önce ebeveyn Google hesabını seçin.", "Select the parent Google account first."))
                    .setPositiveButton(android.R.string.ok, (d, w) -> instance(activity).show(true)).show();
            return;
        }
        Account initialAccount = mSignInService.getSelectedAccount();
        android.app.ProgressDialog progress = new android.app.ProgressDialog(activity);
        progress.setMessage(profileLabel(activity, "Bağlı profiller kontrol ediliyor…", "Checking linked profiles…"));
        progress.setCancelable(true);
        progress.show();
        java.util.concurrent.atomic.AtomicBoolean cancelled = new java.util.concurrent.atomic.AtomicBoolean(false);
        progress.setOnCancelListener(d -> cancelled.set(true));
        new Thread(() -> {
            String result;
            try {
                com.liskovsoft.youtubeapi.auth.V2.AuthApi api =
                        com.liskovsoft.googlecommon.common.helpers.RetrofitHelper.create(com.liskovsoft.youtubeapi.auth.V2.AuthApi.class);
                String query = com.liskovsoft.youtubeapi.auth.V2.AuthApiHelper.getAccountsListQuery()
                        .replace("\"returnPersonaAccounts\":false", "\"returnPersonaAccounts\":true");
                if (!query.contains("\"returnPersonaAccounts\":true")) throw new IllegalStateException();
                com.liskovsoft.googlecommon.common.models.auth.info.AccountsList response =
                        com.liskovsoft.googlecommon.common.helpers.RetrofitHelper.get(api.getAccountsList(query));
                if (response == null || response.getAccounts() == null) {
                    result = profileLabel(activity, "Profil listesi alınamadı.", "Profile list unavailable.");
                } else {
                    int total = 0;
                    int disabled = 0;
                    for (com.liskovsoft.googlecommon.common.models.auth.info.AccountInt item : response.getAccounts()) {
                        if (item == null) continue;
                        total++;
                        if (item.isDisabled()) disabled++;
                    }
                    result = profileLabel(activity, "Dönen kimlik sayısı: ", "Returned identities: ") + total
                            + "\n" + profileLabel(activity, "Devre dışı kimlikler: ", "Disabled identities: ") + disabled
                            + "\n" + profileLabel(activity, "Kids türü ve ebeveyn denetimleri doğrulanmadı. Hiçbir yeni profil etkinleştirilmedi.", "Kids identity and parental controls are unverified. No new profile was activated.");
                }
            } catch (Exception e) {
                result = profileLabel(activity, "Profil sorgusu başarısız. Mevcut oturum değişmedi.", "Profile query failed. Current session unchanged.");
            }
            final String message = result;
            activity.runOnUiThread(() -> {
                if (activity.isFinishing() || activity.isDestroyed() || cancelled.get()) return;
                progress.dismiss();
                if (mSignInService.getSelectedAccount() != initialAccount) {
                    instance(activity).show(true);
                    return;
                }
                new android.app.AlertDialog.Builder(activity)
                        .setTitle(profileLabel(activity, "Bağlı profil tanılama", "Linked profile diagnostics"))
                        .setMessage(message)
                        .setPositiveButton(android.R.string.ok, (d, w) -> instance(activity).show(true)).show();
            });
        }, "xtube-profile-diagnostics").start();
    }

    private void openOfficialKids(android.app.Activity activity) {
        String[] packages = {"com.google.android.youtube.tvkids", "com.google.android.youtube.tv"};
        for (String packageName : packages) {
            android.content.Intent launch = activity.getPackageManager().getLeanbackLaunchIntentForPackage(packageName);
            if (launch == null) launch = activity.getPackageManager().getLaunchIntentForPackage(packageName);
            if (launch != null) {
                final android.content.Intent target = launch;
                new android.app.AlertDialog.Builder(activity)
                        .setTitle(profileLabel(activity, "YouTube Kids", "YouTube Kids"))
                        .setMessage(profileLabel(activity, "Resmi uygulama açılacak. Çocuğunuzun Kids profilini seçin ve ebeveyn kilidini kontrol edin. XTube bu profili veya filtrelerini henüz doğrulayamıyor.", "The official app will open. Select your child's Kids profile and verify parental controls. XTube cannot verify that profile or its filters yet."))
                        .setNegativeButton(android.R.string.cancel, (d, w) -> instance(activity).show(true))
                        .setPositiveButton(android.R.string.ok, (d, w) -> {
                            try {
                                activity.startActivity(target);
                            } catch (android.content.ActivityNotFoundException | SecurityException e) {
                                android.widget.Toast.makeText(activity, profileLabel(activity, "Resmi uygulama açılamadı.", "Could not open official app."), android.widget.Toast.LENGTH_LONG).show();
                            }
                        }).show();
                return;
            }
        }
        new android.app.AlertDialog.Builder(activity)
                .setTitle("YouTube Kids")
                .setMessage(profileLabel(activity, "Resmi YouTube uygulaması bulunamadı. Google TV uygulamalarından YouTube'u açın veya yükleyin. XTube henüz Kids profillerini doğrulayamıyor.", "Official YouTube app not found. Open or install YouTube from Google TV apps. XTube cannot verify Kids profiles yet."))
                .setPositiveButton(android.R.string.ok, (d, w) -> instance(activity).show(true)).show();
    }

    private int dp(Context context, int value) {
        return Math.round(value * context.getResources().getDisplayMetrics().density);
    }

    private void showProfileCards(android.app.Activity activity, List<Account> accounts, List<Drawable> icons) {
        android.app.Dialog dialog = new android.app.Dialog(activity);
        android.widget.LinearLayout root = new android.widget.LinearLayout(activity);
        root.setOrientation(android.widget.LinearLayout.VERTICAL);
        root.setGravity(android.view.Gravity.CENTER);
        root.setPadding(dp(activity, 24), dp(activity, 24), dp(activity, 24), dp(activity, 24));
        root.setBackgroundColor(0xff141414);
        android.widget.TextView heading = new android.widget.TextView(activity);
        heading.setText(profileLabel(activity, "Kim izliyor?", "Who is watching?"));
        heading.setTextSize(26);
        heading.setTextColor(0xffffffff);
        heading.setGravity(android.view.Gravity.CENTER);
        root.addView(heading);
        android.widget.HorizontalScrollView scroll = new android.widget.HorizontalScrollView(activity);
        scroll.setHorizontalScrollBarEnabled(false);
        scroll.setFillViewport(true);
        android.widget.LinearLayout row = new android.widget.LinearLayout(activity);
        row.setGravity(android.view.Gravity.CENTER);
        row.setPadding(0, dp(activity, 24), 0, dp(activity, 24));
        scroll.addView(row);
        root.addView(scroll, new android.widget.LinearLayout.LayoutParams(-1, -2));
        AppPrefs prefs = AppPrefs.instance(activity);
        String activeLocal = prefs.getActiveLocalProfile();
        android.view.View selected = null;
        for (java.util.Map.Entry<String, String> profile : prefs.getLocalProfiles().entrySet()) {
            String id = profile.getKey();
            boolean child = prefs.isLocalChildProfile(id);
            String label = child ? profile.getValue() + "\n" + childAgeLabel(activity, prefs.getChildAgeGroup(id)) + " • " + profileLabel(activity, "Çocuk", "Child") : profile.getValue();
            android.view.View local = addProfileCard(activity, row, label, child ? childAvatar(activity, prefs.getChildAgeGroup(id)) : null, id.equals(child ? prefs.getChildHomeProfile() : activeLocal) && (child || prefs.getChildHomeProfile().isEmpty()), () -> {
                if (child) {
                    dialog.dismiss();
                    if (prefs.setChildHomeProfile(id)) {
                        activity.getWindow().getDecorView().setVisibility(android.view.View.INVISIBLE);
                        Utils.restartTheApp(activity);
                    }
                    return;
                }
                dialog.dismiss();
                boolean leavingChild = !prefs.getChildHomeProfile().isEmpty();
                if (leavingChild && !prefs.setChildHomeProfile("")) return;
                mSignInService.selectAccount(null);
                prefs.selectLocalProfile(id);
                Utils.restartTheApp(activity);
                Utils.updateChannels(activity);
            });
            if (id.equals(activeLocal)) selected = local;
            local.setOnLongClickListener(v -> {
                dialog.dismiss();
                if (child) editChildAge(activity, id, profile.getValue());
                else editLocalProfile(activity, id, profile.getValue());
                return true;
            });
        }
        for (int i = 0; i < accounts.size(); i++) {
            Account account = accounts.get(i);
            Drawable image = icons != null && i < icons.size() ? icons.get(i) : null;
            String name = TextUtils.isEmpty(account.getName()) ? formatAccount(account) : account.getName();
            android.view.View card = addProfileCard(activity, row, name, image, account.isSelected(), () -> {
                dialog.dismiss();
                selectAccount(account);
            });
            card.setContentDescription(formatAccount(account));
            if (account.isSelected()) selected = card;
        }
        android.view.View guest = addProfileCard(activity, row, profileLabel(activity, "Misafir", "Guest"), null,
                mSignInService.getSelectedAccount() == null && activeLocal.isEmpty(), () -> {
                    dialog.dismiss();
                    selectAccount(null);
                });
        if (selected == null) selected = guest;
        addProfileCard(activity, row, profileLabel(activity, "Hesap ekle", "Add account"), activity.getResources().getDrawable(android.R.drawable.ic_input_add), false, () -> {
            dialog.dismiss();
            com.liskovsoft.smartyoutubetv2.common.app.presenters.YTSignInPresenter.instance(activity).start();
        });
        addProfileCard(activity, row, profileLabel(activity, "Profil ekle", "Add profile"),
                activity.getResources().getDrawable(android.R.drawable.ic_input_add), false, () -> {
            dialog.dismiss();
            editLocalProfile(activity, null, "");
        });
        addProfileCard(activity, row, profileLabel(activity, "Çocuk profili ekle", "Add child profile"),
                activity.getResources().getDrawable(android.R.drawable.ic_input_add), false, () -> {
            dialog.dismiss();
            createChildProfileDraft(activity);
        });
        android.widget.Button manage = new android.widget.Button(activity);
        manage.setText(profileLabel(activity, "Profilleri yönet", "Manage profiles"));
        manage.setOnClickListener(v -> {
            dialog.dismiss();
            AccountSettingsPresenter.instance(activity).show();
        });
        root.addView(manage);
        android.widget.Button kids = new android.widget.Button(activity);
        kids.setText(profileLabel(activity, "YouTube Kids (resmi uygulama)", "YouTube Kids (official app)"));
        kids.setOnClickListener(v -> {
            dialog.dismiss();
            openOfficialKids(activity);
        });
        root.addView(kids);
        android.widget.Button inspect = new android.widget.Button(activity);
        inspect.setText(profileLabel(activity, "Bağlı profilleri kontrol et", "Check linked profiles"));
        inspect.setOnClickListener(v -> {
            dialog.dismiss();
            inspectLinkedProfiles(activity);
        });
        root.addView(inspect);
        dialog.setContentView(root);
        dialog.setOnDismissListener(d -> unhold());
        dialog.show();
        if (dialog.getWindow() != null) {
            dialog.getWindow().setBackgroundDrawableResource(android.R.color.transparent);
            dialog.getWindow().setLayout((int)(activity.getResources().getDisplayMetrics().widthPixels * 0.90f), -2);
        }
        selected.requestFocus();
    }

    private android.view.View addProfileCard(Context context, android.widget.LinearLayout row, String name,
                                              Drawable image, boolean selected, Runnable action) {
        android.widget.LinearLayout card = new android.widget.LinearLayout(context);
        card.setOrientation(android.widget.LinearLayout.VERTICAL);
        card.setGravity(android.view.Gravity.CENTER);
        card.setFocusable(true);
        card.setClickable(true);
        android.widget.LinearLayout.LayoutParams params = new android.widget.LinearLayout.LayoutParams(dp(context, 132), dp(context, 152));
        params.setMargins(dp(context, 6), 0, dp(context, 6), 0);
        row.addView(card, params);
        android.widget.ImageView avatar = new android.widget.ImageView(context);
        if (image != null) avatar.setImageDrawable(image);
        else avatar.setImageResource(android.R.drawable.ic_menu_myplaces);
        avatar.setScaleType(android.widget.ImageView.ScaleType.FIT_CENTER);
        card.addView(avatar, new android.widget.LinearLayout.LayoutParams(dp(context, 76), dp(context, 76)));
        android.widget.TextView label = new android.widget.TextView(context);
        label.setText(name);
        label.setTextColor(0xffffffff);
        label.setTextSize(15);
        label.setGravity(android.view.Gravity.CENTER);
        label.setMaxLines(2);
        label.setEllipsize(TextUtils.TruncateAt.END);
        card.addView(label, new android.widget.LinearLayout.LayoutParams(-1, -2));
        android.graphics.drawable.GradientDrawable normal = new android.graphics.drawable.GradientDrawable();
        normal.setColor(selected ? 0xff284e83 : 0xff303030);
        normal.setCornerRadius(dp(context, 12));
        android.graphics.drawable.GradientDrawable focused = new android.graphics.drawable.GradientDrawable();
        focused.setColor(0xff284e83);
        focused.setCornerRadius(dp(context, 12));
        focused.setStroke(dp(context, 3), 0xffffffff);
        android.graphics.drawable.StateListDrawable states = new android.graphics.drawable.StateListDrawable();
        states.addState(new int[]{android.R.attr.state_focused}, focused);
        states.addState(new int[]{}, normal);
        card.setBackground(states);
        card.setOnClickListener(v -> action.run());
        return card;
    }

    private void appendAccountSelection(List<Account> accounts, List<Drawable> icons, AppDialogPresenter settingsPresenter) {
        List<OptionItem> optionItems = new ArrayList<>();

        optionItems.add(UiOptionItem.from(
                getContext().getString(R.string.dialog_account_none), optionItem -> {
                    selectAccount(null);
                    settingsPresenter.closeDialog();
                }, mSignInService.getSelectedAccount() == null
        ));

        int index = -1;

        for (Account account : accounts) {
            index++;
            CharSequence icon = Utils.icon(icons != null && index < icons.size() ? icons.get(index) : null);
            optionItems.add(UiOptionItem.from(
                    TextUtils.concat(icon, " ", formatAccount(account)), option -> {
                        selectAccount(account);
                        settingsPresenter.closeDialog();
                    }, account.isSelected()
            ));
        }

        settingsPresenter.appendRadioCategory(getContext().getString(R.string.dialog_account_list), optionItems);
    }

    private void nextAccountOrDialog(List<Account> accounts) {
        if (accounts == null || accounts.isEmpty()) {
            AccountSettingsPresenter.instance(getContext()).show();
            return;
        }

        Account current = null;

        for (Account account : accounts) {
            if (account.isSelected()) {
                current = account;
                break;
            }
        }

        int index = accounts.indexOf(current);

        int nextIndex = index + 1;
        // null == 'without account'
        selectAccount(nextIndex == accounts.size() ? null : accounts.get(nextIndex));
        //selectAccount(accounts.get(nextIndex == accounts.size() ? 0 : nextIndex));
    }

    public void selectAccount(Account account) {
        AppPrefs prefs = AppPrefs.instance(getContext());
        boolean leavingChild = !prefs.getChildHomeProfile().isEmpty();
        if (leavingChild && !prefs.setChildHomeProfile("")) return;
        boolean leavingLocal = !prefs.getActiveLocalProfile().isEmpty();
        prefs.clearLocalProfile();
        mSignInService.selectAccount(account);
        if (leavingChild || leavingLocal) Utils.restartTheApp(getContext());
        Utils.updateChannels(getContext());

        // Account history might be turned off (common issue).
        GeneralData generalData = GeneralData.instance(getContext());
        int historyState = generalData.getHistoryState();
        if (historyState != GeneralData.HISTORY_AUTO) {
            MediaServiceManager.instance().enableHistory(historyState != GeneralData.HISTORY_DISABLED);
        }
    }

    private String formatAccount(Account account) {
        String name = account.getName();
        String email = account.getEmail();
        if (TextUtils.isEmpty(name)) return TextUtils.isEmpty(email) ? getContext().getString(R.string.settings_accounts) : email;
        return TextUtils.isEmpty(email) || name.equals(email) ? name : name + " (" + email + ")";
    }
}
