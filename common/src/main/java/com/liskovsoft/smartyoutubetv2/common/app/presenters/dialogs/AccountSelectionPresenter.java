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

    private void createChildProfileDraft(android.app.Activity activity) {
        android.widget.EditText input = new android.widget.EditText(activity);
        input.setSingleLine(true);
        input.setFilters(new android.text.InputFilter[]{new android.text.InputFilter.LengthFilter(32)});
        new android.app.AlertDialog.Builder(activity)
                .setTitle(profileLabel(activity, "Çocuk profili oluştur", "Create child profile"))
                .setMessage(profileLabel(activity, "Bu profil taslak olarak kaydedilir. Ebeveyn PIN ve içerik güvenliği tamamlanana kadar izleme kapalıdır.", "This profile is saved as a draft. Playback remains disabled until parental PIN and content safety are ready."))
                .setView(input)
                .setNegativeButton(android.R.string.cancel, (d, w) -> instance(activity).show(true))
                .setPositiveButton(android.R.string.ok, (d, w) -> {
                    String id = AppPrefs.instance(activity).createLocalChildProfile(input.getText().toString().trim());
                    if (id == null) {
                        android.widget.Toast.makeText(activity, profileLabel(activity, "Profil kaydedilemedi.", "Profile could not be saved."), android.widget.Toast.LENGTH_LONG).show();
                    }
                    instance(activity).show(true);
                }).show();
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
            String label = child ? profile.getValue() + "\n" + profileLabel(activity, "Çocuk • Kilitli", "Child • Locked") : profile.getValue();
            android.view.View local = addProfileCard(activity, row, label, null, !child && id.equals(activeLocal), () -> {
                if (child) {
                    android.widget.Toast.makeText(activity, profileLabel(activity, "Çocuk profili henüz izlemeye açık değil.", "Child profile is not ready for playback."), android.widget.Toast.LENGTH_LONG).show();
                    return;
                }
                dialog.dismiss();
                mSignInService.selectAccount(null);
                prefs.selectLocalProfile(id);
                Utils.updateChannels(activity);
            });
            if (id.equals(activeLocal)) selected = local;
            local.setOnLongClickListener(v -> {
                dialog.dismiss();
                editLocalProfile(activity, id, profile.getValue());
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
        AppPrefs.instance(getContext()).clearLocalProfile();
        mSignInService.selectAccount(account);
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
