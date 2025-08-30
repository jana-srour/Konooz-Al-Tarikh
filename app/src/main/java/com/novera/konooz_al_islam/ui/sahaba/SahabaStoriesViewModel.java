package com.novera.konooz_al_islam.ui.sahaba;

import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.ViewModel;

public class SahabaStoriesViewModel extends ViewModel {
    private final MutableLiveData<String> mText;

    public SahabaStoriesViewModel() {
        mText = new MutableLiveData<>();
        mText.setValue("This is sahaba stories fragment");
    }

    public LiveData<String> getText() {
        return mText;
    }
}
