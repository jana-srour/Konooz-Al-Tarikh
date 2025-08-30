package com.novera.konooz_al_islam.ui.imams;

import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.ViewModel;

public class ImamsStoriesViewModel extends ViewModel {

    private final MutableLiveData<String> mText;

    public ImamsStoriesViewModel() {
        mText = new MutableLiveData<>();
        mText.setValue("This is imams stories fragment");
    }

    public LiveData<String> getText() {
        return mText;
    }
}