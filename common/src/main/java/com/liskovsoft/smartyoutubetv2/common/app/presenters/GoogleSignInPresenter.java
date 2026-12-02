package com.liskovsoft.smartyoutubetv2.common.app.presenters;

import android.annotation.SuppressLint;
import android.content.Context;

import com.liskovsoft.googleapi.oauth2.impl.GoogleSignInService;
import com.liskovsoft.sharedutils.mylogger.Log;
import com.liskovsoft.sharedutils.rx.RxHelper;

import io.reactivex.disposables.Disposable;

public class GoogleSignInPresenter extends SignInPresenter {
    private static final String TAG = GoogleSignInPresenter.class.getSimpleName();
    @SuppressLint("StaticFieldLeak")
    private static GoogleSignInPresenter sInstance;
    private final GoogleSignInService mSignInService;
    private Disposable mSignInAction;
    private Runnable mCallback;

    private GoogleSignInPresenter(Context context) {
        super(context);
        mSignInService = GoogleSignInService.instance();
    }

    public static GoogleSignInPresenter instance(Context context) {
        if (sInstance == null) {
            sInstance = new GoogleSignInPresenter(context);
        }

        sInstance.setContext(context);

        return sInstance;
    }

    public void unhold() {
        RxHelper.disposeActions(mSignInAction);
        sInstance = null;
    }

    @Override
    public void onViewDestroyed() {
        RxHelper.disposeActions(mSignInAction);
        mCallback = null;
        super.onViewDestroyed();
        unhold();
    }

    @Override
    public void onViewInitialized() {
        super.onViewInitialized();
        RxHelper.disposeActions(mSignInAction);
        updateUserCode();
    }

    @Override
    public void onActionClicked() {
        if (getView() != null) {
            getView().close();
        }
    }

    private void updateUserCode() {
        mSignInAction = mSignInService.signInObserve()
                .subscribe(
                        code -> {
                            if (getView() != null && code != null) {
                                getView().showCode(code.getSignInCode(), code.getSignInUrl());
                            }
                        },
                        error -> {
                            Log.e(TAG, "Sign in error: %s", error.getClass().getSimpleName());
                            if (getView() != null) {
                                getView().showCode(getContext().getString(com.liskovsoft.smartyoutubetv2.common.R.string.update_error), "");
                            }
                        },
                        () -> {
                            // Success
                            if (getView() == null) return;
                            Runnable callback = mCallback;
                            mCallback = null;
                            getView().close();
                            if (callback != null) callback.run();
                        }
                 );
    }

    @Override
    public void start() {
        RxHelper.disposeActions(mSignInAction);
        super.start();
    }

    public void start(Runnable onSuccess) {
        RxHelper.disposeActions(mSignInAction);
        mCallback = onSuccess;
        super.start();
    }
}
